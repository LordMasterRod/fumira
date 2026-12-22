<script setup>
import { computed, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import Tag from '../components/Tag.vue'
import { api } from '../lib/api'
import { date, dateTime, money } from '../lib/format'
import { useToasts } from '../lib/stores'
const route = useRoute(), toasts = useToasts(), url = '/orders/' + encodeURIComponent(route.params.token)
const o = ref(null), error = ref(''), busy = ref(false), checking = ref(route.query.retour === 'paiement'), print = () => window.print()
const pending = computed(() => o.value?.status === 'EN_ATTENTE_PAIEMENT')
let alive = true
onUnmounted(() => (alive = false))
async function load() {
  try {
    o.value = await api.get(url)
    // Au retour de Stripe : on vérifie le paiement jusqu'à confirmation, 20 secondes au plus.
    for (let i = 0; checking.value && pending.value && i < 8 && alive; i++) { o.value = await api.post(url + '/sync'); if (pending.value) await new Promise((r) => setTimeout(r, 2500)) }
  } catch (e) { if (!o.value) error.value = e.message }
  checking.value = false
}
load()
async function pay() { busy.value = true; try { window.location.assign((await api.post(url + '/pay')).payUrl) } catch (e) { toasts.error(e); busy.value = false; load() } }
async function cancel() {
  if (!confirm('Annuler cette commande ?')) return
  busy.value = true
  try { o.value = await api.post(url + '/cancel'); toasts.push('Commande annulée.') } catch (e) { toasts.error(e); load() }
  busy.value = false
}
</script>
<template>
  <div v-if="error" class="wrap page narrow"><h1>Commande introuvable</h1><p class="lead">Vérifiez le lien, ou retrouvez votre commande avec son numéro.</p><RouterLink to="/suivi" class="btn">Suivre une commande</RouterLink></div>
  <p v-else-if="!o" class="wrap page muted">Chargement…</p>
  <div v-else class="wrap page">
    <div class="row between"><h1>{{ route.query.retour === 'paiement' && o.paidAt ? 'Merci, votre commande est payée' : 'Commande ' + o.number }}</h1><Tag :status="o.status" /></div>
    <p class="muted">Commande {{ o.number }} passée le {{ date(o.createdAt) }}</p>
    <div v-if="pending" class="note act noprint">
      <p v-if="checking" role="status"><b>Vérification du paiement…</b> Ne fermez pas cette page.</p>
      <template v-else><p><b>Cette commande n'est pas encore payée.</b> Vos articles sont réservés pendant environ 40 minutes.</p>
        <div class="row"><button class="btn" :disabled="busy" @click="pay">Payer {{ money(o.totalCents, o.currency) }}</button><button class="link" :disabled="busy" @click="cancel">Annuler la commande</button></div></template>
    </div>
    <div class="cols">
      <div>
        <div class="scroll"><table><thead><tr><th>Article</th><th class="num">Quantité</th><th class="num">Prix</th></tr></thead>
          <tbody><tr v-for="i in o.items" :key="i.id"><td>{{ i.name }} <span class="muted small">{{ i.format }}</span></td><td class="num">{{ i.quantity }}</td><td class="num">{{ money(i.unitPriceCents * i.quantity, o.currency) }}</td></tr></tbody></table></div>
        <dl class="totals"><div><dt>Sous-total</dt><dd>{{ money(o.subtotalCents, o.currency) }}</dd></div><div v-if="o.discountCents"><dt>Remise {{ o.promoCode }}</dt><dd>− {{ money(o.discountCents, o.currency) }}</dd></div><div><dt>{{ o.zoneName }}</dt><dd>{{ o.shippingCents ? money(o.shippingCents, o.currency) : 'Gratuit' }}</dd></div>
          <div class="sum"><dt>Total</dt><dd>{{ money(o.totalCents, o.currency) }}</dd></div><div v-if="o.refundedCents"><dt>Remboursé</dt><dd>{{ money(o.refundedCents, o.currency) }}</dd></div></dl>
      </div>
      <div class="stack">
        <h2>Suivi</h2>
        <ol><li v-for="e in o.events" :key="e.id">{{ e.message }}<br /><span class="muted small">{{ dateTime(e.createdAt) }}</span></li></ol>
        <h2>Livraison</h2>
        <p>{{ o.fullName }}<br />{{ o.phone }}<template v-if="o.addressLine"><br />{{ o.addressLine }}<br />{{ o.city }}, {{ o.country }}</template><br /><span class="muted">{{ o.zoneName }}</span></p>
        <button class="btn line sm noprint" @click="print">Imprimer</button>
      </div>
    </div>
  </div>
</template>
<style scoped>
.act { margin: 24px 0; } .cols { display: grid; grid-template-columns: 1.5fr 1fr; gap: clamp(32px, 5vw, 76px); margin-top: 30px; } h2 { font-size: 1.4rem; } .totals { margin-top: 14px; }
ol { list-style: none; padding: 0; } li { padding: 0 0 16px 20px; border-left: 2px solid var(--or); position: relative; } li::before { content: ''; position: absolute; left: -6px; top: 8px; width: 10px; height: 10px; background: var(--or); border-radius: 0 5px 0 5px; } li:last-child { border-color: transparent; }
@media (max-width: 860px) { .cols { grid-template-columns: 1fr; } }
</style>
