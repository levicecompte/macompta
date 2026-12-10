import { createRouter, createWebHistory } from 'vue-router'
import BalanceView from './views/BalanceView.vue'
import ComptesView from './views/ComptesView.vue'
import EcrituresView from './views/EcrituresView.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/comptes' },
    { path: '/comptes', component: ComptesView },
    { path: '/ecritures', component: EcrituresView },
    { path: '/balance', component: BalanceView },
    { path: '/:cheminInconnu(.*)*', redirect: '/comptes' },
  ],
})
