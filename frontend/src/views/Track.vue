<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../lib/api'
const f = reactive({ number: '', email: '' }), error = ref(''), busy = ref(false), router = useRouter()
async function go() { busy.value = true; error.value = ''; try { router.push('/commande/' + (await api.post('/orders/track', f)).token) } catch (e) { error.value = e.message } busy.value = false }
</script>
<template><div class="wrap page narrow stack"><h1>Suivre une commande</h1><p class="lead">Le numéro figure dans l'e-mail de confirmation. Il commence par FN.</p>
  <form class="stack" @submit.prevent="go"><label class="field"><span>Numéro de commande</span><input v-model="f.number" required placeholder="FN-2026-1001" /></label><label class="field"><span>E-mail de la commande</span><input v-model="f.email" type="email" required autocomplete="email" /></label>
    <p v-if="error" class="note bad" role="alert">{{ error }}</p><button class="btn" :disabled="busy">Voir ma commande</button></form></div></template>
