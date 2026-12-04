// Libellés de la veille par profils (couche contenu, PRF-02, décision Q-3) et du choix des profils
// (PRF-01). La transposition vers le modèle des mises en page est faite par `veille-affichee.ts`.
// Module pur, sans appel réseau ni dépendance à Vue : testé directement par `node --test`.
//
// Aucune règle métier ici (arc42 §5.1) : les éléments reçus sont déjà autorisés, filtrés, dédoublonnés et
// accompagnés de leurs mentions par le serveur. Ce module les nomme (profils, abonnements, types, gravités),
// sans en retirer ni en ajouter.
import type {
  Abonnement,
  ElementVeilleProfils,
  FaitsElementVeille,
  FiltreAbonnement,
  PaquetTouche,
  PlageAffectee,
  ProfilCatalogue,
} from '../api/veille'
import type { FaitsElement, PaquetAffiche } from '../mises-en-page/modele'
import {
  STATUT_INTERDIT,
  STATUT_NON_AUTHENTIFIE,
  STATUT_REQUETE_INVALIDE,
  STATUT_TROP_DE_DEMANDES,
} from '../api/statuts-http.ts'

/** Libellé d'un profil d'après le catalogue, ou son identifiant s'il n'y figure pas. */
export function libelleProfil(identifiant: string, catalogue: readonly ProfilCatalogue[]): string {
  return catalogue.find((profil) => profil.identifiant === identifiant)?.libelle ?? identifiant
}

/**
 * Libellé d'une table pour une valeur reçue du serveur ou d'une source ; undefined si elle n'y figure pas. Une
 * valeur nommée comme une propriété d'objet (« constructor ») n'y figure pas.
 */
export function entree<Valeur>(table: Readonly<Record<string, Valeur>>, cle: string): Valeur | undefined {
  return Object.hasOwn(table, cle) ? table[cle] : undefined
}

const TYPES_FILTRE: Readonly<Record<string, string>> = {
  TECHNOLOGY: 'technologie',
  PACKAGE: 'paquet',
  VENDOR: 'éditeur',
  THEME: 'thème',
  DOMAIN: 'domaine',
  SOURCE: 'source',
  PROJECT: 'projet',
  SEVERITY: 'gravité minimale',
}

const FILTRE_PAQUET = 'PACKAGE'
const FILTRE_GRAVITE = 'SEVERITY'

/** Nom d'usage de chaque écosystème d'une « package URL ». */
const ECOSYSTEMES: Readonly<Record<string, string>> = {
  cargo: 'Cargo',
  composer: 'Composer',
  gem: 'RubyGems',
  golang: 'Go',
  hex: 'Hex',
  maven: 'Maven',
  npm: 'npm',
  nuget: 'NuGet',
  pub: 'pub',
  pypi: 'PyPI',
}

/**
 * Nom d'usage d'un paquet désigné par sa « package URL », par exemple « io.quarkus:quarkus-core (Maven) », sans
 * ses qualificatifs ni son sous-chemin ; la valeur telle quelle si son écosystème est inconnu ou son écriture
 * illisible.
 */
