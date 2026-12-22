<script setup>
import { ref } from 'vue'
import ProductVisual from '../components/ProductVisual.vue'
import Qty from '../components/Qty.vue'
import { money } from '../lib/format'
import { useCart } from '../lib/stores'
const cart = useCart(), notes = ref([])
cart.refresh().then((n) => (notes.value = n)).catch(() => {})
</script>
<template>
  <div class="wrap page">
    <h1>Votre panier</h1>
    <div v-if="notes.length" class="note top" role="status"><p v-for="n in notes" :key="n">{{ n }}</p></div>
    <div v-if="!cart.items.length" class="stack top"><p class="lead">Votre panier est vide.</p><RouterLink to="/boutique" class="btn">Voir la boutique</RouterLink></div>
    <div v-else class="cols">
      <ul>
        <li v-for="i in cart.items" :key="i.id">
          <RouterLink :to="'/produit/' + i.slug" class="v" tabindex="-1" aria-hidden="true"><ProductVisual :product="i" /></RouterLink>
          <div><h2><RouterLink :to="'/produit/' + i.slug">{{ i.name }}</RouterLink></h2><p class="muted small">{{ i.format }}, {{ money(i.priceCents) }} l'unité</p><button class="link small" @click="cart.remove(i.id)">Retirer<span class="vh"> {{ i.name }}</span></button></div>
          <Qty :model-value="i.quantity" :max="Math.min(i.stock, 50)" :label="'Quantité de ' + i.name" @update:model-value="cart.setQuantity(i.id, $event)" />
          <b class="num">{{ money(i.priceCents * i.quantity) }}</b>
        </li>
      </ul>
      <aside><dl class="totals"><div class="sum"><dt>Sous-total</dt><dd>{{ money(cart.subtotal) }}</dd></div></dl>
        <p class="muted small">La livraison et les codes promo se règlent à l'étape suivante.</p>
        <RouterLink to="/commander" class="btn full">Commander</RouterLink><p class="more"><RouterLink to="/boutique">Continuer mes achats</RouterLink></p></aside>
    </div>
  </div>
</template>
<style scoped>
.top { margin-top: 22px; } .cols { display: grid; grid-template-columns: 1fr 330px; gap: clamp(28px, 5vw, 76px); margin-top: 28px; align-items: start; }
ul { list-style: none; margin: 0; padding: 0; } li { display: grid; grid-template-columns: 84px 1fr auto 96px; gap: 20px; align-items: center; padding: 20px 0; border-bottom: 1px solid var(--ligne); } li:first-child { border-top: 1px solid var(--ligne); }
.v { height: 96px; } h2 { font-size: 1.2rem; } h2 a { text-decoration: none; } li p { margin: 4px 0; } aside { background: var(--creme); padding: 14px 26px 24px; } aside .sum { border: 0; margin: 0; } .more { text-align: center; margin: 16px 0 0; }
@media (max-width: 860px) { .cols { grid-template-columns: 1fr; } li { grid-template-columns: 70px 1fr auto; } li > .qty { grid-column: 2; } }
</style>
