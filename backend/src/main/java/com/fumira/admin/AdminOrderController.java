package com.fumira.admin;

import com.fumira.common.ApiException;
import com.fumira.common.Audit;
import com.fumira.common.Mailer;
import com.fumira.order.OrderService;
import com.fumira.order.Orders.Event;
import com.fumira.order.Orders.Item;
import com.fumira.order.Orders.OrderRow;
import com.fumira.order.Orders.Summary;
import com.fumira.payment.PaymentService;
import com.fumira.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tableau de bord et traitement des commandes. */
@RestController
@RequestMapping("/api/admin")
public class AdminOrderController {
    private final JdbcClient db;
    private final OrderService orders;
    private final PaymentService payments;
    private final Mailer mailer;
    private final Audit audit;

    public AdminOrderController(JdbcClient db, OrderService orders, PaymentService payments, Mailer mailer, Audit audit) {
        this.db = db;
        this.orders = orders;
        this.payments = payments;
        this.mailer = mailer;
        this.audit = audit;
    }

    public record Day(LocalDate day, long revenueCents, long orders) {}

    public record Totals(long revenueCents, long orders, long previousRevenueCents, long toPrepare, long toShip) {}

    public record Top(String name, long quantity, long revenueCents) {}

    public record Low(Long id, String name, int stock, int lowStockThreshold) {}

    @GetMapping("/dashboard")
    Map<String, Object> dashboard() {
        Map<String, Object> out = new HashMap<>();
        out.put("totals", db.sql("""
                select
                  coalesce(sum(total_cents - refunded_cents) filter (where paid_at >= current_date - 29), 0)::bigint as revenue_cents,
                  count(*) filter (where paid_at >= current_date - 29) as orders,
                  coalesce(sum(total_cents - refunded_cents) filter (where paid_at < current_date - 29 and paid_at >= current_date - 59), 0)::bigint as previous_revenue_cents,
                  count(*) filter (where status = 'PAYEE') as to_prepare,
                  count(*) filter (where status = 'EN_PREPARATION') as to_ship
                from orders""").query(Totals.class).single());
        out.put("days", db.sql("""
                select d::date as day, coalesce(sum(o.total_cents - o.refunded_cents), 0)::bigint as revenue_cents, count(o.id) as orders
                from generate_series(current_date - 29, current_date, interval '1 day') d
                left join orders o on o.paid_at >= d and o.paid_at < d + interval '1 day'
                group by d order by d""").query(Day.class).list());
        out.put("top", db.sql("""
                select i.name, sum(i.quantity)::bigint as quantity, sum(i.quantity * i.unit_price_cents)::bigint as revenue_cents
                from order_items i join orders o on o.id = i.order_id
                where o.paid_at >= current_date - 29 group by i.name order by 2 desc, 1 limit 6""").query(Top.class).list());
        out.put("low", db.sql("select id, name, stock, low_stock_threshold from products where active and stock <= low_stock_threshold order by stock, name limit 8")
                .query(Low.class).list());
        return out;
    }

    /** Compteurs affichés dans le menu. */
    @GetMapping("/counts")
    Map<String, Long> counts() {
        return Map.of(
                "orders", count("orders where status in ('PAYEE', 'EN_PREPARATION')"),
                "reviews", count("reviews where status = 'EN_ATTENTE'"),
                "messages", count("messages where not handled"));
    }

    private long count(String from) {
        return db.sql("select count(*) from " + from).query(Long.class).single();
    }

    @GetMapping("/orders")
    Map<String, Object> list(@RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String q,
                             @RequestParam(defaultValue = "1") int page) {
        StringBuilder where = new StringBuilder("where true");
        Map<String, Object> args = new HashMap<>();
        if (!status.isBlank()) {
            where.append(" and o.status = :status");
            args.put("status", status);
        }
        if (!q.isBlank()) {
            where.append(" and norm(o.number || ' ' || o.full_name || ' ' || o.email || ' ' || o.phone) like '%' || norm(:q) || '%'");
            args.put("q", q.trim());
        }
        long total = db.sql("select count(*) from orders o " + where).params(args).query(Long.class).single();
        List<Summary> items = db.sql("""
                select o.*, (select coalesce(sum(i.quantity), 0) from order_items i where i.order_id = o.id)::bigint as item_count
                from orders o\s""" + where + " order by o.id desc limit 25 offset " + (Math.max(1, page) - 1) * 25)
                .params(args).query(Summary.class).list();
        return Map.of("items", items, "total", total, "pages", Math.max(1, (total + 24) / 25));
    }

