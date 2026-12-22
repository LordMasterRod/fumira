package com.fumira.admin;

import com.fumira.catalog.Catalog.Zone;
import com.fumira.common.ApiException;
import com.fumira.common.Audit;
import com.fumira.common.Files;
import com.fumira.common.Slugs;
import com.fumira.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Produits, rayons, livraison et codes promo. */
@RestController
@RequestMapping("/api/admin")
public class AdminCatalogController {
    private final JdbcClient db;
    private final Audit audit;

    public AdminCatalogController(JdbcClient db, Audit audit) {
        this.db = db;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- produits

    public record ProductRow(Long id, String name, String slug, String sku, String categoryName, String format, long priceCents, int stock,
                             int lowStockThreshold, boolean active, boolean featured, boolean prescriptionRequired,
                             String pack, String motif, String tint, UUID imageId, long sold) {}

    @GetMapping("/products")
    public List<ProductRow> products() {
        return db.sql("""
                select p.*, c.name as category_name,
                  (select i.media_id from product_images i where i.product_id = p.id order by i.position limit 1) as image_id,
                  (select coalesce(sum(oi.quantity), 0) from order_items oi join orders o on o.id = oi.order_id
                    where oi.product_id = p.id and o.paid_at is not null)::bigint as sold
                from products p join categories c on c.id = p.category_id order by p.name""").query(ProductRow.class).list();
    }

    public record ProductFull(Long id, Long categoryId, String name, String slug, String sku, String shortDescription, String description,
                              String composition, String usageAdvice, String warnings, String format, long priceCents, Long compareAtCents,
                              int stock, int lowStockThreshold, boolean prescriptionRequired, boolean active, boolean featured,
                              String pack, String motif, String tint) {}

    @GetMapping("/products/{id}")
    public Map<String, Object> product(@PathVariable long id) {
        ProductFull p = db.sql("select * from products where id = ?").param(id).query(ProductFull.class).optional()
                .orElseThrow(() -> ApiException.notFound("Produit introuvable."));
        return Map.of("product", p, "images", images(id));
    }

    private List<UUID> images(long id) {
        return db.sql("select media_id from product_images where product_id = ? order by position").param(id).query(UUID.class).list();
    }

    public record ProductForm(@NotNull(message = "Choisissez un rayon.") Long categoryId,
                              @NotBlank(message = "Indiquez le nom du produit.") @Size(max = 160, message = "Nom trop long.") String name,
                              @NotBlank(message = "Indiquez la référence.") @Size(max = 60, message = "Référence trop longue.") String sku,
                              @Size(max = 300, message = "Résumé trop long (300 caractères).") String shortDescription,
                              String description, String composition, String usageAdvice, String warnings,
                              @Size(max = 80, message = "Format trop long.") String format,
                              @Min(value = 0, message = "Prix invalide.") long priceCents, Long compareAtCents,
                              @Min(value = 0, message = "Stock invalide.") int stock,
                              @Min(value = 0, message = "Seuil invalide.") int lowStockThreshold,
                              boolean prescriptionRequired, boolean active, boolean featured,
                              @NotBlank(message = "Choisissez un emballage.") String pack,
                              @NotBlank(message = "Choisissez un motif.") String motif,
                              @NotBlank(message = "Choisissez une couleur.") String tint) {}

    private static String s(String v) { return v == null ? "" : v.trim(); }

    @PostMapping("/products")
    public Map<String, Long> create(@Valid @RequestBody ProductForm f, @AuthenticationPrincipal CurrentUser u) {
        Long id = write("""
                insert into products(category_id, name, slug, sku, short_description, description, composition, usage_advice, warnings, format,
                  price_cents, compare_at_cents, stock, low_stock_threshold, prescription_required, active, featured, pack, motif, tint)
                values (:cat, :name, :slug, :sku, :short, :desc, :compo, :usage, :warn, :format, :price, :compare, :stock, :low, :rx, :active, :featured, :pack, :motif, :tint)
                returning id""", f, uniqueSlug(f.name())).query(Long.class).single();
        audit.log(u, "Produit créé", f.name());
        return Map.of("id", id);
    }

    /** L'adresse de la page (slug) ne change pas, pour ne pas casser les liens existants. Le stock se règle à part. */
    @PutMapping("/products/{id}")
    public void update(@PathVariable long id, @Valid @RequestBody ProductForm f, @AuthenticationPrincipal CurrentUser u) {
        int n = write("""
                update products set category_id = :cat, name = :name, sku = :sku, short_description = :short, description = :desc,
                  composition = :compo, usage_advice = :usage, warnings = :warn, format = :format, price_cents = :price,
                  compare_at_cents = :compare, low_stock_threshold = :low, prescription_required = :rx,
                  active = :active, featured = :featured, pack = :pack, motif = :motif, tint = :tint, updated_at = now()
                where id = :id""", f, "").param("id", id).update();
        if (n == 0) throw ApiException.notFound("Produit introuvable.");
        audit.log(u, "Produit modifié", f.name());
    }

    private JdbcClient.StatementSpec write(String sql, ProductForm f, String slug) {
        Long compare = f.compareAtCents() != null && f.compareAtCents() > f.priceCents() ? f.compareAtCents() : null;
        return db.sql(sql).param("cat", f.categoryId()).param("name", f.name().trim()).param("slug", slug)
                .param("sku", f.sku().trim().toUpperCase(Locale.ROOT)).param("short", s(f.shortDescription())).param("desc", s(f.description()))
                .param("compo", s(f.composition())).param("usage", s(f.usageAdvice())).param("warn", s(f.warnings()))
                .param("format", s(f.format())).param("price", f.priceCents()).param("compare", compare, java.sql.Types.BIGINT)
                .param("stock", f.stock()).param("low", f.lowStockThreshold()).param("rx", f.prescriptionRequired())
                .param("active", f.active()).param("featured", f.featured()).param("pack", f.pack()).param("motif", f.motif()).param("tint", f.tint());
    }

    private String uniqueSlug(String name) {
        String base = Slugs.of(name);
        String slug = base;
        for (int i = 2; db.sql("select exists(select 1 from products where slug = ?)").param(slug).query(Boolean.class).single(); i++) {
            slug = base + "-" + i;
        }
        return slug;
    }

    public record StockForm(int delta) {}

    /** Ajustement relatif : ne peut pas écraser une vente survenue entre-temps. */
    @PostMapping("/products/{id}/stock")
    public Map<String, Integer> stock(@PathVariable long id, @RequestBody StockForm f, @AuthenticationPrincipal CurrentUser u) {
        Integer now = db.sql("update products set stock = stock + ?, updated_at = now() where id = ? and stock + ? >= 0 returning stock")
                .params(f.delta(), id, f.delta()).query(Integer.class).optional()
                .orElseThrow(() -> ApiException.conflict("Le stock ne peut pas devenir négatif."));
        audit.log(u, "Stock ajusté", "Produit n° " + id + " : " + (f.delta() > 0 ? "+" : "") + f.delta() + ", total " + now);
        return Map.of("stock", now);
    }

    /** Un produit déjà vendu reste dans l'historique : on le masque au lieu de le supprimer. */
    @DeleteMapping("/products/{id}")
    public Map<String, Boolean> delete(@PathVariable long id, @AuthenticationPrincipal CurrentUser u) {
        boolean used = db.sql("select exists(select 1 from order_items where product_id = ?)").param(id).query(Boolean.class).single();
        if (used) {
            db.sql("update products set active = false, updated_at = now() where id = ?").param(id).update();
        } else {
            db.sql("delete from media where id in (select media_id from product_images where product_id = ?)").param(id).update();
            db.sql("delete from products where id = ?").param(id).update();
        }
        audit.log(u, used ? "Produit masqué" : "Produit supprimé", "Produit n° " + id);
        return Map.of("hidden", used);
    }

    @PostMapping("/products/{id}/images")
    @Transactional
    public List<UUID> addImage(@PathVariable long id, @RequestParam MultipartFile file) {
        Files.Upload up = Files.read(file, false);
        UUID media = db.sql("insert into media(content_type, data) values (?, ?) returning id").params(up.type(), up.data()).query(UUID.class).single();
        db.sql("insert into product_images(product_id, media_id, position) values (?, ?, (select coalesce(max(position), -1) + 1 from product_images where product_id = ?))")
                .params(id, media, id).update();
        return images(id);
    }

    @PostMapping("/products/{id}/images/{media}/main")
    public List<UUID> mainImage(@PathVariable long id, @PathVariable UUID media) {
        db.sql("update product_images set position = (select min(position) - 1 from product_images where product_id = ?) where product_id = ? and media_id = ?")
                .params(id, id, media).update();
        return images(id);
    }

    @DeleteMapping("/products/{id}/images/{media}")
    public List<UUID> deleteImage(@PathVariable long id, @PathVariable UUID media) {
        db.sql("delete from media where id in (select media_id from product_images where product_id = ? and media_id = ?)").params(id, media).update();
        return images(id);
    }

    // ---------------------------------------------------------------- rayons

    public record CategoryRow(Long id, String name, String slug, String description, int position, boolean active) {}

    public record CategoryForm(@NotBlank(message = "Indiquez le nom du rayon.") @Size(max = 80, message = "Nom trop long.") String name,
                               @Size(max = 400, message = "Description trop longue.") String description, int position, boolean active) {}

    @GetMapping("/categories")
    public List<CategoryRow> categories() {
        return db.sql("select * from categories order by position, id").query(CategoryRow.class).list();
    }

    @PostMapping("/categories")
    public void createCategory(@Valid @RequestBody CategoryForm f, @AuthenticationPrincipal CurrentUser u) {
        db.sql("insert into categories(name, slug, description, position, active) values (?, ?, ?, ?, ?)")
                .params(f.name().trim(), Slugs.of(f.name()), s(f.description()), f.position(), f.active()).update();
        audit.log(u, "Rayon créé", f.name());
    }

    @PutMapping("/categories/{id}")
    public void updateCategory(@PathVariable long id, @Valid @RequestBody CategoryForm f, @AuthenticationPrincipal CurrentUser u) {
        db.sql("update categories set name = ?, description = ?, position = ?, active = ? where id = ?")
                .params(f.name().trim(), s(f.description()), f.position(), f.active(), id).update();
        audit.log(u, "Rayon modifié", f.name());
    }

    @DeleteMapping("/categories/{id}")
    public void deleteCategory(@PathVariable long id, @AuthenticationPrincipal CurrentUser u) {
        if (db.sql("select exists(select 1 from products where category_id = ?)").param(id).query(Boolean.class).single()) {
            throw ApiException.conflict("Ce rayon contient encore des produits. Déplacez-les d'abord ou masquez le rayon.");
        }
        db.sql("delete from categories where id = ?").param(id).update();
        audit.log(u, "Rayon supprimé", "n° " + id);
    }

    // ---------------------------------------------------------------- livraison

    public record ZoneForm(@NotBlank(message = "Indiquez le nom de la zone.") @Size(max = 120, message = "Nom trop long.") String name,
                           @Size(max = 120, message = "Délai trop long.") String delay,
                           @Min(value = 0, message = "Tarif invalide.") long feeCents, Long freeFromCents,
                           boolean pickup, int position, boolean active) {}

    @GetMapping("/zones")
    public List<Zone> zones() {
        return db.sql("select * from delivery_zones order by position, id").query(Zone.class).list();
    }

    @PostMapping("/zones")
    public void createZone(@Valid @RequestBody ZoneForm f, @AuthenticationPrincipal CurrentUser u) {
        db.sql("insert into delivery_zones(name, delay, fee_cents, free_from_cents, pickup, position, active) values (?, ?, ?, ?, ?, ?, ?)")
                .params(f.name().trim(), s(f.delay()), f.feeCents(), f.freeFromCents(), f.pickup(), f.position(), f.active()).update();
        audit.log(u, "Zone de livraison créée", f.name());
    }

    @PutMapping("/zones/{id}")
    public void updateZone(@PathVariable long id, @Valid @RequestBody ZoneForm f, @AuthenticationPrincipal CurrentUser u) {
        db.sql("update delivery_zones set name = ?, delay = ?, fee_cents = ?, free_from_cents = ?, pickup = ?, position = ?, active = ? where id = ?")
                .params(f.name().trim(), s(f.delay()), f.feeCents(), f.freeFromCents(), f.pickup(), f.position(), f.active(), id).update();
        audit.log(u, "Zone de livraison modifiée", f.name());
    }

    @DeleteMapping("/zones/{id}")
    public void deleteZone(@PathVariable long id, @AuthenticationPrincipal CurrentUser u) {
        db.sql("delete from delivery_zones where id = ?").param(id).update();
        audit.log(u, "Zone de livraison supprimée", "n° " + id);
    }

    // ---------------------------------------------------------------- codes promo

    public record PromoRow(Long id, String code, String type, long value, long minSubtotalCents, LocalDate endsAt, Integer maxUses, int usedCount, boolean active) {}

    public record PromoForm(@NotBlank(message = "Indiquez le code.") @Pattern(regexp = "[A-Za-z0-9_-]{3,30}", message = "Le code contient de 3 à 30 lettres ou chiffres, sans espace.") String code,
                            @NotBlank(message = "Choisissez le type de remise.") @Pattern(regexp = "POURCENT|MONTANT", message = "Type inconnu.") String type,
                            @Min(value = 1, message = "La remise doit être positive.") @Max(value = 100_000_00, message = "Remise trop élevée.") long value,
                            @Min(value = 0, message = "Minimum invalide.") long minSubtotalCents,
                            LocalDate endsAt, @Min(value = 1, message = "Nombre d'utilisations invalide.") Integer maxUses, boolean active) {}

    private static void checkPromo(PromoForm f) {
        if (f.type().equals("POURCENT") && f.value() > 100) throw ApiException.bad("Une remise ne peut pas dépasser 100 %.");
    }

    @GetMapping("/promos")
    public List<PromoRow> promos() {
        return db.sql("select * from promo_codes order by active desc, id desc").query(PromoRow.class).list();
    }

    @PostMapping("/promos")
    public void createPromo(@Valid @RequestBody PromoForm f, @AuthenticationPrincipal CurrentUser u) {
        checkPromo(f);
        db.sql("insert into promo_codes(code, type, value, min_subtotal_cents, ends_at, max_uses, active) values (?, ?, ?, ?, ?, ?, ?)")
                .params(f.code().toUpperCase(Locale.ROOT), f.type(), f.value(), f.minSubtotalCents(), f.endsAt(), f.maxUses(), f.active()).update();
        audit.log(u, "Code promo créé", f.code());
    }

    @PutMapping("/promos/{id}")
    public void updatePromo(@PathVariable long id, @Valid @RequestBody PromoForm f, @AuthenticationPrincipal CurrentUser u) {
        checkPromo(f);
        db.sql("update promo_codes set code = ?, type = ?, value = ?, min_subtotal_cents = ?, ends_at = ?, max_uses = ?, active = ? where id = ?")
                .params(f.code().toUpperCase(Locale.ROOT), f.type(), f.value(), f.minSubtotalCents(), f.endsAt(), f.maxUses(), f.active(), id).update();
        audit.log(u, "Code promo modifié", f.code());
    }

    @DeleteMapping("/promos/{id}")
    public void deletePromo(@PathVariable long id, @AuthenticationPrincipal CurrentUser u) {
        db.sql("delete from promo_codes where id = ?").param(id).update();
        audit.log(u, "Code promo supprimé", "n° " + id);
    }
}
