-- Gamme définitive : thés, cosmétiques, compléments alimentaires, produits agricoles.
insert into settings(key, value) values ('prescriptions', '') on conflict (key) do nothing;

update categories set name = 'Cosmétiques', slug = 'cosmetiques', position = 2,
  description = 'Huiles, baumes, savons et soins pour la peau et les cheveux.' where slug = 'huiles-et-baumes';
update categories set position = 3, description = 'Vitamines, minéraux et plantes, en complément d''une alimentation variée.'
  where slug = 'complements-alimentaires';
update categories set name = 'Produits agricoles', slug = 'produits-agricoles', position = 4,
  description = 'Miel, café, céréales, légumes secs et épices.' where slug = 'plantes-et-poudres';

update products set category_id = (select id from categories where slug = 'cosmetiques')
  where sku in ('HYG-001', 'HYG-002');
update products set category_id = (select id from categories where slug = 'complements-alimentaires')
  where sku = 'PLA-001';

-- Exemples hors gamme : supprimés, ou seulement masqués s'ils figurent déjà dans une commande.
delete from products p where p.sku in ('HYG-003', 'PAR-001', 'PAR-002', 'PAR-003', 'ORD-000')
  and not exists (select 1 from order_items i where i.product_id = p.id)
  and not exists (select 1 from prescriptions r where r.product_id = p.id);
update products set active = false where sku in ('HYG-003', 'PAR-001', 'PAR-002', 'PAR-003', 'ORD-000');
update categories set active = false, position = 9 where slug in ('hygiene-et-soin', 'parapharmacie');
delete from categories c where c.slug in ('hygiene-et-soin', 'parapharmacie')
  and not exists (select 1 from products p where p.category_id = c.id);

insert into products(category_id, name, slug, sku, short_description, description, composition, usage_advice, warnings, format, price_cents, stock, featured, pack, motif, tint)
select c.id, v.name, v.slug, v.sku, v.short, v.descr, v.compo, v.usage, v.warn, v.format, v.price, v.stock, v.featured, v.pack, v.motif, v.tint
from (values
 ('cosmetiques','Lait corporel au karité','lait-corporel-karite','COS-001','Un lait fluide pour hydrater le corps au quotidien.','Il s''étale facilement et pénètre vite.','Eau, beurre de karité, huile végétale, glycérine, parfum.','Appliquer sur peau propre, matin ou soir.','Usage externe. Éviter le contact avec les yeux.','250 ml',1190,32,false,'flacon','fleur','creme'),
 ('cosmetiques','Masque à l''argile verte','masque-argile-verte','COS-002','Argile fine à mélanger avec un peu d''eau.','Une pâte douce à poser quelques minutes sur le visage.','Argile verte.','Mélanger avec de l''eau, poser 10 minutes sans laisser sécher, puis rincer.','Usage externe. Éviter le contour des yeux.','150 g',750,28,false,'pot','feuille','feuille'),
 ('produits-agricoles','Miel de forêt','miel-de-foret','AGR-001','Miel brut, au goût ambré et boisé.','Récolté puis filtré, sans sucre ajouté. Il peut cristalliser : c''est naturel.','Miel.','Sur du pain, dans une tisane ou en cuisine.','Ne pas donner aux enfants de moins d''un an.','500 g',980,36,true,'pot','fleur','or'),
 ('produits-agricoles','Café arabica en grains','cafe-arabica-grains','AGR-002','Grains torréfiés, à moudre juste avant de servir.','Une tasse ronde, avec des notes de cacao.','Café arabica.','Moudre selon votre cafetière.','Contient de la caféine. À conserver au sec, bien fermé.','500 g',1090,30,true,'sachet','baie','terre'),
 ('produits-agricoles','Haricots rouges secs','haricots-rouges-secs','AGR-003','Haricots triés, à faire tremper la veille.','Ils gardent leur forme à la cuisson et conviennent aux ragoûts.','Haricots rouges.','Faire tremper 12 heures, jeter l''eau, puis faire bouillir jusqu''à ce qu''ils soient tendres.','Ne jamais consommer crus ou mal cuits.','1 kg',380,60,false,'sachet','brin','hibiscus'),
 ('produits-agricoles','Farine de maïs','farine-de-mais','AGR-004','Mouture fine pour le fufu et la bouillie.','Du maïs séché puis moulu.','Maïs.','Verser en pluie dans l''eau bouillante en remuant.','À conserver au sec.','2 kg',450,54,false,'sachet','epi','or')
) as v(cat, name, slug, sku, short, descr, compo, usage, warn, format, price, stock, featured, pack, motif, tint)
join categories c on c.slug = v.cat
on conflict do nothing;
-- La vitrine de l'accueil montre un peu de chaque rayon
update products set featured = false where sku in ('THE-003', 'HYG-002', 'PLA-001');
