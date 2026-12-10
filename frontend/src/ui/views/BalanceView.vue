<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { messageErreur } from '../../application/ComptabiliteApi'
import type { Balance } from '../../domain/balance'
import { formaterMontant } from '../../domain/montant'
import { useComptabiliteApi } from '../injection'

const api = useComptabiliteApi()

const balance = ref<Balance | null>(null)
const erreur = ref('')

const montant = (valeur: number) => (valeur !== 0 ? formaterMontant(valeur) : '')

onMounted(async () => {
  try {
    balance.value = await api.consulterBalance()
  } catch (e) {
    erreur.value = messageErreur(e)
  }
})
</script>

<template>
  <section>
    <h1>Balance générale</h1>
    <p class="intro">Cumul des mouvements et solde de chaque compte mouvementé.</p>

    <p v-if="erreur" class="erreur" role="alert">{{ erreur }}</p>

    <template v-if="balance">
      <table v-if="balance.lignes.length" class="carte tableau">
        <thead>
          <tr>
            <th>Compte</th>
            <th>Libellé</th>
            <th class="montant">Total débit</th>
            <th class="montant">Total crédit</th>
            <th class="montant">Solde débiteur</th>
            <th class="montant">Solde créditeur</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="ligne in balance.lignes" :key="ligne.compte">
            <td class="code">{{ ligne.compte }}</td>
            <td>{{ ligne.libelle }}</td>
            <td class="montant">{{ montant(ligne.totalDebit) }}</td>
            <td class="montant">{{ montant(ligne.totalCredit) }}</td>
            <td class="montant">{{ ligne.solde > 0 ? formaterMontant(ligne.solde) : '' }}</td>
            <td class="montant">{{ ligne.solde < 0 ? formaterMontant(-ligne.solde) : '' }}</td>
          </tr>
        </tbody>
        <tfoot>
          <tr>
            <td colspan="2">
              Totaux
              <span class="statut" :class="balance.equilibree ? 'statut--ok' : 'statut--ko'">
                {{ balance.equilibree ? 'Équilibrée' : 'Déséquilibrée' }}
              </span>
            </td>
            <td class="montant">{{ formaterMontant(balance.totalDebit) }}</td>
            <td class="montant">{{ formaterMontant(balance.totalCredit) }}</td>
            <td colspan="2"></td>
          </tr>
        </tfoot>
      </table>
      <p v-else class="vide">Aucun mouvement : <RouterLink to="/ecritures">saisissez une écriture</RouterLink>.</p>
    </template>
  </section>
</template>
