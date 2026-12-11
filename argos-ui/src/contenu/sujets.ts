// Page « Gérer ma veille » (SUJ-02, SUJ-05, SUJ-06) : onglets de catégorie, modèle de vignette, libellés d'état et de bouton,
// messages d'échec du suivi. Conversion de forme et libellés seulement : l'état de suivi, les indicateurs et le seuil du
// nombre de comptes sont ceux du serveur (arc42 §5.1). Module pur, sans import exécuté : testé par `node --test`.
import { STATUT_CONFLIT, STATUT_INTROUVABLE } from '../api/statuts-http.ts'
import type { EtatSuiviSujet, SujetVue } from '../api/sujets.ts'
import type { CodeEtatBarometre, CodeEtatSujet, VignetteSujet } from '../mises-en-page/modele.ts'

/** Onglet d'une catégorie du catalogue. */
export interface OngletSujets {
  readonly categorie: string
  readonly libelle: string
}

/**
 * Catégories proposées en onglets. Seule « Développement » a des fiches ; les autres catégories rejoindront cette liste
 * avec leurs fiches (question Q-15 de `suivre-des-sujets` : noms des catégories à venir).
 */
export const ONGLETS_SUJETS: readonly OngletSujets[] = [{ categorie: 'developpement', libelle: 'Développement' }]

/** Catégorie dont l'onglet est ouvert à l'arrivée sur la page. */
export const CATEGORIE_PAR_DEFAUT = 'developpement'

const LIBELLES_ETAT: Readonly<Record<EtatSuiviSujet, string>> = {
  NON_SUIVI: 'Non suivi',
  SUIVI: 'Suivi',
  INCLUS: 'Inclus',
}

const PRECISION_INCLUS = 'Votre équipe suit ce sujet.'
const ACTIVITE_NON_CALCULEE = 'Activité sur 30 jours : pas encore calculée'

function phraseActivite(elements: number | undefined): string {
  if (elements === undefined) return ACTIVITE_NON_CALCULEE
  if (elements === 0) return 'Aucun élément sur 30 jours'
  return `${elements.toLocaleString('fr-FR')} ${elements > 1 ? 'éléments' : 'élément'} sur 30 jours`
}

/** Le serveur ne restitue le nombre de comptes qu'à partir du seuil (SUJ-06) : absent, aucune phrase. */
function phraseSuiveurs(comptes: number | undefined): string | null {
  return comptes === undefined ? null : `${comptes.toLocaleString('fr-FR')} personnes suivent`
}

/** Sujet du serveur transposé vers le modèle commun des vignettes. */
export function vignetteSujet(sujet: SujetVue): VignetteSujet {
  const code: CodeEtatSujet = sujet.etatSuivi
  return {
    identifiant: sujet.id,
    libelle: sujet.libelle,
    description: sujet.description,
    icone: sujet.icone,
    etat: { code, libelle: LIBELLES_ETAT[sujet.etatSuivi] },
    precision: sujet.etatSuivi === 'INCLUS' ? PRECISION_INCLUS : null,
    activite: phraseActivite(sujet.elements30j),
    suiveurs: phraseSuiveurs(sujet.comptes),
  }
}

/**
 * Libellé du bouton de suivi : « Suivre », « Suivi » et, quand l'utilisateur le survole ou le focalise (`actif`),
 * « Ne plus suivre ». « Reprendre le suivi » pour un baromètre dont le suivi est suspendu (EMP-03-S6). Aucun bouton, donc
 * `null`, pour un sujet inclus par l'équipe (SUJ-05).
 */
export function libelleBouton(etat: CodeEtatSujet | CodeEtatBarometre, actif: boolean): string | null {
  if (etat === 'INCLUS') return null
  if (etat === 'NON_SUIVI') return 'Suivre'
  if (etat === 'SUSPENDU') return 'Reprendre le suivi'
  return actif ? 'Ne plus suivre' : 'Suivi'
}

const CODE_SUJET_INCLUS = 'SUJET_INCLUS'

interface EchecLu {
  readonly message: string
  readonly status?: number
  readonly code?: string
}

function lireEchec(echec: unknown): EchecLu | null {
  if (typeof echec !== 'object' || echec === null) return null
  const { message, status, code } = echec as { message?: unknown; status?: unknown; code?: unknown }
  if (typeof message !== 'string') return null
  return {
    message,
    status: typeof status === 'number' ? status : undefined,
    code: typeof code === 'string' ? code : undefined,
  }
}

/** Phrase qui dit pourquoi un suivi ou une fin de suivi a échoué : sujet inclus, sujet retiré du catalogue ou autre refus. */
export function messageEchecSuivi(echec: unknown, libelle: string): string {
  const lecture = lireEchec(echec)
  if (lecture === null) return 'Erreur inattendue.'
  if (lecture.status === STATUT_CONFLIT && lecture.code === CODE_SUJET_INCLUS) {
    return `« ${libelle} » est inclus par votre équipe : il n’y a rien à suivre.`
  }
  if (lecture.status === STATUT_INTROUVABLE) return `« ${libelle} » n’existe plus dans le catalogue.`
  return lecture.message
}

/** Vrai quand l'échec vient d'un catalogue ou d'un état de suivi périmé (sujet retiré, sujet inclus) : la page se relit. */
export function echecDeCatalogue(echec: unknown): boolean {
  const statut = lireEchec(echec)?.status
  return statut === STATUT_CONFLIT || statut === STATUT_INTROUVABLE
}
