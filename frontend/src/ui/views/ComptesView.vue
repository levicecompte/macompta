<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { Archive, ArrowDownUp, BookOpen, Boxes, Building2, ChartColumn, Check, ChevronDown, CircleAlert, Coins, FolderOpen, Landmark, Layers, LayoutGrid, List, Plus, Search, Users, Wallet, X } from '@lucide/vue'
import { messageErreur } from '../../application/ComptabiliteApi'
import { CLASSES_PCG, numeroCompteValide, type Compte } from '../../domain/compte'
import { useComptabiliteApi } from '../injection'
import Indicateur from '../components/Indicateur.vue'
import PageHero from '../components/PageHero.vue'

const api = useComptabiliteApi()
const comptes = ref<Compte[]>([])
const chargement = ref(true)
const envoi = ref(false)
const erreur = ref('')
const erreurSaisie = ref('')
const confirmation = ref('')
const dialogue = ref<HTMLDialogElement | null>(null)
const saisie = reactive({ numero: '', libelle: '' })
const vue = ref<'classes' | 'comptes'>('classes')
const recherche = ref('')
const icones = [Landmark, Building2, Boxes, Users, Wallet, ArrowDownUp, ChartColumn, Archive]
const tons = ['or', 'bleu', 'menthe', 'lilas', 'menthe', 'rose', 'bleu', 'or']

const numeroValide = computed(() => numeroCompteValide(saisie.numero))
const peutAjouter = computed(() => numeroValide.value && saisie.libelle.trim() !== '' && !envoi.value)
const classes = computed(() => Object.entries(CLASSES_PCG).map(([id, libelle], index) => ({
  id: Number(id), libelle, icone: icones[index], ton: tons[index],
  comptes: comptes.value.filter(compte => compte.classe === Number(id)),
})))
const actives = computed(() => classes.value.filter(classe => classe.comptes.length).length)
const disponible = computed(() => !chargement.value && !erreur.value)
const normaliser = (texte: string) => texte.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
const filtre = computed(() => normaliser(recherche.value.trim()))
function correspond(compte: Compte) {
  return normaliser(`${compte.numero} ${compte.libelle} ${CLASSES_PCG[compte.classe]}`).includes(filtre.value)
}
const comptesFiltres = computed(() => comptes.value.filter(correspond))
const classesFiltrees = computed(() => classes.value.flatMap(classe => {
  if (normaliser(`classe ${classe.id} ${classe.libelle}`).includes(filtre.value)) return [classe]
  const resultats = classe.comptes.filter(correspond)
  return resultats.length ? [{ ...classe, comptes: resultats }] : []
}))

async function charger() {
  chargement.value = true
  erreur.value = ''
  try {
    comptes.value = await api.listerComptes()
  } catch (e) {
    erreur.value = messageErreur(e)
  } finally {
    chargement.value = false
  }
}

function ouvrir(classe = '') {
  saisie.numero = classe
  saisie.libelle = ''
  erreurSaisie.value = ''
  confirmation.value = ''
  dialogue.value?.showModal()
}

async function ajouter() {
  if (!peutAjouter.value) return
  envoi.value = true
  erreurSaisie.value = ''
  try {
    const compte = await api.ouvrirCompte({ numero: saisie.numero.trim(), libelle: saisie.libelle.trim() })
    dialogue.value?.close()
    recherche.value = ''
    vue.value = 'comptes'
    confirmation.value = `Compte ${compte.numero} « ${compte.libelle} » ajouté.`
    await charger()
  } catch (e) {
    erreurSaisie.value = messageErreur(e)
  } finally {
    envoi.value = false
  }
}

onMounted(charger)
</script>

