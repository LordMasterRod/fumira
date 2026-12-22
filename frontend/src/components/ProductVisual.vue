<script setup>
import { computed } from 'vue'
// Emballage dessiné, utilisé tant qu'aucune photo n'est ajoutée au produit.
const p = defineProps({ product: { type: Object, required: true }, eager: Boolean })
const TINTS = { foret: '#0f4a2d', feuille: '#62872a', or: '#b98a24', hibiscus: '#8e2f3c', terre: '#8f5a35', creme: '#dcc59c', eau: '#2f6b73', encre: '#26322b' }
const c = computed(() => TINTS[p.product.tint] || TINTS.foret)
// étiquette [x, y, largeur, hauteur]
const LABELS = { sachet: [46, 92, 108, 104], boite: [54, 84, 92, 122], pot: [44, 128, 112, 78], flacon: [60, 136, 80, 76], pilulier: [48, 116, 104, 86], savon: [54, 160, 92, 76], carton: [36, 142, 110, 72] }
const pack = computed(() => (LABELS[p.product.pack] ? p.product.pack : 'sachet'))
const box = computed(() => LABELS[pack.value])
const lines = computed(() => {
  const max = Math.floor(box.value[2] / 7.4), out = ['']
  for (const w of p.product.name.replace(/(\d) (mg|g|ml)\b/g, '$1\u00a0$2').split(' ')) {
    const cur = out[out.length - 1]
    if (!cur) out[out.length - 1] = w
    else if ((cur + ' ' + w).length <= max) out[out.length - 1] = cur + ' ' + w
    else out.push(w)
  }
  return out.slice(0, 4)
})
const size = computed(() => Math.min(14, (box.value[3] * 0.56) / (lines.value.length * 1.12), (box.value[2] - 8) / (Math.max(...lines.value.map((l) => l.length)) * 0.56)))
const textTop = computed(() => box.value[1] + box.value[3] - 12 - (lines.value.length - 1) * size.value * 1.12)
const room = computed(() => textTop.value - size.value - box.value[1] - 6)
const art = computed(() => {
  const s = Math.max(0.3, Math.min(1, room.value / 60))
  return `translate(${box.value[0] + box.value[2] / 2} ${box.value[1] + 5 + room.value / 2}) scale(${s})`
})
</script>

