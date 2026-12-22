<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import MoneyInput from '../../components/MoneyInput.vue'
import ProductVisual from '../../components/ProductVisual.vue'
import { api } from '../../lib/api'
import { useShop, useToasts } from '../../lib/stores'
const route = useRoute(), router = useRouter(), toasts = useToasts(), shop = useShop(), isNew = route.params.id === 'nouveau', base = '/admin/products/' + route.params.id
const cats = ref([]), images = ref([]), busy = ref(false), error = ref(''), slug = ref('')
const f = ref(isNew ? { categoryId: null, name: '', sku: '', shortDescription: '', description: '', composition: '', usageAdvice: '', warnings: '', format: '', priceCents: null, compareAtCents: null, stock: 0, lowStockThreshold: 5, prescriptionRequired: false, active: true, featured: false, pack: 'sachet', motif: 'feuille', tint: 'foret' } : null)
api.get('/admin/categories').then((r) => (cats.value = r)).catch(toasts.error)
if (!isNew) api.get(base).then((r) => { f.value = r.product; images.value = r.images; slug.value = r.product.slug }).catch((e) => (error.value = e.message))
const PACKS = { sachet: 'Sachet', boite: 'Boîte haute', pot: 'Pot', flacon: 'Flacon', pilulier: 'Pilulier', savon: 'Savon', carton: 'Boîte plate' }
const MOTIFS = { feuille: 'Feuilles', fleur: 'Fleur', racine: 'Racine', brin: 'Brins', epi: 'Épi', baie: 'Baies', agrume: 'Agrume', goutte: 'Goutte' }
const TINTS = { foret: 'Vert forêt', feuille: 'Vert feuille', or: 'Or', hibiscus: 'Hibiscus', terre: 'Terre', creme: 'Crème', eau: 'Bleu-vert', encre: 'Encre' }
const preview = computed(() => ({ ...f.value, name: f.value.name || 'Nom du produit', imageId: images.value[0] }))
async function save() {
  busy.value = true; error.value = ''
  try { if (isNew) { const r = await api.post('/admin/products', f.value); toasts.push('Produit créé. Vous pouvez ajouter des photos.'); router.replace('/admin/produits/' + r.id) } else { await api.put(base, f.value); toasts.push('Produit enregistré.') } } catch (e) { error.value = e.message }
  busy.value = false
}
async function img(fn) { busy.value = true; try { images.value = await fn() } catch (e) { toasts.error(e) } busy.value = false }
const upload = (ev) => { const file = ev.target.files[0]; ev.target.value = ''; if (!file) return; const d = new FormData(); d.append('file', file); img(() => api.post(base + '/images', d)) }
async function del() { if (!confirm(`Supprimer « ${f.value.name} » ?`)) return; try { const r = await api.del(base); toasts.push(r.hidden ? 'Produit déjà vendu : il est masqué, l’historique est conservé.' : 'Produit supprimé.'); router.push('/admin/produits') } catch (e) { toasts.error(e) } }
</script>
<template><p><RouterLink to="/admin/produits">Tous les produits</RouterLink></p><p v-if="error" class="note bad" role="alert">{{ error }}</p>
  <form v-if="f" @submit.prevent="save"><div class="row between"><h1>{{ isNew ? 'Nouveau produit' : f.name }}</h1><div class="row"><RouterLink v-if="slug && f.active" :to="'/produit/' + slug">Voir la fiche</RouterLink><button class="btn" :disabled="busy">Enregistrer</button></div></div>
    <div class="cols"><div class="stack">
      <div class="grid2"><label class="field wide"><span>Nom</span><input v-model="f.name" required maxlength="160" /></label><label class="field"><span>Rayon</span><select v-model="f.categoryId" required><option v-for="c in cats" :key="c.id" :value="c.id">{{ c.name }}</option></select></label><label class="field"><span>Référence</span><input v-model="f.sku" required maxlength="60" /></label>
        <label class="field"><span>Prix</span><MoneyInput v-model="f.priceCents" required /></label><label class="field"><span>Ancien prix (facultatif)</span><MoneyInput v-model="f.compareAtCents" /><small>Affiché barré s'il est plus élevé que le prix.</small></label>
        <label class="field"><span>Format</span><input v-model="f.format" maxlength="80" placeholder="100 g, 20 sachets…" /></label><label v-if="isNew" class="field"><span>Stock de départ</span><input v-model.number="f.stock" type="number" min="0" required /></label><label class="field"><span>Alerte de stock bas à partir de</span><input v-model.number="f.lowStockThreshold" type="number" min="0" required /></label></div>
      <label class="field"><span>Résumé</span><textarea v-model="f.shortDescription" maxlength="300" rows="2" /></label><label class="field"><span>Description</span><textarea v-model="f.description" rows="5" /></label><label class="field"><span>Composition</span><textarea v-model="f.composition" rows="2" /></label><label class="field"><span>Conseils d'utilisation</span><textarea v-model="f.usageAdvice" rows="2" /></label><label class="field"><span>Précautions</span><textarea v-model="f.warnings" rows="2" /></label>
      <p class="note small">Évitez les promesses de guérison (« soigne », « guérit »). Elles peuvent être illégales et faire fermer votre compte Stripe.</p>
    </div><div class="stack side"><div class="stage"><ProductVisual :product="preview" /></div>
      <template v-if="!isNew"><label class="btn line sm full">Ajouter une photo<input class="vh" type="file" accept="image/jpeg,image/png,image/webp" @change="upload" /></label><ul v-if="images.length"><li v-for="(i, k) in images" :key="i"><img :src="'/api/media/' + i" alt="" /><span v-if="!k" class="small">Principale</span><button v-else type="button" class="link small" @click="img(() => api.post(`${base}/images/${i}/main`))">Mettre en premier</button><button type="button" class="link small red" @click="img(() => api.del(`${base}/images/${i}`))">Supprimer</button></li></ul></template>
      <p v-if="!images.length" class="small muted">Sans photo, la boutique affiche ce dessin.</p>
      <template v-if="!images.length"><label class="field"><span>Emballage</span><select v-model="f.pack"><option v-for="(l, k) in PACKS" :key="k" :value="k">{{ l }}</option></select></label><label class="field"><span>Motif</span><select v-model="f.motif"><option v-for="(l, k) in MOTIFS" :key="k" :value="k">{{ l }}</option></select></label><label class="field"><span>Couleur</span><select v-model="f.tint"><option v-for="(l, k) in TINTS" :key="k" :value="k">{{ l }}</option></select></label></template>
      <label class="check"><input v-model="f.active" type="checkbox" />Visible dans la boutique</label><label class="check"><input v-model="f.featured" type="checkbox" />Mettre en avant sur l'accueil</label><label v-if="shop.rx || f.prescriptionRequired" class="check"><input v-model="f.prescriptionRequired" type="checkbox" /><span>Sur ordonnance<br /><span class="small muted">Non payable en ligne : le client envoie son ordonnance.</span></span></label>
      <button v-if="!isNew" type="button" class="link red" @click="del">Supprimer ce produit</button></div></div></form></template>
<style scoped>.cols { display: grid; grid-template-columns: 1fr 280px; gap: 52px; margin-top: 26px; align-items: start; } .stage { height: 270px; background: var(--creme); border-bottom: 4px solid var(--or); padding: 24px 40px 0; } ul { list-style: none; padding: 0; } li { display: flex; gap: 12px; align-items: center; padding: 8px 0; border-bottom: 1px solid var(--ligne); } li img { width: 48px; height: 48px; object-fit: contain; } @media (max-width: 1000px) { .cols { grid-template-columns: 1fr; } }</style>
