<script setup>
import { reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import Qty from '../components/Qty.vue'
import { api } from '../lib/api'
import { useAuth } from '../lib/stores'
const route = useRoute(), auth = useAuth(), p = ref(null), missing = ref(false), file = ref(null), error = ref(''), busy = ref(false), done = ref(false)
const f = reactive({ quantity: 1, fullName: '', email: '', phone: '', note: '' })
api.get('/products/' + encodeURIComponent(route.params.slug)).then((r) => { p.value = r.card; missing.value = !r.card.prescriptionRequired }).catch(() => (missing.value = true))
auth.init().then(() => { if (auth.user) Object.assign(f, { fullName: `${auth.user.firstName} ${auth.user.lastName}`, email: auth.user.email, phone: auth.user.phone || '' }) })
async function send() {
  if (file.value?.size > 5 * 1024 * 1024) { error.value = 'Le fichier dépasse 5 Mo.'; return }
  busy.value = true; error.value = ''
  const d = new FormData(); d.append('productId', p.value.id); d.append('file', file.value); Object.entries(f).forEach(([k, v]) => d.append(k, v))
  try { await api.post('/prescriptions', d); done.value = true } catch (e) { error.value = e.message }
  busy.value = false
}
</script>
<template><div class="wrap page narrow stack">
  <template v-if="missing"><h1>Produit introuvable</h1><p class="lead">Ce produit n'est pas disponible sur ordonnance.</p><RouterLink to="/boutique" class="btn">Voir la boutique</RouterLink></template>
  <template v-else-if="done"><h1>Ordonnance envoyée</h1><p class="lead">Un pharmacien la contrôle et vous répond par e-mail ou par téléphone. Vous réglerez au moment du retrait.</p><RouterLink to="/boutique" class="btn">Revenir à la boutique</RouterLink></template>
  <template v-else-if="p"><h1>Envoyer une ordonnance</h1><p class="lead">Pour « {{ p.name }} ». Seul le personnel autorisé peut ouvrir votre document.</p>
    <form class="stack" @submit.prevent="send">
      <label class="field"><span>Photo ou PDF de l'ordonnance</span><input type="file" required accept="image/jpeg,image/png,image/webp,application/pdf" @change="file = $event.target.files[0]" /><small>Lisible en entier, 5 Mo au maximum.</small></label>
      <div class="field"><span>Quantité</span><Qty v-model="f.quantity" :max="20" /></div>
      <div class="grid2"><label class="field wide"><span>Nom complet</span><input v-model="f.fullName" required maxlength="160" autocomplete="name" /></label><label class="field"><span>E-mail</span><input v-model="f.email" type="email" required autocomplete="email" /></label><label class="field"><span>Téléphone</span><input v-model="f.phone" type="tel" required maxlength="40" autocomplete="tel" /></label></div>
      <label class="field"><span>Précision (facultatif)</span><textarea v-model="f.note" maxlength="600" /></label>
      <p v-if="error" class="note bad" role="alert">{{ error }}</p><button class="btn" :disabled="busy">{{ busy ? 'Envoi…' : 'Envoyer mon ordonnance' }}</button>
    </form></template>
</div></template>
