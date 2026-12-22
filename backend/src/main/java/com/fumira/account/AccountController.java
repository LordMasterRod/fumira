package com.fumira.account;

import com.fumira.catalog.Catalog;
import com.fumira.catalog.Catalog.Card;
import com.fumira.common.ApiException;
import com.fumira.order.Orders.Summary;
import com.fumira.security.CurrentUser;
import com.fumira.security.SessionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final SessionService sessions;

    public AccountController(JdbcClient db, PasswordEncoder encoder, SessionService sessions) {
        this.db = db;
        this.encoder = encoder;
        this.sessions = sessions;
    }

    @GetMapping("/orders")
    List<Summary> orders(@AuthenticationPrincipal CurrentUser u) {
        return db.sql("""
                select o.*, (select coalesce(sum(i.quantity), 0) from order_items i where i.order_id = o.id)::bigint as item_count
                from orders o where o.user_id = ? order by o.id desc limit 200""").param(u.id()).query(Summary.class).list();
    }

    public record PrescriptionLine(String token, String productName, int quantity, String status, String pharmacistNote, OffsetDateTime createdAt) {}

    @GetMapping("/prescriptions")
    List<PrescriptionLine> prescriptions(@AuthenticationPrincipal CurrentUser u) {
        return db.sql("""
                select token, product_name, quantity, status, pharmacist_note, created_at
                from prescriptions where user_id = ? order by id desc""").param(u.id()).query(PrescriptionLine.class).list();
    }

    public record ProfileForm(@NotBlank(message = "Indiquez votre prénom.") @Size(max = 80, message = "Prénom trop long.") String firstName,
                              @NotBlank(message = "Indiquez votre nom.") @Size(max = 80, message = "Nom trop long.") String lastName,
                              @Size(max = 40, message = "Téléphone trop long.") String phone) {}

    @PutMapping("/profile")
    CurrentUser profile(@AuthenticationPrincipal CurrentUser u, @Valid @RequestBody ProfileForm f) {
        db.sql("update users set first_name = ?, last_name = ?, phone = ? where id = ?")
                .params(f.firstName().trim(), f.lastName().trim(), f.phone() == null ? "" : f.phone().trim(), u.id()).update();
        return new CurrentUser(u.id(), u.email(), f.firstName().trim(), f.lastName().trim(), f.phone(), u.role());
    }

    public record PasswordForm(@NotBlank(message = "Indiquez votre mot de passe actuel.") String current,
                               @NotBlank(message = "Choisissez un nouveau mot de passe.") @Size(min = 8, max = 64, message = "Le mot de passe doit contenir de 8 à 64 caractères.") String next) {}

    /** Ferme toutes les autres sessions et en rouvre une pour cet appareil. */
    @PutMapping("/password")
    ResponseEntity<Void> password(@AuthenticationPrincipal CurrentUser u, @Valid @RequestBody PasswordForm f) {
        String hash = db.sql("select password_hash from users where id = ?").param(u.id()).query(String.class).single();
        if (!encoder.matches(f.current(), hash)) throw ApiException.bad("Le mot de passe actuel est incorrect.");
        db.sql("update users set password_hash = ? where id = ?").params(encoder.encode(f.next()), u.id()).update();
        sessions.closeAll(u.id());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessions.open(u.id()).toString()).build();
    }

    // Adresses

    public record Address(Long id, String label, String fullName, String phone, String addressLine, String city, String country) {}

    public record AddressForm(@NotBlank(message = "Donnez un nom à cette adresse.") @Size(max = 60, message = "Nom trop long.") String label,
                              @NotBlank(message = "Indiquez le destinataire.") @Size(max = 160, message = "Nom trop long.") String fullName,
                              @NotBlank(message = "Indiquez le téléphone.") @Size(max = 40, message = "Téléphone trop long.") String phone,
                              @NotBlank(message = "Indiquez l'adresse.") @Size(max = 300, message = "Adresse trop longue.") String addressLine,
                              @NotBlank(message = "Indiquez la ville.") @Size(max = 120, message = "Ville trop longue.") String city,
                              @NotBlank(message = "Indiquez le pays.") @Size(max = 120, message = "Pays trop long.") String country) {}

    @GetMapping("/addresses")
    List<Address> addresses(@AuthenticationPrincipal CurrentUser u) {
        return db.sql("select * from addresses where user_id = ? order by id").param(u.id()).query(Address.class).list();
    }

    @PostMapping("/addresses")
    List<Address> addAddress(@AuthenticationPrincipal CurrentUser u, @Valid @RequestBody AddressForm f) {
        db.sql("insert into addresses(user_id, label, full_name, phone, address_line, city, country) values (?, ?, ?, ?, ?, ?, ?)")
                .params(u.id(), f.label().trim(), f.fullName().trim(), f.phone().trim(), f.addressLine().trim(), f.city().trim(), f.country().trim()).update();
        return addresses(u);
    }

    @DeleteMapping("/addresses/{id}")
    List<Address> deleteAddress(@AuthenticationPrincipal CurrentUser u, @PathVariable long id) {
        db.sql("delete from addresses where id = ? and user_id = ?").params(id, u.id()).update();
        return addresses(u);
    }

    // Favoris

    @GetMapping("/favorites")
    List<Card> favorites(@AuthenticationPrincipal CurrentUser u) {
        return db.sql(Catalog.CARD_SQL + "join favorites f on f.product_id = p.id where f.user_id = :u and p.active and c.active order by p.name")
                .param("u", u.id()).query(Card.class).list();
    }

    @PutMapping("/favorites/{productId}")
    void addFavorite(@AuthenticationPrincipal CurrentUser u, @PathVariable long productId) {
        db.sql("insert into favorites(user_id, product_id) values (?, ?) on conflict do nothing").params(u.id(), productId).update();
    }

    @DeleteMapping("/favorites/{productId}")
    void removeFavorite(@AuthenticationPrincipal CurrentUser u, @PathVariable long productId) {
        db.sql("delete from favorites where user_id = ? and product_id = ?").params(u.id(), productId).update();
    }

    // Avis : réservés aux clients qui ont payé le produit, publiés après modération

    public record ReviewForm(@NotNull(message = "Produit manquant.") Long productId,
                             @Min(value = 1, message = "Choisissez une note.") @Max(value = 5, message = "Note invalide.") int rating,
                             @Size(max = 1500, message = "Avis trop long.") String comment) {}

    @PostMapping("/reviews")
    void review(@AuthenticationPrincipal CurrentUser u, @Valid @RequestBody ReviewForm f) {
        boolean bought = db.sql("""
                select exists(select 1 from orders o join order_items i on i.order_id = o.id
                where o.user_id = ? and i.product_id = ? and o.paid_at is not null)""")
                .params(u.id(), f.productId()).query(Boolean.class).single();
        if (!bought) throw ApiException.bad("Seuls les clients qui ont acheté ce produit peuvent laisser un avis.");
        db.sql("""
                insert into reviews(product_id, user_id, rating, comment) values (?, ?, ?, ?)
                on conflict (product_id, user_id) do update set rating = excluded.rating, comment = excluded.comment,
                    status = 'EN_ATTENTE', created_at = now()""")
                .params(f.productId(), u.id(), f.rating(), f.comment() == null ? "" : f.comment().trim()).update();
    }
}
