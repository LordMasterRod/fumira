package com.fumira.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/** Formes de données des commandes. */
public final class Orders {
    private Orders() {}

    public record Line(@NotNull(message = "Article invalide.") Long productId,
                       @Min(value = 1, message = "Quantité invalide.") @Max(value = 50, message = "50 unités au maximum par article.") int quantity) {}

    public record QuoteForm(@NotEmpty(message = "Votre panier est vide.") @Size(max = 60, message = "Trop d'articles différents.") List<@Valid Line> items,
                            Long zoneId, String promoCode) {}

    public record CheckoutForm(@NotEmpty(message = "Votre panier est vide.") @Size(max = 60, message = "Trop d'articles différents.") List<@Valid Line> items,
                               @NotBlank(message = "Indiquez votre e-mail.") @Email(message = "E-mail invalide.") @Size(max = 200, message = "E-mail trop long.") String email,
                               @NotBlank(message = "Indiquez votre nom complet.") @Size(max = 160, message = "Nom trop long.") String fullName,
                               @NotBlank(message = "Indiquez votre téléphone.") @Size(min = 7, max = 40, message = "Téléphone invalide.") String phone,
                               @Size(max = 300, message = "Adresse trop longue.") String addressLine,
                               @Size(max = 120, message = "Ville trop longue.") String city,
                               @Size(max = 120, message = "Pays trop long.") String country,
                               @NotNull(message = "Choisissez un mode de livraison.") Long zoneId,
                               @Size(max = 600, message = "Note trop longue.") String note,
                               String promoCode,
                               boolean acceptTerms) {}

    public record Quote(long subtotalCents, long discountCents, long shippingCents, long totalCents, String promoCode, String promoMessage) {}

    public record OrderRow(Long id, String number, String token, Long userId, String email, String fullName, String phone,
                           String addressLine, String city, String country, String zoneName, String note,
                           long subtotalCents, long discountCents, long shippingCents, long totalCents, long refundedCents,
                           String currency, String promoCode, String status, boolean stockReserved,
                           String stripeSessionId, String stripePaymentIntent, String tracking,
                           OffsetDateTime createdAt, OffsetDateTime paidAt, OffsetDateTime expiresAt) {}

    public record Item(Long id, Long productId, String name, String sku, String format, long unitPriceCents, int quantity) {}

    public record Event(Long id, String message, boolean internal, String actor, OffsetDateTime createdAt) {}

    /** Vue client : sans identifiants Stripe ni notes internes. */
    public record PublicOrder(String number, String token, String email, String fullName, String phone, String addressLine,
                              String city, String country, String zoneName, String note, long subtotalCents, long discountCents,
                              long shippingCents, long totalCents, long refundedCents, String currency, String promoCode,
                              String status, String tracking, OffsetDateTime createdAt, OffsetDateTime paidAt,
                              List<Item> items, List<Event> events) {}

    public record Summary(String number, String token, String fullName, String email, long totalCents, String currency, String status,
                          OffsetDateTime createdAt, long itemCount, Long id) {}
}
