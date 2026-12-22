<script setup>
import { ref } from 'vue'
import Tag from '../../components/Tag.vue'
import { api } from '../../lib/api'
import { dateTime } from '../../lib/format'
import { useToasts } from '../../lib/stores'
const list = ref(null), notes = ref({}), busy = ref(false), toasts = useToasts()
const load = () => api.get('/admin/prescriptions').then((r) => (list.value = r)).catch(toasts.error)
load()
async function decide(r, status) {
  const note = notes.value[r.id] || ''
  if (status === 'REFUSEE' && !note.trim()) return toasts.error('Expliquez le motif du refus au client.')
  busy.value = true; try { await api.post(`/admin/prescriptions/${r.id}/decision`, { status, note }); toasts.push('Décision enregistrée.') } catch (e) { toasts.error(e) } await load(); busy.value = false
}
</script>
<template><h1>Ordonnances</h1><p class="muted">Chaque ouverture de document est inscrite au journal.</p><p v-if="list && !list.length" class="lead">Aucune ordonnance reçue.</p>
  <article v-for="r in list" :key="r.id"><div class="row between"><h2>{{ r.quantity }} × {{ r.productName }}</h2><Tag rx :status="r.status" /></div>
    <p>{{ r.fullName }}, <a :href="'tel:' + r.phone">{{ r.phone }}</a>, <a :href="'mailto:' + r.email">{{ r.email }}</a><br /><span class="muted small">Reçue le {{ dateTime(r.createdAt) }}<template v-if="r.reviewedBy">, traitée par {{ r.reviewedBy }} le {{ dateTime(r.reviewedAt) }}</template></span></p>
    <p v-if="r.note">« {{ r.note }} »</p><p v-if="r.pharmacistNote" class="note">{{ r.pharmacistNote }}</p>
    <label v-if="r.status === 'RECUE'" class="field"><span>Message au client (obligatoire en cas de refus)</span><textarea v-model="notes[r.id]" maxlength="800" rows="2" /></label>
    <div class="row act"><a v-if="r.hasFile" class="btn line sm" :href="`/api/admin/prescriptions/${r.id}/file`" target="_blank" rel="noopener">Ouvrir l'ordonnance</a><template v-if="r.status === 'RECUE'"><button class="btn sm" :disabled="busy" @click="decide(r, 'VALIDEE')">Valider</button><button class="btn danger sm" :disabled="busy" @click="decide(r, 'REFUSEE')">Refuser</button></template><button v-if="r.status === 'VALIDEE'" class="btn sm" :disabled="busy" @click="decide(r, 'REMISE')">Marquer comme remise</button></div></article></template>
<style scoped>article { padding: 24px 0; border-bottom: 1px solid var(--ligne); max-width: 860px; } article p { margin: 8px 0; } .act { margin-top: 14px; }</style>
