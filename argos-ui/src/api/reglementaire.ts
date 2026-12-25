// Veille réglementaire d'un espace (REG-04 à REG-08, REG-11 à REG-13) : domaines, règles, experts, rappels, fiches et
// calendrier, par le point d'appel commun `appelerApi`. Aucune règle métier ici (arc42 §5.1) : le serveur décide des
// droits de l'administrateur et de l'expert, de l'ordre du suivi et de la validité de chaque saisie.
import { appelerApi } from './client'
import { avecIdentifiants } from './identifiants'

const ESPACE = "Identifiant d'espace"
const FICHE = 'Identifiant de fiche'

/** Nombre de fiches demandées, le plus grand que le serveur accepte : la liste n'est pas paginée. */
export const LIMITE_FICHES = 200

/** En-tête de réponse de la liste des fiches, de valeur `true` quand d'autres fiches visibles répondent aux filtres. */
const EN_TETE_FICHES_RESTANTES = 'Argos-Fiches-Restantes'

/** Types de règle de rattachement d'un texte à un domaine (énumération `TypeRegle` du serveur). */
export const TYPES_REGLE = ['MOT_CLE', 'NATURE', 'MINISTERE', 'NOR', 'CODE'] as const

export type TypeRegle = (typeof TYPES_REGLE)[number]

/** Règle de rattachement d'un domaine (schéma `Regle`). */
export interface RegleDomaine {
  type: TypeRegle
  valeur: string
}

/** Expert désigné d'un domaine (schéma `Expert`). */
export interface ExpertDomaine {
  compteId: string
  email: string | null
}

/** Domaine métier d'un espace (schéma `DomaineMetier`). */
export interface DomaineMetier {
  code: string
  libelle: string
  regles: RegleDomaine[]
  experts: ExpertDomaine[]
}

/** Libellé donné à un domaine (schéma `SaisieDomaineMetier`). */
export interface SaisieDomaine {
  libelle: string
}

/** Règles d'un domaine, remplacées ensemble (schéma `ReglesDictionnaire`). */
export interface ReglesDomaine {
  regles: RegleDomaine[]
}

/** Comptes experts d'un domaine, remplacés ensemble (schéma `ExpertsDomaine`). */
export interface ExpertsDomaine {
  comptes: string[]
}

/** Jours de rappel avant une entrée en vigueur (schéma `RappelsReglementaires`). */
export interface RappelsReglementaires {
  rappelsJours: number[]
}

/** Code consolidé modifié par un texte (schéma `Code`). */
export interface CodeModifie {
  identifiant: string
  libelle: string | null
}

/** Texte officiel analysé (schéma `Texte`). */
export interface TexteOfficiel {
  identifiant: string
  nature: string | null
  numero: string | null
  nor: string | null
  ministere: string | null
  titre: string
  datePublication: string
  codesModifies: CodeModifie[]
  lienPublie: string | null
  lienConsolide: string | null
}

/** Domaine rattaché à une fiche, avec l'origine du rattachement (schéma `DomaineRattache`). */
export interface DomaineRattache {
  code: string
  libelle: string
  origine: string
  confiance: number | null
  motif: string | null
}

/** Demande d'évolution associée à une fiche (schéma `Demande`). */
export interface DemandeAssociee {
  adresse: string
  forge: string
  etat: string | null
}

/** Événement de l'historique d'une fiche ; `detail` est un objet JSON (schéma `EvenementHistorique`). */
export interface EvenementFiche {
  action: string
  detail: string | null
  auteur: string | null
  le: string
}

export type EtatValidation = 'EN_ATTENTE_VALIDATION' | 'VALIDEE' | 'REJETEE'

export type EtatSuivi = 'NOUVEAU' | 'EN_ANALYSE' | 'SANS_IMPACT' | 'IMPACT_PRODUIT' | 'SPECIFIE' | 'LIVRE'

