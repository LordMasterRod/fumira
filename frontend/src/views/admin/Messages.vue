<script setup>
import { inject, ref } from 'vue'
import { api } from '../../lib/api'
import { dateTime } from '../../lib/format'
import { useToasts } from '../../lib/stores'
const list = ref(null), toasts = useToasts(), refreshCounts = inject('refreshCounts')
api.get('/admin/messages').then((r) => (list.value = r)).catch(toasts.error)
async function toggle(m) { try { await api.post(`/admin/messages/${m.id}/toggle`); m.handled = !m.handled; refreshCounts() } catch (e) { toasts.error(e) } }
</script>
<template><h1>Messages</h1><p v-if="list && !list.length" class="lead">Aucun message reçu.</p><article v-for="m in list" :key="m.id" :class="{ done: m.handled }"><div class="row between"><b>{{ m.subject }}</b><span class="tag" :class="m.handled ? 'ok' : 'attente'">{{ m.handled ? 'Traité' : 'À traiter' }}</span></div><p class="muted small">{{ m.name }}, {{ m.email }}, le {{ dateTime(m.createdAt) }}</p><p class="b">{{ m.body }}</p><div class="row"><a class="btn sm" :href="`mailto:${m.email}?subject=${encodeURIComponent('Re: ' + m.subject)}`">Répondre par e-mail</a><button class="link" @click="toggle(m)">{{ m.handled ? 'Remettre à traiter' : 'Marquer comme traité' }}</button></div></article></template>
<style scoped>article { padding: 20px 0; border-bottom: 1px solid var(--ligne); max-width: 860px; } .b { white-space: pre-line; overflow-wrap: anywhere; } p { margin: 6px 0 12px; }</style>
