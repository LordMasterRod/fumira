<script setup>
import { ref } from 'vue'
import { api } from '../../lib/api'
import { useShop, useToasts } from '../../lib/stores'
const d = ref(null), busy = ref(false), toasts = useToasts(), shop = useShop()
api.get('/admin/settings').then((r) => (d.value = r)).catch(toasts.error)
const A = [['announcement', 'Annonce en haut du site'], ['phone', 'Téléphone'], ['whatsapp', 'WhatsApp, avec l’indicatif du pays'], ['email', 'E-mail de contact'], ['address', 'Adresse'], ['hours', 'Horaires']]
const B = [['legal_name', 'Raison sociale'], ['legal_rccm', 'Numéro RCCM'], ['legal_id_nat', 'Identification nationale'], ['legal_tax', 'Numéro impôt'], ['legal_authorization', 'Autorisations de vente (compléments, cosmétiques)']]
async function save() { busy.value = true; try { await api.put('/admin/settings', d.value.values); await shop.load(); toasts.push('Réglages enregistrés.') } catch (e) { toasts.error(e) } busy.value = false }
</script>
<template><h1>Réglages</h1><form v-if="d" class="cols" @submit.prevent="save"><div class="stack"><h2>Boutique</h2><label v-for="[k, l] in A" :key="k" class="field"><span>{{ l }}</span><input v-model="d.values[k]" maxlength="500" /></label></div>
  <div class="stack"><h2>Informations légales</h2><label v-for="[k, l] in B" :key="k" class="field"><span>{{ l }}</span><input v-model="d.values[k]" maxlength="500" /></label>
    <h2 class="t">Services</h2><dl><div><dt>Stripe</dt><dd><span class="tag" :class="d.stripe ? 'ok' : 'non'">{{ d.stripe ? (d.stripeLive ? 'Mode réel' : 'Mode test') : d.demo ? 'Mode démo' : 'Non configuré' }}</span></dd></div><div><dt>Webhook Stripe</dt><dd><span class="tag" :class="d.webhook ? 'ok' : 'non'">{{ d.webhook ? 'Configuré' : 'Non configuré' }}</span></dd></div><div><dt>E-mails Brevo</dt><dd><span class="tag" :class="d.mail ? 'ok' : 'non'">{{ d.mail ? 'Configuré' : 'Non configuré' }}</span></dd></div></dl>
    <p class="small muted">Les clés se règlent dans Render, jamais ici. Adresse à donner à Stripe pour le webhook :<br /><b class="u">{{ d.webhookUrl }}</b></p></div>
  <label class="check wide"><input v-model="d.values.prescriptions" type="checkbox" true-value="oui" false-value="" /><span><b>Vendre des produits sur ordonnance</b><br /><span class="small muted">Affiche l'espace Ordonnances et le rôle Pharmacien. À laisser décoché si vous ne vendez pas de médicaments.</span></span></label>
  <div class="wide"><button class="btn" :disabled="busy">Enregistrer les réglages</button></div></form></template>
<style scoped>.cols { display: grid; grid-template-columns: 1fr 1fr; gap: 34px 60px; margin-top: 26px; } .wide { grid-column: 1 / -1; } .t { padding-top: 16px; } dl div { display: flex; justify-content: space-between; padding: 9px 0; border-bottom: 1px solid var(--ligne); } dd { margin: 0; } .u { overflow-wrap: anywhere; } @media (max-width: 860px) { .cols { grid-template-columns: 1fr; } }</style>
