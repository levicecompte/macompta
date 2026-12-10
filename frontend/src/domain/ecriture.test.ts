import { describe, expect, it } from 'vitest'
import { estEquilibree, ligneValide, totaux, type LigneSaisie } from './ecriture'

const ligne = (compte: string, debit: number | null, credit: number | null): LigneSaisie => ({ compte, debit, credit })

describe('écriture en partie double', () => {
  it('additionne sans erreur d’arrondi flottant', () => {
    const t = totaux([ligne('607', 0.1, null), ligne('607', 0.2, null), ligne('401', null, 0.3)])
    expect(t).toEqual({ debit: 0.3, credit: 0.3, ecart: 0 })
  })

  it('accepte une écriture équilibrée', () => {
    expect(estEquilibree([ligne('607', 100, null), ligne('44566', 20, null), ligne('401', null, 120)])).toBe(true)
  })

  it('refuse une écriture déséquilibrée ou incomplète', () => {
    expect(estEquilibree([ligne('512', 10, null), ligne('706', null, 9.99)])).toBe(false)
    expect(estEquilibree([ligne('512', 10, null)])).toBe(false)
    expect(estEquilibree([ligne('512', 10, null), ligne('', null, 10)])).toBe(false)
  })

  it('une ligne est soit au débit, soit au crédit', () => {
    expect(ligneValide(ligne('512', 10, null))).toBe(true)
    expect(ligneValide(ligne('512', 10, 10))).toBe(false)
    expect(ligneValide(ligne('512', null, null))).toBe(false)
    expect(ligneValide(ligne('512', -5, null))).toBe(false)
  })
})
