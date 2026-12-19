// Page « Actualités » (PRF-20) : `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes` par le point d'appel
// commun `appelerApi`. Aucune règle métier ici (arc42 §5.1) : la visibilité, le dédoublonnage, le thème et le tri sont
// ceux du serveur. Titre, extrait et lien viennent des sources : données externes, rendues comme texte.
import { appelerApi } from './client'
import type { FaitsElementVeille, MotifVeille } from './veille'

/** Thème qui restitue les éléments des entités suivies, en trois sections (PRF-16). */
export const THEME_CINEMA = 'Cinéma et séries'

/** Thème qui restitue les parutions des artistes et labels suivis, avec les articles de la presse musicale (ENT-18). */
export const THEME_MUSIQUE = 'Musique'

/** Thème qui restitue les baromètres de l'emploi suivis, un élément par métier et territoire (EMP-06). */
export const THEME_EMPLOI = 'Emploi'

/**
 * Entrée du menu et valeur du filtre que le serveur réserve aux actualités des sources sans thème, sans égard à la casse
 * (PRF-13-S5) ; une source ne peut pas porter ce nom.
 */
export const THEME_SANS = 'Sans thème'

/** Blanc de bord que le serveur retire d'un thème demandé : espace, espace insécable, caractère de largeur nulle. */
const BLANC_DE_BORD = /^[\p{Z}\p{Cf}\s]$/u

/** Thème sans ses blancs de bord, parcouru caractère par caractère (temps linéaire). */
function sansBlancsDeBord(theme: string): string {
  const caracteres = Array.from(theme)
  let debut = 0
  let fin = caracteres.length
  while (debut < fin && BLANC_DE_BORD.test(caracteres[debut])) debut++
  while (fin > debut && BLANC_DE_BORD.test(caracteres[fin - 1])) fin--
  return caracteres.slice(debut, fin).join('')
}

const CARACTERES_DE_FORMAT = /\p{Cf}/gu
const BLANCS_INTERIEURS = /[\p{Z}\s]+/gu

/**
 * Forme sous laquelle le serveur compare un thème à « Sans thème » : sans blancs de bord, composée (NFC), sans caractère
 * de format, blancs intérieurs réduits à une espace, sans casse.
 */
function canonique(theme: string): string {
  return sansBlancsDeBord(theme)
    .normalize('NFC')
    .replace(CARACTERES_DE_FORMAT, '')
    .replace(BLANCS_INTERIEURS, ' ')
    .trim()
    .toLowerCase()
}

const THEME_SANS_CANONIQUE = canonique(THEME_SANS)

/** Vrai si le thème demandé se confond avec l'entrée réservée « Sans thème », selon la comparaison du serveur. */
export function estSansTheme(theme: string | null): boolean {
  return theme !== null && canonique(theme) === THEME_SANS_CANONIQUE
}

/** Taille de page de la page « Actualités », dans les bornes du serveur (ARCH-0059). */
export const TAILLE_PAGE_ACTUALITES = 20

/** Contenu cité d'une source, marqué non fiable (schéma `ContenuExterne`). */
export interface ContenuExterne {
  texte: string | null
  nature: string | null
  fiable: boolean
}

/** Valeur d'un indicateur pour une période, telle que publiée par France Travail (schéma `ValeurMarcheVue`). */
export interface ValeurMarche {
  /** Valeur chiffrée ; absente quand l'indicateur est un texte. */
  nombre?: number | null
  /** Valeur en texte ; absente quand l'indicateur est un nombre. */
  texte?: string | null
  unite?: string | null
  /** Unité d'un salaire, en toutes lettres. */
  uniteLibelle?: string | null
  periode: string
  debut: string
  fin: string
  publieLe?: string | null
}

/** Indicateur publié, avec sa dernière valeur et la période précédente (schéma `IndicateurMarcheVue`). */
export interface IndicateurMarche {
  indicateur: string
  libelle: string
  derniere: ValeurMarche
  /** Période précédente de même durée ; absente si aucune n'est connue. */
  precedente?: ValeurMarche | null
}

