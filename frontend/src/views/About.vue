<script setup>
import { useShop } from '../lib/stores'
const shop = useShop()
</script>
<template><div class="wrap page"><div class="cols"><img src="/brand/mark.png" alt="" width="216" height="226" /><div class="stack">
  <h1>Des thés, des soins et des produits de la terre</h1>
  <p class="lead">Fumira nature SARL vend en ligne des thés et tisanes, des produits cosmétiques, des compléments alimentaires et des produits agricoles.</p>
  <h2>Des fiches claires</h2><p>Chaque fiche indique la composition, le mode d'emploi et les précautions. Nous ne promettons pas de guérison : nos produits ne sont pas des médicaments.</p>
  <h2>Un avis de professionnel quand il le faut</h2><p>Si vous êtes enceinte, suivez un traitement ou achetez pour un enfant, demandez conseil à un pharmacien ou à un médecin avant d'utiliser un produit.</p>
  <h2>Une question ?</h2><p><RouterLink to="/contact">Écrivez-nous</RouterLink><template v-if="shop.settings.phone"> ou appelez le {{ shop.settings.phone }}</template>.</p>
</div></div></div></template>
<style scoped>.cols { display: grid; grid-template-columns: 250px 1fr; gap: clamp(28px, 6vw, 96px); } .stack { max-width: 66ch; } h2 { font-size: 1.5rem; padding-top: 14px; } @media (max-width: 760px) { .cols { grid-template-columns: 1fr; } img { width: 110px; height: auto; } }</style>
