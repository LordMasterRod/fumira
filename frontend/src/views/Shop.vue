<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProductTile from '../components/ProductTile.vue'
import { api } from '../lib/api'
import { plural } from '../lib/format'
import { useShop } from '../lib/stores'
const route = useRoute(), router = useRouter(), shop = useShop()
const data = ref(null), error = ref('')
const cat = computed(() => shop.categories.find((c) => c.slug === route.params.cat))
const title = computed(() => (route.query.q ? `Résultats pour « ${route.query.q} »` : cat.value?.name || 'Toute la boutique'))
let n = 0
watch(() => [route.params.cat, route.query], async () => {
  if (route.name !== 'shop') return
  const mine = ++n
  const s = new URLSearchParams({ sort: route.query.tri || 'selection', page: route.query.page || 1 })
  if (route.query.q) s.set('q', route.query.q)
  if (route.params.cat) s.set('category', route.params.cat)
  if (route.query.stock) s.set('inStock', 'true')
  if (route.query.max) s.set('max', route.query.max)
  try { const r = await api.get('/products?' + s); if (mine === n) { data.value = r; error.value = '' } }
  catch (e) { if (mine === n) error.value = e.message }
  document.title = title.value + ' | Fumira nature'
}, { immediate: true })
const set = (k, v) => { const query = { ...route.query, [k]: v || undefined }; if (k !== 'page') delete query.page; router.push({ params: route.params, query }) }
const go = (p) => { set('page', p > 1 ? p : ''); window.scrollTo({ top: 0 }) }
</script>

<template>
  <div class="wrap page">
    <h1>{{ title }}</h1>
    <p v-if="cat && !route.query.q" class="lead">{{ cat.description }}</p>
    <nav class="cats" aria-label="Rayons">
      <RouterLink :to="{ path: '/boutique', query: { q: route.query.q } }" :class="{ on: !route.params.cat }">Tout</RouterLink>
      <RouterLink v-for="c in shop.categories" :key="c.id" :to="{ path: '/boutique/' + c.slug, query: { q: route.query.q } }" :class="{ on: route.params.cat === c.slug }">{{ c.name }}</RouterLink>
    </nav>
    <div class="bar row between">
      <p role="status">{{ data ? plural(data.total, 'produit', 'produits') : 'Chargement…' }}</p>
      <div class="row">
        <label class="check"><input type="checkbox" :checked="!!route.query.stock" @change="set('stock', $event.target.checked ? '1' : '')" />En stock</label>
        <label class="sel"><span class="vh">Prix maximum</span><select :value="route.query.max || ''" @change="set('max', $event.target.value)"><option value="">Tous les prix</option><option value="500">Jusqu'à 5</option><option value="1000">Jusqu'à 10</option><option value="2000">Jusqu'à 20</option><option value="5000">Jusqu'à 50</option></select></label>
        <label class="sel"><span class="vh">Trier par</span><select :value="route.query.tri || 'selection'" @change="set('tri', $event.target.value)"><option value="selection">Notre sélection</option><option value="nouveautes">Nouveautés</option><option value="prix-croissant">Prix croissant</option><option value="prix-decroissant">Prix décroissant</option><option value="nom">Nom</option></select></label>
      </div>
    </div>
    <p v-if="error" class="note bad">{{ error }}</p>
    <div v-else-if="data && !data.items.length" class="note"><p><b>Aucun produit ne correspond.</b> Essayez un mot plus court, ou retirez un filtre.</p><RouterLink to="/boutique">Voir toute la boutique</RouterLink></div>
    <div v-else-if="data" class="shelf"><ProductTile v-for="p in data.items" :key="p.id" :product="p" /></div>
    <nav v-if="data && data.pages > 1" class="row pager" aria-label="Pages">
      <button class="btn line sm" :disabled="data.page === 1" @click="go(data.page - 1)">Précédent</button><span>Page {{ data.page }} sur {{ data.pages }}</span>
      <button class="btn line sm" :disabled="data.page === data.pages" @click="go(data.page + 1)">Suivant</button>
    </nav>
  </div>
</template>

<style scoped>
.lead { margin: 14px 0 0; }
.cats { display: flex; gap: 8px; margin: 28px 0 0; overflow-x: auto; padding: 4px 2px 10px; } .cats a { flex: none; padding: 9px 17px; text-decoration: none; font-weight: 600; border: 1px solid #a9b5a6; border-radius: 0 12px 0 12px; } .cats a:hover { background: var(--creme); } .cats .on { background: var(--encre); color: #fff; border-color: var(--encre); }
.bar { margin: 14px 0 44px; } .bar p { margin: 0; } .sel { width: 172px; } .sel select { min-height: 44px; }
.pager { justify-content: center; margin-top: 60px; }
@media (max-width: 620px) { .sel { width: calc(50% - 7px); } .bar .row { width: 100%; } }
</style>
