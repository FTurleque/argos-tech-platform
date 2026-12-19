// Espaces de l'utilisateur, leurs membres et leurs invitations (ACC-03, ACC-05, ACC-20 à ACC-23) : appels de
// `/api/v1/espaces` et `/api/v1/invitations`, par le point d'appel commun `appelerApi`. Aucune règle métier ici
// (arc42 §5.1) : l'appartenance et les droits sont décidés par le serveur ; le rôle sert seulement à ne pas proposer une
// commande que le serveur refuserait.
import { appelerApi } from './client'
import { avecIdentifiants } from './identifiants'

const ESPACE = "Identifiant d'espace"
const MEMBRE = 'Identifiant de membre'
const INVITATION = "Identifiant d'invitation"

/** Rôles d'un compte dans un espace (énumération `Role` du serveur), dans l'ordre croissant des droits. */
export const ROLES_ESPACE = ['LECTEUR', 'CONTRIBUTEUR', 'ADMINISTRATEUR'] as const

export type RoleEspace = (typeof ROLES_ESPACE)[number]

/** Espace vu par un de ses membres (schéma `EspaceDeCompte`). */
export interface EspaceDeCompte {
  id: string
  nom: string
  role: RoleEspace
  creeLe: string
}

/** Membre d'un espace (schéma `Membre`). */
export interface MembreEspace {
  compteId: string
  nomAffiche: string | null
  role: RoleEspace
  depuis: string
}

/** Invitation à rejoindre un espace (schéma `Invitation`) ; `etat` : `EN_ATTENTE`, `ACCEPTEE` ou `REVOQUEE`. */
export interface InvitationEspace {
  id: string
  espaceId: string
  /** Nom de l'espace ; absent d'une invitation que la personne ne peut plus accepter. */
  espaceNom: string | null
  email: string
  role: RoleEspace
  etat: string
  invitePar: string | null
  creeLe: string
  expireLe: string
}

/** Nom donné à un espace, créé ou renommé (schéma `NouvelEspace`). */
export interface NomEspace {
  nom: string
}

/** Rôle demandé pour un membre (schéma `ChangementRole`). */
export interface ChangementRole {
  role: RoleEspace
}

/** Personne à inviter et son rôle (schéma `NouvelleInvitation`). */
export interface NouvelleInvitation {
  email: string
  role: RoleEspace
}

/** Page d'invitations, émises par un espace ou reçues (schéma `PageInvitation`), au format des listes paginées (ARCH-0059). */
export interface PageInvitations {
  items: InvitationEspace[]
  /** Numéro de page, à partir de 0. */
  page: number
  /** Taille de page appliquée par le serveur. */
  size: number
  /** Nombre total d'invitations de la liste. */
  total: number
}

/** Espaces dont l'utilisateur est membre, avec son rôle dans chacun. */
export function fetchEspaces(signal?: AbortSignal): Promise<EspaceDeCompte[]> {
  return appelerApi<EspaceDeCompte[]>('/api/v1/espaces', { signal })
}

/** Espace dont l'utilisateur est membre ; 404 pour un espace inconnu ou dont il n'est pas membre. */
export function fetchEspace(espaceId: string, signal?: AbortSignal): Promise<EspaceDeCompte> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<EspaceDeCompte>(`/api/v1/espaces/${espace}`, { signal }),
  )
}

/** Crée un espace, dont l'utilisateur devient administrateur. */
export function creerEspace(nom: string): Promise<EspaceDeCompte> {
  const demande: NomEspace = { nom }
  return appelerApi<EspaceDeCompte>('/api/v1/espaces', { methode: 'POST', corps: demande })
}

/** Renomme un espace (administrateur de l'espace). */
export function renommerEspace(espaceId: string, nom: string): Promise<EspaceDeCompte> {
  const demande: NomEspace = { nom }
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<EspaceDeCompte>(`/api/v1/espaces/${espace}/nom`, { methode: 'PUT', corps: demande }),
  )
}

/** Retire l'utilisateur de l'espace ; 409 `DERNIER_ADMINISTRATEUR` pour le seul administrateur. */
export function quitterEspace(espaceId: string): Promise<void> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<void>(`/api/v1/espaces/${espace}/depart`, { methode: 'POST' }),
  )
}

/** Membres de l'espace (tout membre). */
export function fetchMembres(espaceId: string): Promise<MembreEspace[]> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<MembreEspace[]>(`/api/v1/espaces/${espace}/membres`),
  )
}

/** Change le rôle d'un membre (administrateur de l'espace). */
export function changerRole(espaceId: string, compteId: string, role: RoleEspace): Promise<MembreEspace> {
  const demande: ChangementRole = { role }
  return avecIdentifiants(MEMBRE, [espaceId, compteId], ([espace, compte]) =>
    appelerApi<MembreEspace>(`/api/v1/espaces/${espace}/membres/${compte}/role`, { methode: 'PUT', corps: demande }),
  )
}

/** Retire un membre de l'espace (administrateur de l'espace). */
export function retirerMembre(espaceId: string, compteId: string): Promise<void> {
  return avecIdentifiants(MEMBRE, [espaceId, compteId], ([espace, compte]) =>
    appelerApi<void>(`/api/v1/espaces/${espace}/membres/${compte}`, { methode: 'DELETE' }),
  )
}

/** Page des invitations de l'espace, tous états confondus (administrateur de l'espace). */
export function fetchInvitations(espaceId: string, page: number): Promise<PageInvitations> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<PageInvitations>(`/api/v1/espaces/${espace}/invitations?page=${page}`),
  )
}

/** Invite une adresse e-mail dans l'espace (administrateur de l'espace) ; aucun e-mail n'est envoyé. */
export function inviter(espaceId: string, demande: NouvelleInvitation): Promise<InvitationEspace> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<InvitationEspace>(`/api/v1/espaces/${espace}/invitations`, { methode: 'POST', corps: demande }),
  )
}

/** Révoque une invitation en attente (administrateur de l'espace). */
export function revoquerInvitation(espaceId: string, invitationId: string): Promise<void> {
  return avecIdentifiants(INVITATION, [espaceId, invitationId], ([espace, invitation]) =>
    appelerApi<void>(`/api/v1/espaces/${espace}/invitations/${invitation}`, { methode: 'DELETE' }),
  )
}

/** Page des invitations en attente adressées à l'e-mail vérifié de l'utilisateur. */
export function fetchInvitationsRecues(page: number): Promise<PageInvitations> {
  return appelerApi<PageInvitations>(`/api/v1/invitations?page=${page}`)
}

/** Accepte une invitation reçue ; renvoie l'espace rejoint. */
export function accepterInvitation(invitationId: string): Promise<EspaceDeCompte> {
  return avecIdentifiants(INVITATION, [invitationId], ([invitation]) =>
    appelerApi<EspaceDeCompte>(`/api/v1/invitations/${invitation}/acceptation`, { methode: 'POST' }),
  )
}
