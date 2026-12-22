<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../lib/api'
import { money } from '../lib/format'
import { useAuth, useCart, useShop, useToasts } from '../lib/stores'
const cart = useCart(), shop = useShop(), auth = useAuth(), toasts = useToasts(), router = useRouter()
const f = reactive({ email: '', fullName: '', phone: '', addressLine: '', city: '', country: 'RD Congo', zoneId: null, note: '', acceptTerms: false })
const quote = ref(null), error = ref(''), busy = ref(false), addresses = ref([]), code = ref(cart.promo), leaving = ref(false)
const zone = computed(() => shop.zones.find((z) => z.id === f.zoneId))
cart.refresh().then((n) => { n.forEach((t) => toasts.push(t)); if (!cart.items.length) router.replace('/panier') }).catch(() => {})
auth.init().then(async () => {
  if (!auth.user) return
  f.email ||= auth.user.email; f.fullName ||= `${auth.user.firstName} ${auth.user.lastName}`; f.phone ||= auth.user.phone || ''
  try { addresses.value = await api.get('/account/addresses'); if (addresses.value[0] && !f.addressLine) use(addresses.value[0]) } catch { /* facultatif */ }
})
const use = (a) => Object.assign(f, { fullName: a.fullName, phone: a.phone, addressLine: a.addressLine, city: a.city, country: a.country })
let n = 0
async function price() {
  if (!cart.items.length || leaving.value) return
  const mine = ++n
  try { const r = await api.post('/orders/quote', { items: cart.lines, zoneId: f.zoneId, promoCode: cart.promo }); if (mine === n) { quote.value = r; error.value = '' } }
  catch (e) { if (mine === n) error.value = e.message }
}
watch(() => [f.zoneId, cart.promo, cart.lines], price, { immediate: true, deep: true })
const apply = () => { cart.promo = code.value.trim().toUpperCase() }
async function pay() {
  if (busy.value) return
  busy.value = true; error.value = ''
  try {
    const r = await api.post('/orders', { ...f, items: cart.lines, promoCode: quote.value?.promoCode || null })
    leaving.value = true; cart.clear()
    if (r.payUrl) window.location.assign(r.payUrl)
    else router.replace('/commande/' + r.token)
  } catch (e) { error.value = e.message; busy.value = false }
}
</script>

