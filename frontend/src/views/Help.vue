<script setup>
import { money } from '../lib/format'
import { useShop } from '../lib/stores'
const shop = useShop()
const QA = [
  ['Comment payer ?', 'Par carte bancaire, sur la page sécurisée de Stripe. Votre numéro de carte ne passe jamais par notre site.'],
  ['Faut-il créer un compte ?', "Non. Avec un compte, vous retrouvez vos commandes, vos adresses et vos favoris."],
  ["J'ai quitté la page de paiement. Que faire ?", 'Ouvrez la page de votre commande : le bouton « Payer » y reste disponible environ 40 minutes. Ensuite, la commande est annulée et rien n’est débité.'],
  ['Comment suivre ma commande ?', "Avec le lien reçu par e-mail, ou depuis « Suivre une commande » avec votre numéro et votre e-mail."],
  ['Puis-je annuler ?', "Une commande non payée s'annule depuis sa page. Après le paiement, contactez-nous avant l'expédition."],
  ...(!shop.rx ? [] : [['Comment acheter un produit sur ordonnance ?', "Envoyez votre ordonnance depuis la fiche du produit. Un pharmacien la contrôle, puis vous contacte. Le règlement se fait au retrait, pas en ligne."]]),
]
</script>
<template><div class="wrap page narrow stack"><h1>Livraison et aide</h1>
  <div class="scroll"><table><thead><tr><th>Zone</th><th>Délai</th><th class="num">Tarif</th></tr></thead><tbody><tr v-for="z in shop.zones" :key="z.id"><td>{{ z.name }}</td><td>{{ z.delay }}</td><td class="num">{{ z.feeCents ? money(z.feeCents) : 'Gratuit' }}<span v-if="z.freeFromCents" class="small muted"><br />offert dès {{ money(z.freeFromCents) }}</span></td></tr></tbody></table></div>
  <h2>Questions fréquentes</h2><details v-for="q in QA" :key="q[0]"><summary>{{ q[0] }}</summary><p>{{ q[1] }}</p></details>
  <p>Vous ne trouvez pas la réponse ? <RouterLink to="/contact">Écrivez-nous</RouterLink>.</p></div></template>
<style scoped>h2 { padding-top: 26px; } details { border-bottom: 1px solid var(--ligne); margin: 0 !important; } summary { padding: 17px 0; font-weight: 700; cursor: pointer; }</style>
