// Libellés, saisies et corrections des écrans « Réglementaire » d'un espace (REG-12, REG-13). Module pur, sans appel
// réseau : testé par `node --test`.
import type {
  CorrectionFiche,
  DomaineMetier,
  DomaineRattache,
  EtatSuivi,
  EtatValidation,
  EvenementFiche,
  ExpertDomaine,
  FicheAnalyse,
  RegleDomaine,
  TypeRegle,
} from '../api/reglementaire'
import type { MembreEspace } from '../api/espaces'
import { nomMembre } from './espaces.ts'
import { dateLisible } from './veille-profils.ts'

const LIBELLES_TYPE_REGLE: Readonly<Record<TypeRegle, string>> = {
  MOT_CLE: 'Mot-clé du titre',
  NATURE: 'Nature du texte',
  MINISTERE: 'Ministère',
  NOR: 'Préfixe NOR',
  CODE: 'Code modifié',
}

export const LIBELLES_VALIDATION: Readonly<Record<EtatValidation, string>> = {
  EN_ATTENTE_VALIDATION: 'À valider',
  VALIDEE: 'Validée',
  REJETEE: 'Rejetée',
}

const LIBELLES_SUIVI: Readonly<Record<EtatSuivi, string>> = {
  NOUVEAU: 'nouveau',
  EN_ANALYSE: 'en analyse',
  SANS_IMPACT: 'sans impact',
  IMPACT_PRODUIT: 'impact produit',
  SPECIFIE: 'spécifié',
  LIVRE: 'livré',
}

/** Étapes proposées depuis chaque état ; le serveur décide de l'ordre du suivi et refuse les autres. */
const ETAPES_SUIVANTES: Readonly<Record<EtatSuivi, readonly EtatSuivi[]>> = {
  NOUVEAU: [],
  EN_ANALYSE: ['SANS_IMPACT', 'IMPACT_PRODUIT'],
  SANS_IMPACT: [],
  IMPACT_PRODUIT: ['SPECIFIE'],
  SPECIFIE: ['LIVRE'],
  LIVRE: [],
}

/** États dans lesquels une demande d'évolution s'associe au texte (REG-08). */
const ETATS_AVEC_DEMANDE: ReadonlySet<EtatSuivi> = new Set(['IMPACT_PRODUIT', 'SPECIFIE', 'LIVRE'])

const LIBELLES_ACTION: Readonly<Record<string, string>> = {
  PREPARATION: 'Fiche préparée',
  CORRECTION: 'Fiche corrigée',
  VALIDATION: 'Fiche validée',
  REJET: 'Fiche rejetée',
  TRANSITION: 'Suivi avancé',
  DEMANDE_EVOLUTION: 'Demande d’évolution associée',
}

const LIBELLES_ORIGINE_DOMAINE: Readonly<Record<string, string>> = {
  REGLE: 'règle du domaine',
  IA: 'proposé par l’IA',
  EXPERT: 'choisi par l’expert',
}

const LONGUEUR_CODE_MAX = 64

export function libelleTypeRegle(type: TypeRegle): string {
  return LIBELLES_TYPE_REGLE[type] ?? type
}

export function libelleRegle(regle: RegleDomaine): string {
  return `${libelleTypeRegle(regle.type)} : ${regle.valeur}`
}

/** Code d'un domaine tiré de son nom : « Congés payés » donne `conges-payes` ; vide si le nom n'a ni lettre ni chiffre. */
export function codeDomaine(libelle: string): string {
  const sansAccent = libelle.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
  return sansAccent.replace(/[^a-z0-9]+/g, ' ').trim().slice(0, LONGUEUR_CODE_MAX).trim().replaceAll(' ', '-')
}

/** Membres qui peuvent être experts d'un domaine (REG-12-S2) : contributeurs et administrateurs. */
export function expertsPossibles(membres: readonly MembreEspace[]): MembreEspace[] {
  return membres.filter((membre) => membre.role !== 'LECTEUR')
}

/** Nom d'un expert désigné ; une désignation est sans effet si la personne est lectrice ou a quitté l'espace. */
export function libelleExpert(expert: ExpertDomaine, membres: readonly MembreEspace[] | null): string {
  const membre = membres?.find((candidat) => candidat.compteId === expert.compteId)
  const nom = membre ? nomMembre(membre) : (expert.email ?? 'Compte inconnu')
  const sansEffet = membres !== null && (!membre || membre.role === 'LECTEUR')
  return sansEffet ? `${nom} (sans effet : n’est plus contributeur)` : nom
}

/** Vrai si le compte est désigné expert d'au moins un domaine. */
export function estExpert(domaines: readonly DomaineMetier[], compteId: string | undefined): boolean {
  return domaines.some((domaine) => domaine.experts.some((expert) => expert.compteId === compteId))
}

/**
 * Comptes à désigner : experts actuels, avec les seuls ajouts et retraits faits depuis les experts affichés. Une personne qui
 * n'est plus proposée n'est pas renvoyée : le serveur refuserait sa désignation.
 */
export function comptesADesigner(
  possibles: readonly MembreEspace[],
  experts: { affiches: readonly ExpertDomaine[]; actuels: readonly ExpertDomaine[] },
  choisis: readonly string[],
): string[] {
  const affiches = new Set(experts.affiches.map((expert) => expert.compteId))
  const actuels = new Set(experts.actuels.map((expert) => expert.compteId))
  return possibles
    .map((membre) => membre.compteId)
    .filter((compte) => (affiches.has(compte) === choisis.includes(compte) ? actuels.has(compte) : choisis.includes(compte)))
}

