package com.fumira.prescription;

import com.fumira.common.ApiException;
import com.fumira.common.Audit;
import com.fumira.common.Files;
import com.fumira.common.Mailer;
import com.fumira.common.RateLimiter;
import com.fumira.common.Tokens;
import com.fumira.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Produits sur ordonnance : le client envoie son ordonnance, un pharmacien la contrôle,
 * et le règlement se fait hors du site (Stripe n'accepte pas les médicaments sur ordonnance).
 */
@RestController
public class PrescriptionController {
    private final JdbcClient db;
    private final Mailer mailer;
    private final RateLimiter limiter;
    private final Audit audit;

    public PrescriptionController(JdbcClient db, Mailer mailer, RateLimiter limiter, Audit audit) {
        this.db = db;
        this.mailer = mailer;
        this.limiter = limiter;
        this.audit = audit;
    }

    private static String required(String v, int max, String message) {
        if (v == null || v.isBlank() || v.length() > max) throw ApiException.bad(message);
        return v.trim();
    }

    @PostMapping("/api/prescriptions")
    Map<String, String> submit(@RequestParam long productId, @RequestParam(defaultValue = "1") int quantity,
                               @RequestParam String fullName, @RequestParam String email, @RequestParam String phone,
                               @RequestParam(defaultValue = "") String note, @RequestParam MultipartFile file,
                               @AuthenticationPrincipal CurrentUser user, HttpServletRequest req) {
        limiter.check("ordonnance:" + req.getRemoteAddr(), 8);
        String name = required(fullName, 160, "Indiquez votre nom complet.");
        String mail = required(email, 200, "Indiquez votre e-mail.").toLowerCase(Locale.ROOT);
        if (!mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw ApiException.bad("E-mail invalide.");
        String tel = required(phone, 40, "Indiquez votre téléphone.");
        if (quantity < 1 || quantity > 20) throw ApiException.bad("Quantité invalide.");
        if (note.length() > 600) throw ApiException.bad("Note trop longue.");
        String product = db.sql("select name from products where id = ? and active and prescription_required").param(productId)
                .query(String.class).optional().orElseThrow(() -> ApiException.notFound("Ce produit n'est plus au catalogue."));
        Files.Upload up = Files.read(file, true);
        String fileName = file.getOriginalFilename() == null ? "ordonnance" : file.getOriginalFilename().replaceAll("[^\\p{L}\\p{N}._ -]", "_");
        String token = Tokens.random();
        db.sql("""
                insert into prescriptions(token, user_id, product_id, product_name, quantity, full_name, email, phone, note, file_name, file_type, file_data)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(token, user == null ? null : user.id(), productId, product, quantity, name, mail, tel, note.trim(),
                        fileName.substring(0, Math.min(120, fileName.length())), up.type(), up.data()).update();
        mailer.send(mail, "Ordonnance reçue", "Bonjour " + name + ",\nVotre ordonnance est bien arrivée. Notre pharmacien la contrôle et vous répond par e-mail.", null, null);
        return Map.of("status", "RECUE");
    }

    // ---------------------------------------------------------------- pharmacien

    public record Row(Long id, String productName, int quantity, String fullName, String email, String phone, String note,
                      String fileName, String fileType, boolean hasFile, String status, String pharmacistNote, String reviewedBy,
                      OffsetDateTime createdAt, OffsetDateTime reviewedAt) {}

    @GetMapping("/api/admin/prescriptions")
    List<Row> list() {
        return db.sql("""
                select id, product_name, quantity, full_name, email, phone, note, file_name, file_type, file_data is not null as has_file,
                       status, pharmacist_note, reviewed_by, created_at, reviewed_at
                from prescriptions order by (status = 'RECUE') desc, id desc limit 300""").query(Row.class).list();
    }

    private record Doc(String name, String type, byte[] data) {}

    @GetMapping("/api/admin/prescriptions/{id}/file")
    ResponseEntity<byte[]> file(@PathVariable long id, @AuthenticationPrincipal CurrentUser user) {
        Doc d = db.sql("select file_name, file_type, file_data from prescriptions where id = ? and file_data is not null").param(id)
                .query((rs, n) -> new Doc(rs.getString(1), rs.getString(2), rs.getBytes(3))).optional()
                .orElseThrow(() -> ApiException.notFound("Fichier introuvable."));
        audit.log(user, "Consultation d'ordonnance", "Demande n° " + id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(d.type())).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(d.name(), StandardCharsets.UTF_8).build().toString())
                .body(d.data());
    }

    public record Decision(@NotBlank(message = "Choisissez une décision.") String status,
                           @Size(max = 800, message = "Message trop long.") String note) {}

    @PostMapping("/api/admin/prescriptions/{id}/decision")
    void decide(@PathVariable long id, @Valid @RequestBody Decision d, @AuthenticationPrincipal CurrentUser user) {
        String from = switch (d.status()) {
            case "VALIDEE", "REFUSEE" -> "RECUE";
            case "REMISE" -> "VALIDEE";
            default -> throw ApiException.bad("Décision inconnue.");
        };
        String note = d.note() == null ? "" : d.note().trim();
        if (d.status().equals("REFUSEE") && note.isEmpty()) throw ApiException.bad("Expliquez le motif du refus au client.");
        int n = db.sql("""
                update prescriptions set status = ?, pharmacist_note = case when ? = '' then pharmacist_note else ? end,
                    reviewed_by = ?, reviewed_at = now() where id = ? and status = ?""")
                .params(d.status(), note, note, user.email(), id, from).update();
        if (n == 0) throw ApiException.conflict("Cette demande a déjà été traitée. Rechargez la page.");
        audit.log(user, "Ordonnance : " + d.status(), "Demande n° " + id);
        if (d.status().equals("REMISE")) return;
        Row r = list().stream().filter(x -> x.id() == id).findFirst().orElse(null);
        if (r == null) return;
        boolean ok = d.status().equals("VALIDEE");
        mailer.send(r.email(), ok ? "Ordonnance validée" : "Ordonnance non validée",
                "Bonjour " + r.fullName() + ",\n" + (ok
                        ? "Votre ordonnance pour « " + r.productName() + " » est validée. Nous vous contactons au " + r.phone() + " pour le retrait et le règlement."
                        : "Nous ne pouvons pas donner suite à votre demande pour « " + r.productName() + " ».")
                        + (note.isEmpty() ? "" : "\nMessage du pharmacien : " + note), null, null);
    }
}
