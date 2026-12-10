export interface LigneBalance {
  compte: string
  libelle: string
  totalDebit: number
  totalCredit: number
  /** positif = solde débiteur, négatif = solde créditeur */
  solde: number
}

export interface Balance {
  lignes: LigneBalance[]
  totalDebit: number
  totalCredit: number
  equilibree: boolean
}
