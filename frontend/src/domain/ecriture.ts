import { enCentimes } from './montant'

export const JOURNAUX = {
  AC: 'Achats',
  VE: 'Ventes',
  BQ: 'Banque',
  OD: 'Opérations diverses',
} as const

export type Journal = keyof typeof JOURNAUX

export interface LigneEcriture {
  compte: string
  debit: number
  credit: number
}

export interface Ecriture {
  id: string
  date: string
  journal: Journal
  libelle: string
  lignes: LigneEcriture[]
  totalDebit: number
  totalCredit: number
}

/** Ligne en cours de saisie : un champ vide vaut null. */
export interface LigneSaisie {
  compte: string
  debit: number | null
  credit: number | null
}

export interface NouvelleEcriture {
  date: string
  journal: Journal
  libelle: string
  lignes: LigneSaisie[]
}

export interface Totaux {
  debit: number
  credit: number
  /** débit - crédit ; 0 si l'écriture est équilibrée */
  ecart: number
}

export function totaux(lignes: readonly LigneSaisie[]): Totaux {
  const debit = lignes.reduce((somme, l) => somme + enCentimes(l.debit), 0)
  const credit = lignes.reduce((somme, l) => somme + enCentimes(l.credit), 0)
  return { debit: debit / 100, credit: credit / 100, ecart: (debit - credit) / 100 }
}

/** Une ligne porte soit un débit, soit un crédit, strictement positif. */
export function ligneValide(ligne: LigneSaisie): boolean {
  const auDebit = enCentimes(ligne.debit) > 0
  const auCredit = enCentimes(ligne.credit) > 0
  const sansNegatif = enCentimes(ligne.debit) >= 0 && enCentimes(ligne.credit) >= 0
  return ligne.compte !== '' && sansNegatif && auDebit !== auCredit
}

/** Prépare une ligne pour l'envoi : montants arrondis au centime, côté vide = null. */
export function normaliserLigne(ligne: LigneSaisie): LigneSaisie {
  const montant = (valeur: number | null) => (enCentimes(valeur) > 0 ? enCentimes(valeur) / 100 : null)
  return { compte: ligne.compte, debit: montant(ligne.debit), credit: montant(ligne.credit) }
}

/** Partie double : au moins deux lignes valides et total débit = total crédit. */
export function estEquilibree(lignes: readonly LigneSaisie[]): boolean {
  const t = totaux(lignes)
  return lignes.length >= 2 && lignes.every(ligneValide) && t.debit > 0 && t.ecart === 0
}
