<script setup>
defineProps({ modelValue: Number, max: { type: Number, default: 50 }, label: { type: String, default: 'Quantité' } })
defineEmits(['update:modelValue'])
</script>
<template>
  <div class="qty" role="group" :aria-label="label">
    <button type="button" :disabled="modelValue <= 1" aria-label="Diminuer" @click="$emit('update:modelValue', modelValue - 1)">−</button>
    <output aria-live="polite">{{ modelValue }}</output>
    <button type="button" :disabled="modelValue >= max" aria-label="Augmenter" @click="$emit('update:modelValue', modelValue + 1)">+</button>
  </div>
</template>
<style scoped>
.qty { display: inline-flex; align-items: center; border: 1px solid #a9b5a6; border-radius: 3px; }
button { width: 46px; height: 46px; border: 0; background: none; font-size: 1.25rem; } button:disabled { opacity: .3; cursor: default; }
output { min-width: 30px; text-align: center; font-weight: 700; font-variant-numeric: tabular-nums; }
</style>
