<script setup>
import { ref, watch } from 'vue'
const p = defineProps({ modelValue: [Number, null], required: Boolean })
const emit = defineEmits(['update:modelValue'])
const show = (v) => (v === null || v === undefined ? '' : (v / 100).toFixed(2))
const text = ref(show(p.modelValue))
const parse = (t) => (t === '' ? null : Math.round(Number(String(t).replace(',', '.')) * 100))
watch(() => p.modelValue, (v) => { if (parse(text.value) !== v) text.value = show(v) })
</script>
<template><input v-model="text" type="number" step="0.01" min="0" inputmode="decimal" :required="required" @input="emit('update:modelValue', parse(text))" @blur="text = show(modelValue)" /></template>
