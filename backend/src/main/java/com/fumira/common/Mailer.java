package com.fumira.common;

import com.fumira.config.AppProperties;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;

/** Envoi par l'API HTTP de Brevo. Sans clé, les e-mails sont seulement signalés dans les journaux. */
@Component
public class Mailer {
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    private final AppProperties props;
    private final RestClient http = RestClient.create("https://api.brevo.com");

    public Mailer(AppProperties props) { this.props = props; }

    public boolean enabled() {
        return props.brevoApiKey() != null && !props.brevoApiKey().isBlank()
                && props.mailFrom() != null && !props.mailFrom().isBlank();
    }

    /** path : page du site ouverte par le bouton (peut être null). */
    @Async
    public void send(String to, String subject, String text, String button, String path) {
        if (!enabled()) {
            log.info("E-mail non envoyé (Brevo non configuré) : « {} »", subject);
            return;
        }
        StringBuilder html = new StringBuilder("<div style=\"background:#fef2e2;padding:32px 16px;font-family:Arial,sans-serif;color:#08321e\">")
                .append("<div style=\"max-width:560px;margin:auto;background:#fff;padding:32px;border-top:4px solid #ae7d17\">")
                .append("<p style=\"font-size:22px;font-family:Georgia,serif;margin:0 0 20px\">Fumira nature</p>");
        for (String p : text.split("\n")) {
            html.append("<p style=\"line-height:1.6;margin:0 0 14px\">").append(HtmlUtils.htmlEscape(p)).append("</p>");
        }
        if (path != null) {
            html.append("<p style=\"margin:24px 0 0\"><a href=\"").append(HtmlUtils.htmlEscape(props.url(path)))
                    .append("\" style=\"background:#08321e;color:#fff;padding:13px 22px;text-decoration:none;display:inline-block\">")
                    .append(HtmlUtils.htmlEscape(button)).append("</a></p>");
        }
        html.append("</div></div>");
        try {
            http.post().uri("/v3/smtp/email")
                    .header("api-key", props.brevoApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "sender", Map.of("name", "Fumira nature", "email", props.mailFrom()),
                            "to", List.of(Map.of("email", to)),
                            "subject", subject,
                            "htmlContent", html.toString()))
                    .retrieve().toBodilessEntity();
        } catch (Exception e) {
            log.error("Échec d'envoi de l'e-mail « {} » : {}", subject, e.getMessage());
        }
    }
}