/** Indicateurs d'un baromètre de l'emploi : métier, territoire et valeurs publiées (schéma `MarcheVue`). */
export interface MarcheVue {
  codeRome: string
  intitule: string
  territoire: string
  territoireLibelle: string
  /** Vrai quand France Travail ne publie rien pour ce territoire. */
  aucuneDonnee: boolean
  indicateurs: IndicateurMarche[]
}

/** Source qui a cité une actualité (schéma `Citation`). */
export interface CitationActualite {
  /** Absent d'un média ou de TMDB, qui ne sont pas des sources de l'appelant. */
  sourceId: string | null
  libelle: string | null
  portee: string | null
  lien: string | null
}

/** Actualité d'une source web, restituée une seule fois avec toutes ses sources visibles (schéma `ActualiteAffichee`). */
export interface ActualiteWeb {
  id: string
  type: string
  titre: string | null
  lien: string | null
  publieLe: string | null
  recuLe: string | null
  contenu: ContenuExterne | null
  sources: CitationActualite[]
  /** Faits de la source (PRF-11) : l'extrait seulement ; absents d'un serveur antérieur. */
  faits?: FaitsElementVeille | null
  /** Résumé en français produit par l'IA, présent seulement avec le contenu `FAITS_ET_RESUME` et s'il est produit (IAG-06). */
  resume?: string | null
  /** Mention « produit par l'IA » qui accompagne `resume` (IAG-05) ; absente sans résumé. */
  mentionIa?: string | null
  /** Section d'un thème d'entités : `ACTUALITES`, `SORTIES`, `DISPONIBILITES`, `PARUTIONS` ou `MARCHE` ; absente sinon. */
  section?: string | null
  /** Entités suivies qui retiennent l'élément ; absents d'une actualité de source web. */
  motifs?: MotifVeille[] | null
  /** Source de l'information datée à attribuer : `TMDB` (ENT-10) ; `JustWatch` pour une disponibilité ; `MusicBrainz` pour une parution. */
  attribution?: string | null
  /** Média qui rapporte l'information d'un article. */
  rapportePar?: string | null
  /** Indicateurs d'un baromètre de l'emploi (EMP-06) ; absents d'un autre élément et d'un serveur antérieur. */
  marche?: MarcheVue | null
}

/** Page des actualités de l'appelant (schéma `PageActualiteVue`), au format des listes paginées (ARCH-0059). */
export interface PageActualites {
  items: ActualiteWeb[]
  /** Numéro de page, à partir de 0. */
  page: number
  /** Taille de page appliquée par le serveur. */
  size: number
  /** Nombre total d'actualités du thème demandé, ou de toutes. */
  total: number
}

/** Thème non vide et nombre de ses actualités visibles (schéma `ThemeActualites`). */
export interface ThemeActualitesLu {
  theme: string
  total: number
}

/** Page d'actualités ; `theme` nul : toutes les actualités ; `profil` absent : celles de tous les profils actifs (PRF-02-S5). */
export function lireActualites(
  page: number,
  theme: string | null,
  signal?: AbortSignal,
  profil?: string,
): Promise<PageActualites> {
  const parametres = new URLSearchParams({ page: String(page), size: String(TAILLE_PAGE_ACTUALITES) })
  if (theme !== null) parametres.set('theme', theme)
  if (profil) parametres.set('profil', profil)
  return appelerApi<PageActualites>(`/api/v1/me/actualites?${parametres}`, { signal })
}

/** Thèmes non vides du filtre de la page « Actualités », pour le profil donné ou pour tous les profils actifs. */
export function lireThemesActualites(signal?: AbortSignal, profil?: string): Promise<ThemeActualitesLu[]> {
  if (!profil) return appelerApi<ThemeActualitesLu[]>('/api/v1/me/actualites/themes', { signal })
  const parametres = new URLSearchParams({ profil })
  return appelerApi<ThemeActualitesLu[]>(`/api/v1/me/actualites/themes?${parametres}`, { signal })
}
