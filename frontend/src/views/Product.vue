<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProductVisual from '../components/ProductVisual.vue'
import ProductTile from '../components/ProductTile.vue'
import Qty from '../components/Qty.vue'
import { api } from '../lib/api'
import { date, money, plural } from '../lib/format'
import { useAuth, useCart, useToasts } from '../lib/stores'
const route = useRoute(), router = useRouter(), auth = useAuth(), cart = useCart(), toasts = useToasts()
const data = ref(null), error = ref(''), qty = ref(1), image = ref(null)
const review = ref({ rating: 0, comment: '' }), sent = ref(false), busy = ref(false)
watch(() => route.params.slug, async (slug) => {
  if (!slug) return
  data.value = null; error.value = ''; qty.value = 1; sent.value = false; review.value = { rating: 0, comment: '' }
  try { data.value = await api.get('/products/' + encodeURIComponent(slug)); image.value = data.value.images[0] || null; document.title = data.value.card.name + ' | Fumira nature' }
  catch (e) { error.value = e.message }
}, { immediate: true })
const p = computed(() => data.value?.card)
const left = computed(() => Math.min(p.value.stock, 50) - (cart.items.find((i) => i.id === p.value.id)?.quantity || 0))
const sheets = computed(() => [['Composition', data.value.detail.composition], ["Conseils d'utilisation", data.value.detail.usageAdvice], ['Précautions', data.value.detail.warnings]].filter((s) => s[1]))
function add(go) {
  if (left.value > 0) cart.add(p.value, Math.min(qty.value, left.value))
  if (go) return router.push('/panier')
  toasts.push(`« ${p.value.name} » ajouté au panier.`, { to: '/panier', label: 'Voir le panier' }); qty.value = 1
}
async function fav() {
  if (!auth.user) return router.push({ name: 'login', query: { suite: route.fullPath } })
  try { await auth.toggleFavorite(p.value.id) } catch (e) { toasts.error(e) }
}
async function send() {
  busy.value = true
  try { await api.post('/account/reviews', { productId: p.value.id, ...review.value }); sent.value = true } catch (e) { toasts.error(e) }
  busy.value = false
}
</script>

