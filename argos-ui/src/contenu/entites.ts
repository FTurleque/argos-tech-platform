// Recherche et suivi d'entités de la page « Gérer l’actualité » (ENT-02, ENT-03, ENT-10, ENT-11) : modèle de vignette, libellés
// des types, des événements et des fonctions, options proposées, messages d'échec et mentions de source. Conversion de
// forme et libellés seulement : la recherche, l'état de suivi, les options par type et le seuil du nombre de comptes sont
// ceux du serveur (arc42 §5.1). Module pur, sans dépendance au framework (seul import exécuté : `statuts-http.ts`) :
// testé par `node --test`.
import type { DemandeSuivi, EntiteVue, OptionsChoisies, OptionsDisponibles } from '../api/entites.ts'
import { STATUT_INTROUVABLE, STATUT_TROP_DE_DEMANDES } from '../api/statuts-http.ts'
import type { VignetteEntite } from '../mises-en-page/modele.ts'

/** Types d'entité du serveur, dans l'ordre du filtre de la recherche. */
export const TYPES_ENTITE: readonly string[] = [
  'PERSONNE',
  'FILM',
  'COLLECTION',
  'SERIE',
  'SOCIETE',
  'PLATEFORME',
  'UNIVERS',
  'MEDIA',
  'ARTISTE',
  'LABEL',
]

const LIBELLES_TYPE: Readonly<Record<string, string>> = {
  PERSONNE: 'Personne',
  FILM: 'Film',
  COLLECTION: 'Collection',
  SERIE: 'Série',
  SOCIETE: 'Société',
  PLATEFORME: 'Plateforme',
  UNIVERS: 'Univers',
  MEDIA: 'Média',
  ARTISTE: 'Artiste',
  LABEL: 'Label',
}

const LIBELLES_EVENEMENT: Readonly<Record<string, string>> = {
  ACTUALITES: 'Actualités',
  BANDES_ANNONCES: 'Bandes-annonces',
  SORTIES: 'Sorties',
  PARUTIONS: 'Nouvelles parutions',
  REEDITIONS: 'Rééditions',
  PARTICIPATIONS: 'Participations et crédits',
}

const LIBELLES_FORMAT: Readonly<Record<string, string>> = {
  VINYLE: 'Vinyle',
  CD: 'CD',
  CASSETTE: 'Cassette',
  NUMERIQUE: 'Numérique',
}

const LIBELLES_FONCTION: Readonly<Record<string, string>> = {
  INTERPRETATION: 'Interprétation',
  REALISATION: 'Réalisation',
  SCENARIO: 'Scénario',
  COMPOSITION: 'Composition',
  DOUBLAGE: 'Doublage',
}

/** Icônes du jeu embarqué de l'IHM, décoratives ; le type est écrit en toutes lettres à côté. */
const ICONE_ENTITE = 'film'
const ICONE_MUSIQUE = 'musique'
const TYPES_MUSICAUX: ReadonlySet<string> = new Set(['ARTISTE', 'LABEL'])

/** Mention imposée par TMDB et JustWatch, en texte et sans logo (ENT-10, question D-Q25 de `suivre-des-entites-cinema`). */
export const MENTION_TMDB_JUSTWATCH =
  'Ce produit utilise l’API de TMDB mais n’est ni approuvé ni certifié par TMDB. Les disponibilités sont fournies par JustWatch.'

/** Mention de MusicBrainz, en texte et sans logo : ses données de base sont sous licence CC0 (ENT-12, question F-Q53). */
export const MENTION_MUSICBRAINZ =
  'Les artistes, labels et parutions viennent de MusicBrainz, dont les données de base sont sous licence CC0.'

/** Mentions de source de la page « Gérer l’actualité » : celle de chaque source des entités proposées, en un seul paragraphe. */
export const MENTIONS_SOURCE = `${MENTION_TMDB_JUSTWATCH} ${MENTION_MUSICBRAINZ}`

/** Territoires proposés dans les options, après celui par défaut (liste provisoire, question E-Q38). */
const CODES_TERRITOIRES: readonly string[] = ['BE', 'CH', 'CA', 'LU', 'US', 'GB', 'DE', 'ES', 'IT']

/** Libellé d'une valeur de l'énumération du serveur ; une valeur que cette IHM ne connaît pas garde son nom. */
function libelleDe(table: Readonly<Record<string, string>>, valeur: string): string {
  return Object.hasOwn(table, valeur) ? table[valeur] : valeur
}

export function libelleType(type: string): string {
  return libelleDe(LIBELLES_TYPE, type)
}

export function libelleEvenement(evenement: string): string {
  return libelleDe(LIBELLES_EVENEMENT, evenement)
}

export function libelleFonction(fonction: string): string {
  return libelleDe(LIBELLES_FONCTION, fonction)
}

export function libelleFormat(format: string): string {
  return libelleDe(LIBELLES_FORMAT, format)
}

/** Phrase du nombre de comptes : le serveur ne le restitue que pour un univers ou un média, à partir de 5 (ENT-11). */
function phraseSuiveurs(comptes: number | undefined): string | null {
  return comptes === undefined ? null : `${comptes.toLocaleString('fr-FR')} personnes suivent`
}

