// Veille par profils et choix des profils actifs (PRF-01, PRF-02, décision Q-3 de `profils-veille`) :
// appels à `GET /api/v1/me/veille`, au catalogue des profils, aux préférences et aux abonnements (lecture,
// suspension, réactivation et suppression : ABO-07, ABO-08), tous
// par le point d'appel commun `appelerApi` du client REST. Aucune règle métier ici (arc42 §5.1) : l'union
// des profils et des abonnements PERSONAL, le dédoublonnage, les garde-fous et les droits sont calculés
// par le serveur.
import { appelerApi } from './client'

/** Réponse de `GET /api/v1/preferences` (schéma OpenAPI `PreferencesEffectives`). */
export interface PreferencesEffectives {
  miseEnPage: string
  miseEnPageChoisie: string | null
  miseEnPageIndisponible: boolean
  message: string | null
  profilsActifs: string[]
  profilsParDefaut: boolean
  profilsIndisponibles: string[]
  /** Profil affiché dans « Ma veille » et « Actualités » (PRF-22) ; absent d'un serveur antérieur. */
  profilAffiche?: string
  /** Présentation de « Ma veille » à appliquer : `DATE` (défaut) ou `PRIORITE` (PRF-14) ; absente d'un serveur antérieur. */
  presentation?: PresentationVeille
  /** Présentation enregistrée, nulle si jamais choisie. */
  presentationChoisie?: PresentationVeille | null
  /** Contenu des éléments à restituer : `FAITS` (défaut) ou `FAITS_ET_RESUME` (IAG-06) ; absent d'un serveur antérieur. */
  contenu?: ContenuVeille
  /** Contenu enregistré, nul si jamais choisi. */
  contenuChoisi?: ContenuVeille | null
  /** Thème d'affichage à appliquer : `SYSTEME` (défaut), `CLAIR` ou `SOMBRE` (AFF-12) ; absent d'un serveur antérieur. */
  theme?: ChoixTheme
  /** Thème enregistré, nul si jamais choisi. */
  themeChoisi?: ChoixTheme | null
}

/** Thème d'affichage du compte : celui du système, clair ou sombre (AFF-12). */
export type ChoixTheme = 'SYSTEME' | 'CLAIR' | 'SOMBRE'

/** Présentation de « Ma veille » : par date ou par priorité (PRF-14). */
export type PresentationVeille = 'DATE' | 'PRIORITE'

/** Contenu des éléments de veille : les faits seuls, ou les faits et un résumé produit par l'IA (IAG-06). */
export type ContenuVeille = 'FAITS' | 'FAITS_ET_RESUME'

/** Rubrique d'un profil actif portée par un élément (schéma `RubriqueElementVeille`). */
export interface RubriqueElementVeille {
  profil: string
  identifiant: string
  libelle: string
}

/** Projet des espaces de l'appelant concerné par un élément (schéma `ProjetConcerne`). */
export interface ProjetConcerne {
  projetId: string
  projet: string | null
  niveau: string | null
}

/** Motif d'un élément : sujet suivi ou abonnement pour lequel il est restitué (schéma `MotifVeille`, SUJ-10). */
export interface MotifVeille {
  /** `SUJET` ou `ABONNEMENT` (schéma `TypeMotifVeille`) ; une autre valeur reste affichable. */
  type: string
  /** Identifiant du sujet, ou de l'abonnement. */
  id: string
  /** Libellé de la fiche d'un sujet ; pour un abonnement, ses filtres sous forme de texte (`TECHNOLOGY=rust`). */
  libelle: string
}

/** Produit, version et nature d'une échéance du calendrier des sorties (schéma `EcheanceProduitVeille`, PRF-15). */
export interface EcheanceProduitVeille {
  produit: string
  version: string
  /** `SORTIE`, `CORRECTIF` ou `FIN_DE_SUPPORT` ; une autre valeur reste affichable. */
  nature: string
}

/**
 * Élément de la veille, restitué une seule fois (schéma `ElementVeilleProfils`). Titre, résumé et lien
 * viennent de la source : données externes, rendues comme texte ; le lien n'est cliquable qu'après `urlSure`.
 */
