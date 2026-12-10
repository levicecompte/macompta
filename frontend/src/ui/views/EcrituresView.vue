<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ArrowRight, BookOpen, Check, CircleAlert, List, NotebookPen, Plus, Save, Trash2 } from '@lucide/vue'
import { messageErreur } from '../../application/ComptabiliteApi'
import type { Compte } from '../../domain/compte'
import { JOURNAUX, estEquilibree, normaliserLigne, totaux, type Ecriture, type Journal, type LigneSaisie } from '../../domain/ecriture'
import { formaterMontant } from '../../domain/montant'
import PageHero from '../components/PageHero.vue'
import { useComptabiliteApi } from '../injection'

const api = useComptabiliteApi()
const comptes = ref<Compte[]>([])
const ecritures = ref<Ecriture[]>([])
const chargement = ref(true)
const envoi = ref(false)
const erreur = ref('')
const erreurSaisie = ref('')
const confirmation = ref('')

function aujourdhui(): string {
  const d = new Date()
  return [d.getFullYear(), d.getMonth() + 1, d.getDate()].map((n) => String(n).padStart(2, '0')).join('-')
}
const ligneVide = (): LigneSaisie => ({ compte: '', debit: null, credit: null })
const saisie = reactive({ date: aujourdhui(), journal: 'OD' as Journal, libelle: '', lignes: [ligneVide(), ligneVide()] })
const total = computed(() => totaux(saisie.lignes))
const equilibree = computed(() => estEquilibree(saisie.lignes))
const peutEnregistrer = computed(() => equilibree.value && saisie.libelle.trim() !== '' && saisie.date !== '' && !envoi.value)
const libelles = computed(() => new Map(comptes.value.map((c) => [c.numero, c.libelle])))

async function charger() {
  chargement.value = true
  erreur.value = ''
  try {
    const [plan, journal] = await Promise.all([api.listerComptes(), api.listerEcritures()])
    comptes.value = plan
    ecritures.value = journal
  } catch (e) {
    erreur.value = messageErreur(e)
  } finally {
    chargement.value = false
  }
}

