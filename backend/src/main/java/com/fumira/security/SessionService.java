package com.fumira.security;

import com.fumira.common.Tokens;
import com.fumira.config.AppProperties;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Sessions en base : seule l'empreinte du jeton est stockée, et chaque session est révocable. */
@Service
public class SessionService {
    public static final String COOKIE = "fumira_session";
    private static final Duration TTL = Duration.ofDays(14);
    private final JdbcClient db;
    private final AppProperties props;

    public SessionService(JdbcClient db, AppProperties props) {
        this.db = db;
        this.props = props;
    }

    public ResponseCookie open(long userId) {
        String token = Tokens.random();
        db.sql("insert into sessions(token_hash, user_id, expires_at) values (?, ?, ?)")
                .params(Tokens.hash(token), userId, OffsetDateTime.now().plus(TTL)).update();
        return cookie(token, TTL);
    }

    public ResponseCookie close(String token) {
        if (token != null) db.sql("delete from sessions where token_hash = ?").param(Tokens.hash(token)).update();
        return cookie("", Duration.ZERO);
    }

    public void closeAll(long userId) {
        db.sql("delete from sessions where user_id = ?").param(userId).update();
    }

    public Optional<CurrentUser> find(String token) {
        return db.sql("""
                select u.id, u.email, u.first_name, u.last_name, u.phone, u.role
                from sessions s join users u on u.id = s.user_id
                where s.token_hash = ? and s.expires_at > now() and u.active""")
                .param(Tokens.hash(token)).query(CurrentUser.class).optional();
    }

    private ResponseCookie cookie(String value, Duration age) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(props.secureCookies())
                .sameSite("Lax").path("/").maxAge(age).build();
    }

    @Scheduled(fixedDelay = 3_600_000)
    void purge() {
        db.sql("delete from sessions where expires_at < now()").update();
        db.sql("delete from password_resets where expires_at < now()").update();
    }
}
