package com.fumira.common;

import com.fumira.security.CurrentUser;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class Audit {
    private final JdbcClient db;

    public Audit(JdbcClient db) { this.db = db; }

    public void log(CurrentUser user, String action, String detail) {
        db.sql("insert into audit_log(actor, action, detail) values (?, ?, ?)")
                .params(user == null ? "Système" : user.email(), action, detail).update();
    }
}
