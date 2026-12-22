<script setup>
import { computed, reactive, ref } from 'vue'
import { api } from '../../lib/api'
import { date, money } from '../../lib/format'
import { useAuth, useShop, useToasts } from '../../lib/stores'
const shop = useShop(), R = { CLIENT: 'Client', GESTIONNAIRE: 'Gestionnaire', PHARMACIEN: 'Pharmacien', ADMIN: 'Administrateur' }, auth = useAuth(), toasts = useToasts(), list = ref(null), q = ref(''), open = ref(false), error = ref('')
const blank = { firstName: '', lastName: '', email: '', role: 'GESTIONNAIRE', password: '' }, f = reactive({ ...blank })
const load = () => api.get('/admin/users').then((r) => (list.value = r)).catch(toasts.error)
load()
const shown = computed(() => (list.value || []).filter((u) => (u.firstName + ' ' + u.lastName + ' ' + u.email).toLowerCase().includes(q.value.toLowerCase())))
async function access(u, change) { try { await api.put('/admin/users/' + u.id, { role: u.role, active: u.active, ...change }); toasts.push('Droits mis à jour.') } catch (e) { toasts.error(e) } load() }
async function create() { error.value = ''; try { await api.post('/admin/users', f); Object.assign(f, blank); open.value = false; toasts.push('Compte créé.'); load() } catch (e) { error.value = e.message } }
</script>
<template><div class="row between"><h1>Comptes</h1><button class="btn" @click="open = !open">Créer un compte d'équipe</button></div>
  <form v-if="open" class="stack edit" @submit.prevent="create"><div class="grid2"><label class="field"><span>Prénom</span><input v-model="f.firstName" required /></label><label class="field"><span>Nom</span><input v-model="f.lastName" required /></label><label class="field"><span>E-mail</span><input v-model="f.email" type="email" required /></label><label class="field"><span>Rôle</span><select v-model="f.role"><option value="GESTIONNAIRE">Gestionnaire : commandes et produits</option><option v-if="shop.rx" value="PHARMACIEN">Pharmacien : ordonnances</option><option value="ADMIN">Administrateur : tout</option></select></label><label class="field"><span>Mot de passe provisoire</span><input v-model="f.password" type="password" required minlength="8" maxlength="64" autocomplete="new-password" /></label></div><p v-if="error" class="note bad">{{ error }}</p><button class="btn">Créer le compte</button></form>
  <input v-model="q" class="q" type="search" aria-label="Rechercher un compte" placeholder="Nom ou e-mail" />
  <div class="scroll"><table><thead><tr><th>Nom</th><th>Rôle</th><th>Inscription</th><th class="num">Commandes</th><th class="num">Achats</th><th>Accès</th></tr></thead><tbody><tr v-for="u in shown" :key="u.id"><td><b>{{ u.firstName }} {{ u.lastName }}</b><br /><span class="muted small">{{ u.email }}</span></td><td><span v-if="u.id === auth.user?.id">{{ R[u.role] }}</span><select v-else :value="u.role" :aria-label="'Rôle de ' + u.email" @change="access(u, { role: $event.target.value })"><template v-for="(l, k) in R" :key="k"><option v-if="k !== 'PHARMACIEN' || shop.rx || u.role === k" :value="k">{{ l }}</option></template></select></td><td>{{ date(u.createdAt) }}</td><td class="num">{{ u.orderCount }}</td><td class="num">{{ money(u.spentCents) }}</td><td><span v-if="u.id === auth.user?.id" class="muted">Vous</span><button v-else class="link" :class="{ red: u.active }" @click="access(u, { active: !u.active })">{{ u.active ? 'Désactiver' : 'Réactiver' }}</button></td></tr></tbody></table></div></template>
<style scoped>.edit { background: var(--creme); padding: 24px; margin: 22px 0; } .q { margin: 22px 0 12px; } select { min-width: 160px; }</style>
