// Messages d'erreur et motifs d'annulation partagés par l'écran de recherche et ses sections.
import { ApiError } from '../../api/client'
import { messageErreur } from '../../api/recherche-criteres'

/** Vrai quand le chargement a été abandonné au profit d'un plus récent ou de la sortie de l'écran. */
export function estAnnule(echec: unknown): boolean {
  return echec instanceof ApiError && echec.motif === 'ANNULE'
}

/** Message affiché pour l'échec d'une opération de l'écran ; le délai dépassé a son propre texte. */
export function texteErreur(operation: Parameters<typeof messageErreur>[0], echec: unknown): string {
  if (echec instanceof ApiError && echec.motif === 'DELAI_DEPASSE') {
    return "Le serveur ARGOS n'a pas répondu à temps. Précisez les mots ou les filtres, puis relancez."
  }
  if (echec instanceof ApiError) return messageErreur(operation, echec.status, echec.message)
  return 'Erreur inattendue.'
}