export interface ElementVeilleProfils {
  type: string
  id: string
  source: string | null
  identifiant: string | null
  titre: string | null
  resume: string | null
  gravite: string | null
  date: string | null
  dateEffet: string | null
  lien: string | null
  /** Profils actifs dont l'élément relève ; vide si seuls des abonnements PERSONAL le retiennent. */
  profils: string[]
  rubriques: RubriqueElementVeille[]
  /** Mentions obligatoires des garde-fous des profils actifs qui rangent l'élément. */
  gardeFous: string[]
  mentionValidation: string | null
  projets: ProjetConcerne[]
  /** Abonnements PERSONAL de l'appelant qui ont retenu l'élément (décision Q-3). */
  abonnements?: string[]
  /** Sujets suivis et abonnements pour lesquels l'élément est restitué (SUJ-10) ; absent d'un serveur antérieur. */
  motifs?: MotifVeille[]
  /** Détail d'une échéance de produit (type `ECHEANCE_PRODUIT`, PRF-15) ; absent pour les autres éléments. */
  echeance?: EcheanceProduitVeille | null
  /** Mention « produit par l'IA » quand le résumé vient du modèle (ADR-0023, IAG-05, IAG-06) ; absente sinon. */
  mentionIa?: string | null
  /** Mention de la source, de sa licence et de la date de mise à jour des données, si la source l'exige. */
  mentionSource?: string | null
  /** Faits de la source (PRF-11) ; absents d'un serveur antérieur. */
  faits?: FaitsElementVeille | null
}

/** Intervalle de versions touchées (schéma `PlageAffectee`) : `depuis` incluse, `avant` exclue, `jusqua` incluse. */
export interface PlageAffectee {
  depuis: string | null
  avant: string | null
  jusqua: string | null
}

/** Intervalles d'un paquet, en liste bornée (schéma `PlagesAffectees`) : ceux montrés et le nombre des autres. */
export interface PlagesAffectees {
  montrees: PlageAffectee[]
  autres: number
}

/** Versions d'un paquet, en liste bornée (schéma `VersionsListees`) : celles montrées et le nombre des autres. */
export interface VersionsListees {
  montrees: string[]
  autres: number
}

/** Paquet touché par un avis (schéma `PaquetTouche`). */
export interface PaquetTouche {
  paquet: string
  ecosysteme: string | null
  plages: PlagesAffectees
  /** Versions touchées que la source énumère sans intervalle. */
  versions: VersionsListees
  /** Versions corrigées données par la source ; vide si elle n'en donne aucune. */
  corrigees: VersionsListees
  /** Intervalles pour lesquels la source ne donne aucune version corrigée. */
  sansCorrectif: PlagesAffectees
}

/** Faits de la source d'un élément (schéma `FaitsElementVeille`) : données externes, rendues comme texte. */
export interface FaitsElementVeille {
  extrait: string | null
  paquets: PaquetTouche[]
  /** Nombre de paquets touchés non détaillés. */
  autresPaquets: number
  /** Mise à jour ou vérification de version : paquet utilisé, corrigé pour tout ce que la source déclare touché. */
  action: string | null
}

/** Rubrique d'un profil actif et nombre d'éléments de toute la veille qui en relèvent (schéma `RubriqueDeSommaire`). */
export interface RubriqueDeSommaire {
  profil: string
  identifiant: string
  libelle: string
  nombre: number
}

/**
 * Page de `GET /api/v1/me/veille` (schéma `VeilleProfils`, PRF-09, ADR-0040) : éléments de la page, numéro de page
 * à partir de 0, taille appliquée, nombre d'éléments de la veille, profils actifs et sommaire de toute la veille.
 */
export interface VeilleProfils {
  items: ElementVeilleProfils[]
  page: number
  size: number
  total: number
  profilsActifs: string[]
  /** Absent quand le serveur ne fournit pas de sommaire. */
  sommaire?: RubriqueDeSommaire[]
}

/** Point d'accès de la veille de l'appelant. */
const CHEMIN_VEILLE = '/api/v1/me/veille'

/**
 * Taille d'une page de « Ma veille », envoyée à chaque lecture : taille par défaut des listes de l'API (ADR-0040,
 * décision du porteur du 2026-11-27) ; la taille appliquée revient dans `size`.
 */
export const TAILLE_PAGE_VEILLE = 50

