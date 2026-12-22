package com.fumira.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Accepte directement l'URL fournie par Render (postgres://user:pass@host/base). */
@Configuration
public class DataSourceConfig {

    @Bean
    DataSource dataSource(AppProperties props) {
        HikariConfig cfg = new HikariConfig();
        String url = props.databaseUrl().trim();
        if (url.startsWith("jdbc:")) {
            cfg.setJdbcUrl(url);
        } else {
            URI u = URI.create(url);
            String[] auth = u.getRawUserInfo().split(":", 2);
            String query = u.getRawQuery() == null ? "" : "?" + u.getRawQuery();
            int port = u.getPort() == -1 ? 5432 : u.getPort();
            cfg.setJdbcUrl("jdbc:postgresql://" + u.getHost() + ":" + port + u.getPath() + query);
            cfg.setUsername(URLDecoder.decode(auth[0], StandardCharsets.UTF_8));
            if (auth.length > 1) cfg.setPassword(URLDecoder.decode(auth[1], StandardCharsets.UTF_8));
        }
        cfg.setMaximumPoolSize(8);
        cfg.setMinimumIdle(1);
        return new HikariDataSource(cfg);
    }
}
