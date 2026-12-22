package com.fumira.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fumira")
public record AppProperties(
        String databaseUrl, String publicUrl, boolean secureCookies, String currency,
        String adminEmail, String adminPassword,
        String stripeSecretKey, String stripeWebhookSecret, boolean demoPayments,
        String brevoApiKey, String mailFrom) {

    public boolean stripeEnabled() {
        return stripeSecretKey != null && !stripeSecretKey.isBlank();
    }

    /** Le mode démo ne peut jamais coexister avec une clé Stripe. */
    public boolean demoEnabled() {
        return demoPayments && !stripeEnabled();
    }

    public String url(String path) {
        String base = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
        return base + path;
    }
}
