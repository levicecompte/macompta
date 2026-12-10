<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ArrowDownLeft, ArrowRight, ArrowUpRight, CircleAlert, NotebookPen, Scale, Table2 } from '@lucide/vue'
import { messageErreur } from '../../application/ComptabiliteApi'
import type { Balance } from '../../domain/balance'
import { formaterMontant } from '../../domain/montant'
import { useComptabiliteApi } from '../injection'
import Indicateur from '../components/Indicateur.vue'
import PageHero from '../components/PageHero.vue'

const api = useComptabiliteApi()
const balance = ref<Balance | null>(null)
const erreur = ref('')
const montant = (valeur: number) => (valeur !== 0 ? formaterMontant(valeur) : '—')

async function charger() {
  erreur.value = ''
  try {
    balance.value = await api.consulterBalance()
  } catch (e) {
    erreur.value = messageErreur(e)
  }
}
onMounted(charger)
</script>

<template>
  <section class="view">
    <PageHero rubrique="Synthèse comptable" titre="Balance générale" description="Consultez les mouvements et le solde de chaque compte mouvementé." />
    <div class="row metrics">
      <Indicateur titre="Total débit" :valeur="balance ? formaterMontant(balance.totalDebit) : '—'" detail="Cumul des débits" :icone="ArrowDownLeft" ton="or" />
      <Indicateur titre="Total crédit" :valeur="balance ? formaterMontant(balance.totalCredit) : '—'" detail="Cumul des crédits" :icone="ArrowUpRight" ton="bleu" />
      <Indicateur titre="Comptes mouvementés" :valeur="balance?.lignes.length ?? '—'" detail="Avec des écritures" :icone="Scale" ton="menthe" />
    </div>
    <section class="panel">
      <header class="panel-heading">
        <div class="heading-with-icon"><span class="section-icon"><Table2 :size="19" /></span><h2>Soldes par compte</h2></div>
        <span v-if="balance?.lignes.length" class="tag" :class="balance.equilibree ? 'status-ok' : 'status-warn'">{{ balance.equilibree ? 'Équilibrée' : 'Déséquilibrée' }}</span>
      </header>
      <div v-if="erreur" class="notice notice-error" role="alert"><CircleAlert :size="16" /><span>{{ erreur }}</span><button type="button" class="text-btn" @click="charger">Réessayer</button></div>
      <p v-else-if="!balance" class="empty-state" role="status">Chargement de la balance…</p>
      <template v-else>
        <div v-if="balance.lignes.length" class="table-wrap" tabindex="0" role="region" aria-label="Soldes par compte">
          <table class="tableau balance-table">
            <thead><tr><th>Compte</th><th>Libellé</th><th class="montant">Total débit</th><th class="montant">Total crédit</th><th class="montant">Solde débiteur</th><th class="montant">Solde créditeur</th></tr></thead>
            <tbody><tr v-for="ligne in balance.lignes" :key="ligne.compte">
              <td><span class="code">{{ ligne.compte }}</span></td><td>{{ ligne.libelle }}</td>
              <td class="montant">{{ montant(ligne.totalDebit) }}</td><td class="montant">{{ montant(ligne.totalCredit) }}</td>
              <td class="montant">{{ ligne.solde > 0 ? formaterMontant(ligne.solde) : '—' }}</td>
              <td class="montant">{{ ligne.solde < 0 ? formaterMontant(-ligne.solde) : '—' }}</td>
            </tr></tbody>
            <tfoot><tr><th colspan="2" scope="row">Totaux</th><td class="montant">{{ formaterMontant(balance.totalDebit) }}</td><td class="montant">{{ formaterMontant(balance.totalCredit) }}</td><td colspan="2"></td></tr></tfoot>
          </table>
        </div>
        <div v-else class="empty-state"><NotebookPen :size="26" /><strong>Aucun mouvement enregistré</strong><RouterLink to="/ecritures" class="text-btn">Saisir une écriture <ArrowRight :size="15" /></RouterLink></div>
      </template>
    </section>
  </section>
</template>