<template>
  <div v-if="error" class="wrap page narrow"><h1>Produit introuvable</h1><p class="lead">{{ error }}</p><RouterLink to="/boutique" class="btn">Voir la boutique</RouterLink></div>
  <p v-else-if="!data" class="wrap page muted">Chargement…</p>
  <div v-else class="wrap page">
    <nav class="small crumbs" aria-label="Fil d'Ariane"><RouterLink to="/boutique">Boutique</RouterLink> / <RouterLink :to="'/boutique/' + p.categorySlug">{{ p.categoryName }}</RouterLink></nav>
    <div class="cols">
      <div>
        <div class="stage"><ProductVisual :product="{ ...p, imageId: image }" eager /></div>
        <div v-if="data.images.length > 1" class="thumbs row"><button v-for="i in data.images" :key="i" :class="{ on: i === image }" aria-label="Afficher cette photo" @click="image = i"><img :src="'/api/media/' + i" alt="" /></button></div>
      </div>
      <div class="stack">
        <h1>{{ p.name }}</h1>
        <p class="lead">{{ p.shortDescription }}</p>
        <p v-if="p.reviewCount"><a href="#avis">{{ p.rating.toFixed(1).replace('.', ',') }} sur 5, {{ plural(p.reviewCount, 'avis', 'avis') }}</a></p>
        <p class="price">{{ money(p.priceCents) }} <s v-if="p.compareAtCents" class="muted">{{ money(p.compareAtCents) }}</s> <span class="muted fmt">{{ p.format }}</span></p>
        <template v-if="p.prescriptionRequired">
          <div class="note"><p><b>Ce produit nécessite une ordonnance.</b> Envoyez-la nous : un pharmacien la contrôle, puis vous contacte pour le retrait et le règlement.</p></div>
          <RouterLink :to="'/ordonnance/' + p.slug" class="btn">Envoyer mon ordonnance</RouterLink>
        </template>
        <template v-else-if="p.stock">
          <p v-if="p.stock <= 5" class="low">Plus que {{ p.stock }} en stock</p>
          <div v-if="left > 0" class="row"><Qty v-model="qty" :max="left" /><button class="btn" @click="add(false)">Ajouter au panier</button><button class="btn line" @click="add(true)">Acheter maintenant</button></div>
          <div v-else class="row"><span>Tout le stock est déjà dans votre panier.</span><RouterLink to="/panier" class="btn">Voir le panier</RouterLink></div>
        </template>
        <p v-else class="note">Ce produit est épuisé pour le moment.</p>
        <button class="link" :aria-pressed="auth.favorites.has(p.id)" @click="fav">{{ auth.favorites.has(p.id) ? 'Retirer des favoris' : 'Garder en favori' }}</button>
        <p class="desc">{{ data.detail.description }}</p>
        <dl><div v-for="s in sheets" :key="s[0]"><dt>{{ s[0] }}</dt><dd>{{ s[1] }}</dd></div><div><dt>Référence</dt><dd>{{ data.detail.sku }}</dd></div></dl>
      </div>
    </div>

    <section id="avis" class="avis">
      <h2>Avis des clients</h2>
      <div class="two">
        <div>
          <p v-if="!data.reviews.length" class="muted">Aucun avis pour le moment.</p>
          <article v-for="r in data.reviews" :key="r.id"><b>{{ r.author }}</b>, {{ r.rating }} sur 5 <span class="muted small">le {{ date(r.createdAt) }}</span><p v-if="r.comment">{{ r.comment }}</p></article>
        </div>
        <div>
          <p v-if="sent" class="note good">Merci. Votre avis sera publié après relecture.</p>
          <form v-else-if="auth.user" class="stack" @submit.prevent="send">
            <h3>Donner votre avis</h3>
            <fieldset><legend class="small muted">Votre note sur 5</legend><div class="row rate"><label v-for="n in 5" :key="n" :class="{ on: review.rating === n }"><input v-model="review.rating" class="vh" type="radio" name="note" :value="n" required />{{ n }}</label></div></fieldset>
            <label class="field"><span>Votre commentaire</span><textarea v-model="review.comment" maxlength="1500" /></label>
            <button class="btn" :disabled="busy || !review.rating">Envoyer mon avis</button>
          </form>
          <p v-else class="muted">Vous avez acheté ce produit ? <RouterLink :to="{ name: 'login', query: { suite: route.fullPath } }">Connectez-vous</RouterLink> pour donner votre avis.</p>
        </div>
      </div>
    </section>
    <section v-if="data.related.length"><h2 class="rel">À voir aussi</h2><div class="shelf"><ProductTile v-for="r in data.related" :key="r.id" :product="r" /></div></section>
  </div>
</template>

<style scoped>
.crumbs { margin-bottom: 26px; }
.cols { display: grid; grid-template-columns: 1fr 1.05fr; gap: clamp(28px, 5vw, 80px); align-items: start; }
.stage { background: var(--creme); height: clamp(300px, 42vw, 560px); padding: 9% 12% 0; border-bottom: 5px solid var(--or); }
.thumbs { margin-top: 14px; } .thumbs button { width: 72px; height: 72px; padding: 4px; background: #fff; border: 1px solid var(--ligne); } .thumbs .on { border: 2px solid var(--encre); } .thumbs img { width: 100%; height: 100%; object-fit: contain; }
.lead { margin: 14px 0 0; } .price { font-size: 1.75rem; font-weight: 800; margin-bottom: 0; } .price s, .fmt { font-weight: 400; font-size: 1.05rem; } .low { color: var(--or-texte); font-weight: 700; margin-bottom: 0; }
.desc { padding-top: 22px; border-top: 1px solid var(--ligne); max-width: 65ch; }
dl { margin-bottom: 0; } dl div { display: grid; grid-template-columns: 160px 1fr; gap: 16px; padding: 13px 0; border-top: 1px solid var(--ligne); } dt { font-weight: 700; } dd { margin: 0; }
.avis { margin-block: clamp(56px, 7vw, 92px); } .two { display: grid; grid-template-columns: 1.3fr 1fr; gap: 48px; margin-top: 24px; } article { padding: 16px 0; border-bottom: 1px solid var(--ligne); } article p { margin: 6px 0 0; }
.rate { gap: 8px; margin-top: 8px; } .rate label { width: 46px; height: 46px; display: grid; place-items: center; border: 1px solid #a9b5a6; border-radius: 3px; cursor: pointer; font-weight: 700; } .rate .on { background: var(--encre); color: #fff; } .rate label:focus-within { outline: 3px solid var(--or); }
.rel { margin-bottom: 34px; }
@media (max-width: 820px) { .cols, .two { grid-template-columns: 1fr; } dl div { grid-template-columns: 1fr; gap: 2px; } }
</style>
