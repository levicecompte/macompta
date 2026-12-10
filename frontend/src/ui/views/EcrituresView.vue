<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { messageErreur } from '../../application/ComptabiliteApi'
import type { Compte } from '../../domain/compte'
import {
  JOURNAUX,
  estEquilibree,
  normaliserLigne,
  totaux,
  type Ecriture,
  type Journal,
  type LigneSaisie,
} from '../../domain/ecriture'
import { formaterMontant } from '../../domain/montant'
import { useComptabiliteApi } from '../injection'

const api = useComptabiliteApi()

const comptes = ref<Compte[]>([])
const ecritures = ref<Ecriture[]>([])
const chargement = ref(true)
const envoi = ref(false)
const erreur = ref('')

function aujourdhui(): string {
  const d = new Date()
  return [d.getFullYear(), d.getMonth() + 1, d.getDate()].map((n) => String(n).padStart(2, '0')).join('-')
}

const ligneVide = (): LigneSaisie => ({ compte: '', debit: null, credit: null })

const saisie = reactive({
  date: aujourdhui(),
  journal: 'OD' as Journal,
  libelle: '',
  lignes: [ligneVide(), ligneVide()],
})

const total = computed(() => totaux(saisie.lignes))
const equilibree = computed(() => estEquilibree(saisie.lignes))
const peutEnregistrer = computed(
  () => equilibree.value && saisie.libelle.trim() !== '' && saisie.date !== '' && !envoi.value,
)
const libelles = computed(() => new Map(comptes.value.map((c) => [c.numero, c.libelle])))

function ajouterLigne() {
  saisie.lignes.push(ligneVide())
}

function retirerLigne(index: number) {
  if (saisie.lignes.length > 2) saisie.lignes.splice(index, 1)
}

function formaterDate(iso: string): string {
  const [annee, mois, jour] = iso.split('-')
  return `${jour}/${mois}/${annee}`
}

async function charger() {
  chargement.value = true
  try {
    ;[comptes.value, ecritures.value] = await Promise.all([api.listerComptes(), api.listerEcritures()])
    erreur.value = ''
  } catch (e) {
    erreur.value = messageErreur(e)
  } finally {
    chargement.value = false
  }
}

async function enregistrer() {
  envoi.value = true
  try {
    await api.saisirEcriture({
      date: saisie.date,
      journal: saisie.journal,
      libelle: saisie.libelle.trim(),
      lignes: saisie.lignes.map(normaliserLigne),
    })
    saisie.libelle = ''
    saisie.lignes = [ligneVide(), ligneVide()]
    erreur.value = ''
    ecritures.value = await api.listerEcritures()
  } catch (e) {
    erreur.value = messageErreur(e)
  } finally {
    envoi.value = false
  }
}

onMounted(charger)
</script>

<template>
  <section>
    <h1>Écritures</h1>
    <p class="intro">Chaque écriture est en partie double : le total des débits doit égaler le total des crédits.</p>

    <p v-if="!chargement && !comptes.length && !erreur" class="vide">
      Le plan comptable est vide : <RouterLink to="/comptes">créez d'abord des comptes</RouterLink>.
    </p>

    <form v-else class="carte saisie" @submit.prevent="enregistrer">
      <div class="formulaire">
        <label>
          Date
          <input v-model="saisie.date" type="date" required />
        </label>
        <label>
          Journal
          <select v-model="saisie.journal">
            <option v-for="(libelle, code) in JOURNAUX" :key="code" :value="code">{{ code }} · {{ libelle }}</option>
          </select>
        </label>
        <label class="formulaire__large">
          Libellé
          <input v-model="saisie.libelle" placeholder="Facture F-2026-001" maxlength="255" autocomplete="off" />
        </label>
      </div>

      <table class="tableau tableau--saisie">
        <thead>
          <tr>
            <th>Compte</th>
            <th class="montant">Débit</th>
            <th class="montant">Crédit</th>
            <th><span class="sr-only">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(ligne, index) in saisie.lignes" :key="index">
            <td>
              <select v-model="ligne.compte" :aria-label="`Compte de la ligne ${index + 1}`">
                <option value="" disabled>Choisir un compte…</option>
                <option v-for="c in comptes" :key="c.id" :value="c.numero">{{ c.numero }} · {{ c.libelle }}</option>
              </select>
            </td>
            <td class="montant">
              <input v-model.number="ligne.debit" type="number" min="0" step="0.01" placeholder="0,00"
                :aria-label="`Débit de la ligne ${index + 1}`" />
            </td>
            <td class="montant">
              <input v-model.number="ligne.credit" type="number" min="0" step="0.01" placeholder="0,00"
                :aria-label="`Crédit de la ligne ${index + 1}`" />
            </td>
            <td>
              <button type="button" class="bouton-discret" :disabled="saisie.lignes.length <= 2"
                :aria-label="`Retirer la ligne ${index + 1}`" @click="retirerLigne(index)">✕</button>
            </td>
          </tr>
        </tbody>
        <tfoot>
          <tr>
            <td>
              <button type="button" class="bouton-discret" @click="ajouterLigne">+ Ajouter une ligne</button>
            </td>
            <td class="montant">{{ formaterMontant(total.debit) }}</td>
            <td class="montant">{{ formaterMontant(total.credit) }}</td>
            <td></td>
          </tr>
        </tfoot>
      </table>

      <div class="saisie__pied">
        <span v-if="equilibree" class="statut statut--ok">Équilibrée</span>
        <span v-else-if="total.ecart !== 0" class="statut statut--ko">
          Écart {{ formaterMontant(Math.abs(total.ecart)) }} au {{ total.ecart > 0 ? 'crédit' : 'débit' }}
        </span>
        <span v-else class="statut">Une ligne = un compte et un montant au débit ou au crédit</span>
        <button type="submit" :disabled="!peutEnregistrer">Enregistrer l'écriture</button>
      </div>
    </form>

    <p v-if="erreur" class="erreur" role="alert">{{ erreur }}</p>

    <h2 v-if="ecritures.length">Journal des écritures</h2>
    <article v-for="ecriture in ecritures" :key="ecriture.id" class="carte ecriture">
      <header class="ecriture__entete">
        <span class="discret">{{ formaterDate(ecriture.date) }}</span>
        <span class="badge" :title="JOURNAUX[ecriture.journal]">{{ ecriture.journal }}</span>
        <strong>{{ ecriture.libelle }}</strong>
        <span class="ecriture__total">{{ formaterMontant(ecriture.totalDebit) }}</span>
      </header>
      <table class="tableau tableau--compact">
        <tbody>
          <tr v-for="(ligne, index) in ecriture.lignes" :key="index">
            <td class="code">{{ ligne.compte }}</td>
            <td :class="{ 'retrait': ligne.credit > 0 }">{{ libelles.get(ligne.compte) }}</td>
            <td class="montant">{{ ligne.debit > 0 ? formaterMontant(ligne.debit) : '' }}</td>
            <td class="montant">{{ ligne.credit > 0 ? formaterMontant(ligne.credit) : '' }}</td>
          </tr>
        </tbody>
      </table>
    </article>
  </section>
</template>