/** Entité du serveur transposée vers le modèle commun des vignettes. */
export function vignetteEntite(entite: EntiteVue): VignetteEntite {
  const suivie = entite.etatSuivi === 'SUIVI'
  return {
    identifiant: entite.id,
    libelle: entite.nom,
    type: libelleType(entite.type),
    icone: TYPES_MUSICAUX.has(entite.type) ? ICONE_MUSIQUE : ICONE_ENTITE,
    indice: entite.indice,
    etat: { code: entite.etatSuivi, libelle: suivie ? 'Suivi' : 'Non suivi' },
    suiveurs: phraseSuiveurs(entite.comptes),
  }
}

/**
 * Options à cocher à l'ouverture du panneau : celles choisies pour une entité suivie, sinon celles par défaut du serveur
 * (ENT-03-S4 : tous les types du cinéma ; ENT-14, ENT-15 : actualités et parutions seulement pour la musique, aucun format).
 */
export function optionsInitiales(disponibles: OptionsDisponibles, choisies: OptionsChoisies | undefined): Required<OptionsChoisies> {
  if (choisies !== undefined) {
    return {
      evenements: [...choisies.evenements],
      territoire: choisies.territoire,
      fonctions: [...(choisies.fonctions ?? [])],
      formats: [...(choisies.formats ?? [])],
    }
  }
  return {
    evenements: [...(disponibles.evenementsParDefaut ?? disponibles.evenements)],
    territoire: disponibles.territoireParDefaut,
    fonctions: [...disponibles.fonctions],
    formats: [],
  }
}

/** Demande de suivi pour les options cochées ; fonctions et formats ne sont envoyés que pour une entité qui en propose. */
export function demandeSuivi(selection: Required<OptionsChoisies>, disponibles: OptionsDisponibles): DemandeSuivi {
  const demande: DemandeSuivi = { evenements: selection.evenements, territoire: selection.territoire }
  if (disponibles.fonctions.length > 0) demande.fonctions = selection.fonctions
  if ((disponibles.formats ?? []).length > 0) demande.formats = selection.formats
  return demande
}

/** Territoire proposé dans le panneau d'options. */
export interface TerritoirePropose {
  readonly code: string
  readonly libelle: string
}

const NOMS_DE_PAYS = new Intl.DisplayNames(['fr'], { type: 'region' })

function libelleTerritoire(code: string): string {
  try {
    return NOMS_DE_PAYS.of(code) ?? code
  } catch {
    // Code que l'environnement ne sait pas nommer : le code lui-même sert de libellé.
    return code
  }
}

/** Territoires du panneau : celui par défaut en tête, puis la liste fixe, puis le territoire déjà choisi s'il en sort. */
export function territoiresProposes(parDefaut: string, choisi?: string): readonly TerritoirePropose[] {
  const codes = [parDefaut, ...CODES_TERRITOIRES.filter((code) => code !== parDefaut)]
  if (choisi !== undefined && !codes.includes(choisi)) codes.push(choisi)
  return codes.map((code) => ({ code, libelle: libelleTerritoire(code) }))
}

/** Mention de recherche externe indisponible (ENT-02-S2) : le serveur la signale sur chaque résultat renvoyé. */
export function mentionRechercheExterne(entites: readonly EntiteVue[]): string | null {
  return entites.some((entite) => entite.externeIndisponible)
    ? 'Recherche externe indisponible : seules les fiches locales sont proposées.'
    : null
}

interface EchecLu {
  readonly message: string
  readonly status?: number
}

function lireEchec(echec: unknown): EchecLu | null {
  if (typeof echec !== 'object' || echec === null) return null
  const { message, status } = echec as { message?: unknown; status?: unknown }
  if (typeof message !== 'string') return null
  return { message, status: typeof status === 'number' ? status : undefined }
}

/** Remplacement d'options qui a supprimé l'ancien suivi sans pouvoir le rétablir : le suivi n'existe plus. */
export class SuiviPerdu extends Error {
  readonly refus: unknown
  readonly retablissement: unknown

  constructor(refus: unknown, retablissement: unknown) {
    super('Suivi supprimé et non rétabli.')
    this.refus = refus
    this.retablissement = retablissement
  }
}

/** Phrase qui dit pourquoi un suivi, une fin de suivi ou une lecture d'options a échoué. */
export function messageEchecEntite(echec: unknown, nom: string): string {
  if (echec instanceof SuiviPerdu) {
    const refus = messageEchecEntite(echec.refus, nom)
    const retablissement = messageEchecEntite(echec.retablissement, nom)
    return `Le suivi de « ${nom} » a été supprimé : l’enregistrement des options a échoué (${refus}), puis son rétablissement aussi (${retablissement}). Suivez-le de nouveau.`
  }
  const lecture = lireEchec(echec)
  if (lecture === null) return 'Erreur inattendue.'
  if (lecture.status === STATUT_INTROUVABLE) return `« ${nom} » n’est plus disponible.`
  if (lecture.status === STATUT_TROP_DE_DEMANDES) return 'Trop de demandes en peu de temps : réessayez dans un instant.'
  return lecture.message
}

/** Vrai quand l'échec vient d'une liste périmée (entité disparue) : la recherche se relit. */
export function echecEntiteDePeremption(echec: unknown): boolean {
  return lireEchec(echec)?.status === STATUT_INTROUVABLE
}
