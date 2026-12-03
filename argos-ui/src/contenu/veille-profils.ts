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
  FiltreAbonnement,
  ProfilCatalogue,
} from '../api/veille'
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

/** Écosystème d'une « package URL » : son nom d'usage et le séparateur entre espace de noms et nom. */
const ECOSYSTEMES: Readonly<Record<string, { nom: string; separateur: string }>> = {
  cargo: { nom: 'Cargo', separateur: '/' },
  composer: { nom: 'Composer', separateur: '/' },
  gem: { nom: 'RubyGems', separateur: '/' },
  golang: { nom: 'Go', separateur: '/' },
  hex: { nom: 'Hex', separateur: '/' },
  maven: { nom: 'Maven', separateur: ':' },
  npm: { nom: 'npm', separateur: '/' },
  nuget: { nom: 'NuGet', separateur: '/' },
  pub: { nom: 'pub', separateur: '/' },
  pypi: { nom: 'PyPI', separateur: '/' },
}

/**
 * Nom d'usage d'un paquet désigné par sa « package URL », par exemple « io.quarkus:quarkus-core (Maven) », sans
 * ses qualificatifs ni son sous-chemin ; la valeur telle quelle si son écosystème est inconnu ou son écriture
 * illisible.
 */
function nomPaquet(valeur: string): string {
  const [, type = '', chemin] = /^pkg:([^/]+)\/([^?#]+)/.exec(valeur) ?? []
  const cle = type.toLowerCase()
  const ecosysteme = Object.hasOwn(ECOSYSTEMES, cle) ? ECOSYSTEMES[cle] : undefined
  if (!ecosysteme || !chemin) return valeur
  try {
    return `${chemin.split('/').map(decodeURIComponent).join(ecosysteme.separateur)} (${ecosysteme.nom})`
  } catch (erreur) {
    if (erreur instanceof URIError) return valeur
    throw erreur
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
  return `${TYPES_FILTRE[filtre.type] ?? filtre.type.toLowerCase()} : ${valeur}`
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
  return TYPES_ELEMENT[type] ?? type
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
  return libelleVecteurCvss(gravite) ?? GRAVITES[gravite.toUpperCase()] ?? gravite.toLowerCase()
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