/** Profil publié au catalogue (schéma `ProfilCatalogue`). */
export interface ProfilCatalogue {
  identifiant: string
  libelle: string
  description: string
  version: string
  rubriques: { identifiant: string; libelle: string }[]
  gardeFous: string[]
}

/** Critère d'un abonnement de veille (schéma `Filter`). */
export interface FiltreAbonnement {
  type: string
  value: string
}

/** Abonnement qui s'applique à l'appelant (schéma `Subscription` de `GET /api/v1/subscriptions`). */
export interface Abonnement {
  id: string
  scope: string
  ownerWorkspaceId: string | null
  ownerUserId: string | null
  filters: FiltreAbonnement[]
  channel: string
  frequency: string
  mandatory: boolean
  /** `ACTIVE` ou `SUSPENDED` (ABO-07) ; seul un abonnement actif produit des notifications. */
  state: string
  createdAt: string
  /** Profil d'un abonnement personnel (ABO-14), nul pour une équipe ; absent d'un serveur antérieur. */
  profil?: string | null
  /** Sujets des filtres `SUJET` que le catalogue ne contient plus (SUJ-08) ; absent d'un serveur antérieur. */
  sujetsRetires?: string[]
}

/** Choix de la mise en page (schéma `ChoixMiseEnPage`). */
export interface ChoixMiseEnPage {
  miseEnPage: string
}

/** Choix de la présentation de « Ma veille » (schéma `ChoixPresentation`). */
export interface ChoixPresentation {
  presentation: PresentationVeille
}

/** Choix du contenu des éléments de veille (schéma `ChoixContenu`). */
export interface ChoixContenu {
  contenu: ContenuVeille
}

/** Choix du thème d'affichage (schéma `ChoixTheme`). */
export interface ChoixThemeAffichage {
  theme: ChoixTheme
}

/** Ensemble des profils actifs choisis (schéma `ChoixProfils`). */
export interface ChoixProfils {
  profilsActifs: string[]
}

/** Choix du profil affiché (schéma `ChoixProfilAffiche`). */
export interface ChoixProfilAffiche {
  profilAffiche: string
}

/** Choix du profil d'un abonnement personnel (schéma `ChoixProfilAbonnement`). */
export interface ChoixProfilAbonnement {
  profil: string
}

/**
 * Page de la veille de l'appelant, sous ses droits : celle du profil donné, avec les abonnements personnels rattachés à ce
 * profil (PRF-02-S5) ; sans profil, l'union de ses profils actifs.
 */
export function lireVeille(page = 0, signal?: AbortSignal, profil?: string): Promise<VeilleProfils> {
  const parametres = new URLSearchParams({ page: String(page), size: String(TAILLE_PAGE_VEILLE) })
  if (profil) parametres.set('profil', profil)
  return appelerApi<VeilleProfils>(`${CHEMIN_VEILLE}?${parametres}`, { signal, delaiMs: 15_000 })
}

/** Profils de veille publiés au catalogue. */
export function lireCatalogueProfils(signal?: AbortSignal): Promise<ProfilCatalogue[]> {
  return appelerApi<ProfilCatalogue[]>('/api/v1/catalogue/profils', { signal })
}

/**
 * Préférences appliquées : mise en page, profils actifs, profils par défaut et profils retirés du
 * catalogue. Lecture de `GET /api/v1/preferences` partagée par la veille, les profils et la mise en page.
 */
export function lirePreferences(signal?: AbortSignal): Promise<PreferencesEffectives> {
  return appelerApi<PreferencesEffectives>('/api/v1/preferences', { signal })
}

/** Enregistre la mise en page choisie et renvoie les préférences effectives (AFF-01, AFF-03). */
export function choisirMiseEnPage(miseEnPage: string): Promise<PreferencesEffectives> {
  const choix: ChoixMiseEnPage = { miseEnPage }
  return appelerApi<PreferencesEffectives>('/api/v1/preferences/mise-en-page', {
    methode: 'PUT',
    corps: choix,
  })
}

/**
 * Enregistre la présentation de « Ma veille » (PRF-14-S3) : le serveur la garde pour le compte et l'applique à toute
 * lecture de la veille sans paramètre `ordre`, sur le web comme sur le desktop. Refus : 400 `PRESENTATION_INCONNUE`.
 */
