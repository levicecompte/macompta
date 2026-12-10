<script setup lang="ts">
import { computed, watchEffect } from 'vue'
import { BookOpen, CalendarDays, ChevronRight, Euro, NotebookPen, PanelsTopLeft, Scale } from '@lucide/vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'

const route = useRoute()
const rubriques = [
  { path: '/comptes', titre: 'Plan comptable', court: 'Comptes', icone: BookOpen },
  { path: '/ecritures', titre: 'Écritures', court: 'Écritures', icone: NotebookPen },
  { path: '/balance', titre: 'Balance générale', court: 'Balance', icone: Scale },
]
const titre = computed(() => rubriques.find(item => item.path === route.path)?.titre)
watchEffect(() => { document.title = titre.value ? `${titre.value} · MaCompta` : 'MaCompta' })
const date = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' }).format(new Date())
</script>

<template>
  <a class="skip-link" href="#contenu">Aller au contenu</a>
  <div class="workspace">
    <aside class="sidebar">
      <RouterLink to="/" class="brand" aria-label="MaCompta, accueil">
        <img src="/favicon.svg" width="40" height="40" alt="" />
        <span>MaCompta<span class="brand-point">.</span></span>
      </RouterLink>
      <nav class="navigation" aria-label="Navigation principale">
        <p class="nav-caption">Comptabilité</p>
        <div class="nav-links">
          <RouterLink v-for="item in rubriques" :key="item.path" :to="item.path">
            <component :is="item.icone" :size="18" aria-hidden="true" />
            <span class="nav-full">{{ item.titre }}</span><span class="nav-mobile">{{ item.court }}</span>
            <i class="nav-active-dot" aria-hidden="true"></i>
          </RouterLink>
        </div>
      </nav>
      <div class="currency">
        <span class="currency-symbol"><Euro :size="17" aria-hidden="true" /></span>
        <div><small>Devise comptable</small><strong>Euro <span>· EUR</span></strong></div>
      </div>
    </aside>
    <div class="main-column">
      <header class="topbar">
        <div class="breadcrumb-line flex items-center gap-3">
          <PanelsTopLeft :size="16" aria-hidden="true" /><span>Espace de travail</span>
          <ChevronRight :size="13" aria-hidden="true" /><strong>{{ titre }}</strong>
        </div>
        <div class="date-line flex items-center gap-2"><CalendarDays :size="15" aria-hidden="true" />{{ date }}</div>
      </header>
      <main id="contenu" class="page" tabindex="-1">
        <RouterView />
      </main>
    </div>
  </div>
</template>
