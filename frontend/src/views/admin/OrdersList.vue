<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Tag from '../../components/Tag.vue'
import { api } from '../../lib/api'
import { dateTime, money, plural, STATUS } from '../../lib/format'
const route = useRoute(), router = useRouter(), d = ref(null), error = ref(''), q = ref(route.query.q || '')
watch(() => route.query, async (x) => { if (route.name !== 'a-orders') return; try { d.value = await api.get('/admin/orders?' + new URLSearchParams({ status: x.statut || '', q: x.q || '', page: x.page || 1 })) } catch (e) { error.value = e.message } }, { immediate: true })
const set = (o) => router.push({ query: { ...route.query, page: undefined, ...o } })
</script>
<template><div class="row between"><h1>Commandes</h1><a href="/api/admin/orders/export.csv" class="btn line sm">Exporter en CSV</a></div>
  <form class="row f" @submit.prevent="set({ q: q || undefined })"><label class="grow"><span class="vh">Rechercher</span><input v-model="q" type="search" placeholder="Numéro, nom, e-mail ou téléphone" /></label>
    <label><span class="vh">Statut</span><select :value="route.query.statut || ''" @change="set({ statut: $event.target.value || undefined })"><option value="">Tous les statuts</option><option v-for="(s, k) in STATUS" :key="k" :value="k">{{ s[0] }}</option></select></label><button class="btn">Rechercher</button></form>
  <p v-if="error" class="note bad">{{ error }}</p><p v-else-if="d && !d.items.length" class="muted">Aucune commande ne correspond.</p>
  <template v-else-if="d"><p class="muted">{{ plural(d.total, 'commande', 'commandes') }}</p><div class="scroll"><table><thead><tr><th>Numéro</th><th>Client</th><th>Date</th><th>Statut</th><th class="num">Articles</th><th class="num">Total</th></tr></thead><tbody><tr v-for="o in d.items" :key="o.id"><td><RouterLink :to="'/admin/commandes/' + o.id"><b>{{ o.number }}</b></RouterLink></td><td>{{ o.fullName }}<br /><span class="muted small">{{ o.email }}</span></td><td>{{ dateTime(o.createdAt) }}</td><td><Tag :status="o.status" /></td><td class="num">{{ o.itemCount }}</td><td class="num">{{ money(o.totalCents, o.currency) }}</td></tr></tbody></table></div>
    <div v-if="d.pages > 1" class="row f"><button class="btn line sm" :disabled="(+route.query.page || 1) <= 1" @click="set({ page: (+route.query.page || 1) - 1 })">Précédent</button><span>Page {{ route.query.page || 1 }} sur {{ d.pages }}</span><button class="btn line sm" :disabled="(+route.query.page || 1) >= d.pages" @click="set({ page: (+route.query.page || 1) + 1 })">Suivant</button></div></template></template>
<style scoped>.f { margin: 22px 0; } .grow { flex: 1 1 260px; }</style>
