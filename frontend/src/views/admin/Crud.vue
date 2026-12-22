<script setup>
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import MoneyInput from '../../components/MoneyInput.vue'
import { api } from '../../lib/api'
import { date, money } from '../../lib/format'
import { useShop, useToasts } from '../../lib/stores'
// Une même page pour les trois petites listes à gérer. Champ : [clé, libellé, type, options]
const CONF = {
  rayons: { url: '/admin/categories', title: 'Rayons', add: 'Ajouter un rayon', blank: { name: '', description: '', position: 1, active: true },
    cols: [['Nom', (r) => r.name], ['Description', (r) => r.description], ['Ordre', (r) => r.position]],
    fields: [['name', 'Nom', 'text', { required: true, maxlength: 80 }], ['position', "Ordre d'affichage", 'number', { required: true }], ['description', 'Description', 'textarea', { maxlength: 400 }], ['active', 'Visible dans la boutique', 'bool']] },
  livraison: { url: '/admin/zones', title: 'Livraison', add: 'Ajouter une zone', blank: { name: '', delay: '', feeCents: 0, freeFromCents: null, pickup: false, position: 1, active: true },
    cols: [['Zone', (r) => r.name], ['Délai', (r) => r.delay], ['Tarif', (r) => (r.feeCents ? money(r.feeCents) : 'Gratuit')], ['Offert dès', (r) => (r.freeFromCents ? money(r.freeFromCents) : 'Jamais')]],
    fields: [['name', 'Nom de la zone', 'text', { required: true, maxlength: 120 }], ['delay', 'Délai affiché', 'text', { maxlength: 120 }], ['feeCents', 'Tarif', 'money', { required: true }], ['freeFromCents', 'Livraison offerte dès (facultatif)', 'money'], ['position', "Ordre d'affichage", 'number', { required: true }], ['pickup', "Retrait sur place, sans adresse à remplir", 'bool'], ['active', 'Proposée aux clients', 'bool']] },
  promos: { url: '/admin/promos', title: 'Codes promo', add: 'Créer un code', blank: { code: '', type: 'POURCENT', value: 10, minSubtotalCents: 0, endsAt: null, maxUses: null, active: true },
    cols: [['Code', (r) => r.code], ['Remise', (r) => (r.type === 'POURCENT' ? r.value + ' %' : money(r.value))], ['Dès', (r) => money(r.minSubtotalCents)], ['Fin', (r) => (r.endsAt ? date(r.endsAt + 'T12:00') : 'Sans fin')], ['Utilisations', (r) => r.usedCount + (r.maxUses ? ' sur ' + r.maxUses : '')]],
    fields: [['code', 'Code', 'text', { required: true, minlength: 3, maxlength: 30, pattern: '[A-Za-z0-9_\\-]+' }], ['type', 'Type de remise', 'select', { POURCENT: 'Pourcentage', MONTANT: 'Montant fixe' }], ['value', 'Valeur', 'promo'], ['minSubtotalCents', "Minimum d'achat", 'money', { required: true }], ['endsAt', 'Dernier jour (facultatif)', 'date'], ['maxUses', "Nombre d'utilisations maximum (facultatif)", 'number', { min: 1 }], ['active', 'Code actif', 'bool']] },
}
const c = CONF[useRoute().params.kind], toasts = useToasts(), shop = useShop(), list = ref(null), f = ref(null), busy = ref(false), error = ref('')
const load = () => api.get(c.url).then((r) => (list.value = r)).catch(toasts.error)
load()
const edit = (r) => { error.value = ''; f.value = r ? { ...r } : { ...c.blank, ...('position' in c.blank ? { position: (list.value?.length || 0) + 1 } : {}) } }
const title = computed(() => (f.value?.id ? 'Modifier' : c.add))
async function save() {
  busy.value = true; error.value = ''
  const b = { ...f.value }; for (const k of ['maxUses', 'endsAt']) if (b[k] === '') b[k] = null
  try { b.id ? await api.put(c.url + '/' + b.id, b) : await api.post(c.url, b); f.value = null; toasts.push('Enregistré.'); load(); shop.load() } catch (e) { error.value = e.message }
  busy.value = false
}
async function del() { if (!confirm('Supprimer définitivement cet élément ?')) return; try { await api.del(c.url + '/' + f.value.id); f.value = null; toasts.push('Supprimé.'); load(); shop.load() } catch (e) { error.value = e.message } }
</script>
<template><div class="row between"><h1>{{ c.title }}</h1><button v-if="!f" class="btn" @click="edit()">{{ c.add }}</button></div>
  <form v-if="f" class="stack edit" @submit.prevent="save"><h2>{{ title }}</h2><div class="grid2"><template v-for="[k, l, t, o] in c.fields" :key="k">
    <label v-if="t === 'bool'" class="check wide"><input v-model="f[k]" type="checkbox" />{{ l }}</label>
    <label v-else class="field" :class="{ wide: t === 'textarea' }"><span>{{ l }}{{ t === 'promo' ? (f.type === 'POURCENT' ? ' (%)' : '') : '' }}</span>
      <textarea v-if="t === 'textarea'" v-model="f[k]" v-bind="o" rows="2" /><select v-else-if="t === 'select'" v-model="f[k]"><option v-for="(x, v) in o" :key="v" :value="v">{{ x }}</option></select>
      <MoneyInput v-else-if="t === 'money' || (t === 'promo' && f.type === 'MONTANT')" v-model="f[k]" :required="!!o?.required || t === 'promo'" /><input v-else-if="t === 'promo'" v-model.number="f[k]" type="number" min="1" max="100" required /><input v-else-if="t === 'number'" v-model.number="f[k]" type="number" v-bind="o" /><input v-else v-model="f[k]" :type="t" v-bind="o" /></label></template></div>
    <p v-if="error" class="note bad" role="alert">{{ error }}</p><div class="row"><button class="btn" :disabled="busy">Enregistrer</button><button type="button" class="link" @click="f = null">Fermer sans enregistrer</button><button v-if="f.id" type="button" class="link red" @click="del">Supprimer</button></div></form>
  <p v-if="!list" class="muted">Chargement…</p><p v-else-if="!list.length" class="muted">La liste est vide.</p>
  <div v-else class="scroll"><table><thead><tr><th v-for="x in c.cols" :key="x[0]">{{ x[0] }}</th><th>État</th><th><span class="vh">Action</span></th></tr></thead><tbody><tr v-for="r in list" :key="r.id"><td v-for="(x, i) in c.cols" :key="x[0]"><b v-if="!i">{{ x[1](r) }}</b><template v-else>{{ x[1](r) }}</template></td><td><span class="tag" :class="{ ok: r.active }">{{ r.active ? 'Actif' : 'Inactif' }}</span></td><td><button class="link" @click="edit(r)">Modifier</button></td></tr></tbody></table></div></template>
<style scoped>.edit { background: var(--creme); padding: 24px; margin: 22px 0; } .scroll { margin-top: 20px; }</style>