async function enregistrer() {
  if (!peutEnregistrer.value) return
  envoi.value = true
  erreurSaisie.value = ''
  confirmation.value = ''
  try {
    const ecriture = await api.saisirEcriture({
      date: saisie.date, journal: saisie.journal, libelle: saisie.libelle.trim(), lignes: saisie.lignes.map(normaliserLigne),
    })
    saisie.libelle = ''
    saisie.lignes = [ligneVide(), ligneVide()]
    confirmation.value = `Écriture « ${ecriture.libelle} » enregistrée.`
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
    <PageHero rubrique="Journal comptable" titre="Écritures" description="Saisissez vos opérations en partie double et retrouvez-les dans votre journal." />

    <section class="panel">
      <header class="panel-heading"><div class="heading-with-icon"><span class="section-icon"><NotebookPen :size="19" /></span><h2>Nouvelle écriture</h2></div></header>
      <p v-if="chargement" class="empty-state" role="status">Chargement des comptes…</p>
      <div v-else-if="erreur" class="notice notice-error" role="alert"><CircleAlert :size="16" /><span>{{ erreur }}</span><button type="button" class="text-btn" @click="charger">Réessayer</button></div>
      <div v-else-if="!comptes.length" class="empty-state">
        <BookOpen :size="26" /><strong>Créez vos premiers comptes</strong><p>Chaque ligne d’écriture doit être rattachée à un compte.</p>
        <RouterLink class="text-btn" to="/comptes">Ouvrir le plan comptable <ArrowRight :size="15" /></RouterLink>
      </div>
      <form v-else class="saisie" @submit.prevent="enregistrer">
        <fieldset :disabled="envoi">
          <div class="entry-fields">
            <label>Date<input v-model="saisie.date" type="date" required /></label>
            <label>Journal<select v-model="saisie.journal"><option v-for="(libelle, code) in JOURNAUX" :key="code" :value="code">{{ code }} · {{ libelle }}</option></select></label>
            <label>Libellé<input v-model="saisie.libelle" placeholder="Facture F-2026-001" maxlength="255" autocomplete="off" required /></label>
          </div>
          <table class="tableau entry-table">
            <thead><tr><th>Compte</th><th class="montant">Débit</th><th class="montant">Crédit</th><th><span class="sr-only">Actions</span></th></tr></thead>
            <tbody><tr v-for="(ligne, index) in saisie.lignes" :key="index">
              <td data-label="Compte"><select v-model="ligne.compte" :aria-label="`Compte de la ligne ${index + 1}`"><option value="" disabled>Choisir un compte…</option><option v-for="c in comptes" :key="c.id" :value="c.numero">{{ c.numero }} · {{ c.libelle }}</option></select></td>
              <td data-label="Débit" class="montant"><input v-model.number="ligne.debit" type="number" min="0" step="0.01" placeholder="0,00" :aria-label="`Débit de la ligne ${index + 1}`" /></td>
              <td data-label="Crédit" class="montant"><input v-model.number="ligne.credit" type="number" min="0" step="0.01" placeholder="0,00" :aria-label="`Crédit de la ligne ${index + 1}`" /></td>
              <td><button type="button" class="icon-btn" :disabled="saisie.lignes.length <= 2" :aria-label="`Retirer la ligne ${index + 1}`" @click="saisie.lignes.splice(index, 1)"><Trash2 :size="15" /></button></td>
            </tr></tbody>
            <tfoot><tr>
              <td><button type="button" class="text-btn" @click="saisie.lignes.push(ligneVide())"><Plus :size="15" />Ajouter une ligne</button></td>
              <td class="montant" data-label="Total débit">{{ formaterMontant(total.debit) }}</td><td class="montant" data-label="Total crédit">{{ formaterMontant(total.credit) }}</td><td></td>
            </tr></tfoot>
          </table>
          <div class="entry-footer">
            <div aria-live="polite">
              <span v-if="equilibree" class="tag status-ok">Équilibrée</span>
              <span v-else-if="total.ecart !== 0" class="tag status-warn">Écart de {{ formaterMontant(Math.abs(total.ecart)) }} au {{ total.ecart > 0 ? 'crédit' : 'débit' }}</span>
              <span v-else class="field-help">Chaque ligne porte un débit ou un crédit.</span>
            </div>
            <button type="submit" class="btn-gold" :disabled="!peutEnregistrer"><Save :size="16" />{{ envoi ? 'Enregistrement…' : 'Enregistrer l’écriture' }}</button>
          </div>
        </fieldset>
        <p v-if="erreurSaisie" class="notice notice-error" role="alert">{{ erreurSaisie }}</p>
      </form>
      <p v-if="confirmation" class="notice notice-ok" role="status"><Check :size="16" />{{ confirmation }}</p>
    </section>

    <section v-if="!erreur && !chargement" class="panel journal">
      <header class="panel-heading"><div class="heading-with-icon"><span class="section-icon"><List :size="19" /></span><h2>Journal des écritures</h2></div><span class="tag class-tag">{{ ecritures.length }}</span></header>
      <p v-if="!ecritures.length" class="empty-state">Aucune écriture enregistrée.</p>
      <article v-for="ecriture in ecritures" :key="ecriture.id" class="journal-item">
        <header class="journal-heading"><span class="tag class-tag" :title="JOURNAUX[ecriture.journal]">{{ ecriture.journal }}</span><strong>{{ ecriture.libelle }}</strong><time :datetime="ecriture.date">{{ ecriture.date.split('-').reverse().join('/') }}</time><span class="montant">{{ formaterMontant(ecriture.totalDebit) }}</span></header>
        <div class="table-wrap"><table class="tableau">
          <thead><tr><th>Compte</th><th>Libellé</th><th class="montant">Débit</th><th class="montant">Crédit</th></tr></thead>
          <tbody><tr v-for="(ligne, index) in ecriture.lignes" :key="index"><td><span class="code">{{ ligne.compte }}</span></td><td>{{ libelles.get(ligne.compte) }}</td><td class="montant">{{ ligne.debit > 0 ? formaterMontant(ligne.debit) : '—' }}</td><td class="montant">{{ ligne.credit > 0 ? formaterMontant(ligne.credit) : '—' }}</td></tr></tbody>
        </table></div>
      </article>
    </section>
  </section>
</template>