<template>
  <div class="wrap page">
    <h1>Commander</h1>
    <p v-if="leaving" class="lead" role="status">Ouverture de la page de paiement…</p>
    <form v-else class="cols" @submit.prevent="pay">
      <div class="parts">
        <p v-if="!auth.user" class="note">Vous avez un compte ? <RouterLink :to="{ name: 'login', query: { suite: '/commander' } }">Connectez-vous</RouterLink> pour remplir vos coordonnées. Le compte n'est pas obligatoire.</p>
        <fieldset><legend>Vos coordonnées</legend><div class="grid2">
          <label class="field wide"><span>Nom complet</span><input v-model="f.fullName" required maxlength="160" autocomplete="name" /></label>
          <label class="field"><span>E-mail</span><input v-model="f.email" type="email" required maxlength="200" autocomplete="email" /></label>
          <label class="field"><span>Téléphone</span><input v-model="f.phone" type="tel" required minlength="7" maxlength="40" autocomplete="tel" /></label>
        </div></fieldset>
        <fieldset><legend>Livraison</legend>
          <label v-for="z in shop.zones" :key="z.id" class="zone" :class="{ on: f.zoneId === z.id }"><input v-model="f.zoneId" type="radio" name="zone" :value="z.id" required /><span><b>{{ z.name }}</b><br /><span class="muted small">{{ z.delay }}<template v-if="z.freeFromCents">, offert dès {{ money(z.freeFromCents) }}</template></span></span><b class="num">{{ z.feeCents ? money(z.feeCents) : 'Gratuit' }}</b></label>
        </fieldset>
        <fieldset v-if="zone && !zone.pickup"><legend>Adresse</legend>
          <div v-if="addresses.length" class="row saved"><button v-for="a in addresses" :key="a.id" type="button" class="btn line sm" @click="use(a)">{{ a.label }}</button></div>
          <div class="grid2">
            <label class="field wide"><span>Adresse et repère</span><input v-model="f.addressLine" required maxlength="300" autocomplete="street-address" placeholder="Avenue, numéro, quartier, commune, point de repère" /></label>
            <label class="field"><span>Ville</span><input v-model="f.city" required maxlength="120" autocomplete="address-level2" /></label>
            <label class="field"><span>Pays</span><input v-model="f.country" required maxlength="120" autocomplete="country-name" /></label>
          </div></fieldset>
        <label class="field"><span>Note pour la commande (facultatif)</span><textarea v-model="f.note" maxlength="600" /></label>
      </div>
      <aside>
        <h2>Récapitulatif</h2>
        <ul><li v-for="i in cart.items" :key="i.id"><span>{{ i.quantity }} × {{ i.name }}</span><span class="num">{{ money(i.quantity * i.priceCents) }}</span></li></ul>
        <div class="promo"><label class="field"><span>Code promo</span><input v-model="code" maxlength="30" @keydown.enter.prevent="apply" /></label><button type="button" class="btn line sm" @click="apply">Appliquer</button></div>
        <p v-if="quote?.promoMessage" class="small bad" role="alert">{{ quote.promoMessage }}</p>
        <p v-else-if="quote?.promoCode" class="small good">Code {{ quote.promoCode }} appliqué.</p>
        <dl v-if="quote" class="totals"><div><dt>Sous-total</dt><dd>{{ money(quote.subtotalCents) }}</dd></div><div v-if="quote.discountCents"><dt>Remise</dt><dd>− {{ money(quote.discountCents) }}</dd></div>
          <div><dt>Livraison</dt><dd>{{ zone ? (quote.shippingCents ? money(quote.shippingCents) : 'Gratuite') : 'À choisir' }}</dd></div><div class="sum"><dt>Total</dt><dd>{{ money(quote.totalCents) }}</dd></div></dl>
        <label class="check small"><input v-model="f.acceptTerms" type="checkbox" required /><span>J'accepte les <RouterLink to="/informations/cgv" target="_blank">conditions de vente</RouterLink> et la <RouterLink to="/informations/confidentialite" target="_blank">politique de confidentialité</RouterLink>.</span></label>
        <p v-if="error" class="note bad" role="alert">{{ error }} <RouterLink to="/panier">Modifier le panier</RouterLink></p>
        <p v-if="!shop.paymentsReady" class="note">Le paiement en ligne n'est pas encore activé.</p>
        <button class="btn full" :disabled="busy || !quote || !shop.paymentsReady">{{ busy ? 'Un instant…' : zone && quote ? `Payer ${money(quote.totalCents)}` : 'Payer' }}</button>
        <p class="small muted">Le paiement se fait sur la page sécurisée de Stripe. Fumira ne voit jamais votre numéro de carte.</p>
      </aside>
    </form>
  </div>
</template>

<style scoped>
.cols { display: grid; grid-template-columns: 1fr 390px; gap: clamp(28px, 5vw, 76px); margin-top: 28px; align-items: start; } .parts > * + * { margin-top: 38px; }
legend { font-family: var(--titre); font-size: 1.5rem; padding: 0; margin-bottom: 16px; } .saved { margin-bottom: 18px; }
.zone { display: grid; grid-template-columns: auto 1fr auto; gap: 14px; padding: 15px 16px; border: 1px solid #a9b5a6; margin-top: -1px; cursor: pointer; } .zone.on { background: #f0f5e4; border-color: var(--feuille); position: relative; }
aside { background: var(--creme); padding: 26px; } aside > * + * { margin-top: 18px; } aside h2 { font-size: 1.5rem; } aside ul { list-style: none; padding: 0; margin-bottom: 0; } li { display: flex; justify-content: space-between; gap: 16px; padding: 7px 0; } aside p:last-child { margin-bottom: 0; } aside .muted { color: #43594c; }
.promo { display: flex; gap: 10px; align-items: end; } .promo label { flex: 1; } .promo .btn { min-height: 48px; } .bad { color: var(--rouge); } .good { color: #38520f; font-weight: 700; }
@media (max-width: 940px) { .cols { grid-template-columns: 1fr; } }
</style>