function nomPaquet(valeur: string): string {
  const [, type = '', chemin] = /^pkg:([^/]+)\/([^?#]+)/.exec(valeur) ?? []
  const cle = type.toLowerCase()
  const ecosysteme = entree(ECOSYSTEMES, cle)
  if (!ecosysteme || !chemin) return valeur
  // Maven sépare le groupe de l'artefact par « : » ; les autres écosystèmes gardent la barre oblique.
  const separateur = cle === 'maven' ? ':' : '/'
  try {
    return `${chemin.split('/').map(decodeURIComponent).join(separateur)} (${ecosysteme})`
  } catch (error_) {
    if (error_ instanceof URIError) return valeur
    throw error_
  }
}

function valeurFiltre(filtre: FiltreAbonnement): string {
  if (filtre.type === FILTRE_PAQUET) return nomPaquet(filtre.value)
  if (filtre.type === FILTRE_GRAVITE) return libelleGravite(filtre.value) ?? filtre.value
  return filtre.value
}

/** Libellé d'un critère d'abonnement, par exemple « paquet : hyper (Cargo) ». */
export function libelleFiltre(filtre: FiltreAbonnement): string {
  const valeur = valeurFiltre(filtre)
  return `${entree(TYPES_FILTRE, filtre.type) ?? filtre.type.toLowerCase()} : ${valeur}`
}

/** Critères en une ligne ; plusieurs paquets sont nommés ensemble, après les autres critères. */
export function libelleCriteres(filtres: readonly FiltreAbonnement[]): string {
  const paquets = filtres.filter((filtre) => filtre.type === FILTRE_PAQUET)
  if (paquets.length < 2) return filtres.map(libelleFiltre).join(', ')
  const autres = filtres.filter((filtre) => filtre.type !== FILTRE_PAQUET).map(libelleFiltre)
  return [...autres, `paquets : ${paquets.map((filtre) => nomPaquet(filtre.value)).join(', ')}`].join(', ')
}

/** Nom d'un abonnement personnel d'après ses critères, par exemple « Abonnement personnel (technologie : rust) ». */
export function libelleAbonnement(abonnement: Abonnement | undefined): string {
  if (!abonnement || abonnement.filters.length === 0) return 'Abonnement personnel'
  return `Abonnement personnel (${libelleCriteres(abonnement.filters)})`
}

/**
 * Origine d'un élément, telle que le serveur la restitue : les profils actifs dont il relève, puis les
 * abonnements PERSONAL qui l'ont retenu. Un abonnement inconnu de la liste fournie est nommé sans critère.
 */
export function originesElement(
  element: ElementVeilleProfils,
  catalogue: readonly ProfilCatalogue[] = [],
  abonnements: readonly Abonnement[] = [],
): string[] {
  const origines = (element.profils ?? []).map((profil) => `Profil ${libelleProfil(profil, catalogue)}`)
  for (const id of element.abonnements ?? []) {
    origines.push(libelleAbonnement(abonnements.find((abonnement) => abonnement.id === id)))
  }
  return origines
}

const TYPES_ELEMENT: Readonly<Record<string, string>> = {
  AVIS_SECURITE: 'Avis de sécurité',
  FICHE_REGLEMENTAIRE: 'Fiche réglementaire',
}

/** Libellé du type d'un élément ; un type inconnu est affiché tel quel. */
export function libelleType(type: string): string {
  return entree(TYPES_ELEMENT, type) ?? type
}

const GRAVITES: Readonly<Record<string, string>> = {
  CRITICAL: 'critique',
  HIGH: 'élevée',
  MEDIUM: 'moyenne',
  MODERATE: 'moyenne',
  LOW: 'faible',
}

/**
 * Libellé d'une gravité faite uniquement de vecteurs CVSS (« CVSS_V3:CVSS:3.1/… ») : ils décrivent une attaque
 * sans la graduer, la fiche de l'avis les donne en entier. Null pour toute autre gravité.
 */
export function libelleVecteurCvss(gravite: string): string | null {
  const vecteursSeuls = gravite.split(' ').every((partie) => partie.toUpperCase().startsWith('CVSS'))
  return vecteursSeuls ? 'non graduée (vecteur CVSS seul)' : null
}

/** Libellé d'une gravité de source ; null si aucune n'est donnée. */
export function libelleGravite(gravite: string | null | undefined): string | null {
  if (!gravite) return null
  return libelleVecteurCvss(gravite) ?? entree(GRAVITES, gravite.toUpperCase()) ?? gravite.toLowerCase()
}

/** Date lisible en français ; la valeur reçue si elle n'est pas une date ; null si absente. */
export function dateLisible(iso: string | null | undefined): string | null {
  if (!iso) return null
  const date = new Date(iso)
  return Number.isNaN(date.getTime())
    ? iso
    : date.toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })
}

