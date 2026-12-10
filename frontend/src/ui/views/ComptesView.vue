<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { messageErreur } from '../../application/ComptabiliteApi'
import { CLASSES_PCG, numeroCompteValide, type Compte } from '../../domain/compte'
import { useComptabiliteApi } from '../injection'

const api = useComptabiliteApi()

const comptes = ref<Compte[]>([])
const chargement = ref(true)
const envoi = ref(false)
const erreur = ref('')
const saisie = reactive({ numero: '', libelle: '' })

const numeroValide = computed(() => numeroCompteValide(saisie.numero))
const classeSaisie = computed(() =>
  numeroValide.value ? `Classe ${saisie.numero.trim()[0]} · ${CLASSES_PCG[Number(saisie.numero.trim()[0])]}` : '',
)
const peutAjouter = computed(() => numeroValide.value && saisie.libelle.trim() !== '' && !envoi.value)

async function charger() {
  chargement.value = true
  try {
    comptes.value = await api.listerComptes()
    erreur.value = ''
  } catch (e) {
    erreur.value = messageErreur(e)
  } finally {
    chargement.value = false
  }
}

async function ajouter() {
  envoi.value = true
  try {
    await api.ouvrirCompte({ numero: saisie.numero.trim(), libelle: saisie.libelle.trim() })
    saisie.numero = ''
    saisie.libelle = ''
    await charger()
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
    <h1>Plan comptable</h1>
    <p class="intro">
      Les comptes sur lesquels passer les écritures. Le premier chiffre du numéro donne la classe du compte.
    </p>

    <form class="carte formulaire" @submit.prevent="ajouter">
      <label>
        Numéro
        <input v-model="saisie.numero" placeholder="512" inputmode="numeric" maxlength="8" autocomplete="off" />
      </label>
      <label class="formulaire__large">
        Libellé
        <input v-model="saisie.libelle" placeholder="Banque" maxlength="255" autocomplete="off" />
      </label>
      <button type="submit" :disabled="!peutAjouter">Ajouter le compte</button>
      <p class="indice">{{ classeSaisie || '3 à 8 chiffres, commençant par 1 à 8' }}</p>
    </form>

    <p v-if="erreur" class="erreur" role="alert">{{ erreur }}</p>

    <table v-if="comptes.length" class="carte tableau">
      <thead>
        <tr>
          <th>Numéro</th>
          <th>Libellé</th>
          <th>Classe</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="compte in comptes" :key="compte.id">
          <td class="code">{{ compte.numero }}</td>
          <td>{{ compte.libelle }}</td>
          <td class="discret">{{ compte.classe }} · {{ CLASSES_PCG[compte.classe] }}</td>
        </tr>
      </tbody>
    </table>
    <p v-else-if="!chargement && !erreur" class="vide">
      Aucun compte pour l'instant. Pour commencer : 512 Banque, 411 Clients, 706 Prestations de services.
    </p>
  </section>
</template>