    public record Full(OrderRow order, List<Item> items, List<Event> events) {}

    @GetMapping("/orders/{id}")
    Full get(@PathVariable long id) {
        return new Full(orders.byId(id), orders.items(id), orders.events(id, true));
    }

    public record AdvanceForm(@NotBlank(message = "Statut manquant.") String status, @Size(max = 200, message = "Suivi trop long.") String tracking) {}

    @PostMapping("/orders/{id}/advance")
    Full advance(@PathVariable long id, @Valid @RequestBody AdvanceForm f, @AuthenticationPrincipal CurrentUser u) {
        OrderRow o = orders.advance(id, f.status(), f.tracking(), u.email());
        audit.log(u, "Commande " + f.status(), o.number());
        if (f.status().equals("EXPEDIEE")) {
            mailer.send(o.email(), "Commande " + o.number() + " en route",
                    "Bonjour " + o.fullName() + ",\nVotre commande a été remise à la livraison."
                            + (o.tracking().isBlank() ? "" : "\nSuivi : " + o.tracking()),
                    "Suivre ma commande", "/commande/" + o.token());
        }
        return get(id);
    }

    public record NoteForm(@NotBlank(message = "Écrivez une note.") @Size(max = 1000, message = "Note trop longue.") String message) {}

    @PostMapping("/orders/{id}/note")
    Full note(@PathVariable long id, @Valid @RequestBody NoteForm f, @AuthenticationPrincipal CurrentUser u) {
        orders.byId(id);
        orders.event(id, f.message().trim(), true, u.email());
        return get(id);
    }

    @PostMapping("/orders/{id}/cancel")
    Full cancel(@PathVariable long id, @AuthenticationPrincipal CurrentUser u) {
        OrderRow o = orders.byId(id);
        if (!payments.cancel(o, "Commande annulée par la boutique.", u.email())) {
            throw ApiException.conflict("Seule une commande non payée peut être annulée. Pour une commande payée, faites un remboursement.");
        }
        audit.log(u, "Commande annulée", o.number());
        return get(id);
    }

    public record RefundForm(long amountCents, boolean restock) {}

    @PostMapping("/orders/{id}/refund")
    Full refund(@PathVariable long id, @RequestBody RefundForm f, @AuthenticationPrincipal CurrentUser u) {
        OrderRow o = orders.byId(id);
        payments.refund(o, f.amountCents(), f.restock(), u.email());
        audit.log(u, "Remboursement", o.number() + " : " + String.format(Locale.FRANCE, "%.2f %s", f.amountCents() / 100.0, o.currency()));
        return get(id);
    }

    @GetMapping("/orders/export.csv")
    ResponseEntity<byte[]> export() {
        StringBuilder csv = new StringBuilder("\uFEFFNuméro;Date;Statut;Client;E-mail;Téléphone;Ville;Sous-total;Remise;Livraison;Total;Remboursé;Devise\r\n");
        db.sql("select * from orders order by id desc").query(OrderRow.class).list().forEach(o -> {
            csv.append(o.number()).append(';').append(o.createdAt().toLocalDate()).append(';').append(o.status()).append(';')
                    .append(cell(o.fullName())).append(';').append(cell(o.email())).append(';').append(cell(o.phone())).append(';').append(cell(o.city()));
            for (long v : new long[]{o.subtotalCents(), o.discountCents(), o.shippingCents(), o.totalCents(), o.refundedCents()}) {
                csv.append(';').append(String.format(Locale.FRANCE, "%d,%02d", v / 100, v % 100));
            }
            csv.append(';').append(o.currency()).append("\r\n");
        });
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"commandes-fumira.csv\"")
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Une cellule qui commence par = + - @ serait lue comme une formule par Excel. */
    private static String cell(String v) {
        String t = v.replace("\"", "\"\"").replaceAll("[\\r\\n]+", " ");
        if (!t.isEmpty() && "=+-@".indexOf(t.charAt(0)) >= 0) t = "'" + t;
        return "\"" + t + "\"";
    }
}
