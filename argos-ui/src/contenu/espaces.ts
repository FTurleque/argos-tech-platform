// Libellés et saisies des écrans « Espaces » (ACC-23, RAD-11). Module pur, sans appel réseau : testé par `node --test`.
import type { InvitationEspace, MembreEspace, RoleEspace } from '../api/espaces'
import { introuvableOuInterdit } from '../api/statuts-http.ts'

const LIBELLES_ROLE: Readonly<Record<RoleEspace, string>> = {
  LECTEUR: 'Lecteur',
  CONTRIBUTEUR: 'Contributeur',
  ADMINISTRATEUR: 'Administrateur',
}

const LIBELLES_ETAT: Readonly<Record<string, string>> = {
  EN_ATTENTE: 'En attente',
  ACCEPTEE: 'Acceptée',
  REVOQUEE: 'Révoquée',
}

/** Partie de la page d'un espace, portée par la requête `?partie=`. */
export type PartieEspace = 'membres' | 'invitations' | 'radar' | 'reglementaire'

export const LIBELLES_PARTIE: Readonly<Record<PartieEspace, string>> = {
  membres: 'Membres',
  invitations: 'Invitations',
  radar: 'Radar',
  reglementaire: 'Réglementaire',
}

export function libelleRole(role: RoleEspace): string {
  return LIBELLES_ROLE[role] ?? role
}

export function nomMembre(membre: Pick<MembreEspace, 'nomAffiche'>): string {
  return membre.nomAffiche?.trim() || 'Membre sans nom'
}

/** Parties proposées selon le rôle : « Invitations » à l'administrateur seulement, seul à pouvoir les lire. */
export function partiesProposees(role: RoleEspace): PartieEspace[] {
  return role === 'ADMINISTRATEUR' ? ['membres', 'invitations', 'radar', 'reglementaire'] : ['membres', 'radar', 'reglementaire']
}

/** Partie demandée par l'adresse si le rôle la propose, sinon « Membres ». */
export function partieDemandee(valeur: unknown, role: RoleEspace): PartieEspace {
  return partiesProposees(role).find((partie) => partie === valeur) ?? 'membres'
}

/** État d'une invitation ; une invitation en attente dont la date est passée est « Expirée ». */
export function libelleEtatInvitation(invitation: Pick<InvitationEspace, 'etat' | 'expireLe'>, maintenant: Date): string {
  if (invitation.etat === 'EN_ATTENTE' && new Date(invitation.expireLe) <= maintenant) return 'Expirée'
  return LIBELLES_ETAT[invitation.etat] ?? invitation.etat
}

/** Date d'un horodatage de l'API, « 12/12/2026 » ; vide s'il est illisible. */
export function dateCourte(horodatage: string): string {
  const date = new Date(horodatage)
  return Number.isNaN(date.getTime()) ? '' : date.toLocaleDateString('fr-FR')
}

/** Jours de rappel du plus lointain au jour même. */
export function joursDecroissants(jours: readonly number[]): number[] {
  return [...jours].sort((premier, second) => second - premier)
}

/** Rappels du plus lointain au jour même : « J-30, J-7, J0 ». */
export function libelleRappels(jours: readonly number[]): string {
  return joursDecroissants(jours).map((jour) => (jour === 0 ? 'J0' : `J-${jour}`)).join(', ')
}

/**
 * Jours saisis, séparés par une virgule, un point-virgule ou un espace ; `null` si un élément n'est pas un nombre entier
 * ou si la saisie est vide. Le nombre de jours et leurs bornes sont contrôlés par le serveur.
 */
export function joursDeSaisie(saisie: string): number[] | null {
  const elements = saisie.split(/[\s,;]+/).filter((element) => element !== '')
  if (elements.length === 0 || !elements.every((element) => /^\d{1,6}$/.test(element))) return null
  return elements.map(Number)
}

/** Vrai si un refus montre que les droits de la personne sur l'espace ne sont plus ceux que la page affiche. */
export function droitsChanges(echec: unknown): boolean {
  const refus = echec as { status?: number; code?: string } | null | undefined
  return introuvableOuInterdit(refus?.status) || refus?.code === 'DEPART_A_REFAIRE'
}
