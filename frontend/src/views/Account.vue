<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProductTile from '../components/ProductTile.vue'
import Tag from '../components/Tag.vue'
import { api } from '../lib/api'
import { date, money, plural } from '../lib/format'
import { useAuth, useShop, useToasts } from '../lib/stores'
const auth = useAuth(), toasts = useToasts(), route = useRoute(), router = useRouter()
const TABS = { commandes: 'Commandes', favoris: 'Favoris', adresses: 'Adresses', ...(useShop().rx ? { ordonnances: 'Ordonnances' } : {}), profil: 'Profil' }
const tab = computed(() => (TABS[route.query.vue] ? route.query.vue : 'commandes')), data = ref(null), busy = ref(false)
const URLS = { commandes: '/account/orders', favoris: '/account/favorites', adresses: '/account/addresses', ordonnances: '/account/prescriptions' }
watch(tab, async (t) => { data.value = null; if (URLS[t]) try { const r = await api.get(URLS[t]); if (tab.value === t) data.value = r } catch (e) { toasts.error(e) } }, { immediate: true })
const me = reactive({ firstName: auth.user.firstName, lastName: auth.user.lastName, phone: auth.user.phone || '' }), pw = reactive({ current: '', next: '' })
const blank = () => ({ label: '', fullName: `${auth.user?.firstName} ${auth.user?.lastName}`, phone: auth.user?.phone || '', addressLine: '', city: '', country: 'RD Congo' })
const addr = ref(blank())
async function run(fn, ok) { busy.value = true; try { await fn(); if (ok) toasts.push(ok) } catch (e) { toasts.error(e) } busy.value = false }
const saveMe = () => run(async () => { auth.user = await api.put('/account/profile', me) }, 'Profil enregistré.')
const savePw = () => run(async () => { await api.put('/account/password', pw); pw.current = pw.next = '' }, 'Mot de passe modifié. Vos autres appareils sont déconnectés.')
const addAddr = () => run(async () => { data.value = await api.post('/account/addresses', addr.value); addr.value = blank() }, 'Adresse ajoutée.')
const delAddr = (id) => run(async () => { data.value = await api.del('/account/addresses/' + id) }, 'Adresse supprimée.')
const out = () => run(async () => { await auth.logout(); router.replace('/') })
</script>
<template><div class="wrap page">
  <div class="row between"><h1>Bonjour {{ auth.user?.firstName }}</h1><div class="row"><RouterLink v-if="auth.isStaff" to="/admin" class="btn sm">Administration</RouterLink><button class="btn line sm" @click="out">Se déconnecter</button></div></div>
  <nav class="tabs" aria-label="Mon compte"><RouterLink v-for="(l, k) in TABS" :key="k" :to="{ query: { vue: k } }" :class="{ on: tab === k }">{{ l }}</RouterLink></nav>

  <template v-if="tab === 'profil'"><div class="two">
    <form class="stack" @submit.prevent="saveMe"><h2>Vos informations</h2><label class="field"><span>Prénom</span><input v-model="me.firstName" required maxlength="80" /></label><label class="field"><span>Nom</span><input v-model="me.lastName" required maxlength="80" /></label><label class="field"><span>Téléphone</span><input v-model="me.phone" type="tel" maxlength="40" /></label><p class="muted">E-mail : {{ auth.user?.email }}</p><button class="btn" :disabled="busy">Enregistrer</button></form>
    <form class="stack" @submit.prevent="savePw"><h2>Mot de passe</h2><label class="field"><span>Mot de passe actuel</span><input v-model="pw.current" type="password" required autocomplete="current-password" /></label><label class="field"><span>Nouveau mot de passe</span><input v-model="pw.next" type="password" required minlength="8" maxlength="64" autocomplete="new-password" /></label><button class="btn" :disabled="busy">Changer le mot de passe</button></form></div></template>
  <p v-else-if="!data" class="muted">Chargement…</p>
  <template v-else-if="tab === 'commandes'"><p v-if="!data.length" class="lead">Vous n'avez pas encore de commande. <RouterLink to="/boutique">Voir la boutique</RouterLink></p>
    <div v-else class="scroll"><table><thead><tr><th>Numéro</th><th>Date</th><th>Statut</th><th>Articles</th><th class="num">Total</th></tr></thead><tbody><tr v-for="o in data" :key="o.token"><td><RouterLink :to="'/commande/' + o.token"><b>{{ o.number }}</b></RouterLink></td><td>{{ date(o.createdAt) }}</td><td><Tag :status="o.status" /></td><td>{{ plural(o.itemCount, 'article', 'articles') }}</td><td class="num">{{ money(o.totalCents, o.currency) }}</td></tr></tbody></table></div></template>
  <template v-else-if="tab === 'favoris'"><p v-if="!data.length" class="lead">Aucun favori. Utilisez « Garder en favori » sur la page d'un produit.</p><div v-else class="shelf"><ProductTile v-for="p in data" :key="p.id" :product="p" /></div></template>
  <template v-else-if="tab === 'ordonnances'"><p v-if="!data.length" class="lead">Aucune ordonnance envoyée.</p><div v-else class="scroll"><table><thead><tr><th>Produit</th><th>Date</th><th>Statut</th><th>Message</th></tr></thead><tbody><tr v-for="r in data" :key="r.token"><td>{{ r.quantity }} × {{ r.productName }}</td><td>{{ date(r.createdAt) }}</td><td><Tag rx :status="r.status" /></td><td>{{ r.pharmacistNote }}</td></tr></tbody></table></div></template>
  <div v-else class="two"><div><p v-if="!data.length" class="muted">Aucune adresse enregistrée.</p><div v-for="a in data" :key="a.id" class="addr"><b>{{ a.label }}</b><br />{{ a.fullName }}, {{ a.phone }}<br />{{ a.addressLine }}<br />{{ a.city }}, {{ a.country }}<br /><button class="link small red" @click="delAddr(a.id)">Supprimer</button></div></div>
    <form class="stack" @submit.prevent="addAddr"><h2>Ajouter une adresse</h2><div class="grid2"><label class="field wide"><span>Nom de l'adresse</span><input v-model="addr.label" required maxlength="60" placeholder="Maison, bureau…" /></label><label class="field"><span>Destinataire</span><input v-model="addr.fullName" required maxlength="160" /></label><label class="field"><span>Téléphone</span><input v-model="addr.phone" type="tel" required maxlength="40" /></label><label class="field wide"><span>Adresse et repère</span><input v-model="addr.addressLine" required maxlength="300" /></label><label class="field"><span>Ville</span><input v-model="addr.city" required maxlength="120" /></label><label class="field"><span>Pays</span><input v-model="addr.country" required maxlength="120" /></label></div><button class="btn" :disabled="busy">Ajouter l'adresse</button></form></div>
</div></template>
<style scoped>
.tabs { display: flex; gap: 26px; overflow-x: auto; margin: 26px 0 34px; border-bottom: 1px solid var(--ligne); } .tabs a { padding: 12px 0; text-decoration: none; font-weight: 600; white-space: nowrap; } .tabs .on { box-shadow: inset 0 -3px 0 var(--or); }
.two { display: grid; grid-template-columns: 1fr 1fr; gap: 40px 72px; } h2 { font-size: 1.45rem; } .addr { padding: 16px 0; border-bottom: 1px solid var(--ligne); } @media (max-width: 800px) { .two { grid-template-columns: 1fr; } }
</style>
