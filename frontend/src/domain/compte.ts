export interface Compte {
  id: string
  numero: string
  libelle: string
  classe: number
}

export interface NouveauCompte {
  numero: string
  libelle: string
}

/** Classes du Plan Comptable Général (premier chiffre du numéro de compte). */
export const CLASSES_PCG: Readonly<Record<number, string>> = {
  1: 'Capitaux',
  2: 'Immobilisations',
  3: 'Stocks et en-cours',
  4: 'Tiers',
  5: 'Financiers',
  6: 'Charges',
  7: 'Produits',
  8: 'Comptes spéciaux',
}

/** Même règle que le domaine backend : 3 à 8 chiffres, commençant par 1 à 8. */
export function numeroCompteValide(numero: string): boolean {
  return /^[1-8][0-9]{2,7}$/.test(numero.trim())
}
