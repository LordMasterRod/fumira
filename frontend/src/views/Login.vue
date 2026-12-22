<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '../lib/stores'
const auth = useAuth(), route = useRoute(), router = useRouter(), create = ref(route.query.creer === '1'), error = ref(''), busy = ref(false)
const f = reactive({ firstName: '', lastName: '', email: '', phone: '', password: '' })
function next() {
  const s = route.query.suite // uniquement une page interne
  return typeof s === 'string' && s.startsWith('/') && !s.startsWith('//') ? s : auth.isStaff ? '/admin' : '/compte'
}
async function go() { busy.value = true; error.value = ''; try { create.value ? await auth.register(f) : await auth.login({ email: f.email, password: f.password }); router.replace(next()) } catch (e) { error.value = e.message } busy.value = false }
</script>
<template><div class="wrap page"><div class="box stack"><h1>{{ create ? 'Créer un compte' : 'Connexion' }}</h1>
  <form class="stack" @submit.prevent="go">
    <div v-if="create" class="grid2"><label class="field"><span>Prénom</span><input v-model="f.firstName" required maxlength="80" autocomplete="given-name" /></label><label class="field"><span>Nom</span><input v-model="f.lastName" required maxlength="80" autocomplete="family-name" /></label><label class="field wide"><span>Téléphone (facultatif)</span><input v-model="f.phone" type="tel" maxlength="40" autocomplete="tel" /></label></div>
    <label class="field"><span>E-mail</span><input v-model="f.email" type="email" required autocomplete="email" /></label>
    <label class="field"><span>Mot de passe</span><input v-model="f.password" type="password" required :minlength="create ? 8 : undefined" maxlength="64" :autocomplete="create ? 'new-password' : 'current-password'" /><small v-if="create">8 caractères au minimum.</small></label>
    <p v-if="error" class="note bad" role="alert">{{ error }}</p><button class="btn full" :disabled="busy">{{ create ? 'Créer mon compte' : 'Se connecter' }}</button>
  </form>
  <div class="row between"><button class="link" @click="create = !create; error = ''">{{ create ? "J'ai déjà un compte" : 'Créer un compte' }}</button><RouterLink v-if="!create" to="/mot-de-passe-oublie">Mot de passe oublié</RouterLink></div></div></div></template>
<style scoped>.box { max-width: 480px; }</style>