<template>
  <section class="view">
    <PageHero rubrique="Référentiel comptable" titre="Plan comptable" description="Organisez vos comptes et explorez les huit classes du plan comptable général.">
      <button type="button" class="btn-gold" @click="ouvrir()"><Plus :size="16" />Nouveau compte</button>
    </PageHero>

    <div class="row metrics">
      <Indicateur titre="Comptes ouverts" :valeur="disponible ? comptes.length : '—'" detail="Dans votre répertoire" :icone="BookOpen" ton="or" />
      <Indicateur titre="Classes actives" :valeur="disponible ? actives : '—'" detail="Avec au moins un compte" :icone="Layers" ton="menthe" />
      <Indicateur titre="Classes du PCG" :valeur="classes.length" detail="Dans le référentiel" :icone="LayoutGrid" ton="bleu" />
    </div>

    <section class="panel directory" aria-labelledby="titre-repertoire">
      <header class="panel-heading">
        <div class="heading-with-icon"><span class="section-icon"><FolderOpen :size="19" /></span><h2 id="titre-repertoire">Répertoire des comptes</h2></div>
        <label class="search-box">
          <Search :size="16" aria-hidden="true" /><span class="sr-only">Rechercher un compte ou une classe</span>
          <input v-model="recherche" type="search" placeholder="Rechercher…" />
        </label>
      </header>
      <div class="view-tabs" role="group" aria-label="Affichage du répertoire">
        <button type="button" :aria-pressed="vue === 'classes'" @click="vue = 'classes'"><LayoutGrid :size="15" />Par classe</button>
        <button type="button" :aria-pressed="vue === 'comptes'" @click="vue = 'comptes'"><List :size="16" />Tous les comptes</button>
      </div>
      <p v-if="confirmation" role="status" class="notice notice-ok"><Check :size="16" />{{ confirmation }}</p>
      <div v-if="erreur" class="notice notice-error" role="alert">
        <CircleAlert :size="16" /><span>Chargement des comptes impossible. {{ erreur }}</span>
        <button class="text-btn" type="button" @click="charger">Réessayer</button>
      </div>

      <template v-if="vue === 'classes'">
        <div v-if="classesFiltrees.length" class="class-grid">
          <details v-for="classe in classesFiltrees" :key="classe.id" :open="Boolean(filtre)" class="class-card" :class="'ton-' + classe.ton">
            <summary>
              <span class="class-icon"><component :is="classe.icone" :size="21" aria-hidden="true" /></span>
              <span class="class-title"><small>Classe {{ classe.id }}</small><strong>{{ classe.libelle }}</strong></span>
              <ChevronDown class="disclosure" :size="15" aria-hidden="true" />
            </summary>
            <div class="class-content">
              <p v-if="!disponible">{{ chargement ? 'Chargement des comptes…' : 'Comptes indisponibles.' }}</p>
              <ul v-else-if="classe.comptes.length">
                <li v-for="compte in classe.comptes" :key="compte.id"><span class="code">{{ compte.numero }}</span>{{ compte.libelle }}</li>
              </ul>
              <p v-else>Aucun compte dans cette classe.</p>
              <button type="button" class="text-btn" @click="ouvrir(String(classe.id))"><Plus :size="14" />Ajouter un compte</button>
            </div>
          </details>
        </div>
        <p v-else class="empty-state">Aucune classe ne correspond à votre recherche.</p>
      </template>
      <template v-else>
        <p v-if="chargement" class="empty-state" role="status">Chargement des comptes…</p>
        <template v-else-if="!erreur">
          <div v-if="comptesFiltres.length" class="table-wrap">
            <table class="tableau">
              <thead><tr><th>Numéro</th><th>Libellé</th><th>Classe</th></tr></thead>
              <tbody>
                <tr v-for="compte in comptesFiltres" :key="compte.id">
                  <td><span class="code">{{ compte.numero }}</span></td><td>{{ compte.libelle }}</td>
                  <td><span class="tag class-tag">{{ compte.classe }} · {{ CLASSES_PCG[compte.classe] }}</span></td>
                </tr>
              </tbody>
            </table>
          </div>
          <p v-else-if="recherche" class="empty-state">Aucun compte ne correspond à votre recherche.</p>
          <div v-else class="empty-state"><Coins :size="24" /><strong>Votre répertoire est vide</strong><button class="text-btn" @click="ouvrir()">Créer votre premier compte</button></div>
        </template>
      </template>
    </section>

    <dialog ref="dialogue" class="account-dialog" aria-labelledby="titre-compte" @cancel="envoi && $event.preventDefault()">
      <header class="panel-heading"><h2 id="titre-compte">Nouveau compte</h2><button type="button" class="icon-btn" aria-label="Fermer" :disabled="envoi" @click="dialogue?.close()"><X :size="18" /></button></header>
      <form class="dialog-body" @submit.prevent="ajouter">
        <label>Numéro de compte<input v-model="saisie.numero" autofocus placeholder="512" inputmode="numeric" maxlength="8" autocomplete="off" required aria-describedby="aide-numero" /></label>
        <p id="aide-numero" class="field-help">{{ numeroValide ? 'Classe ' + saisie.numero.trim()[0] + ' · ' + CLASSES_PCG[Number(saisie.numero.trim()[0])] : '3 à 8 chiffres, commençant par 1 à 8.' }}</p>
        <label>Libellé<input v-model="saisie.libelle" placeholder="Banque" maxlength="255" autocomplete="off" required /></label>
        <p v-if="erreurSaisie" class="notice notice-error" role="alert">{{ erreurSaisie }}</p>
        <footer class="dialog-actions">
          <button type="button" class="btn-quiet" :disabled="envoi" @click="dialogue?.close()">Annuler</button>
          <button type="submit" class="btn-gold" :disabled="!peutAjouter"><Plus :size="16" />{{ envoi ? 'Ajout en cours…' : 'Ajouter le compte' }}</button>
        </footer>
      </form>
    </dialog>
  </section>
</template>
