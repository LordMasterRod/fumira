<script setup>
import { ref } from 'vue'
import { api } from '../../lib/api'
import { dateTime } from '../../lib/format'
import { useToasts } from '../../lib/stores'
const list = ref(null)
api.get('/admin/audit').then((r) => (list.value = r)).catch(useToasts().error)
</script>
<template><h1>Journal</h1><p class="muted">Les 300 dernières actions de l'équipe.</p><p v-if="list && !list.length">Aucune action enregistrée.</p><div v-else class="scroll"><table><thead><tr><th>Date</th><th>Compte</th><th>Action</th><th>Détail</th></tr></thead><tbody><tr v-for="a in list" :key="a.id"><td>{{ dateTime(a.createdAt) }}</td><td>{{ a.actor }}</td><td>{{ a.action }}</td><td>{{ a.detail }}</td></tr></tbody></table></div></template>
