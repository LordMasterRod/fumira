<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../lib/api'
import { money } from '../lib/format'
import { useToasts } from '../lib/stores'
const route = useRoute(), router = useRouter(), toasts = useToasts(), o = ref(null), busy = ref(false), url = '/orders/' + encodeURIComponent(route.params.token)
api.get(url).then((r) => (o.value = r)).catch(toasts.error)
async function pay() { busy.value = true; try { await api.post(url + '/demo-pay'); router.replace(`/commande/${route.params.token}?retour=paiement`) } catch (e) { toasts.error(e); busy.value = false } }
</script>
<template><div class="wrap page narrow stack"><h1>Paiement de démonstration</h1><p class="note">Cette page remplace Stripe pendant les essais. Aucun argent n'est débité.</p>
  <template v-if="o"><p class="lead">Commande {{ o.number }}, {{ money(o.totalCents, o.currency) }}</p><div class="row"><button class="btn" :disabled="busy" @click="pay">Simuler le paiement</button><RouterLink :to="'/commande/' + route.params.token">Revenir sans payer</RouterLink></div></template></div></template>
