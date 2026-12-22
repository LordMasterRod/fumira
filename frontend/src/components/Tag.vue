<script setup>
import { STATUS, RX_STATUS } from '../lib/format'
const p = defineProps({ status: String, rx: Boolean })
const get = () => (p.rx ? RX_STATUS : STATUS)[p.status] || [p.status, '']
</script>
<template><span class="tag" :class="get()[1]">{{ get()[0] }}</span></template>