/** Fiche d'analyse d'un texte officiel (schéma `FicheAnalyse`). */
export interface FicheAnalyse {
  id: string
  espaceId: string
  texte: TexteOfficiel
  etatValidation: EtatValidation
  etatSuivi: EtatSuivi
  libelleSuivi: string
  resume: string | null
  resumeOrigine: string
  mentionIa: string | null
  dateEffet: string | null
  dateEffetOrigine: string | null
  dateEffetLibelle: string
  motifDateEffet: string | null
  dateEffetIa: string | null
  articlesModifies: string[]
  domaines: DomaineRattache[]
  demande: DemandeAssociee | null
  decideLe: string | null
  peutExpertiser: boolean
  mentionValidation: string
  mentionAvisJuridique: string
  mentionSource: string
  historique: EvenementFiche[]
}

/** Page du calendrier des entrées en vigueur (schéma `PageFicheAnalyse`). */
export interface PageCalendrier {
  items: FicheAnalyse[]
  page: number
  size: number
  total: number
}

/** Correction d'une fiche en attente ; un champ absent reste inchangé (schéma `CorrectionFiche`). */
export interface CorrectionFiche {
  resume?: string
  dateEffet?: string
  dateEffetAConfirmer?: boolean
  domaines?: string[]
}

/** Motif du rejet d'une fiche (schéma `RejetFiche`). */
export interface RejetFiche {
  motif: string
}

/** État de suivi demandé (schéma `TransitionFiche`). */
export interface TransitionFiche {
  etat: EtatSuivi
}

/** Ticket ou demande de fusion à associer (schéma `DemandeEvolution`). */
export interface DemandeEvolution {
  adresse: string
}

/** Domaines de l'espace, avec leurs règles et leurs experts (tout membre). */
export function fetchDomaines(espaceId: string): Promise<DomaineMetier[]> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<DomaineMetier[]>(`/api/v1/reglementaire/espaces/${espace}/domaines`),
  )
}

/** Crée un domaine ou change son libellé (administrateur de l'espace). */
export function enregistrerDomaine(espaceId: string, code: string, libelle: string): Promise<DomaineMetier> {
  const corps: SaisieDomaine = { libelle }
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<DomaineMetier>(`/api/v1/reglementaire/espaces/${espace}/domaines/${encodeURIComponent(code)}`, {
      methode: 'PUT',
      corps,
    }),
  )
}

/** Supprime un domaine, ses règles, ses experts et ses rattachements (administrateur de l'espace). */
export function supprimerDomaine(espaceId: string, code: string): Promise<void> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<void>(`/api/v1/reglementaire/espaces/${espace}/domaines/${encodeURIComponent(code)}`, { methode: 'DELETE' }),
  )
}

/** Remplace les règles d'un domaine (administrateur de l'espace). */
export function remplacerRegles(espaceId: string, code: string, regles: RegleDomaine[]): Promise<DomaineMetier> {
  const corps: ReglesDomaine = { regles }
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<DomaineMetier>(`/api/v1/reglementaire/espaces/${espace}/domaines/${encodeURIComponent(code)}/regles`, {
      methode: 'PUT',
      corps,
    }),
  )
}

/** Remplace les experts d'un domaine (administrateur de l'espace). */
export function remplacerExperts(espaceId: string, code: string, comptes: string[]): Promise<DomaineMetier> {
  const corps: ExpertsDomaine = { comptes }
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<DomaineMetier>(`/api/v1/reglementaire/espaces/${espace}/domaines/${encodeURIComponent(code)}/experts`, {
      methode: 'PUT',
      corps,
    }),
  )
}

/** Jours de rappel avant une entrée en vigueur (tout membre). */
export function fetchRappelsReglementaires(espaceId: string): Promise<RappelsReglementaires> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<RappelsReglementaires>(`/api/v1/reglementaire/espaces/${espace}/rappels`),
  )
}

/** Remplace les jours de rappel avant une entrée en vigueur (administrateur de l'espace). */
export function modifierRappelsReglementaires(espaceId: string, rappelsJours: number[]): Promise<RappelsReglementaires> {
  const corps: RappelsReglementaires = { rappelsJours }
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<RappelsReglementaires>(`/api/v1/reglementaire/espaces/${espace}/rappels`, { methode: 'PUT', corps }),
  )
}

