import { ErreurApi, type ComptabiliteApi, type ErreurChamp } from '../application/ComptabiliteApi'
import type { Balance } from '../domain/balance'
import type { Compte, NouveauCompte } from '../domain/compte'
import type { Ecriture, NouvelleEcriture } from '../domain/ecriture'

/** Réponse d'erreur RFC 7807 renvoyée par le backend Spring Boot. */
interface ProblemDetail {
  title?: string
  detail?: string
  erreurs?: ErreurChamp[]
}

/** Adaptateur : implémente le port ComptabiliteApi via l'API REST du backend. */
export class HttpComptabiliteApi implements ComptabiliteApi {
  private readonly baseUrl: string

  constructor(baseUrl = '/api') {
    this.baseUrl = baseUrl
  }

  listerComptes(): Promise<Compte[]> {
    return this.requete('GET', '/comptes')
  }

  ouvrirCompte(compte: NouveauCompte): Promise<Compte> {
    return this.requete('POST', '/comptes', compte)
  }

  listerEcritures(): Promise<Ecriture[]> {
    return this.requete('GET', '/ecritures')
  }

  saisirEcriture(ecriture: NouvelleEcriture): Promise<Ecriture> {
    return this.requete('POST', '/ecritures', ecriture)
  }

  consulterBalance(): Promise<Balance> {
    return this.requete('GET', '/balance')
  }

  private async requete<T>(methode: 'GET' | 'POST', chemin: string, corps?: unknown): Promise<T> {
    let reponse: Response
    try {
      reponse = await fetch(this.baseUrl + chemin, {
        method: methode,
        headers: corps === undefined ? undefined : { 'Content-Type': 'application/json' },
        body: corps === undefined ? undefined : JSON.stringify(corps),
      })
    } catch {
      throw new ErreurApi('Le serveur MaCompta est injoignable. Le backend est-il démarré ?', 0)
    }

    if (!reponse.ok) {
      const probleme = (await reponse.json().catch(() => ({}))) as ProblemDetail
      throw new ErreurApi(
        probleme.detail ?? probleme.title ?? `Erreur HTTP ${reponse.status}`,
        reponse.status,
        probleme.erreurs ?? [],
      )
    }
    return (await reponse.json()) as T
  }
}
