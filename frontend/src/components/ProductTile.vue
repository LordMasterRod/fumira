<script setup>
import { computed } from 'vue'
import ProductVisual from './ProductVisual.vue'
import { money } from '../lib/format'
import { useCart, useToasts } from '../lib/stores'
const p = defineProps({ product: { type: Object, required: true } })
const cart = useCart(), toasts = useToasts()
const inCart = computed(() => cart.items.find((i) => i.id === p.product.id)?.quantity || 0)
function add() {
  if (inCart.value >= Math.min(p.product.stock, 50)) return toasts.push('Vous avez déjà tout le stock disponible dans votre panier.')
  cart.add(p.product)
  toasts.push(`« ${p.product.name} » ajouté au panier.`, { to: '/panier', label: 'Voir le panier' })
}
</script>

<template>
  <article class="tile" :class="{ out: product.stock === 0 }">
    <RouterLink :to="'/produit/' + product.slug" class="stand" tabindex="-1" aria-hidden="true"><ProductVisual :product="product" /></RouterLink>
    <div class="info">
      <h3><RouterLink :to="'/produit/' + product.slug">{{ product.name }}</RouterLink></h3>
      <p class="muted small">{{ product.format }}</p>
      <div class="buy">
        <p class="price">{{ money(product.priceCents) }} <s v-if="product.compareAtCents" class="muted">{{ money(product.compareAtCents) }}</s></p>
        <RouterLink v-if="product.prescriptionRequired" :to="'/ordonnance/' + product.slug" class="btn line sm">Ordonnance</RouterLink>
        <span v-else-if="product.stock === 0" class="muted small">Épuisé</span>
        <button v-else class="btn line sm" @click="add">Ajouter<span class="vh"> {{ product.name }} au panier</span></button>
      </div>
    </div>
  </article>
</template>

<style scoped>
.tile { display: flex; flex-direction: column; min-width: 0; }
.stand { display: block; height: clamp(170px, 21vw, 250px); padding: 0 12% 0; border-bottom: 3px solid var(--or); }
.stand :deep(svg), .stand :deep(img) { transition: transform .2s; transform-origin: bottom; }
.tile:hover .stand :deep(svg), .tile:hover .stand :deep(img) { transform: translateY(-6px); }
.out .stand > * { opacity: .4; }
.info { flex: 1; display: flex; flex-direction: column; padding: 16px 22px 0 0; }
h3 { font-size: 1.16rem; } h3 a { text-decoration: none; } h3 a:hover { text-decoration: underline; }
p { margin: 3px 0 0; }
.buy { min-height: 52px; margin-top: auto; padding-top: 12px; display: flex; justify-content: space-between; align-items: center; gap: 8px; flex-wrap: wrap; }
.price { font-weight: 800; font-size: 1.06rem; margin: 0; } .price s { font-weight: 400; font-size: .9rem; }
@media (max-width: 700px) { .info { padding-right: 12px; } h3 { font-size: 1.03rem; } .stand { padding-inline: 8%; } }
</style>