/** Filtres de la liste des fiches ; une valeur vide ne filtre pas. */
export interface FiltresFiches {
  etat: EtatValidation | ''
  domaine: string
}

/** Fiches lues d'un espace, et signalement du serveur que d'autres fiches visibles répondent aux filtres. */
export interface ListeFiches {
  fiches: FicheAnalyse[]
  restantes: boolean
}

/**
 * Fiches de l'espace visibles de la personne, de la publication la plus récente à la plus ancienne, `LIMITE_FICHES` au
 * plus. Le serveur signale le reste par un en-tête de réponse (REG-21).
 */
export function fetchFiches(espaceId: string, filtres: FiltresFiches): Promise<ListeFiches> {
  return avecIdentifiants(ESPACE, [espaceId], async ([espace]) => {
    const parametres = new URLSearchParams({ limite: String(LIMITE_FICHES) })
    if (filtres.etat) parametres.set('etat', filtres.etat)
    if (filtres.domaine) parametres.set('domaine', filtres.domaine)
    const { corps, entetes } = await appelerApi<FicheAnalyse[]>(`/api/v1/reglementaire/fiches?espace=${espace}&${parametres}`, {
      entetesRendus: [EN_TETE_FICHES_RESTANTES],
    })
    return { fiches: corps, restantes: entetes[EN_TETE_FICHES_RESTANTES] === 'true' }
  })
}

/** Fiche et son historique. */
export function fetchFiche(ficheId: string): Promise<FicheAnalyse> {
  return avecIdentifiants(FICHE, [ficheId], ([fiche]) => appelerApi<FicheAnalyse>(`/api/v1/reglementaire/fiches/${fiche}`))
}

/** Corrige une fiche en attente (expert d'un de ses domaines). */
export function corrigerFiche(ficheId: string, corps: CorrectionFiche): Promise<FicheAnalyse> {
  return avecIdentifiants(FICHE, [ficheId], ([fiche]) =>
    appelerApi<FicheAnalyse>(`/api/v1/reglementaire/fiches/${fiche}`, { methode: 'PUT', corps }),
  )
}

/** Valide une fiche : les membres de l'espace la voient et le texte passe en analyse. */
export function validerFiche(ficheId: string): Promise<FicheAnalyse> {
  return avecIdentifiants(FICHE, [ficheId], ([fiche]) =>
    appelerApi<FicheAnalyse>(`/api/v1/reglementaire/fiches/${fiche}/validation`, { methode: 'POST' }),
  )
}

/** Rejette une fiche en attente : elle n'est jamais diffusée. */
export function rejeterFiche(ficheId: string, motif: string): Promise<FicheAnalyse> {
  const corps: RejetFiche = { motif }
  return avecIdentifiants(FICHE, [ficheId], ([fiche]) =>
    appelerApi<FicheAnalyse>(`/api/v1/reglementaire/fiches/${fiche}/rejet`, { methode: 'POST', corps }),
  )
}

/** Fait avancer le suivi du texte dans l'espace. */
export function avancerFiche(ficheId: string, etat: EtatSuivi): Promise<FicheAnalyse> {
  const corps: TransitionFiche = { etat }
  return avecIdentifiants(FICHE, [ficheId], ([fiche]) =>
    appelerApi<FicheAnalyse>(`/api/v1/reglementaire/fiches/${fiche}/transitions`, { methode: 'POST', corps }),
  )
}

/** Associe un ticket ou une demande de fusion GitHub ou GitLab à un texte qui a un impact sur un produit. */
export function associerDemande(ficheId: string, adresse: string): Promise<FicheAnalyse> {
  const corps: DemandeEvolution = { adresse }
  return avecIdentifiants(FICHE, [ficheId], ([fiche]) =>
    appelerApi<FicheAnalyse>(`/api/v1/reglementaire/fiches/${fiche}/demande-evolution`, { methode: 'PUT', corps }),
  )
}

/** Page des entrées en vigueur des douze mois à venir, dans l'ordre des dates d'effet. */
export function fetchCalendrier(espaceId: string, page: number): Promise<PageCalendrier> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<PageCalendrier>(`/api/v1/reglementaire/calendrier?espace=${espace}&page=${page}`),
  )
}