<template>
  <img v-if="product.imageId" :src="'/api/media/' + product.imageId" :alt="product.name" class="photo" :loading="eager ? 'eager' : 'lazy'" />
  <svg v-else viewBox="0 0 200 240" preserveAspectRatio="xMidYMax meet" role="img" :aria-label="product.name" class="pack">
    <g v-if="pack === 'sachet'">
      <path d="M38 34h124l6 190q0 14-12 14H44q-12 0-12-14z" :fill="c" />
      <path d="M38 34h124l.7 22H37.3z" fill="#000" opacity=".16" />
      <path d="M38 40h124M38 46h124M37.600 52h124.800" stroke="#fff" stroke-opacity=".22" />
      <path d="M150 58l10 164q0 8-5 14 13 0 12-13l-5-165z" fill="#000" opacity=".12" />
    </g>
    <g v-else-if="pack === 'boite'">
      <path d="M42 48h116v190H42z" :fill="c" /><path d="M158 48l12 8v182h-12z" :fill="c" /><path d="M158 48l12 8v182h-12z" fill="#000" opacity=".28" />
      <path d="M42 48h116v20H42z" fill="#fff" opacity=".16" /><circle cx="100" cy="68" r="7" fill="#000" opacity=".2" />
    </g>
    <g v-else-if="pack === 'pot'">
      <path d="M36 108q0-12 12-12h104q12 0 12 12v116q0 14-14 14H50q-14 0-14-14z" :fill="c" />
      <path d="M42 66h116q4 0 4 4v24q0 4-4 4H42q-4 0-4-4V70q0-4 4-4z" fill="#c79a3b" /><path d="M38 84h124v10q0 4-4 4H42q-4 0-4-4z" fill="#000" opacity=".14" />
      <path d="M150 100q8 2 8 10v112q0 10-8 14 14 0 14-12V108q0-10-14-12z" fill="#000" opacity=".14" />
    </g>
    <g v-else-if="pack === 'flacon'">
      <path d="M86 26q14-16 28 0v24H86z" fill="#26322b" /><path d="M82 48h36v26H82z" fill="#c79a3b" /><path d="M82 64h36v10H82z" fill="#000" opacity=".16" />
      <path d="M86 74h28v16q34 6 34 36v98q0 14-14 14H66q-14 0-14-14v-98q0-30 34-36z" :fill="c" />
      <path d="M62 124q2-18 22-24" stroke="#fff" stroke-opacity=".4" stroke-width="4" fill="none" stroke-linecap="round" />
    </g>
    <g v-else-if="pack === 'pilulier'">
      <path d="M54 48h92q4 0 4 4v32H50V52q0-4 4-4z" fill="#f7f3ea" /><path d="M60 52v30M70 52v30M80 52v30M90 52v30M100 52v30M110 52v30M120 52v30M130 52v30M140 52v30" stroke="#cdbf9f" stroke-width="2" />
      <path d="M56 84h88v8q14 4 14 18v114q0 14-14 14H56q-14 0-14-14V110q0-14 14-18z" :fill="c" /><path d="M146 96q6 4 6 14v112q0 12-8 16 14 0 14-14V110q0-12-12-17z" fill="#000" opacity=".15" />
    </g>
    <g v-else-if="pack === 'savon'">
      <path d="M22 176q0-14 14-14h128q14 0 14 14v48q0 14-14 14H36q-14 0-14-14z" fill="#f0e2c5" /><path d="M22 218v6q0 14 14 14h128q14 0 14-14v-6q-6 8-16 8H38q-10 0-16-8z" fill="#000" opacity=".08" />
      <path d="M48 162h104v76H48z" :fill="c" />
    </g>
    <g v-else>
      <path d="M24 128h134v110H24z" :fill="c" /><path d="M24 128l16-14h134l-16 14z" :fill="c" /><path d="M24 128l16-14h134l-16 14z" fill="#fff" opacity=".25" />
      <path d="M158 128l16-14v110l-16 14z" :fill="c" /><path d="M158 128l16-14v110l-16 14z" fill="#000" opacity=".25" />
    </g>

    <rect :x="box[0]" :y="box[1]" :width="box[2]" :height="box[3]" fill="#fef6ea" />
    <g :transform="art" :fill="c">
      <g v-if="product.motif === 'fleur'"><g v-for="a in 5" :key="a" :transform="`rotate(${a * 72})`"><path d="M0-3C-13-9-12-27 0-28 12-27 13-9 0-3z" /></g><circle r="5" fill="#fef6ea" /><circle r="3" /></g>
      <path v-else-if="product.motif === 'racine'" d="M-30 8c-2-9 8-12 14-8 0-9 2-20 11-20s9 9 7 16c6-3 11-14 19-12s7 13-1 17c7 0 12 5 9 11s-14 5-21 1c1 7-4 13-11 12s-8-8-7-12c-6 5-19 5-20-5z" />
      <g v-else-if="product.motif === 'brin'"><path d="M-3 28C-6 6-14-10-26-20-10-16-1 2 1 28zM1 28C-2 0 0-18 6-30 9-12 7 8 5 28zM4 28C8 8 16-4 28-12 20 0 12 12 8 28z" /></g>
      <g v-else-if="product.motif === 'epi'"><path d="M-1.5 30V-6h3V30z" /><path d="M0-31c6 6 6 12 0 17-6-5-6-11 0-17z" /><g v-for="y in [-10, 1, 12]" :key="y"><path :d="`M2 ${y + 8}c0-9 5-14 14-15 0 9-5 15-14 15z`" /><path :d="`M-2 ${y + 8}c0-9-5-14-14-15 0 9 5 15 14 15z`" /></g></g>
      <g v-else-if="product.motif === 'baie'"><circle cx="-11" cy="8" r="12" /><circle cx="13" cy="10" r="11" /><circle cx="2" cy="-9" r="11" /><path d="M4-18C8-30 20-32 28-27 24-17 14-14 4-18z" /></g>
      <path v-else-if="product.motif === 'goutte'" d="M0-28C12-10 19-1 19 9a19 19 0 0 1-38 0C-19-1-12-10 0-28z" />
      <g v-else-if="product.motif === 'agrume'"><circle r="27" /><circle r="22" fill="#fef6ea" /><g v-for="a in 8" :key="a" :transform="`rotate(${a * 45})`"><path d="M0-4L6.500-17Q0-22-6.500-17z" /></g></g>
      <g v-else><path d="M-3 4C-30 4-32-14-32-22-14-22-3-14-3 4z" /><path d="M2 12C2-10 14-20 32-20 32 0 20 12 2 12z" /><path d="M-2 28C-1 12-3 6-14-6M0 18C4 6 12-4 22-10" stroke="#fef6ea" stroke-width="1.600" fill="none" /><path d="M-1 4V28" :stroke="c" stroke-width="3" /></g>
    </g>
    <text :x="box[0] + box[2] / 2" :y="textTop" text-anchor="middle" :font-size="size" fill="#08321e" font-family="Marcellus, Georgia, serif">
      <tspan v-for="(l, i) in lines" :key="i" :x="box[0] + box[2] / 2" :dy="i ? size * 1.12 : 0">{{ l }}</tspan>
    </text>
  </svg>
</template>

<style scoped>
.pack { width: 100%; height: 100%; }
.photo { width: 100%; height: 100%; object-fit: contain; object-position: bottom; }
</style>