export function choisirPresentation(presentation: PresentationVeille): Promise<PreferencesEffectives> {
  const choix: ChoixPresentation = { presentation }
  return appelerApi<PreferencesEffectives>('/api/v1/preferences/presentation', {
    methode: 'PUT',
    corps: choix,
  })
}

/**
 * Enregistre le contenu des éléments de veille (IAG-06-S4) : le serveur le garde pour le compte et n'ajoute un résumé
 * qu'avec `FAITS_ET_RESUME`, sur le web comme sur le desktop. Refus : 400 `CONTENU_INCONNU`.
 */
export function choisirContenu(contenu: ContenuVeille): Promise<PreferencesEffectives> {
  const choix: ChoixContenu = { contenu }
  return appelerApi<PreferencesEffectives>('/api/v1/preferences/contenu', {
    methode: 'PUT',
    corps: choix,
  })
}

/**
 * Enregistre le thème d'affichage (AFF-12-S1) : le serveur le garde pour le compte, le portail web et le desktop
 * l'appliquent. Refus : 400 `DONNEE_INVALIDE`.
 */
export function choisirTheme(theme: ChoixTheme): Promise<PreferencesEffectives> {
  const choix: ChoixThemeAffichage = { theme }
  return appelerApi<PreferencesEffectives>('/api/v1/preferences/theme', {
    methode: 'PUT',
    corps: choix,
  })
}

/**
 * Remplace l'ensemble des profils actifs. Le serveur refuse un profil absent du catalogue
 * (400 `PROFIL_INCONNU`) et un ensemble vide (400 `AU_MOINS_UN_PROFIL`).
 */
export function choisirProfils(profilsActifs: readonly string[]): Promise<PreferencesEffectives> {
  const choix: ChoixProfils = { profilsActifs: [...profilsActifs] }
  return appelerApi<PreferencesEffectives>('/api/v1/preferences/profils', {
    methode: 'PUT',
    corps: choix,
  })
}

/** Enregistre le profil affiché (PRF-22). Refus : 400 `DONNEE_INVALIDE` pour un profil inactif ou inconnu. */
export function choisirProfilAffiche(profilAffiche: string): Promise<PreferencesEffectives> {
  const choix: ChoixProfilAffiche = { profilAffiche }
  return appelerApi<PreferencesEffectives>('/api/v1/preferences/profil-affiche', {
    methode: 'PUT',
    corps: choix,
  })
}

/**
 * Abonnements visibles de l'appelant, actifs ou suspendus (ABO-07-S4), chacun avec son état : pour nommer
 * l'origine des éléments de sa veille et pour les gérer.
 */
export function lireAbonnements(signal?: AbortSignal): Promise<Abonnement[]> {
  return appelerApi<Abonnement[]>('/api/v1/subscriptions', { signal })
}

/**
 * Suspend un abonnement : critères conservés, plus aucune notification (ABO-07). Le serveur décide des droits :
 * 403 pour un abonnement d'équipe dont l'appelant n'administre pas l'espace, 404 s'il est inconnu ou invisible.
 */
export function suspendreAbonnement(id: string): Promise<Abonnement> {
  return appelerApi<Abonnement>(`/api/v1/subscriptions/${encodeURIComponent(id)}/suspension`, { methode: 'POST' })
}

/** Rattache un abonnement personnel à un profil du catalogue (ABO-14-S2), même inactif : il est alors masqué. */
export function rattacherAbonnement(id: string, profil: string): Promise<Abonnement> {
  const choix: ChoixProfilAbonnement = { profil }
  return appelerApi<Abonnement>(`/api/v1/subscriptions/${encodeURIComponent(id)}`, { methode: 'PATCH', corps: choix })
}

/** Réactive un abonnement suspendu, sans rejouer la période de suspension (ABO-07-S2). */
export function reactiverAbonnement(id: string): Promise<Abonnement> {
  return appelerApi<Abonnement>(`/api/v1/subscriptions/${encodeURIComponent(id)}/reactivation`, { methode: 'POST' })
}

/** Supprime définitivement un abonnement, actif ou suspendu (ABO-08) ; réponse 204 sans corps. */
export function supprimerAbonnement(id: string): Promise<void> {
  return appelerApi<void>(`/api/v1/subscriptions/${encodeURIComponent(id)}`, { methode: 'DELETE' })
}
