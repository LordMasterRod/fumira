<script setup>
import { computed, ref } from 'vue'
import { api } from '../../lib/api'
import { money, plural } from '../../lib/format'
const d = ref(null), error = ref(''), hover = ref(null)
api.get('/admin/dashboard').then((r) => (d.value = r)).catch((e) => (error.value = e.message))
const top = computed(() => {
  const m = Math.max(...d.value.days.map((x) => x.revenueCents), 1000), p = 10 ** Math.floor(Math.log10(m))
  return [1, 2, 2.5, 5, 10].map((k) => k * p).find((v) => v >= m)
})
const day = (s, long) => new Date(s + 'T12:00').toLocaleDateString('fr-FR', { day: 'numeric', month: long ? 'long' : 'short' })
const h = (v) => (v / top.value) * 180
const trend = computed(() => { const t = d.value.totals; return t.previousRevenueCents ? Math.round((t.revenueCents / t.previousRevenueCents - 1) * 100) : null })
</script>
<template><h1>Tableau de bord</h1><p v-if="error" class="note bad">{{ error }}</p>
  <template v-if="d">
    <dl class="kpi">
      <div><dt>Ventes sur 30 jours</dt><dd>{{ money(d.totals.revenueCents) }}</dd><span v-if="trend !== null" class="small muted">{{ trend >= 0 ? '+' : '−' }}{{ Math.abs(trend) }} % par rapport aux 30 jours précédents</span></div>
      <div><dt>Commandes payées sur 30 jours</dt><dd>{{ d.totals.orders }}</dd></div>
      <div><dt>À préparer</dt><dd><RouterLink to="/admin/commandes?statut=PAYEE">{{ d.totals.toPrepare }}</RouterLink></dd></div>
      <div><dt>À expédier</dt><dd><RouterLink to="/admin/commandes?statut=EN_PREPARATION">{{ d.totals.toShip }}</RouterLink></dd></div>
    </dl>
    <section><h2>Ventes par jour</h2>
      <div class="chart" @mouseleave="hover = null">
        <svg viewBox="0 0 900 232" role="img" aria-label="Ventes par jour sur 30 jours. Les valeurs sont dans le tableau ci-dessous.">
          <g v-for="k in [0, 0.5, 1]" :key="k"><path :d="`M70 ${200 - k * 180}H900`" :stroke="k ? '#ebe3d4' : '#08321e'" /><text x="60" :y="204 - k * 180" text-anchor="end">{{ money(top * k).replace(/,00/, '') }}</text></g>
          <g v-for="(x, i) in d.days" :key="x.day" @mouseenter="hover = i" @click="hover = i"><rect :x="72 + i * 27.6" y="10" width="27.600" height="192" fill="transparent" />
            <path v-if="x.revenueCents" :d="`M${76 + i * 27.6} 200v${-Math.max(h(x.revenueCents) - 4, 0)}q0-4 4-4h12q4 0 4 4v${Math.max(h(x.revenueCents) - 4, 0)}z`" :fill="hover === i ? '#08321e' : '#55771f'" />
            <text v-if="i % 5 === 0" :x="86 + i * 27.6" y="222" text-anchor="middle">{{ day(x.day) }}</text></g>
        </svg>
        <div v-if="hover !== null" class="tip" :style="{ left: ((86 + hover * 27.6) / 900) * 100 + '%' }"><b>{{ money(d.days[hover].revenueCents) }}</b><br />{{ day(d.days[hover].day, true) }}, {{ plural(d.days[hover].orders, 'commande', 'commandes') }}</div>
      </div>
      <details><summary>Voir les chiffres</summary><table><thead><tr><th>Jour</th><th class="num">Commandes</th><th class="num">Ventes</th></tr></thead><tbody><tr v-for="x in [...d.days].reverse()" :key="x.day"><td>{{ day(x.day, true) }}</td><td class="num">{{ x.orders }}</td><td class="num">{{ money(x.revenueCents) }}</td></tr></tbody></table></details>
    </section>
    <div class="two"><section><h2>Meilleures ventes sur 30 jours</h2><p v-if="!d.top.length" class="muted">Aucune vente pour le moment.</p><table v-else><tbody><tr v-for="t in d.top" :key="t.name"><td>{{ t.name }}</td><td class="num">{{ t.quantity }}</td><td class="num">{{ money(t.revenueCents) }}</td></tr></tbody></table></section>
      <section><h2>Stock à surveiller</h2><p v-if="!d.low.length" class="muted">Tous les stocks sont suffisants.</p><table v-else><tbody><tr v-for="l in d.low" :key="l.id"><td><RouterLink :to="'/admin/produits/' + l.id">{{ l.name }}</RouterLink></td><td class="num"><span class="tag" :class="l.stock ? 'attente' : 'non'">{{ l.stock ? 'Reste ' + l.stock : 'Épuisé' }}</span></td></tr></tbody></table></section></div>
  </template></template>
<style scoped>
.kpi { display: grid; grid-template-columns: 1.7fr 1.3fr 1fr 1fr; margin: 26px 0 0; border-block: 1px solid var(--ligne); } .kpi div { padding: 18px 20px 18px 0; } dt { color: var(--gris); } dd { margin: 0; font-family: var(--titre); font-size: 2.1rem; line-height: 1.3; } section { margin-top: 42px; } section h2 { margin-bottom: 16px; }
.chart { position: relative; } svg text { font: 12px var(--texte); fill: var(--gris); } .tip { position: absolute; top: -8px; transform: translateX(-50%); background: var(--encre); color: #fff; padding: 7px 12px; font-size: .88rem; white-space: nowrap; pointer-events: none; } summary { cursor: pointer; font-weight: 600; padding: 10px 0; } .two { display: grid; grid-template-columns: 1fr 1fr; gap: 0 56px; }
@media (max-width: 1000px) { .kpi, .two { grid-template-columns: 1fr 1fr; } } @media (max-width: 640px) { .two, .kpi { grid-template-columns: 1fr; } .kpi div { padding: 10px 0; } .chart { overflow-x: auto; } .chart svg { min-width: 640px; } }
</style>
