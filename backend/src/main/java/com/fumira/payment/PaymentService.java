package com.fumira.payment;

import com.fumira.common.ApiException;
import com.fumira.common.Mailer;
import com.fumira.config.AppProperties;
import com.fumira.order.OrderService;
import com.fumira.order.Orders.Item;
import com.fumira.order.Orders.OrderRow;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.Coupon;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.CouponCreateParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Tout ce qui parle à Stripe. Les appels réseau restent hors des transactions SQL. */
@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private final AppProperties props;
    private final OrderService orders;
    private final Mailer mailer;

    public PaymentService(AppProperties props, OrderService orders, Mailer mailer) {
        this.props = props;
        this.orders = orders;
        this.mailer = mailer;
        if (props.stripeEnabled()) {
            Stripe.apiKey = props.stripeSecretKey().trim();
            Stripe.setMaxNetworkRetries(2);
        } else {
            log.warn(props.demoEnabled() ? "PAIEMENT EN MODE DÉMO : aucun argent n'est encaissé."
                    : "STRIPE_SECRET_KEY absente : le paiement est désactivé.");
        }
    }

    public void requireReady() {
        if (!props.stripeEnabled() && !props.demoEnabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Le paiement en ligne n'est pas encore activé.");
        }
    }

    /** Adresse où envoyer le client pour payer. Réutilise la session encore ouverte. */
    public String payUrl(OrderRow o) {
        if (!o.status().equals(OrderService.PENDING)) throw ApiException.conflict("Cette commande n'attend plus de paiement.");
        requireReady();
        if (props.demoEnabled()) return props.url("/paiement-demo/" + o.token());
        try {
            if (o.stripeSessionId() != null) {
                Session old = Session.retrieve(o.stripeSessionId());
                if ("open".equals(old.getStatus())) return old.getUrl();
                if ("complete".equals(old.getStatus())) {
                    apply(old);
                    return props.url("/commande/" + o.token());
                }
            }
            Session s = Session.create(params(o));
            orders.attachSession(o.id(), s.getId());
            return s.getUrl();
        } catch (StripeException e) {
            throw stripeError(e);
        }
    }

    private SessionCreateParams params(OrderRow o) throws StripeException {
        String currency = o.currency().toLowerCase(Locale.ROOT);
        SessionCreateParams.Builder b = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setLocale(SessionCreateParams.Locale.FR)
                .setCustomerEmail(o.email())
                .setClientReferenceId(o.number())
                .putMetadata("order_id", String.valueOf(o.id()))
                .putMetadata("order_number", o.number())
                .setPaymentIntentData(SessionCreateParams.PaymentIntentData.builder()
                        .setDescription("Commande " + o.number())
                        .putMetadata("order_number", o.number()).build())
                .setExpiresAt(Instant.now().plusSeconds(31 * 60).getEpochSecond())
                .setSuccessUrl(props.url("/commande/" + o.token() + "?retour=paiement"))
                .setCancelUrl(props.url("/commande/" + o.token() + "?retour=annule"));
        for (Item i : orders.items(o.id())) {
            String name = i.format().isBlank() ? i.name() : i.name() + " (" + i.format() + ")";
            b.addLineItem(line(name, i.unitPriceCents(), i.quantity(), currency));
        }
        if (o.shippingCents() > 0) b.addLineItem(line("Livraison : " + o.zoneName(), o.shippingCents(), 1, currency));
        if (o.discountCents() > 0) {
            Coupon c = Coupon.create(CouponCreateParams.builder()
                    .setAmountOff(o.discountCents()).setCurrency(currency)
                    .setDuration(CouponCreateParams.Duration.ONCE).setMaxRedemptions(1L)
                    .setName("Code " + o.promoCode()).build());
            b.addDiscount(SessionCreateParams.Discount.builder().setCoupon(c.getId()).build());
        }
        return b.build();
    }

    private static SessionCreateParams.LineItem line(String name, long amount, long qty, String currency) {
        return SessionCreateParams.LineItem.builder().setQuantity(qty)
                .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                        .setCurrency(currency).setUnitAmount(amount)
                        .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder().setName(name).build())
                        .build())
                .build();
    }

    /** Relit la session chez Stripe : source de vérité du webhook comme de la page de retour. */
    public void refresh(String sessionId) throws StripeException {
        apply(Session.retrieve(sessionId));
    }

    private void apply(Session s) {
        if (!"paid".equals(s.getPaymentStatus())) return;
        OrderRow o = orders.bySession(s.getId()).orElse(null);
        if (o == null) {
            String id = s.getMetadata() == null ? null : s.getMetadata().get("order_id");
            if (id == null) {
                log.warn("Session Stripe {} sans commande associée", s.getId());
                return;
            }
            o = orders.byId(Long.parseLong(id));
        }
        paid(o, s.getPaymentIntent(), s.getAmountTotal(), s.getCurrency());
    }

    private void paid(OrderRow o, String pi, long amount, String currency) {
        if (orders.markPaid(o.id(), pi, amount, currency)) {
            mailer.send(o.email(), "Commande " + o.number() + " confirmée",
                    "Bonjour " + o.fullName() + ",\nNous avons bien reçu votre paiement. Votre commande " + o.number()
                            + " part maintenant en préparation.\nVous pouvez suivre chaque étape sur la page de votre commande.",
                    "Suivre ma commande", "/commande/" + o.token());
        }
    }

    public void demoPay(OrderRow o) {
        if (!props.demoEnabled()) throw ApiException.notFound("Page introuvable.");
        if (!o.status().equals(OrderService.PENDING)) throw ApiException.conflict("Cette commande n'attend plus de paiement.");
        paid(o, null, o.totalCents(), o.currency());
    }

    /** Vérifie l'état du paiement au retour du client, même si le webhook tarde. */
    public void sync(OrderRow o) {
        if (!props.stripeEnabled() || o.stripeSessionId() == null || o.paidAt() != null) return;
        try {
            refresh(o.stripeSessionId());
        } catch (StripeException e) {
            log.warn("Synchronisation impossible pour {} : {}", o.number(), e.getMessage());
        }
    }

    /** Ferme la session Stripe avant de libérer le stock, pour qu'un client ne puisse plus payer. */
    public boolean cancel(OrderRow o, String reason, String actor) {
        if (props.stripeEnabled() && o.stripeSessionId() != null) {
            try {
                Session s = Session.retrieve(o.stripeSessionId());
                if ("complete".equals(s.getStatus())) {
                    apply(s); // payée, ou paiement différé en cours : on n'annule pas
                    return false;
                }
                if ("open".equals(s.getStatus())) s.expire();
            } catch (StripeException e) {
                log.warn("Annulation reportée pour {} : {}", o.number(), e.getMessage());
                return false;
            }
        }
        return orders.cancelUnpaid(o.id(), reason, actor);
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    void cancelExpired() {
        for (OrderRow o : orders.expired()) {
            try {
                cancel(o, "Commande annulée : le paiement n'a pas été effectué à temps.", "Système");
            } catch (RuntimeException e) {
                log.error("Expiration de {} impossible", o.number(), e);
            }
        }
    }

    public void refund(OrderRow o, long amount, boolean restock, String actor) {
        if (o.paidAt() == null) throw ApiException.conflict("Cette commande n'a pas été payée.");
        long left = o.totalCents() - o.refundedCents();
        if (amount <= 0 || amount > left) throw ApiException.bad("Le montant doit être compris entre 0,01 et le reste remboursable.");
        if (props.demoEnabled() && o.stripePaymentIntent() == null) {
            orders.recordRefund(o.id(), o.refundedCents() + amount, restock, actor);
        } else {
            if (!props.stripeEnabled() || o.stripePaymentIntent() == null) {
                throw ApiException.conflict("Cette commande n'a pas de paiement Stripe à rembourser.");
            }
            try {
                // Même clé pour le même état : un double clic ne rembourse pas deux fois.
                String key = UUID.nameUUIDFromBytes((o.number() + ":" + o.refundedCents() + ":" + amount).getBytes()).toString();
                Refund r = Refund.create(RefundCreateParams.builder().setPaymentIntent(o.stripePaymentIntent()).setAmount(amount).build(),
                        RequestOptions.builder().setIdempotencyKey(key).build());
                Charge c = Charge.retrieve(r.getCharge());
                orders.recordRefund(o.id(), c.getAmountRefunded(), restock, actor);
            } catch (StripeException e) {
                throw stripeError(e);
            }
        }
        mailer.send(o.email(), "Remboursement de la commande " + o.number(),
                "Bonjour " + o.fullName() + ",\n" + String.format(Locale.FRANCE, "Nous avons remboursé %.2f %s sur votre commande %s.",
                        amount / 100.0, o.currency(), o.number()) + "\nLe délai d'affichage sur votre compte dépend de votre banque.",
                "Voir la commande", "/commande/" + o.token());
    }

    public void chargeRefunded(String paymentIntent, long refundedTotal) {
        if (paymentIntent == null) return;
        orders.byPaymentIntent(paymentIntent).ifPresent(o -> orders.recordRefund(o.id(), refundedTotal, false, "Stripe"));
    }

    private static ApiException stripeError(StripeException e) {
        log.error("Erreur Stripe ({}) : {}", e.getCode(), e.getMessage());
        return new ApiException(HttpStatus.BAD_GATEWAY, "Le service de paiement ne répond pas. Réessayez dans un instant.");
    }
}
