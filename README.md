# Fumira nature

Boutique en ligne : Spring Boot 4.1 (Java 21), Vue 3, PostgreSQL, Stripe Checkout. Un seul service Render sert l'API et le site.

## Essayer en local

```
docker compose up --build
```

Ouvrez http://localhost:8080. Connexion admin : `admin@fumira.local` / `changez-moi-1`.
Sans clé Stripe, le paiement passe en mode démo : aucun argent n'est encaissé.

Pour développer sans tout reconstruire :

```
docker compose up db
cd backend && PUBLIC_URL=http://localhost:5173 SECURE_COOKIES=false DEMO_PAYMENTS=true ADMIN_EMAIL=admin@fumira.local ADMIN_PASSWORD=changez-moi-1 mvn spring-boot:run
cd frontend && npm install && npm run dev      # http://localhost:5173
```

Sous Windows, définissez ces variables dans votre IDE (IntelliJ : Run > Edit Configurations).

## Mettre en ligne sur Render

1. Poussez le dossier sur GitHub.
2. Render > New > Blueprint, puis choisissez le dépôt. `render.yaml` crée le site et la base.
3. Renseignez `ADMIN_EMAIL`, `ADMIN_PASSWORD` (10 caractères au minimum) et `STRIPE_SECRET_KEY` (`sk_test_...` pour commencer).
4. Dans Stripe > Développeurs > Webhooks, ajoutez `https://VOTRE-SITE/api/stripe/webhook` avec ces événements :
   `checkout.session.completed`, `checkout.session.async_payment_succeeded`, `checkout.session.async_payment_failed`, `checkout.session.expired`, `charge.refunded`.
5. Copiez le secret `whsec_...` dans `STRIPE_WEBHOOK_SECRET`.
6. Testez avec la carte `4242 4242 4242 4242`, une date future et un CVC quelconque.

Le compte admin est créé au premier démarrage seulement. Changez ensuite le mot de passe dans Compte > Profil.

## Variables

| Variable | Rôle |
|---|---|
| `DATABASE_URL` | Base PostgreSQL (remplie par Render) |
| `PUBLIC_URL` | Adresse du site avec votre domaine. Par défaut, celle de Render |
| `CURRENCY` | `usd` par défaut. Devises à centimes seulement (`eur`, `cad`...). À fixer avant la première vente |
| `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` | Paiement |
| `DEMO_PAYMENTS` | `true` simule le paiement, uniquement sans clé Stripe |
| `BREVO_API_KEY`, `MAIL_FROM` | E-mails (confirmation, expédition, mot de passe oublié) |
| `SECURE_COOKIES` | `false` en local sans HTTPS |

## Rôles

- **Gestionnaire** : commandes, produits, promos, livraison, avis, messages
- **Administrateur** : tout, plus remboursements, comptes, réglages et journal

## À faire avant d'ouvrir

- [ ] Remplacer le catalogue d'exemple, les prix, les stocks et les tarifs de livraison
- [ ] Remplir Admin > Réglages (contact, RCCM, identification nationale, autorisations)
- [ ] Faire relire les conditions de vente et la politique de confidentialité, et compléter les passages entre crochets (`frontend/src/views/Legal.vue`)
- [ ] Confirmer avec Stripe que vos produits sont acceptés

## Fonctionnement à connaître

- Le stock est réservé à la commande et libéré après 40 minutes environ sans paiement.
- Les prix viennent toujours de la base, jamais du navigateur.
- La vente sur ordonnance existe mais elle est désactivée (Admin > Réglages). Activée, elle ajoute le rôle Pharmacien et l'envoi d'ordonnance, sans paiement en ligne.
- Les photos sont stockées dans PostgreSQL, car le disque de Render est effacé à chaque déploiement.
- Pour ajouter FlexPay plus tard, tout le paiement est regroupé dans `backend/src/main/java/com/fumira/payment`.