const LIBELLES_DEMANDE: Readonly<Record<string, string>> = {
  open: 'ouverte',
  opened: 'ouverte',
  closed: 'fermée',
  merged: 'fusionnée',
  locked: 'verrouillée',
  inconnu: 'état inconnu',
}

/** État d'une demande d'évolution, lu par le serveur sur sa forge ; absent, il n'a pas pu être vérifié. */
export function libelleDemande(etat: string | null): string {
  return etat === null ? 'état non vérifié' : (LIBELLES_DEMANDE[etat] ?? etat)
}

export function libelleSuivi(etat: EtatSuivi): string {
  return LIBELLES_SUIVI[etat] ?? etat
}

export function etapesSuivantes(etat: EtatSuivi): readonly EtatSuivi[] {
  return ETAPES_SUIVANTES[etat] ?? []
}

export function accepteDemande(etat: EtatSuivi): boolean {
  return ETATS_AVEC_DEMANDE.has(etat)
}

/** Domaine rattaché, avec ce qui l'a rattaché : « Paie (proposé par l'IA, confiance 80 %) ». */
export function libelleDomaineRattache(domaine: DomaineRattache): string {
  const origine = LIBELLES_ORIGINE_DOMAINE[domaine.origine] ?? domaine.origine
  const confiance = domaine.confiance === null ? '' : `, confiance ${domaine.confiance} %`
  return `${domaine.libelle} (${origine}${confiance})`
}

/** Date d'entrée en vigueur : retenue, ou à confirmer avec la proposition éventuelle de l'IA (REG-13-S4). */
export function libelleDateEffet(fiche: Pick<FicheAnalyse, 'dateEffet' | 'dateEffetLibelle' | 'dateEffetIa'>): string {
  if (fiche.dateEffet) return dateLisible(fiche.dateEffet) ?? fiche.dateEffet
  if (fiche.dateEffetIa) return `à confirmer ; l’IA propose le ${dateLisible(fiche.dateEffetIa)}`
  return fiche.dateEffetLibelle
}

/** Champs d'une fiche que l'expert corrige. */
type ChampsCorrigibles = Pick<FicheAnalyse, 'resume' | 'dateEffet' | 'domaines'>

/** Saisie de l'expert sur une fiche en attente ; une date vide vaut « date à confirmer ». */
export interface SaisieFiche {
  resume: string
  dateEffet: string
  domaines: string[]
}

/** Saisie qui correspond à la fiche enregistrée. */
export function saisieDeFiche(fiche: ChampsCorrigibles): SaisieFiche {
  return {
    resume: fiche.resume ?? '',
    dateEffet: fiche.dateEffet ?? '',
    domaines: fiche.domaines.map((domaine) => domaine.code),
  }
}

/**
 * Saisie en cours reportée sur la fiche relue : un champ que la personne n'a pas touché prend la valeur relue, pour ne pas
 * annuler la correction d'une autre personne.
 */
export function reporterSaisie(
  ancienne: ChampsCorrigibles,
  relue: ChampsCorrigibles,
  saisie: SaisieFiche,
): SaisieFiche {
  const modifiee = correctionDeSaisie(ancienne, saisie) ?? {}
  const actuelle = saisieDeFiche(relue)
  return {
    resume: modifiee.resume === undefined ? actuelle.resume : saisie.resume,
    dateEffet: saisie.dateEffet === (ancienne.dateEffet ?? '') ? actuelle.dateEffet : saisie.dateEffet,
    domaines: modifiee.domaines ? saisie.domaines : actuelle.domaines,
  }
}

function memesDomaines(premiers: readonly string[], seconds: readonly string[]): boolean {
  return premiers.length === seconds.length && premiers.every((code) => seconds.includes(code))
}

/** Champs qui diffèrent de la fiche enregistrée ; `null` si rien n'a changé. */
export function correctionDeSaisie(
  fiche: ChampsCorrigibles,
  saisie: SaisieFiche,
): CorrectionFiche | null {
  const enregistree = saisieDeFiche(fiche)
  const correction: CorrectionFiche = {}
  const resume = saisie.resume.trim()
  if (resume !== enregistree.resume.trim()) correction.resume = resume
  if (saisie.dateEffet !== enregistree.dateEffet) {
    if (saisie.dateEffet) correction.dateEffet = saisie.dateEffet
    else correction.dateEffetAConfirmer = true
  }
  if (!memesDomaines(saisie.domaines, enregistree.domaines)) correction.domaines = [...saisie.domaines]
  return Object.keys(correction).length > 0 ? correction : null
}

export function libelleEvenement(evenement: Pick<EvenementFiche, 'action'>): string {
  return LIBELLES_ACTION[evenement.action] ?? evenement.action
}

/** Motif d'un rejet ou étape atteinte, lus dans le détail de l'événement ; vide si le détail n'en dit rien. */
export function precisionEvenement(evenement: Pick<EvenementFiche, 'action' | 'detail'>): string {
  let detail: { motif?: unknown; etatSuivi?: { apres?: unknown } } | null
  try {
    detail = JSON.parse(evenement.detail ?? 'null')
  } catch {
    return ''
  }
  if (evenement.action === 'REJET' && typeof detail?.motif === 'string') return detail.motif
  const etape = detail?.etatSuivi?.apres
  return typeof etape === 'string' ? libelleSuivi(etape as EtatSuivi) : ''
}
