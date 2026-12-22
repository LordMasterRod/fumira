<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth, useCart, useShop, useToasts } from './lib/stores'
const shop = useShop(), auth = useAuth(), cart = useCart(), toasts = useToasts()
const route = useRoute(), router = useRouter()
const open = ref(false), q = ref(''), failed = ref(false)
const admin = computed(() => route.path.startsWith('/admin'))
const load = () => { failed.value = false; shop.load().catch(() => (failed.value = true)) }
load()
watch(() => route.fullPath, () => { open.value = false; q.value = route.name === 'shop' ? route.query.q || '' : '' })
const search = () => router.push({ path: '/boutique', query: q.value.trim() ? { q: q.value.trim() } : {} })
const whatsapp = computed(() => (shop.settings.whatsapp || '').replace(/\D/g, ''))
</script>

<template>
  <a href="#contenu" class="skip">Aller au contenu</a>
  <template v-if="!admin">
    <p v-if="shop.demoPayments" class="demo">Site de démonstration : aucun paiement réel n'est encaissé.</p>
    <p v-if="shop.settings.announcement" class="announce">{{ shop.settings.announcement }}</p>
    <header>
      <div class="wrap bar">
        <RouterLink to="/" class="logo"><img src="/brand/logo.png" alt="Fumira nature, accueil" width="717" height="226" /></RouterLink>
        <nav :class="{ open }" id="menu" aria-label="Principal">
          <RouterLink to="/boutique">Boutique</RouterLink>
          <RouterLink to="/aide">Livraison et aide</RouterLink>
          <RouterLink to="/a-propos">À propos</RouterLink>
          <RouterLink to="/contact">Contact</RouterLink>
          <RouterLink to="/suivi" class="only-sm">Suivre une commande</RouterLink>
        </nav>
        <form v-if="route.name !== 'home'" role="search" class="search" @submit.prevent="search">
          <label class="vh" for="q">Rechercher un produit</label>
          <input id="q" v-model="q" type="search" placeholder="Rechercher un produit" />
        </form>
        <div class="tools">
          <RouterLink v-if="auth.isStaff" to="/admin" class="only-lg">Admin</RouterLink>
          <RouterLink :to="auth.user ? '/compte' : '/connexion'" :aria-label="auth.user ? 'Mon compte' : 'Connexion'">
            <svg viewBox="0 0 24 24" width="24" fill="none" stroke="currentColor" stroke-width="1.7"><circle cx="12" cy="8" r="4" /><path d="M4 21c0-5 4-7 8-7s8 2 8 7" /></svg>
          </RouterLink>
          <RouterLink to="/panier" class="cart" :aria-label="`Panier, ${cart.count} article(s)`">
            <svg viewBox="0 0 24 24" width="24" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M4 8h16l-1.500 12h-13zM8 8c0-6 8-6 8 0" /></svg>
            <b v-if="cart.count">{{ cart.count }}</b>
          </RouterLink>
          <button class="burger" :aria-expanded="open" aria-controls="menu" @click="open = !open">{{ open ? 'Fermer' : 'Menu' }}</button>
        </div>
      </div>
    </header>
  </template>

  <main id="contenu" tabindex="-1">
    <div v-if="failed" class="wrap page narrow">
      <h1>La boutique ne répond pas</h1>
      <p class="lead">Le serveur est peut-être en train de démarrer. Attendez une minute, puis réessayez.</p>
      <button class="btn" @click="load">Réessayer</button>
    </div>
    <RouterView v-else-if="shop.loaded" />
    <p v-else class="wrap page muted" role="status">Chargement…</p>
  </main>

  <footer v-if="!admin && shop.loaded">
    <div class="wrap foot">
      <div><img src="/brand/logo-clair.png" alt="Fumira nature SARL" width="717" height="226" loading="lazy" />
        <address v-if="shop.settings.address || shop.settings.phone || shop.settings.email">
          <span v-if="shop.settings.address">{{ shop.settings.address }}</span>
          <a v-if="shop.settings.phone" :href="'tel:' + shop.settings.phone.replace(/\s/g, '')">{{ shop.settings.phone }}</a>
          <a v-if="shop.settings.email" :href="'mailto:' + shop.settings.email">{{ shop.settings.email }}</a>
        </address>
      </div>
      <nav aria-label="Rayons"><h2>Rayons</h2><RouterLink v-for="c in shop.categories" :key="c.id" :to="'/boutique/' + c.slug">{{ c.name }}</RouterLink></nav>
      <nav aria-label="Service client"><h2>Service client</h2>
        <RouterLink to="/suivi">Suivre une commande</RouterLink><RouterLink to="/aide">Livraison et aide</RouterLink><RouterLink to="/contact">Contact</RouterLink>
        <a v-if="whatsapp" :href="'https://wa.me/' + whatsapp" target="_blank" rel="noopener">WhatsApp</a></nav>
      <nav aria-label="Informations"><h2>Informations</h2>
        <RouterLink to="/a-propos">À propos</RouterLink><RouterLink to="/informations/cgv">Conditions de vente</RouterLink><RouterLink to="/informations/retours">Retours et remboursements</RouterLink>
        <RouterLink to="/informations/confidentialite">Confidentialité</RouterLink><RouterLink to="/informations/mentions">Mentions légales</RouterLink></nav>
    </div>
    <p class="wrap small end">© {{ new Date().getFullYear() }} Fumira nature SARL. Les produits présentés ne remplacent pas l'avis d'un professionnel de santé.</p>
  </footer>

  <div class="toasts" aria-live="polite">
    <div v-for="t in toasts.list" :key="t.id" :class="{ error: t.error }">
      <span>{{ t.text }}</span><RouterLink v-if="t.to" :to="t.to" @click="toasts.close(t.id)">{{ t.label }}</RouterLink>
      <button aria-label="Fermer le message" @click="toasts.close(t.id)">×</button>
    </div>
  </div>
