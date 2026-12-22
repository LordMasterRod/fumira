<script setup>
import { computed, inject, ref } from 'vue'
import { useRoute } from 'vue-router'
import MoneyInput from '../../components/MoneyInput.vue'
import Tag from '../../components/Tag.vue'
import { api } from '../../lib/api'
import { dateTime, money } from '../../lib/format'
import { useAuth, useToasts } from '../../lib/stores'
const auth = useAuth(), toasts = useToasts(), url = '/admin/orders/' + useRoute().params.id, refreshCounts = inject('refreshCounts')
const d = ref(null), error = ref(''), busy = ref(false), tracking = ref(''), note = ref(''), amount = ref(0), restock = ref(true), refunding = ref(false)
const o = computed(() => d.value.order)
const STEP = { PAYEE: ['EN_PREPARATION', 'Commencer la préparation'], EN_PREPARATION: ['EXPEDIEE', 'Marquer comme remise à la livraison'], EXPEDIEE: ['LIVREE', 'Marquer comme livrée'] }
const left = computed(() => o.value.totalCents - o.value.refundedCents)
const set = (r) => { d.value = r; tracking.value = r.order.tracking; amount.value = r.order.totalCents - r.order.refundedCents }
api.get(url).then(set).catch((e) => (error.value = e.message))
async function run(path, body, ok) { busy.value = true; try { set(await api.post(url + path, body)); toasts.push(ok); refreshCounts(); return true } catch (e) { toasts.error(e) } finally { busy.value = false } }
const advance = () => run('/advance', { status: STEP[o.value.status][0], tracking: tracking.value }, 'Statut mis à jour.')
const cancel = () => confirm('Annuler cette commande et remettre les articles en stock ?') && run('/cancel', undefined, 'Commande annulée.')
async function refund() { if (confirm(`Rembourser ${money(amount.value, o.value.currency)} au client ? Cette opération est définitive.`) && (await run('/refund', { amountCents: amount.value, restock: restock.value }, 'Remboursement envoyé.'))) refunding.value = false }
async function addNote() { if (await run('/note', { message: note.value }, 'Note ajoutée.')) note.value = '' }
</script>
<template><p><RouterLink to="/admin/commandes">Toutes les commandes</RouterLink></p><p v-if="error" class="note bad">{{ error }}</p>
  <template v-if="d"><div class="row between"><h1>{{ o.number }}</h1><Tag :status="o.status" /></div><p class="muted">Créée le {{ dateTime(o.createdAt) }}<template v-if="o.paidAt">, payée le {{ dateTime(o.paidAt) }}</template></p>
    <div v-if="STEP[o.status]" class="note row next"><label v-if="o.status === 'EN_PREPARATION'" class="field grow"><span>Livreur ou numéro de suivi (facultatif)</span><input v-model="tracking" maxlength="200" /></label><button class="btn" :disabled="busy" @click="advance">{{ STEP[o.status][1] }}</button></div>
    <div class="cols"><div class="stack">
      <table><thead><tr><th>Article</th><th>Référence</th><th class="num">Qté</th><th class="num">Total</th></tr></thead><tbody><tr v-for="i in d.items" :key="i.id"><td>{{ i.name }} <span class="muted small">{{ i.format }}</span></td><td>{{ i.sku }}</td><td class="num"><b>{{ i.quantity }}</b></td><td class="num">{{ money(i.quantity * i.unitPriceCents, o.currency) }}</td></tr></tbody></table>
      <dl class="totals"><div><dt>Sous-total</dt><dd>{{ money(o.subtotalCents, o.currency) }}</dd></div><div v-if="o.discountCents"><dt>Remise {{ o.promoCode }}</dt><dd>− {{ money(o.discountCents, o.currency) }}</dd></div><div><dt>{{ o.zoneName }}</dt><dd>{{ money(o.shippingCents, o.currency) }}</dd></div><div class="sum"><dt>Total</dt><dd>{{ money(o.totalCents, o.currency) }}</dd></div><div v-if="o.refundedCents"><dt>Remboursé</dt><dd>{{ money(o.refundedCents, o.currency) }}</dd></div></dl>
      <h2>Historique</h2><ul><li v-for="e in d.events" :key="e.id" :class="{ int: e.internal }">{{ e.message }}<br /><span class="muted small">{{ dateTime(e.createdAt) }}, {{ e.actor }}{{ e.internal ? ', note interne' : '' }}</span></li></ul>
      <form class="stack" @submit.prevent="addNote"><label class="field"><span>Ajouter une note interne</span><textarea v-model="note" required maxlength="1000" rows="2" /></label><button class="btn line sm" :disabled="busy">Ajouter la note</button></form>
    </div><div class="stack side">
      <h2>Client</h2><p>{{ o.fullName }}<br /><a :href="'mailto:' + o.email">{{ o.email }}</a><br /><a :href="'tel:' + o.phone">{{ o.phone }}</a></p>
      <h2>Livraison</h2><p>{{ o.zoneName }}<template v-if="o.addressLine"><br />{{ o.addressLine }}<br />{{ o.city }}, {{ o.country }}</template></p><p v-if="o.note" class="note">« {{ o.note }} »</p>
      <template v-if="o.stripePaymentIntent"><h2>Paiement</h2><p class="small ref">Référence Stripe : {{ o.stripePaymentIntent }}</p></template>
      <button v-if="o.status === 'EN_ATTENTE_PAIEMENT'" class="btn danger sm" :disabled="busy" @click="cancel">Annuler la commande</button>
      <template v-if="o.paidAt && left > 0 && auth.isAdmin"><button v-if="!refunding" class="btn danger sm" @click="refunding = true">Rembourser</button>
        <form v-else class="stack" @submit.prevent="refund"><label class="field"><span>Montant à rembourser</span><MoneyInput v-model="amount" required /><small>Maximum : {{ money(left, o.currency) }}</small></label><label class="check"><input v-model="restock" type="checkbox" />Remettre tous les articles en stock</label><div class="row"><button class="btn danger sm" :disabled="busy || !amount">Confirmer</button><button type="button" class="link" @click="refunding = false">Fermer</button></div></form></template>
    </div></div></template></template>
<style scoped>.next { align-items: end; margin: 20px 0; } .grow { flex: 1 1 260px; } .cols { display: grid; grid-template-columns: 1.7fr 1fr; gap: 56px; margin-top: 26px; } ul { list-style: none; padding: 0; } li { padding: 11px 0; border-bottom: 1px solid var(--ligne); } .int { background: var(--creme); padding-inline: 12px; } .ref { overflow-wrap: anywhere; } @media (max-width: 1000px) { .cols { grid-template-columns: 1fr; } }</style>
