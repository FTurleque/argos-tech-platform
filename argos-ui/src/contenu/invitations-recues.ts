// Nombre d'invitations reçues, montré par « Espaces » dans le menu (AFF-10-S2). Lu à l'ouverture de la session et après une
// acceptation, jamais en boucle. Un échec de lecture ne montre aucun nombre : la page « Espaces » dit l'erreur.
import { reactive } from 'vue'
import { fetchInvitationsRecues, type PageInvitations } from '../api/espaces'
import { nombrePages } from '../api/pagination'
import { suiteDeLectures } from './lectures'

export const etatInvitations = reactive({ nombre: 0 })

const nouvelleLecture = suiteDeLectures()

/** Session fermée ou compte changé : le nombre du compte précédent ne reste pas, même si sa lecture aboutit. */
export function oublierInvitations(): void {
  nouvelleLecture()
  etatInvitations.nombre = 0
}

/** Page demandée, ou la dernière quand la liste s'est raccourcie depuis : une page vide cacherait les invitations restantes. */
async function lirePage(page: number): Promise<PageInvitations> {
  const lue = await fetchInvitationsRecues(page)
  const derniere = nombrePages(lue.total, lue.size) - 1
  return page > derniere ? fetchInvitationsRecues(derniere) : lue
}

/**
 * Lit une page des invitations reçues et met le nombre du menu à jour. La lecture ne s'annule pas avec la vue qui la demande : le
 * nombre appartient au menu.
 */
export async function lireInvitationsRecues(page = 0): Promise<PageInvitations> {
  const estDerniere = nouvelleLecture()
  const recues = await lirePage(page)
  if (estDerniere()) etatInvitations.nombre = recues.total
  return recues
}

/** Lecture à l'ouverture de la session : le compte précédent est oublié, un échec laisse le menu sans nombre. */
export async function compterInvitationsRecues(): Promise<void> {
  oublierInvitations()
  try {
    await lireInvitationsRecues()
  } catch {
    // Le menu reste sans nombre : la page « Espaces » relit les invitations et affiche l'échec.
  }
}
