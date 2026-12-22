package com.fumira.catalog;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Formes de données du catalogue renvoyées par l'API. */
public final class Catalog {
    private Catalog() {}

    public record Category(Long id, String name, String slug, String description, int position, boolean active, long productCount) {}

    public record Card(Long id, String name, String slug, String shortDescription, String format, long priceCents,
                       Long compareAtCents, int stock, boolean prescriptionRequired, String pack, String motif, String tint,
                       String categoryName, String categorySlug, UUID imageId, Double rating, long reviewCount) {}

    public record Detail(Long id, String description, String composition, String usageAdvice, String warnings, String sku) {}

    public record Review(Long id, String author, int rating, String comment, OffsetDateTime createdAt) {}

    public record Page(List<Card> items, long total, int page, int pages) {}

    public record Product(Card card, Detail detail, List<UUID> images, List<Review> reviews, List<Card> related) {}

    public record Zone(Long id, String name, String delay, long feeCents, Long freeFromCents, boolean pickup, int position, boolean active) {}

    public static final String CARD_SQL = """
            select p.id, p.name, p.slug, p.short_description, p.format, p.price_cents, p.compare_at_cents, p.stock,
                   p.prescription_required, p.pack, p.motif, p.tint, c.name as category_name, c.slug as category_slug,
                   (select i.media_id from product_images i where i.product_id = p.id order by i.position limit 1) as image_id,
                   (select avg(r.rating)::float8 from reviews r where r.product_id = p.id and r.status = 'PUBLIE') as rating,
                   (select count(*) from reviews r where r.product_id = p.id and r.status = 'PUBLIE') as review_count
            from products p join categories c on c.id = p.category_id
            """;
}
