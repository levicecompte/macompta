import { createApp } from 'vue'
import { HttpComptabiliteApi } from './infrastructure/HttpComptabiliteApi'
import App from './ui/App.vue'
import { CLE_COMPTABILITE_API } from './ui/injection'
import { router } from './ui/router'
import './ui/bulma.scss'
import './ui/style.css'

// Racine de composition : le seul endroit qui choisit l'adaptateur branché sur le port.
createApp(App)
  .provide(CLE_COMPTABILITE_API, new HttpComptabiliteApi('/api'))
  .use(router)
  .mount('#app')
