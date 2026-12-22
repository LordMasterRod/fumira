<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useShop } from '../lib/stores'
// Modèles à faire relire par un juriste avant l'ouverture de la boutique.
const shop = useShop(), route = useRoute()
const v = (k) => shop.settings[k] || '[à compléter]'
const DOCS = computed(() => ({
  cgv: ['Conditions générales de vente', [
    ['Vendeur', `${v('legal_name')}, RCCM ${v('legal_rccm')}, ${v('address')}. Contact : ${v('email')}, ${v('phone')}.`],
    ['Produits', "Les fiches décrivent la composition, l'usage et les précautions de chaque produit. Ces produits ne sont pas des médicaments et ne remplacent pas l'avis d'un professionnel de santé." + (shop.rx ? ' Les produits sur ordonnance font exception : ils ne sont pas payables en ligne.' : '')],
    ['Prix', `Les prix sont affichés en ${shop.currency}, hors frais de livraison. Le total complet est affiché avant le paiement.`],
    ['Commande et paiement', "La commande est enregistrée à la validation du formulaire et confirmée à la réception du paiement par carte, traité par Stripe. Sans paiement sous 40 minutes environ, elle est annulée."],
    ['Livraison', 'Les zones, délais et tarifs figurent sur la page « Livraison et aide ». Les délais courent à partir de la confirmation du paiement.'],
    ['Droit applicable', '[À compléter avec un juriste : droit applicable et juridiction compétente.]'],
  ]],
  retours: ['Retours et remboursements', [
    ['Produit abîmé, manquant ou erroné', 'Contactez-nous dès la réception avec votre numéro de commande et une photo. Nous remplaçons le produit ou nous le remboursons.'],
    ['Produits non repris', "Pour des raisons d'hygiène et de sécurité, les produits alimentaires, les compléments et les cosmétiques ouverts ne sont pas repris. Les produits agricoles frais ne sont pas repris non plus, sauf s'ils arrivent abîmés."],
    ['Délai de retour', '[À compléter : délai de retour des produits non ouverts et prise en charge des frais.]'],
    ['Remboursement', "Il est fait sur la carte utilisée pour l'achat. Le délai d'affichage dépend de votre banque."],
  ]],
  confidentialite: ['Politique de confidentialité', [
    ['Données collectées', 'Nom, e-mail, téléphone, adresse, contenu des commandes et messages envoyés.' + (shop.rx ? ' Si vous envoyez une ordonnance, nous conservons aussi ce document.' : '')],
    ['Utilisation', "Ces données servent à préparer et livrer vos commandes, à vous répondre et à respecter nos obligations légales. Elles ne sont pas vendues."],
    ...(!shop.rx ? [] : [['Ordonnances', "Elles sont accessibles au pharmacien et à l'administrateur uniquement. Chaque consultation est enregistrée. [À compléter : durée de conservation.]"]]),
    ['Prestataires', "Stripe traite les paiements. Render héberge le site et la base de données. Brevo envoie les e-mails."],
    ['Cookies', "Un cookie garde votre session ouverte. Votre panier est enregistré dans votre navigateur. Le site n'utilise pas de cookie publicitaire."],
    ['Vos droits', `Pour consulter, corriger ou supprimer vos données, écrivez à ${v('email')}.`],
  ]],
  mentions: ['Mentions légales', [
    ['Éditeur', `${v('legal_name')}, ${v('address')}.`],
    ['Immatriculation', `RCCM ${v('legal_rccm')}. Identification nationale ${v('legal_id_nat')}. Numéro impôt ${v('legal_tax')}.`],
    ['Autorisations', v('legal_authorization')],
    ['Contact', `${v('email')}, ${v('phone')}.`],
    ['Hébergement', 'Render Services, Inc., San Francisco, États-Unis.'],
  ]],
}))
const doc = computed(() => DOCS.value[route.params.doc] || DOCS.value.mentions)
</script>
<template><div class="wrap page narrow"><h1>{{ doc[0] }}</h1><section v-for="s in doc[1]" :key="s[0]"><h2>{{ s[0] }}</h2><p>{{ s[1] }}</p></section></div></template>
<style scoped>section { margin-top: 30px; } h2 { font-size: 1.35rem; margin-bottom: 8px; }</style>