/**
 * Ensemble complet des profils demandé après un clic sur un profil : ajouté s'il était inactif, retiré
 * sinon. Le serveur décide seul de la validité de l'ensemble (au moins un profil, profils publiés).
 */
export function basculerProfil(actifs: readonly string[], identifiant: string): string[] {
  return actifs.includes(identifiant) ? actifs.filter((profil) => profil !== identifiant) : [...actifs, identifiant]
}

/** Message affiché pour un échec d'appel de la veille ou des profils. */
export function messageErreurVeille(
  operation: 'veille' | 'profils' | 'choix',
  status: number | undefined,
  message: string,
): string {
  if (status === undefined) return message
  if (status === STATUT_NON_AUTHENTIFIE) {
    return operation === 'veille' ? 'Connectez-vous pour consulter votre veille.' : 'Connectez-vous pour choisir vos profils.'
  }
  // Refus métier du serveur (profil inconnu, au moins un profil actif) : son message est affiché tel quel.
  if (status === STATUT_REQUETE_INVALIDE) return message
  if (status === STATUT_INTERDIT) return 'Accès refusé : vos droits ne permettent pas cette opération.'
  if (status === STATUT_TROP_DE_DEMANDES) return 'Trop de demandes en peu de temps : réessayez dans quelques instants.'
  return `Le serveur a répondu ${status}.`
}

// Faits de la source d'un élément (PRF-11), mis en phrases pour la rubrique « À savoir » : rien que ce que le serveur
// transmet, et ce que la source ne donne pas est dit.

function intervalle({ depuis, avant, jusqua }: PlageAffectee): string {
  if (avant) return depuis ? `de ${depuis} à ${avant} (exclue)` : `avant ${avant}`
  if (jusqua) return depuis ? `de ${depuis} à ${jusqua} (incluse)` : `jusqu’à ${jusqua} (incluse)`
  return depuis ? `à partir de ${depuis}` : 'toutes les versions'
}

function versionsTouchees(paquet: PaquetTouche): string {
  if (paquet.plages.length) return paquet.plages.map(intervalle).join(' ; ')
  if (!paquet.versions.length) return 'non précisées par la source'
  const liste = paquet.versions.join(', ')
  return paquet.autresVersions > 0 ? `${liste} et ${paquet.autresVersions} autres` : liste
}

function correctif(corrigees: readonly string[]): string {
  if (!corrigees.length) return 'Aucune version corrigée connue de la source'
  return `${corrigees.length > 1 ? 'Versions corrigées' : 'Version corrigée'} : ${corrigees.join(', ')}`
}

function paquetAffiche(paquet: PaquetTouche): PaquetAffiche {
  return {
    nom: paquet.ecosysteme ? `${paquet.paquet} (${paquet.ecosysteme})` : paquet.paquet,
    versions: versionsTouchees(paquet),
    correctif: correctif(paquet.corrigees),
  }
}

function precision(type: string, faits: FaitsElementVeille): string | null {
  if (type === 'AVIS_SECURITE' && !faits.paquets.length) return 'La source ne donne ni paquet touché ni version corrigée.'
  if (faits.autresPaquets <= 0) return null
  return faits.autresPaquets > 1
    ? `et ${faits.autresPaquets} autres paquets touchés`
    : 'et 1 autre paquet touché'
}

/** Faits à présenter, ou null quand il n'y a rien à dire (un serveur antérieur ne les transmet pas). */
export function faitsAffiches(element: ElementVeilleProfils): FaitsElement | null {
  const faits = element.faits
  if (!faits) return null
  const affiches = {
    extrait: faits.extrait?.trim() || null,
    paquets: faits.paquets.map(paquetAffiche),
    precision: precision(element.type, faits),
  }
  return affiches.extrait || affiches.paquets.length || affiches.precision ? affiches : null
}
