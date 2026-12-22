package com.fumira.payment;

import com.fumira.config.AppProperties;
import com.fumira.order.OrderService;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StripeWebhookController {
    private static final Logger log = LoggerFactory.getLogger(StripeWebhookController.class);
    private final AppProperties props;
    private final PaymentService payments;
    private final OrderService orders;
    private final JdbcClient db;

    public StripeWebhookController(AppProperties props, PaymentService payments, OrderService orders, JdbcClient db) {
        this.props = props;
        this.payments = payments;
        this.orders = orders;
        this.db = db;
    }

    @PostMapping("/api/stripe/webhook")
    ResponseEntity<String> receive(@RequestBody String payload,
                                   @RequestHeader(value = "Stripe-Signature", required = false) String signature) throws StripeException {
        String secret = props.stripeWebhookSecret();
        if (secret == null || secret.isBlank() || signature == null) return ResponseEntity.badRequest().body("signature absente");
        Event event;
        try {
            event = Webhook.constructEvent(payload, signature, secret.trim());
        } catch (SignatureVerificationException e) {
            log.warn("Webhook Stripe refusé : signature invalide");
            return ResponseEntity.badRequest().body("signature invalide");
        }
        boolean seen = db.sql("select exists(select 1 from stripe_events where id = ?)").param(event.getId()).query(Boolean.class).single();
        if (seen) return ResponseEntity.ok("deja traite");

        // Chaque traitement est idempotent : l'événement n'est marqué « vu » qu'après succès, sinon Stripe réessaie.
        StripeObject object = object(event);
        switch (event.getType()) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" -> {
                if (object instanceof Session s) payments.refresh(s.getId());
            }
            case "checkout.session.expired" -> {
                if (object instanceof Session s) {
                    orders.bySession(s.getId()).ifPresent(o ->
                            orders.cancelUnpaid(o.id(), "Commande annulée : la page de paiement a expiré.", "Stripe"));
                }
            }
            case "checkout.session.async_payment_failed" -> {
                if (object instanceof Session s) {
                    orders.bySession(s.getId()).ifPresent(o ->
                            orders.cancelUnpaid(o.id(), "Commande annulée : le paiement a été refusé.", "Stripe"));
                }
            }
            case "charge.refunded" -> {
                if (object instanceof Charge c) payments.chargeRefunded(c.getPaymentIntent(), c.getAmountRefunded());
            }
            default -> log.debug("Événement Stripe ignoré : {}", event.getType());
        }
        db.sql("insert into stripe_events(id, type) values (?, ?) on conflict do nothing").params(event.getId(), event.getType()).update();
        return ResponseEntity.ok("ok");
    }

    /** Fonctionne aussi quand la version d'API du webhook diffère de celle de la bibliothèque. */
    private static StripeObject object(Event event) {
        EventDataObjectDeserializer d = event.getDataObjectDeserializer();
        if (d.getObject().isPresent()) return d.getObject().get();
        try {
            return d.deserializeUnsafe();
        } catch (EventDataObjectDeserializationException e) {
            throw new IllegalStateException("Événement Stripe illisible : " + event.getId(), e);
        }
    }
}
