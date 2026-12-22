package com.fumira.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
public class SecurityConfig {
    private static final String CSP = "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; "
            + "font-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'";

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(11); }

    /** Désactive l'utilisateur par défaut de Spring Security : la connexion passe par AuthController. */
    @Bean
    UserDetailsService noDefaultUser() {
        return name -> { throw new UsernameNotFoundException(name); };
    }

    @Bean
    SecurityFilterChain chain(HttpSecurity http, SessionService sessions) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable) // remplacé par SessionFilter (SameSite + en-tête obligatoire)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(CSP)))
                .addFilterBefore(new SessionFilter(sessions), AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/prescriptions/**").hasAnyRole("ADMIN", "PHARMACIEN")
                        .requestMatchers("/api/admin/users/**", "/api/admin/settings/**", "/api/admin/audit/**",
                                "/api/admin/orders/*/refund").hasRole("ADMIN")
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "GESTIONNAIRE")
                        .requestMatchers("/api/account/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, x) -> writeError(res, 401, "Connectez-vous pour continuer."))
                        .accessDeniedHandler((req, res, x) -> writeError(res, 403, "Accès refusé.")))
                .build();
    }

    static void writeError(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
