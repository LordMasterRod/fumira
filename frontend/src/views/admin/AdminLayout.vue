<script setup>
import { computed, provide, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../../lib/api'
import { useAuth, useShop } from '../../lib/stores'
const auth = useAuth(), shop = useShop(), route = useRoute(), router = useRouter(), counts = ref({}), open = ref(false)
const G = ['ADMIN', 'GESTIONNAIRE']
const LINKS = [
  ['/admin', 'Tableau de bord', G], ['/admin/commandes', 'Commandes', G, 'orders'], ['/admin/produits', 'Produits', G], ['/admin/gestion/rayons', 'Rayons', G],
  ['/admin/ordonnances', 'Ordonnances', ['ADMIN', 'PHARMACIEN']], ['/admin/gestion/promos', 'Codes promo', G], ['/admin/gestion/livraison', 'Livraison', G], ['/admin/avis', 'Avis', G, 'reviews'], ['/admin/messages', 'Messages', G, 'messages'],
  ['/admin/comptes', 'Comptes', ['ADMIN']], ['/admin/reglages', 'Réglages', ['ADMIN']], ['/admin/journal', 'Journal', ['ADMIN']],
]
const links = computed(() => LINKS.filter((l) => l[2].includes(auth.user?.role) && (l[1] !== 'Ordonnances' || shop.rx)))
const refresh = () => { if (G.includes(auth.user?.role)) api.get('/admin/counts').then((c) => (counts.value = c)).catch(() => {}) }
provide('refreshCounts', refresh)
watch(() => route.path, () => { open.value = false; refresh() }, { immediate: true })
async function out() { await auth.logout(); router.replace('/') }
const on = (p) => (p === '/admin' ? route.path === p : route.path.startsWith(p))
</script>
<template><div class="shell">
  <aside>
    <div class="head"><RouterLink to="/"><img src="/brand/logo-clair.png" alt="Voir la boutique" width="717" height="226" /></RouterLink><button @click="open = !open" :aria-expanded="open">Menu</button></div>
    <nav :class="{ open }" aria-label="Administration"><RouterLink v-for="l in links" :key="l[0]" :to="l[0]" :class="{ on: on(l[0]) }" :aria-current="on(l[0]) ? 'page' : undefined">{{ l[1] }}<b v-if="counts[l[3]]">{{ counts[l[3]] }}</b></RouterLink>
      <div class="end"><span class="small">{{ auth.user?.email }}</span><RouterLink to="/">Voir la boutique</RouterLink><button @click="out">Se déconnecter</button></div></nav>
  </aside>
  <div class="body"><p v-if="shop.demoPayments" class="note">Paiements en mode démo : aucun argent n'est encaissé.</p><RouterView :key="route.path" /></div>
</div></template>
<style scoped>
.shell { display: grid; grid-template-columns: 236px 1fr; min-height: 100vh; } aside { background: var(--encre); color: var(--creme); padding: 22px 0; } .head { padding: 0 22px 18px; } .head img { width: 160px; height: auto; } .head button { display: none; }
nav { position: sticky; top: 16px; } nav a, nav button { display: flex; justify-content: space-between; align-items: center; width: 100%; padding: 10px 22px; text-decoration: none; background: none; border: 0; color: inherit; text-align: left; } nav a:hover, nav button:hover { background: var(--foret); } nav .on { background: var(--foret); box-shadow: inset 4px 0 0 var(--or); font-weight: 700; }
nav b { background: var(--tendre); color: var(--encre); min-width: 24px; padding: 0 6px; text-align: center; font-size: .84rem; border-radius: 0 8px 0 8px; } .end { margin-top: 22px; padding-top: 14px; border-top: 1px solid #2c5740; } .end span { display: block; padding: 4px 22px; overflow-wrap: anywhere; opacity: .8; }
.body { padding: 34px clamp(18px, 3vw, 46px) 80px; min-width: 0; } .body :deep(h1) { font-size: 2rem; } .body :deep(h2) { font-size: 1.35rem; } .body :deep(.scroll table) { min-width: 740px; } .body > .note { margin-bottom: 24px; }
@media (max-width: 900px) { .shell { grid-template-columns: 1fr; grid-template-rows: auto 1fr; } aside { padding: 12px 0; } .head { display: flex; justify-content: space-between; align-items: center; padding: 0 18px; } .head img { width: 128px; } .head button { display: block; background: none; border: 1px solid var(--creme); color: inherit; min-height: 44px; padding: 0 16px; } nav { display: none; position: static; padding-top: 12px; } nav.open { display: block; } }
</style>
