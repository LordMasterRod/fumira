package com.fumira.order;

import com.fumira.catalog.Catalog.Zone;
import com.fumira.common.ApiException;
import com.fumira.common.Tokens;
import com.fumira.config.AppProperties;
import com.fumira.order.Orders.CheckoutForm;
import com.fumira.order.Orders.Event;
import com.fumira.order.Orders.Item;
import com.fumira.order.Orders.Line;
import com.fumira.order.Orders.OrderRow;
import com.fumira.order.Orders.PublicOrder;
import com.fumira.order.Orders.Quote;
import com.fumira.order.Orders.QuoteForm;
import com.fumira.security.CurrentUser;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    public static final String PENDING = "EN_ATTENTE_PAIEMENT";
    /** Durée pendant laquelle le stock est réservé (une session Stripe doit durer au moins 30 min). */
    public static final int HOLD_MINUTES = 40;

    private final JdbcClient db;
    private final AppProperties props;

    public OrderService(JdbcClient db, AppProperties props) {
        this.db = db;
        this.props = props;
    }

    private record Prod(Long id, String name, String sku, String format, long priceCents, int stock,
                        boolean prescriptionRequired, boolean active) {}

    private record Promo(Long id, String code, String type, long value, long minSubtotalCents, LocalDate endsAt,
                         Integer maxUses, int usedCount, boolean active) {}

    private record Priced(Prod product, int quantity) {}

    // ---------------------------------------------------------------- calculs

    /** Les prix viennent toujours de la base, jamais du navigateur. */
    private List<Priced> price(List<Line> lines, boolean lock) {
        Map<Long, Integer> wanted = new TreeMap<>(); // trié : même ordre de verrouillage pour toutes les commandes
        lines.forEach(l -> wanted.merge(l.productId(), l.quantity(), Integer::sum));
        List<Priced> out = new ArrayList<>();
        wanted.forEach((id, qty) -> {
            Prod p = db.sql("""
                    select id, name, sku, format, price_cents, stock, prescription_required, active
                    from products where id = ?""" + (lock ? " for update" : "")).param(id).query(Prod.class).optional()
                    .filter(Prod::active)
                    .orElseThrow(() -> ApiException.conflict("Un article de votre panier n'est plus au catalogue. Retirez-le pour continuer."));
            if (p.prescriptionRequired()) {
                throw ApiException.bad("« " + p.name() + " » nécessite une ordonnance et ne peut pas être payé en ligne.");
            }
            if (p.stock() < qty) {
                throw ApiException.conflict(p.stock() == 0 ? "« " + p.name() + " » est épuisé."
                        : "Il ne reste que " + p.stock() + " exemplaire(s) de « " + p.name() + " ».");
            }
            out.add(new Priced(p, qty));
        });
        return out;
    }

    private Zone zone(Long id) {
        return db.sql("select * from delivery_zones where id = ? and active").param(id).query(Zone.class).optional()
                .orElseThrow(() -> ApiException.bad("Ce mode de livraison n'est plus proposé."));
    }

    private Promo promo(String code, long subtotal, boolean lock) {
        if (code == null || code.isBlank()) return null;
        Promo p = db.sql("""
                select id, code, type, value, min_subtotal_cents, ends_at, max_uses, used_count, active
                from promo_codes where code = ?""" + (lock ? " for update" : ""))
                .param(code.trim().toUpperCase(Locale.ROOT)).query(Promo.class).optional()
                .filter(Promo::active).orElseThrow(() -> ApiException.bad("Ce code promo n'existe pas."));
        if (p.endsAt() != null && p.endsAt().isBefore(LocalDate.now())) throw ApiException.bad("Ce code promo a expiré.");
        if (p.maxUses() != null && p.usedCount() >= p.maxUses()) throw ApiException.bad("Ce code promo a déjà été entièrement utilisé.");
        if (subtotal < p.minSubtotalCents()) {
            throw ApiException.bad(String.format(Locale.FRANCE, "Ce code s'applique à partir de %.2f %s d'achats.",
                    p.minSubtotalCents() / 100.0, props.currency().toUpperCase()));
        }
        return p;
    }

    private static long discount(Promo p, long subtotal) {
        if (p == null) return 0;
        long d = p.type().equals("POURCENT") ? Math.round(subtotal * p.value() / 100.0) : p.value();
        return Math.min(d, subtotal);
    }

    private static long shipping(Zone z, long afterDiscount) {
        return z == null || (z.freeFromCents() != null && afterDiscount >= z.freeFromCents()) ? 0 : z.feeCents();
    }

    private static long subtotal(List<Priced> items) {
        return items.stream().mapToLong(i -> i.product().priceCents() * i.quantity()).sum();
    }

    public Quote quote(QuoteForm f) {
        long sub = subtotal(price(f.items(), false));
        String message = null;
        Promo promo = null;
        try {
            promo = promo(f.promoCode(), sub, false);
        } catch (ApiException e) {
            message = e.getMessage();
        }
        long disc = discount(promo, sub);
        long ship = shipping(f.zoneId() == null ? null : zone(f.zoneId()), sub - disc);
        return new Quote(sub, disc, ship, sub - disc + ship, promo == null ? null : promo.code(), message);
    }

    // ---------------------------------------------------------------- création

    /** Crée la commande et réserve le stock dans une seule transaction. */
    @Transactional
    public OrderRow create(CheckoutForm f, CurrentUser user) {
        if (!f.acceptTerms()) throw ApiException.bad("Acceptez les conditions générales de vente pour continuer.");
        Zone zone = zone(f.zoneId());
        if (!zone.pickup() && (blank(f.addressLine()) || blank(f.city()) || blank(f.country()))) {
            throw ApiException.bad("Indiquez l'adresse, la ville et le pays de livraison.");
        }
        List<Priced> items = price(f.items(), true);
        long sub = subtotal(items);
        Promo promo = promo(f.promoCode(), sub, true);
        long disc = discount(promo, sub);
        long ship = shipping(zone, sub - disc);
        long total = sub - disc + ship;
        if (total < 50) throw ApiException.bad("Le total est trop faible pour un paiement par carte (minimum 0,50).");

        items.forEach(i -> db.sql("update products set stock = stock - ? where id = ?")
                .params(i.quantity(), i.product().id()).update());
        if (promo != null) db.sql("update promo_codes set used_count = used_count + 1 where id = ?").param(promo.id()).update();

        long seq = db.sql("select nextval('order_number_seq')").query(Long.class).single();
        String number = "FN-" + Year.now() + "-" + seq;
        Long id = db.sql("""
                insert into orders(number, token, user_id, email, full_name, phone, address_line, city, country, zone_name, note,
                    subtotal_cents, discount_cents, shipping_cents, total_cents, currency, promo_code, status, expires_at)
                values (:number, :token, :user, :email, :name, :phone, :line, :city, :country, :zone, :note,
                    :sub, :disc, :ship, :total, :currency, :promo, :status, :expires) returning id""")
                .param("number", number).param("token", Tokens.random()).param("user", user == null ? null : user.id())
                .param("email", f.email().trim().toLowerCase(Locale.ROOT)).param("name", f.fullName().trim())
                .param("phone", f.phone().trim()).param("line", text(f.addressLine())).param("city", text(f.city()))
                .param("country", text(f.country())).param("zone", zone.name()).param("note", text(f.note()))
                .param("sub", sub).param("disc", disc).param("ship", ship).param("total", total)
                .param("currency", props.currency().toUpperCase()).param("promo", promo == null ? null : promo.code())
                .param("status", PENDING).param("expires", OffsetDateTime.now().plusMinutes(HOLD_MINUTES))
                .query(Long.class).single();
        items.forEach(i -> db.sql("""
                insert into order_items(order_id, product_id, name, sku, format, unit_price_cents, quantity)
                values (?, ?, ?, ?, ?, ?, ?)""")
                .params(id, i.product().id(), i.product().name(), i.product().sku(), i.product().format(),
                        i.product().priceCents(), i.quantity()).update());
        event(id, "Commande créée, en attente du paiement.", false, "Système");
        return byId(id);
    }

    // ---------------------------------------------------------------- lecture

    public OrderRow byId(long id) {
        return db.sql("select * from orders where id = ?").param(id).query(OrderRow.class).optional()
                .orElseThrow(() -> ApiException.notFound("Commande introuvable."));
    }

    public OrderRow byToken(String token) {
        return db.sql("select * from orders where token = ?").param(token).query(OrderRow.class).optional()
                .orElseThrow(() -> ApiException.notFound("Commande introuvable."));
    }

    public Optional<OrderRow> bySession(String sessionId) {
        return db.sql("select * from orders where stripe_session_id = ?").param(sessionId).query(OrderRow.class).optional();
    }

    public Optional<OrderRow> byPaymentIntent(String pi) {
        return db.sql("select * from orders where stripe_payment_intent = ?").param(pi).query(OrderRow.class).optional();
    }

    public List<OrderRow> expired() {
        return db.sql("select * from orders where status = ? and expires_at < now() order by id limit 50")
                .param(PENDING).query(OrderRow.class).list();
    }

    public List<Item> items(long orderId) {
        return db.sql("select * from order_items where order_id = ? order by id").param(orderId).query(Item.class).list();
    }

    public List<Event> events(long orderId, boolean withInternal) {
        return db.sql("select * from order_events where order_id = ?" + (withInternal ? "" : " and not internal") + " order by id")
                .param(orderId).query(Event.class).list();
    }

    public PublicOrder view(OrderRow o) {
        return new PublicOrder(o.number(), o.token(), o.email(), o.fullName(), o.phone(), o.addressLine(), o.city(), o.country(),
                o.zoneName(), o.note(), o.subtotalCents(), o.discountCents(), o.shippingCents(), o.totalCents(), o.refundedCents(),
                o.currency(), o.promoCode(), o.status(), o.tracking(), o.createdAt(), o.paidAt(), items(o.id()), events(o.id(), false));
    }

    // ---------------------------------------------------------------- changements d'état

    public void event(long orderId, String message, boolean internal, String actor) {
        db.sql("insert into order_events(order_id, message, internal, actor) values (?, ?, ?, ?)")
                .params(orderId, message, internal, actor).update();
    }

    /** Rattache la session Stripe et prolonge la réservation d'autant. */
    public void attachSession(long orderId, String sessionId) {
        db.sql("update orders set stripe_session_id = ?, expires_at = ? where id = ?")
                .params(sessionId, OffsetDateTime.now().plusMinutes(HOLD_MINUTES), orderId).update();
    }

    private OrderRow lock(long id) {
        return db.sql("select * from orders where id = ? for update").param(id).query(OrderRow.class).single();
    }

    /** Idempotent : renvoie vrai uniquement la première fois que la commande passe à « payée ». */
    @Transactional
    public boolean markPaid(long orderId, String paymentIntent, long amountCents, String currency) {
        OrderRow o = lock(orderId);
        if (o.paidAt() != null) return false;
        db.sql("update orders set status = 'PAYEE', paid_at = now(), stripe_payment_intent = ? where id = ?")
                .params(paymentIntent, orderId).update();
        event(orderId, "Paiement reçu.", false, "Système");
        if (amountCents != o.totalCents() || !o.currency().equalsIgnoreCase(currency)) {
            event(orderId, "À vérifier : montant encaissé " + amountCents + " " + currency + ", attendu " + o.totalCents()
                    + " " + o.currency() + " (en centimes).", true, "Système");
        }
        if (!o.stockReserved()) {
            // Payée après libération du stock : on le reprend sans passer sous zéro et on alerte l'équipe.
            items(orderId).forEach(i -> db.sql("update products set stock = greatest(stock - ?, 0) where id = ?")
                    .params(i.quantity(), i.productId()).update());
            db.sql("update orders set stock_reserved = true where id = ?").param(orderId).update();
            event(orderId, "À vérifier : paiement arrivé après l'annulation, contrôlez le stock.", true, "Système");
        }
        return true;
    }

    /** Annule une commande non payée et libère le stock ainsi que le code promo. */
    @Transactional
    public boolean cancelUnpaid(long orderId, String reason, String actor) {
        OrderRow o = lock(orderId);
        if (!o.status().equals(PENDING)) return false;
        db.sql("update orders set status = 'ANNULEE' where id = ?").param(orderId).update();
        release(o);
        if (o.promoCode() != null) {
            db.sql("update promo_codes set used_count = greatest(used_count - 1, 0) where code = ?").param(o.promoCode()).update();
        }
        event(orderId, reason, false, actor);
        return true;
    }

    private void release(OrderRow o) {
        if (!o.stockReserved()) return;
        items(o.id()).forEach(i -> db.sql("update products set stock = stock + ? where id = ?")
                .params(i.quantity(), i.productId()).update());
        db.sql("update orders set stock_reserved = false where id = ?").param(o.id()).update();
    }

    /** refundedTotal : cumul remboursé connu de Stripe. Idempotent grâce au maximum. */
    @Transactional
    public void recordRefund(long orderId, long refundedTotal, boolean restock, String actor) {
        OrderRow o = lock(orderId);
        long total = Math.max(o.refundedCents(), Math.min(refundedTotal, o.totalCents()));
        if (total > o.refundedCents()) {
            db.sql("update orders set refunded_cents = ? where id = ?").params(total, orderId).update();
            event(orderId, String.format(Locale.FRANCE, "Remboursement de %.2f %s.", (total - o.refundedCents()) / 100.0, o.currency()), false, actor);
        }
        if (total == o.totalCents() && !o.status().equals("REMBOURSEE")) {
            db.sql("update orders set status = 'REMBOURSEE' where id = ?").param(orderId).update();
        }
        if (restock) release(o);
    }

    @Transactional
    public OrderRow advance(long orderId, String next, String tracking, String actor) {
        OrderRow o = lock(orderId);
        String expected = switch (next) {
            case "EN_PREPARATION" -> "PAYEE";
            case "EXPEDIEE" -> "EN_PREPARATION";
            case "LIVREE" -> "EXPEDIEE";
            default -> throw ApiException.bad("Changement de statut inconnu.");
        };
        if (!o.status().equals(expected)) throw ApiException.conflict("Le statut a changé entre-temps. Rechargez la commande.");
        String track = tracking == null || tracking.isBlank() ? o.tracking() : tracking.trim();
        db.sql("update orders set status = ?, tracking = ? where id = ?").params(next, track, orderId).update();
        event(orderId, switch (next) {
            case "EN_PREPARATION" -> "Commande en préparation.";
            case "EXPEDIEE" -> track.isBlank() ? "Commande remise à la livraison." : "Commande remise à la livraison. Suivi : " + track;
            default -> "Commande livrée.";
        }, false, actor);
        return byId(orderId);
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private static String text(String s) { return s == null ? "" : s.trim(); }
}
