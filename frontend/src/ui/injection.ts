import { inject, type InjectionKey } from 'vue'
import type { ComptabiliteApi } from '../application/ComptabiliteApi'

export const CLE_COMPTABILITE_API: InjectionKey<ComptabiliteApi> = Symbol('ComptabiliteApi')

/** Les vues reçoivent le port, jamais l'adaptateur concret. */
export function useComptabiliteApi(): ComptabiliteApi {
  const api = inject(CLE_COMPTABILITE_API)
  if (!api) {
    throw new Error('ComptabiliteApi non fournie : voir la racine de composition (main.ts)')
  }
  return api
}
