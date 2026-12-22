package com.fumira.admin;

import com.fumira.common.ApiException;
import com.fumira.common.Audit;
import com.fumira.common.Mailer;
import com.fumira.config.AppProperties;
import com.fumira.security.CurrentUser;
import com.fumira.security.SessionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Avis, messages, comptes, réglages et journal. */
@RestController
@RequestMapping("/api/admin")
public class AdminOpsController {
    private static final Set<String> SETTINGS = Set.of("announcement", "phone", "whatsapp", "email", "address", "hours",
            "legal_name", "legal_rccm", "legal_id_nat", "legal_tax", "legal_authorization", "prescriptions");
    private static final String ROLES = "CLIENT|GESTIONNAIRE|PHARMACIEN|ADMIN";

    private final JdbcClient db;
    private final Audit audit;
    private final SessionService sessions;
    private final PasswordEncoder encoder;
    private final AppProperties props;
    private final Mailer mailer;

    public AdminOpsController(JdbcClient db, Audit audit, SessionService sessions, PasswordEncoder encoder, AppProperties props, Mailer mailer) {
        this.db = db;
        this.audit = audit;
        this.sessions = sessions;
        this.encoder = encoder;
        this.props = props;
        this.mailer = mailer;
    }

    // Avis

    public record ReviewRow(Long id, String productName, String author, int rating, String comment, String status, OffsetDateTime createdAt) {}

    @GetMapping("/reviews")
    List<ReviewRow> reviews() {
        return db.sql("""
                select r.id, p.name as product_name, u.first_name || ' ' || u.last_name as author, r.rating, r.comment, r.status, r.created_at
                from reviews r join products p on p.id = r.product_id join users u on u.id = r.user_id
                order by (r.status = 'EN_ATTENTE') desc, r.id desc limit 300""").query(ReviewRow.class).list();
    }

    public record StatusForm(@NotBlank(message = "Statut manquant.") @Pattern(regexp = "PUBLIE|REFUSE", message = "Statut inconnu.") String status) {}

    @PostMapping("/reviews/{id}")
    void review(@PathVariable long id, @Valid @RequestBody StatusForm f, @AuthenticationPrincipal CurrentUser u) {
        db.sql("update reviews set status = ? where id = ?").params(f.status(), id).update();
        audit.log(u, "Avis " + f.status(), "n° " + id);
    }

    // Messages

    public record MessageRow(Long id, String name, String email, String subject, String body, boolean handled, OffsetDateTime createdAt) {}

    @GetMapping("/messages")
    List<MessageRow> messages() {
        return db.sql("select * from messages order by handled, id desc limit 300").query(MessageRow.class).list();
    }

    @PostMapping("/messages/{id}/toggle")
    void toggle(@PathVariable long id) {
        db.sql("update messages set handled = not handled where id = ?").param(id).update();
    }

    // Comptes (administrateur)

    public record UserRow(Long id, String email, String firstName, String lastName, String phone, String role, boolean active,
                          OffsetDateTime createdAt, long orderCount, long spentCents) {}

    @GetMapping("/users")
    List<UserRow> users() {
        return db.sql("""
                select u.id, u.email, u.first_name, u.last_name, u.phone, u.role, u.active, u.created_at,
                  count(o.id) filter (where o.paid_at is not null) as order_count,
                  coalesce(sum(o.total_cents - o.refunded_cents) filter (where o.paid_at is not null), 0)::bigint as spent_cents
                from users u left join orders o on o.user_id = u.id
                group by u.id order by (u.role <> 'CLIENT') desc, u.id desc limit 1000""").query(UserRow.class).list();
    }

    public record StaffForm(@NotBlank(message = "Indiquez le prénom.") String firstName, @NotBlank(message = "Indiquez le nom.") String lastName,
                            @NotBlank(message = "Indiquez l'e-mail.") @Email(message = "E-mail invalide.") String email,
                            @NotBlank(message = "Choisissez un rôle.") @Pattern(regexp = ROLES, message = "Rôle inconnu.") String role,
                            @NotBlank(message = "Choisissez un mot de passe.") @Size(min = 8, max = 64, message = "Le mot de passe doit contenir de 8 à 64 caractères.") String password) {}

    @PostMapping("/users")
    void createUser(@Valid @RequestBody StaffForm f, @AuthenticationPrincipal CurrentUser u) {
        db.sql("insert into users(email, password_hash, first_name, last_name, phone, role) values (?, ?, ?, ?, '', ?)")
                .params(f.email().trim().toLowerCase(Locale.ROOT), encoder.encode(f.password()), f.firstName().trim(), f.lastName().trim(), f.role()).update();
        audit.log(u, "Compte créé", f.email() + " (" + f.role() + ")");
    }

    public record AccessForm(@NotBlank(message = "Choisissez un rôle.") @Pattern(regexp = ROLES, message = "Rôle inconnu.") String role, boolean active) {}

    @PutMapping("/users/{id}")
    void access(@PathVariable long id, @Valid @RequestBody AccessForm f, @AuthenticationPrincipal CurrentUser u) {
        if (u.id() == id) throw ApiException.bad("Vous ne pouvez pas modifier vos propres droits.");
        db.sql("update users set role = ?, active = ? where id = ?").params(f.role(), f.active(), id).update();
        if (!f.active()) sessions.closeAll(id);
        audit.log(u, "Droits modifiés", "Compte n° " + id + " : " + f.role() + (f.active() ? "" : ", désactivé"));
    }

    // Réglages (administrateur)

    @GetMapping("/settings")
    Map<String, Object> settings() {
        Map<String, String> values = new LinkedHashMap<>();
        db.sql("select key, value from settings").query(rs -> { values.put(rs.getString(1), rs.getString(2)); });
        return Map.of("values", values,
                "stripe", props.stripeEnabled(),
                "stripeLive", props.stripeEnabled() && props.stripeSecretKey().trim().contains("_live_"),
                "webhook", props.stripeWebhookSecret() != null && !props.stripeWebhookSecret().isBlank(),
                "demo", props.demoEnabled(),
                "mail", mailer.enabled(),
                "webhookUrl", props.url("/api/stripe/webhook"));
    }

    @PutMapping("/settings")
    void saveSettings(@RequestBody Map<String, String> values, @AuthenticationPrincipal CurrentUser u) {
        values.forEach((k, v) -> {
            if (!SETTINGS.contains(k)) return;
            String text = v == null ? "" : v.trim();
            if (text.length() > 500) throw ApiException.bad("Un des champs dépasse 500 caractères.");
            db.sql("insert into settings(key, value) values (?, ?) on conflict (key) do update set value = excluded.value").params(k, text).update();
        });
        audit.log(u, "Réglages modifiés", "");
    }

    public record AuditRow(Long id, String actor, String action, String detail, OffsetDateTime createdAt) {}

    @GetMapping("/audit")
    List<AuditRow> auditLog() {
        return db.sql("select * from audit_log order by id desc limit 300").query(AuditRow.class).list();
    }
}
