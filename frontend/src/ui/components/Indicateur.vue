<script setup lang="ts">
import type { Component } from 'vue'
defineProps<{ titre: string; valeur: string | number; detail: string; icone: Component; ton: 'or' | 'menthe' | 'bleu' }>()
</script>

<template>
  <div class="col-12 col-sm-4">
    <div class="metric" :class="'ton-' + ton">
      <div class="metric-top flex items-center justify-between gap-2">
        <span>{{ titre }}</span><span class="metric-icon"><component :is="icone" :size="17" aria-hidden="true" /></span>
      </div>
      <strong class="metric-value">{{ valeur }}</strong>
      <small>{{ detail }}</small>
    </div>
  </div>
</template>
