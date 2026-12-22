package com.fumira.account;

import com.fumira.common.ApiException;
import com.fumira.common.Mailer;
import com.fumira.common.RateLimiter;
import com.fumira.common.Tokens;
import com.fumira.security.CurrentUser;
import com.fumira.security.SessionFilter;
import com.fumira.security.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final SessionService sessions;
    private final RateLimiter limiter;
    private final Mailer mailer;
    private final String dummyHash;

    public AuthController(JdbcClient db, PasswordEncoder encoder, SessionService sessions, RateLimiter limiter, Mailer mailer) {
        this.db = db;
        this.encoder = encoder;
        this.sessions = sessions;
        this.limiter = limiter;
        this.mailer = mailer;
        this.dummyHash = encoder.encode(Tokens.random().substring(0, 20));
    }

    public record RegisterForm(@NotBlank(message = "Indiquez votre prénom.") @Size(max = 80, message = "Prénom trop long.") String firstName,
                               @NotBlank(message = "Indiquez votre nom.") @Size(max = 80, message = "Nom trop long.") String lastName,
                               @NotBlank(message = "Indiquez votre e-mail.") @Email(message = "E-mail invalide.") @Size(max = 200, message = "E-mail trop long.") String email,
                               @Size(max = 40, message = "Téléphone trop long.") String phone,
                               @NotBlank(message = "Choisissez un mot de passe.") @Size(min = 8, max = 64, message = "Le mot de passe doit contenir de 8 à 64 caractères.") String password) {}

    public record LoginForm(@NotBlank(message = "Indiquez votre e-mail.") String email,
                            @NotBlank(message = "Indiquez votre mot de passe.") String password) {}

    public record ForgotForm(@NotBlank(message = "Indiquez votre e-mail.") String email) {}

    public record ResetForm(@NotBlank(message = "Lien invalide.") String token,
                            @NotBlank(message = "Choisissez un mot de passe.") @Size(min = 8, max = 64, message = "Le mot de passe doit contenir de 8 à 64 caractères.") String password) {}

    private record Login(Long id, String passwordHash, boolean active) {}

    private ResponseEntity<CurrentUser> session(long userId) {
        CurrentUser u = db.sql("select id, email, first_name, last_name, phone, role from users where id = ?")
                .param(userId).query(CurrentUser.class).single();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, sessions.open(userId).toString()).body(u);
    }

    @GetMapping("/me")
    public Map<String, CurrentUser> me(@AuthenticationPrincipal CurrentUser user) {
        return Collections.singletonMap("user", user);
    }

    @PostMapping("/register")
    public ResponseEntity<CurrentUser> register(@Valid @RequestBody RegisterForm f, HttpServletRequest req) {
        limiter.check("inscription:" + req.getRemoteAddr(), 10);
        String email = f.email().trim().toLowerCase(Locale.ROOT);
        boolean exists = db.sql("select exists(select 1 from users where email = ?)").param(email).query(Boolean.class).single();
        if (exists) throw ApiException.conflict("Un compte existe déjà avec cet e-mail. Connectez-vous.");
        long id = db.sql("insert into users(email, password_hash, first_name, last_name, phone) values (?, ?, ?, ?, ?) returning id")
                .params(email, encoder.encode(f.password()), f.firstName().trim(), f.lastName().trim(), f.phone() == null ? "" : f.phone().trim())
                .query(Long.class).single();
        mailer.send(email, "Bienvenue chez Fumira nature",
                "Bonjour " + f.firstName().trim() + ",\nVotre compte est créé. Vous y retrouverez vos commandes, vos adresses et vos favoris.",
                "Voir la boutique", "/boutique");
        return session(id);
    }

    @PostMapping("/login")
    public ResponseEntity<CurrentUser> login(@Valid @RequestBody LoginForm f, HttpServletRequest req) {
        String email = f.email().trim().toLowerCase(Locale.ROOT);
        limiter.check("connexion:" + req.getRemoteAddr(), 80);
        limiter.check("connexion:" + email, 10);
        Login l = db.sql("select id, password_hash, active from users where email = ?").param(email)
                .query(Login.class).optional().orElse(null);
        // Même durée de calcul que le compte existe ou non.
        boolean ok = encoder.matches(f.password(), l == null ? dummyHash : l.passwordHash());
        if (!ok || l == null || !l.active()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "E-mail ou mot de passe incorrect.");
        }
        return session(l.id());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest req) {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, sessions.close(SessionFilter.token(req)).toString()).build();
    }

    /** Répond toujours la même chose, pour ne pas révéler quels e-mails ont un compte. */
    @PostMapping("/forgot")
    public void forgot(@Valid @RequestBody ForgotForm f, HttpServletRequest req) {
        limiter.check("oubli:" + req.getRemoteAddr(), 8);
        String email = f.email().trim().toLowerCase(Locale.ROOT);
        db.sql("select id from users where email = ? and active").param(email).query(Long.class).optional().ifPresent(id -> {
            String token = Tokens.random();
            db.sql("insert into password_resets(token_hash, user_id, expires_at) values (?, ?, ?)")
                    .params(Tokens.hash(token), id, OffsetDateTime.now().plusHours(1)).update();
            mailer.send(email, "Réinitialiser votre mot de passe",
                    "Vous avez demandé un nouveau mot de passe. Ce lien est valable une heure.\nSi vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail.",
                    "Choisir un nouveau mot de passe", "/reinitialiser?jeton=" + token);
        });
    }

    @PostMapping("/reset")
    @Transactional
    public void reset(@Valid @RequestBody ResetForm f) {
        Long id = db.sql("delete from password_resets where token_hash = ? and expires_at > now() returning user_id")
                .param(Tokens.hash(f.token())).query(Long.class).optional()
                .orElseThrow(() -> ApiException.bad("Ce lien a expiré. Demandez-en un nouveau."));
        db.sql("update users set password_hash = ? where id = ?").params(encoder.encode(f.password()), id).update();
        db.sql("delete from password_resets where user_id = ?").param(id).update();
        sessions.closeAll(id);
    }
}
