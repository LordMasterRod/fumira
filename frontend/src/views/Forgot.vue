<script setup>
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../lib/api'
const route = useRoute(), token = computed(() => route.query.jeton), value = ref(''), error = ref(''), done = ref(false), busy = ref(false)
async function go() { busy.value = true; error.value = ''; try { token.value ? await api.post('/auth/reset', { token: token.value, password: value.value }) : await api.post('/auth/forgot', { email: value.value }); done.value = true } catch (e) { error.value = e.message } busy.value = false }
</script>
<template><div class="wrap page narrow stack"><h1>{{ token ? 'Choisir un nouveau mot de passe' : 'Mot de passe oublié' }}</h1>
  <div v-if="done" class="note good"><p v-if="token">Mot de passe enregistré. <RouterLink to="/connexion">Se connecter</RouterLink></p><p v-else>Si un compte existe avec cet e-mail, vous allez recevoir un lien valable une heure.</p></div>
  <form v-else class="stack" @submit.prevent="go"><label class="field"><span>{{ token ? 'Nouveau mot de passe' : 'E-mail de votre compte' }}</span><input v-model="value" :type="token ? 'password' : 'email'" required :minlength="token ? 8 : undefined" maxlength="200" :autocomplete="token ? 'new-password' : 'email'" /></label>
    <p v-if="error" class="note bad" role="alert">{{ error }}</p><button class="btn" :disabled="busy">{{ token ? 'Enregistrer' : 'Recevoir le lien' }}</button></form></div></template>
