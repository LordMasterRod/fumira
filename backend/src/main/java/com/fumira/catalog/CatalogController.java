package com.fumira.catalog;

import com.fumira.catalog.Catalog.Card;
import com.fumira.catalog.Catalog.Category;
import com.fumira.catalog.Catalog.Detail;
import com.fumira.catalog.Catalog.Page;
import com.fumira.catalog.Catalog.Product;
import com.fumira.catalog.Catalog.Review;
import com.fumira.catalog.Catalog.Zone;
import com.fumira.common.ApiException;
import com.fumira.common.RateLimiter;
import com.fumira.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CatalogController {
    private static final int PAGE_SIZE = 12;
    private static final Map<String, String> SORTS = Map.of(
            "nouveautes", "p.created_at desc, p.id desc",
            "prix-croissant", "p.price_cents, p.id",
            "prix-decroissant", "p.price_cents desc, p.id",
            "nom", "p.name, p.id",
            "selection", "p.featured desc, p.id");

    private final JdbcClient db;
    private final AppProperties props;
    private final RateLimiter limiter;

    public CatalogController(JdbcClient db, AppProperties props, RateLimiter limiter) {
        this.db = db;
        this.props = props;
        this.limiter = limiter;
    }

    @GetMapping("/api/health")
    Map<String, String> health() {
        db.sql("select 1").query(Integer.class).single();
        return Map.of("status", "ok");
    }

    @GetMapping("/api/config")
    Map<String, Object> config() {
        Map<String, String> settings = new LinkedHashMap<>();
        db.sql("select key, value from settings").query(rs -> { settings.put(rs.getString(1), rs.getString(2)); });
        Map<String, Object> out = new HashMap<>();
        out.put("currency", props.currency().toUpperCase());
        out.put("paymentsReady", props.stripeEnabled() || props.demoEnabled());
        out.put("demoPayments", props.demoEnabled());
        out.put("settings", settings);
        out.put("categories", categories());
        out.put("zones", db.sql("select * from delivery_zones where active order by position, id").query(Zone.class).list());
        return out;
    }

    private List<Category> categories() {
        return db.sql("""
                select c.*, (select count(*) from products p where p.category_id = c.id and p.active) as product_count
                from categories c where c.active order by c.position, c.id""").query(Category.class).list();
    }

    @GetMapping("/api/products")
    Page products(@RequestParam(defaultValue = "") String q,
                  @RequestParam(defaultValue = "") String category,
                  @RequestParam(defaultValue = "selection") String sort,
                  @RequestParam(required = false) Long max,
                  @RequestParam(defaultValue = "false") boolean inStock,
                  @RequestParam(defaultValue = "1") int page) {
        StringBuilder where = new StringBuilder("where p.active and c.active");
        Map<String, Object> args = new HashMap<>();
        if (!q.isBlank()) {
            int i = 0;
            for (String word : q.trim().split("\\s+")) {
                if (i == 6) break;
                String k = "q" + i++;
                where.append(" and norm(p.name || ' ' || p.short_description || ' ' || p.composition || ' ' || c.name) like '%' || norm(:")
                        .append(k).append(") || '%'");
                args.put(k, word.replace("%", "").replace("_", ""));
            }
        }
        if (!category.isBlank()) {
            where.append(" and c.slug = :category");
            args.put("category", category);
        }
        if (max != null) {
            where.append(" and p.price_cents <= :max");
            args.put("max", max);
        }
        if (inStock) where.append(" and p.stock > 0");
        long total = db.sql("select count(*) from products p join categories c on c.id = p.category_id " + where)
                .params(args).query(Long.class).single();
        int pages = (int) Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Math.min(Math.max(1, page), pages);
        String order = SORTS.getOrDefault(sort, SORTS.get("selection"));
        List<Card> items = db.sql(Catalog.CARD_SQL + where + " order by " + order
                        + " limit " + PAGE_SIZE + " offset " + (current - 1) * PAGE_SIZE)
                .params(args).query(Card.class).list();
        return new Page(items, total, current, pages);
    }

    /** Rafraîchit prix et stock des articles du panier. */
    @GetMapping("/api/products/by-ids")
    List<Card> byIds(@RequestParam List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return db.sql(Catalog.CARD_SQL + "where p.active and c.active and p.id in (:ids)")
                .param("ids", ids.stream().limit(100).toList()).query(Card.class).list();
    }

    @GetMapping("/api/products/{slug}")
    Product product(@PathVariable String slug) {
        Card card = db.sql(Catalog.CARD_SQL + "where p.active and c.active and p.slug = :slug").param("slug", slug)
                .query(Card.class).optional().orElseThrow(() -> ApiException.notFound("Ce produit n'est plus au catalogue."));
        Detail detail = db.sql("select id, description, composition, usage_advice, warnings, sku from products where id = ?")
                .param(card.id()).query(Detail.class).single();
        List<UUID> images = db.sql("select media_id from product_images where product_id = ? order by position")
                .param(card.id()).query(UUID.class).list();
        List<Review> reviews = db.sql("""
                select r.id, u.first_name as author, r.rating, r.comment, r.created_at
                from reviews r join users u on u.id = r.user_id
                where r.product_id = ? and r.status = 'PUBLIE' order by r.created_at desc limit 50""")
                .param(card.id()).query(Review.class).list();
        List<Card> related = new ArrayList<>(db.sql(Catalog.CARD_SQL
                        + "where p.active and c.active and p.id <> :id order by (c.slug = :cat) desc, p.featured desc, p.id limit 4")
                .param("id", card.id()).param("cat", card.categorySlug()).query(Card.class).list());
        return new Product(card, detail, images, reviews, related);
    }

    private record Media(String contentType, byte[] data) {}

    @GetMapping("/api/media/{id}")
    ResponseEntity<byte[]> media(@PathVariable UUID id) {
        Media m = db.sql("select content_type, data from media where id = ?").param(id)
                .query((rs, n) -> new Media(rs.getString(1), rs.getBytes(2))).optional()
                .orElseThrow(() -> ApiException.notFound("Image introuvable."));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(m.contentType()))
                .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable()).body(m.data());
    }

    public record ContactForm(@NotBlank(message = "Indiquez votre nom.") @Size(max = 120, message = "Nom trop long.") String name,
                              @NotBlank(message = "Indiquez votre e-mail.") @Email(message = "E-mail invalide.") String email,
                              @NotBlank(message = "Indiquez le sujet.") @Size(max = 160, message = "Sujet trop long.") String subject,
                              @NotBlank(message = "Écrivez votre message.") @Size(max = 4000, message = "Message trop long.") String body) {}

    @PostMapping("/api/contact")
    void contact(@Valid @RequestBody ContactForm f, HttpServletRequest req) {
        limiter.check("contact:" + req.getRemoteAddr(), 6);
        db.sql("insert into messages(name, email, subject, body) values (?, ?, ?, ?)")
                .params(f.name().trim(), f.email().trim(), f.subject().trim(), f.body().trim()).update();
    }

    @GetMapping(value = "/robots.txt", produces = "text/plain")
    String robots() {
        return "User-agent: *\nDisallow: /admin\nDisallow: /compte\nDisallow: /commande/\nSitemap: " + props.url("/sitemap.xml") + "\n";
    }

    @GetMapping(value = "/sitemap.xml", produces = "application/xml")
    String sitemap() {
        List<String> paths = new ArrayList<>(List.of("/", "/boutique", "/a-propos", "/aide", "/contact"));
        categories().forEach(c -> paths.add("/boutique/" + c.slug()));
        db.sql("select slug from products where active").query(String.class).list().forEach(s -> paths.add("/produit/" + s));
        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">");
        paths.forEach(p -> x.append("<url><loc>").append(props.url(p)).append("</loc></url>"));
        return x.append("</urlset>").toString();
    }
}
