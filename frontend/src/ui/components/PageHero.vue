<script setup lang="ts">
import LignesRegistre from './LignesRegistre.vue'
defineProps<{ rubrique: string; titre: string; description: string }>()
</script>

<template>
  <header class="page-hero">
    <div class="hero-atmosphere" aria-hidden="true"></div>
    <LignesRegistre />
    <div class="hero-copy">
      <div class="eyebrow"><span aria-hidden="true"></span>{{ rubrique }}</div>
      <h1>{{ titre }}</h1>
      <p>{{ description }}</p>
      <div v-if="$slots.default" class="hero-action"><slot /></div>
    </div>
  </header>
</template>
