<script setup>
import { inject, ref } from 'vue'
import { api } from '../../lib/api'
import { date } from '../../lib/format'
import { useToasts } from '../../lib/stores'
const list = ref(null), toasts = useToasts(), refreshCounts = inject('refreshCounts'), L = { EN_ATTENTE: ['À relire', 'attente'], PUBLIE: ['Publié', 'ok'], REFUSE: ['Refusé', 'non'] }
api.get('/admin/reviews').then((r) => (list.value = r)).catch(toasts.error)
async function set(r, status) { try { await api.post('/admin/reviews/' + r.id, { status }); r.status = status; refreshCounts() } catch (e) { toasts.error(e) } }
</script>
<template><h1>Avis</h1><p v-if="list && !list.length" class="lead">Aucun avis reçu.</p><article v-for="r in list" :key="r.id"><div class="row between"><b>{{ r.productName }}, {{ r.rating }} sur 5</b><span class="tag" :class="L[r.status][1]">{{ L[r.status][0] }}</span></div><p>{{ r.comment || 'Sans commentaire' }}</p><p class="muted small">{{ r.author }}, le {{ date(r.createdAt) }}</p><div class="row"><button v-if="r.status !== 'PUBLIE'" class="btn sm" @click="set(r, 'PUBLIE')">Publier</button><button v-if="r.status !== 'REFUSE'" class="btn danger sm" @click="set(r, 'REFUSE')">Refuser</button></div></article></template>
<style scoped>article { padding: 20px 0; border-bottom: 1px solid var(--ligne); max-width: 860px; } p { margin: 6px 0; } .row { margin-top: 8px; }</style>
