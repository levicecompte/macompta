import type { Balance } from '../domain/balance'
import type { Compte, NouveauCompte } from '../domain/compte'
import type { Ecriture, NouvelleEcriture } from '../domain/ecriture'

/**
 * Port : ce dont l'interface a besoin, sans savoir comment c'est obtenu
 * (HTTP aujourd'hui, un faux en mémoire dans un test, autre chose demain).
 */
export interface ComptabiliteApi {
  listerComptes(): Promise<Compte[]>
  ouvrirCompte(compte: NouveauCompte): Promise<Compte>
  listerEcritures(): Promise<Ecriture[]>
  saisirEcriture(ecriture: NouvelleEcriture): Promise<Ecriture>
  consulterBalance(): Promise<Balance>
}

export interface ErreurChamp {
  champ: string
  message: string
}

/** Erreur renvoyée par le port, indépendante du transport. */
export class ErreurApi extends Error {
  readonly statut: number
  readonly champs: ErreurChamp[]

  constructor(message: string, statut: number, champs: ErreurChamp[] = []) {
    super(message)
    this.name = 'ErreurApi'
    this.statut = statut
    this.champs = champs
  }
}

export function messageErreur(erreur: unknown): string {
  if (erreur instanceof ErreurApi) {
    const details = erreur.champs.map((c) => `${c.champ} : ${c.message}`)
    return [erreur.message, ...details].join(' — ')
  }
  return erreur instanceof Error ? erreur.message : String(erreur)
}
