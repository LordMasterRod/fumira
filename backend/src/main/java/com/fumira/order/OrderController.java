package com.fumira.order;

import com.fumira.common.ApiException;
import com.fumira.common.RateLimiter;
import com.fumira.order.Orders.CheckoutForm;
import com.fumira.order.Orders.OrderRow;
import com.fumira.order.Orders.PublicOrder;
import com.fumira.order.Orders.Quote;
import com.fumira.order.Orders.QuoteForm;
import com.fumira.payment.PaymentService;
import com.fumira.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Le jeton de commande (256 bits aléatoires) permet aux clients sans compte de suivre leur achat. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    private final PaymentService payments;
    private final RateLimiter limiter;
    private final JdbcClient db;

    public OrderController(OrderService orders, PaymentService payments, RateLimiter limiter, JdbcClient db) {
        this.orders = orders;
        this.payments = payments;
        this.limiter = limiter;
        this.db = db;
    }

    @PostMapping("/quote")
    Quote quote(@Valid @RequestBody QuoteForm form) {
        return orders.quote(form);
    }

    @PostMapping
    Map<String, String> create(@Valid @RequestBody CheckoutForm form, @AuthenticationPrincipal CurrentUser user, HttpServletRequest req) {
        limiter.check("commande:" + req.getRemoteAddr(), 60);
        payments.requireReady();
        OrderRow o = orders.create(form, user);
        String url;
        try {
            url = payments.payUrl(o);
        } catch (ApiException e) {
            url = ""; // la commande existe : le client peut relancer le paiement depuis sa page
        }
        return Map.of("token", o.token(), "number", o.number(), "payUrl", url);
    }

    @GetMapping("/{token}")
    PublicOrder get(@PathVariable String token) {
        return orders.view(orders.byToken(token));
    }

    @PostMapping("/{token}/sync")
    PublicOrder sync(@PathVariable String token) {
        payments.sync(orders.byToken(token));
        return orders.view(orders.byToken(token));
    }

    @PostMapping("/{token}/pay")
    Map<String, String> pay(@PathVariable String token) {
        return Map.of("payUrl", payments.payUrl(orders.byToken(token)));
    }

    @PostMapping("/{token}/cancel")
    PublicOrder cancel(@PathVariable String token) {
        OrderRow o = orders.byToken(token);
        if (!payments.cancel(o, "Commande annulée par le client.", "Client")) {
            throw ApiException.conflict("Cette commande ne peut plus être annulée en ligne.");
        }
        return orders.view(orders.byToken(token));
    }

    @PostMapping("/{token}/demo-pay")
    PublicOrder demoPay(@PathVariable String token) {
        payments.demoPay(orders.byToken(token));
        return orders.view(orders.byToken(token));
    }

    public record TrackForm(@NotBlank(message = "Indiquez le numéro de commande.") String number,
                            @NotBlank(message = "Indiquez l'e-mail de la commande.") String email) {}

    @PostMapping("/track")
    Map<String, String> track(@Valid @RequestBody TrackForm f, HttpServletRequest req) {
        limiter.check("suivi:" + req.getRemoteAddr(), 15);
        String token = db.sql("select token from orders where number = ? and email = ?")
                .params(f.number().trim().toUpperCase(Locale.ROOT), f.email().trim().toLowerCase(Locale.ROOT))
                .query(String.class).optional()
                .orElseThrow(() -> ApiException.notFound("Aucune commande ne correspond à ce numéro et à cet e-mail."));
        return Map.of("token", token);
    }
}
