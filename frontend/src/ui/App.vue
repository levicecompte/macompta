<script setup lang="ts">
import { RouterLink, RouterView } from 'vue-router'
</script>

<template>
  <header class="entete">
    <div class="entete__contenu">
      <RouterLink to="/" class="marque">Ma<span>Compta</span></RouterLink>
      <nav class="navigation">
        <RouterLink to="/comptes">Plan comptable</RouterLink>
        <RouterLink to="/ecritures">Écritures</RouterLink>
        <RouterLink to="/balance">Balance</RouterLink>
      </nav>
    </div>
  </header>
  <main class="page">
    <RouterView />
  </main>
</template>
