<script setup>
import { reactive, ref } from 'vue'
import { api } from '../lib/api'
import { useShop } from '../lib/stores'
const shop = useShop(), f = reactive({ name: '', email: '', subject: '', body: '' }), error = ref(''), done = ref(false), busy = ref(false)
async function send() { busy.value = true; error.value = ''; try { await api.post('/contact', f); done.value = true } catch (e) { error.value = e.message } busy.value = false }
</script>
<template><div class="wrap page"><div class="cols"><div class="stack"><h1>Contact</h1><p class="lead">Une question sur un produit ou une commande ? Écrivez-nous.</p>
  <dl><template v-for="[l, k] in [['Téléphone', 'phone'], ['WhatsApp', 'whatsapp'], ['E-mail', 'email'], ['Adresse', 'address'], ['Horaires', 'hours']]" :key="k"><div v-if="shop.settings[k]"><dt>{{ l }}</dt><dd>{{ shop.settings[k] }}</dd></div></template></dl></div>
  <p v-if="done" class="note good end">Message envoyé. Nous vous répondrons par e-mail.</p>
  <form v-else class="stack" @submit.prevent="send"><div class="grid2"><label class="field"><span>Nom</span><input v-model="f.name" required maxlength="120" autocomplete="name" /></label><label class="field"><span>E-mail</span><input v-model="f.email" type="email" required autocomplete="email" /></label></div><label class="field"><span>Sujet</span><input v-model="f.subject" required maxlength="160" /></label><label class="field"><span>Message</span><textarea v-model="f.body" required maxlength="4000" rows="7" /></label><p v-if="error" class="note bad" role="alert">{{ error }}</p><button class="btn" :disabled="busy">Envoyer le message</button></form></div></div></template>
<style scoped>.cols { display: grid; grid-template-columns: 1fr 1.3fr; gap: 40px 80px; } dl div { padding: 10px 0; } dt { font-weight: 700; } dd { margin: 0; } .end { align-self: start; } @media (max-width: 800px) { .cols { grid-template-columns: 1fr; } }</style>
