package com.fumira.config;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Au premier démarrage, crée le compte administrateur à partir de ADMIN_EMAIL et ADMIN_PASSWORD. */
@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    public AdminBootstrap(JdbcClient db, PasswordEncoder encoder, AppProperties props) {
        this.db = db;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean exists = db.sql("select exists(select 1 from users where role = 'ADMIN')").query(Boolean.class).single();
        if (exists) return;
        String email = props.adminEmail() == null ? "" : props.adminEmail().trim().toLowerCase(Locale.ROOT);
        String password = props.adminPassword() == null ? "" : props.adminPassword();
        if (email.isEmpty() || password.length() < 10) {
            log.warn("Aucun administrateur : définissez ADMIN_EMAIL et ADMIN_PASSWORD (10 caractères au minimum), puis redémarrez.");
            return;
        }
        db.sql("""
                insert into users(email, password_hash, first_name, last_name, phone, role) values (?, ?, 'Admin', 'Fumira', '', 'ADMIN')
                on conflict (email) do update set role = 'ADMIN', active = true, password_hash = excluded.password_hash""")
                .params(email, encoder.encode(password)).update();
        log.info("Compte administrateur créé.");
    }
}
