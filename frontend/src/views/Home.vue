<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import ProductVisual from '../components/ProductVisual.vue'
import ProductTile from '../components/ProductTile.vue'
import { api } from '../lib/api'
import { money, plural } from '../lib/format'
import { useShop } from '../lib/stores'
const shop = useShop(), router = useRouter()
const q = ref(''), front = ref([]), fresh = ref([])
api.get('/products?sort=selection&inStock=true').then((r) => (front.value = r.items.slice(0, 7))).catch(() => {})
api.get('/products?sort=nouveautes&inStock=true').then((r) => (fresh.value = r.items.slice(0, 8))).catch(() => {})
const search = () => router.push({ path: '/boutique', query: q.value.trim() ? { q: q.value.trim() } : {} })
</script>

<template>
  <section class="hero">
    <div class="wrap top">
      <h1>Thés, soins et produits de la terre, livrés chez vous</h1>
      <form role="search" @submit.prevent="search">
        <label for="hq">Que cherchez-vous ?</label>
        <div><input id="hq" v-model="q" type="search" placeholder="Gingembre, karité, miel…" /><button class="btn light">Rechercher</button></div>
      </form>
    </div>
    <div class="ledge" :aria-busy="!front.length">
      <RouterLink v-for="p in front" :key="p.id" :to="'/produit/' + p.slug" :aria-label="`${p.name}, ${money(p.priceCents)}`">
        <span class="v"><ProductVisual :product="p" eager /></span><span class="t">{{ money(p.priceCents) }}</span>
      </RouterLink>
    </div>
  </section>

  <section class="wrap rayons">
    <h2>Nos rayons</h2>
    <ul>
      <li v-for="c in shop.categories" :key="c.id">
        <RouterLink :to="'/boutique/' + c.slug"><span class="n">{{ c.name }}</span><span class="muted">{{ c.description }}</span><span class="muted small c">{{ plural(c.productCount, 'produit', 'produits') }}</span></RouterLink>
      </li>
    </ul>
  </section>

  <section class="cream">
    <div class="wrap">
      <div class="row between head"><h2>Derniers arrivages</h2><RouterLink to="/boutique">Voir toute la boutique</RouterLink></div>
      <div class="shelf"><ProductTile v-for="p in fresh" :key="p.id" :product="p" /></div>
    </div>
  </section>

  <section class="wrap deliver">
    <div><h2>Livraison et retrait</h2><p class="muted">Le tarif exact s'affiche avant le paiement, selon votre adresse.</p><RouterLink to="/aide">Tout savoir sur la livraison</RouterLink></div>
    <div class="scroll"><table>
      <thead><tr><th>Zone</th><th>Délai</th><th class="num">Tarif</th></tr></thead>
      <tbody><tr v-for="z in shop.zones" :key="z.id"><td>{{ z.name }}</td><td class="muted">{{ z.delay }}</td>
        <td class="num"><b>{{ z.feeCents ? money(z.feeCents) : 'Gratuit' }}</b><br v-if="z.freeFromCents" /><span v-if="z.freeFromCents" class="small muted">offert dès {{ money(z.freeFromCents) }}</span></td></tr></tbody>
    </table></div>
  </section>
</template>

<style scoped>
.hero { background: var(--encre); color: var(--creme); overflow: hidden; padding-bottom: 62px; }
.top { display: grid; grid-template-columns: 1.25fr 1fr; gap: 30px 64px; align-items: end; padding-block: clamp(36px, 5vw, 68px) clamp(28px, 3vw, 44px); }
h1 { font-size: clamp(2.3rem, 5.2vw, 4.3rem); }
form label { display: block; font-weight: 700; margin-bottom: 8px; } form div { display: flex; gap: 10px; }
form input { color: var(--encre); min-width: 0; }
.ledge { display: grid; grid-template-columns: repeat(7, 1fr); gap: clamp(8px, 1.6vw, 28px); padding-inline: var(--marge); border-bottom: 5px solid var(--or); height: clamp(190px, 20vw, 292px); }
.ledge a { position: relative; text-decoration: none; min-width: 0; } .v { display: block; height: 100%; }
.v :deep(svg) { transition: transform .2s; } .ledge a:hover :deep(svg) { transform: translateY(-8px); }
.t { position: absolute; top: calc(100% + 16px); left: 0; right: 0; text-align: center; font-weight: 700; font-variant-numeric: tabular-nums; }
.rayons { padding-block: clamp(52px, 7vw, 96px); } ul { list-style: none; margin: 26px 0 0; padding: 0; border-top: 1.5px solid var(--encre); }
.rayons a { display: grid; grid-template-columns: 1fr 1.5fr auto; gap: 6px 28px; align-items: baseline; padding: 19px 0; border-bottom: 1px solid var(--ligne); text-decoration: none; }
.rayons a > span { min-width: 0; } .n { font-family: var(--titre); font-size: 1.55rem; } .rayons a:hover .n { text-decoration: underline; text-decoration-color: var(--or); text-underline-offset: 6px; }
.cream { background: var(--creme); padding-block: clamp(48px, 6vw, 84px); } .cream .muted { color: #43594c; } .head { margin-bottom: 34px; } .head a { font-weight: 700; }
.deliver { display: grid; grid-template-columns: 1fr 1.7fr; gap: 36px 72px; padding-block: clamp(52px, 7vw, 96px); } .deliver p { margin-top: 12px; } .deliver > div > a { font-weight: 700; }
@media (max-width: 860px) {
  .top, .deliver { grid-template-columns: 1fr; } .rayons a { grid-template-columns: 1fr auto; } .rayons a .muted:not(.c) { grid-column: 1 / -1; grid-row: 2; }
  .ledge { grid-template-columns: repeat(4, 1fr); height: 34vw; max-height: 240px; } .ledge a:nth-child(n+5) { display: none; } .t { font-size: .93rem; }
}
@media (max-width: 420px) { form div { flex-direction: column; } }
</style>