</template>

<style scoped>
.skip { position: absolute; left: -999px; } .skip:focus { left: 12px; top: 12px; z-index: 50; background: #fff; padding: 10px 16px; }
main:focus { outline: 0; }
.demo, .announce { margin: 0; text-align: center; padding: 8px 16px; font-size: .92rem; font-weight: 600; }
.demo { background: #fbe8bf; color: #553d03; } .announce { background: var(--foret); color: #fff; }
header { background: #fff; border-bottom: 1px solid var(--ligne); position: sticky; top: 0; z-index: 20; }
.bar { display: flex; align-items: center; gap: clamp(16px, 2.5vw, 36px); min-height: 82px; }
.logo img { width: 172px; height: auto; } .logo { flex: none; }
nav a { text-decoration: none; } nav a:hover { text-decoration: underline; }
.bar nav { display: flex; gap: clamp(14px, 2vw, 28px); font-weight: 600; white-space: nowrap; }
.bar nav .router-link-active { box-shadow: 0 2px 0 var(--or); }
.search { margin-left: auto; flex: 0 1 260px; } .search input { min-height: 44px; }
.tools { display: flex; align-items: center; gap: 6px; } .search + .tools { margin-left: 0; } .bar nav + .tools { margin-left: auto; }
.tools a { min-width: 44px; min-height: 44px; display: grid; place-items: center; font-weight: 600; }
.cart { position: relative; } .cart b { position: absolute; top: 1px; right: -1px; min-width: 21px; height: 21px; padding: 0 5px; background: var(--feuille); color: #fff; font-size: .78rem; line-height: 21px; text-align: center; border-radius: 0 8px 0 8px; }
.burger { display: none; min-height: 44px; border: 0; background: none; font-weight: 700; padding: 0 4px; }
.only-sm { display: none; }
@media (max-width: 1020px) {
  .burger { display: block; } .only-lg { display: none !important; } .only-sm { display: block; }
  .bar { flex-wrap: wrap; padding-block: 12px; row-gap: 10px; min-height: 0; } .logo img { width: 142px; }
  .tools { margin-left: auto !important; } .search { order: 3; flex: 1 0 100%; margin: 0; }
  .bar nav { display: none; order: 4; flex: 1 0 100%; flex-direction: column; gap: 0; } .bar nav.open { display: flex; }
  .bar nav a { padding: 13px 0; border-top: 1px solid var(--ligne); } .bar nav .router-link-active { box-shadow: none; }
}
footer { background: var(--encre); color: var(--creme); }
.foot { display: grid; grid-template-columns: 1.5fr 1fr 1fr 1fr; gap: 36px; padding-block: 60px 40px; }
.foot img { width: 210px; height: auto; } .foot h2 { font-size: 1.15rem; margin-bottom: 12px; }
.foot nav a, address > * { display: block; padding: 5px 0; } address { font-style: normal; margin-top: 20px; }
.end { opacity: .8; padding-block: 0 32px; margin-block: 0; }
@media (max-width: 860px) { .foot { grid-template-columns: 1fr 1fr; } } @media (max-width: 480px) { .foot { grid-template-columns: 1fr; gap: 26px; } }
.toasts { position: fixed; bottom: 20px; right: 20px; left: 20px; display: grid; justify-items: end; gap: 10px; z-index: 40; pointer-events: none; }
.toasts > div { pointer-events: auto; display: flex; gap: 14px; align-items: center; max-width: 460px; background: var(--encre); color: #fff; padding: 12px 10px 12px 18px; border-radius: var(--feuillu); }
.toasts > .error { background: var(--rouge); } .toasts a { font-weight: 700; white-space: nowrap; } .toasts button { background: none; border: 0; color: inherit; font-size: 1.4rem; width: 36px; height: 36px; line-height: 1; flex: none; }
</style>
