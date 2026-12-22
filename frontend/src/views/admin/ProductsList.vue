<script setup>
import { computed, ref } from 'vue'
import ProductVisual from '../../components/ProductVisual.vue'
import { api } from '../../lib/api'
import { money, plural } from '../../lib/format'
import { useToasts } from '../../lib/stores'
const list = ref(null), q = ref(''), only = ref(''), toasts = useToasts(), busy = ref(0)
api.get('/admin/products').then((r) => (list.value = r)).catch(toasts.error)
const n = (s) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
const shown = computed(() => (list.value || []).filter((p) => n(p.name + ' ' + p.sku + ' ' + p.categoryName).includes(n(q.value)) && (!only.value || (only.value === 'bas' ? p.stock <= p.lowStockThreshold : !p.active))))
async function stock(p) {
  const t = prompt(`Stock actuel de « ${p.name} » : ${p.stock}.\nQuantité à ajouter (ou à retirer avec un signe moins) :`)
  if (t === null || !t.trim()) return
  const delta = Number(t.replace('−', '-'))
  if (!Number.isInteger(delta) || !delta) return toasts.error('Entrez un nombre entier.')
  busy.value = p.id; try { p.stock = (await api.post(`/admin/products/${p.id}/stock`, { delta })).stock; toasts.push(`Stock de « ${p.name} » : ${p.stock}.`) } catch (e) { toasts.error(e) } busy.value = 0
}
</script>
<template><div class="row between"><h1>Produits</h1><RouterLink to="/admin/produits/nouveau" class="btn">Ajouter un produit</RouterLink></div>
  <div class="row f"><label class="grow"><span class="vh">Rechercher</span><input v-model="q" type="search" placeholder="Nom, référence ou rayon" /></label><label><span class="vh">Filtrer</span><select v-model="only"><option value="">Tous les produits</option><option value="bas">Stock bas</option><option value="masque">Masqués</option></select></label></div>
  <p v-if="!list" class="muted">Chargement…</p><template v-else><p class="muted">{{ plural(shown.length, 'produit', 'produits') }}</p><div class="scroll"><table><thead><tr><th><span class="vh">Image</span></th><th>Produit</th><th>Rayon</th><th class="num">Prix</th><th class="num">Vendus</th><th class="num">Stock</th></tr></thead><tbody><tr v-for="p in shown" :key="p.id"><td class="v"><div><ProductVisual :product="p" /></div></td><td><RouterLink :to="'/admin/produits/' + p.id"><b>{{ p.name }}</b></RouterLink> <span v-if="!p.active" class="tag">Masqué</span> <span v-if="p.prescriptionRequired" class="tag attente">Ordonnance</span><br /><span class="muted small">{{ p.sku }}, {{ p.format }}</span></td><td>{{ p.categoryName }}</td><td class="num">{{ money(p.priceCents) }}</td><td class="num">{{ p.sold }}</td><td class="num"><span v-if="p.stock <= p.lowStockThreshold" class="tag" :class="p.stock ? 'attente' : 'non'">{{ p.stock }}</span><template v-else>{{ p.stock }}</template><br /><button class="link small" :disabled="busy === p.id" @click="stock(p)">Ajuster</button></td></tr></tbody></table></div></template></template>
<style scoped>.f { margin: 22px 0; } .grow { flex: 1 1 260px; } .v { width: 66px; } .v div { height: 58px; width: 50px; }</style>
