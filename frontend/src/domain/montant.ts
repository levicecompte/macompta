/**
 * Les montants sont additionnés en centimes entiers : 0.1 + 0.2 !== 0.3 en virgule flottante,
 * ce qui est inacceptable pour vérifier l'équilibre d'une écriture.
 * Accepte aussi '' (champ de saisie vidé) et null, comptés comme zéro.
 */
export function enCentimes(montant: number | string | null | undefined): number {
  const valeur = Number(montant ?? 0)
  return Number.isFinite(valeur) ? Math.round(valeur * 100) : 0
}

const euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' })

export function formaterMontant(montant: number): string {
  return euros.format(montant)
}
