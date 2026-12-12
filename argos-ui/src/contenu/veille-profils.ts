// Libellés de la veille par profils (couche contenu, PRF-02, décision Q-3) et du choix des profils
// (PRF-01). La transposition vers le modèle des mises en page est faite par `veille-affichee.ts`.
// Module pur, sans appel réseau ni dépendance à Vue : testé directement par `node --test`.
//
// Aucune règle métier ici (arc42 §5.1) : les éléments reçus sont déjà autorisés, filtrés, dédoublonnés et
// accompagnés de leurs mentions par le serveur. Ce module les nomme (profils, abonnements, types, gravités),
// sans en retirer ni en ajouter.
import type {
  Abonnement,
  EcheanceProduitVeille,
  ElementVeilleProfils,
  FaitsElementVeille,
  FiltreAbonnement,
  PaquetTouche,
  PlageAffectee,
  PlagesAffectees,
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

/** Profils dans l'ordre du catalogue, puis ceux qu'il ne nomme pas. */
export function profilsOrdonnes(profils: readonly string[], catalogue: readonly ProfilCatalogue[]): string[] {
  const publies = catalogue.map((profil) => profil.identifiant)
  return [...publies.filter((profil) => profils.includes(profil)), ...profils.filter((profil) => !publies.includes(profil))]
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
  SUJET: 'sujet',
  ENTITE: 'entité',
  BAROMETRE: 'baromètre',
  SEVERITY: 'gravité minimale',
}

const FILTRE_PAQUET = 'PACKAGE'
const FILTRE_GRAVITE = 'SEVERITY'
const FILTRE_BAROMETRE = 'BAROMETRE'

const TERRITOIRE_FRANCE = 'FR'

/** Niveaux de territoire du serveur, nommés d'après le préfixe du code (`REG-84`, `DEP-69`). */
const NIVEAUX_TERRITOIRE: Readonly<Record<string, string>> = { REG: 'région', DEP: 'département' }

/**
 * Valeur d'un filtre `BAROMETRE`, `<code ROME>:<territoire>`, en « métier M1805, département 69 » : le libellé du métier et
 * du territoire n'est connu que du serveur, aucun appel n'est fait ici. La valeur mal formée reste telle que reçue.
 */
function nomBarometre(valeur: string): string {
  const [, codeRome, territoire] = /^([A-Z]\d{4}):(.+)$/.exec(valeur) ?? []
  if (!codeRome) return valeur
  if (territoire === TERRITOIRE_FRANCE) return `métier ${codeRome}, France entière`
  const [, niveau, code] = /^([A-Z]+)-(.+)$/.exec(territoire) ?? []
  const nomNiveau = niveau ? entree(NIVEAUX_TERRITOIRE, niveau) : undefined
  return nomNiveau ? `métier ${codeRome}, ${nomNiveau} ${code}` : valeur
}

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
  if (filtre.type === FILTRE_BAROMETRE) return nomBarometre(filtre.value)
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

const MOTIF_SUJET = 'SUJET'

/**
 * Sujets suivis pour lesquels le serveur restitue l'élément (motifs de type `SUJET`, SUJ-10), par le libellé de leur
 * fiche (leur identifiant à défaut), dans l'ordre reçu. Les motifs de type `ABONNEMENT` ne s'y ajoutent pas : l'origine
 * nomme déjà les abonnements personnels qui ont retenu l'élément, par leurs critères.
 */
export function sujetsElement(element: ElementVeilleProfils): string[] {
  return (element.motifs ?? [])
    .filter((motif) => motif.type === MOTIF_SUJET)
    .map((motif) => motif.libelle?.trim() || motif.id)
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
  ECHEANCE_PRODUIT: 'Échéance de produit',
}

/** Nature d'une échéance de produit (PRF-15) : sortie d'une version, correctif ou fin de support. */
const NATURES_ECHEANCE: Readonly<Record<string, string>> = {
  SORTIE: 'Sortie',
  CORRECTIF: 'Correctif',
  FIN_DE_SUPPORT: 'Fin de support',
}

/** Libellé de la nature d'une échéance de produit ; undefined si le serveur n'en donne pas ou si elle est inconnue. */
export function libelleNatureEcheance(nature: string | null | undefined): string | undefined {
  return nature ? entree(NATURES_ECHEANCE, nature) : undefined
}

/** Titre d'une échéance : produit puis version, d'après le détail du serveur ; null sans produit. */
export function titreEcheance(echeance: EcheanceProduitVeille | null | undefined): string | null {
  const produit = echeance?.produit?.trim()
  if (!produit) return null
  const version = echeance?.version?.trim()
  return version ? `${produit} ${version}` : produit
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

/** Message d'une session absente ou expirée, selon l'opération. */
const MESSAGES_NON_AUTHENTIFIE = {
  veille: 'Connectez-vous pour consulter votre veille.',
  profils: 'Connectez-vous pour choisir vos profils.',
  choix: 'Connectez-vous pour choisir vos profils.',
  presentation: 'Connectez-vous pour choisir la présentation de votre veille.',
  contenu: 'Connectez-vous pour choisir le contenu de votre veille.',
} as const

/** Message affiché pour un échec d'appel de la veille, des profils, de la présentation ou du contenu. */
export function messageErreurVeille(
  operation: 'veille' | 'profils' | 'choix' | 'presentation' | 'contenu',
  status: number | undefined,
  message: string,
): string {
  if (status === undefined) return message
  if (status === STATUT_NON_AUTHENTIFIE) {
    return MESSAGES_NON_AUTHENTIFIE[operation]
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

/** Éléments d'une liste bornée par le serveur, suivis du nombre de ceux qu'il ne transmet pas. */
function enumeration(montres: readonly string[], autres: number, separateur: string): string {
  const enumeres = montres.join(separateur)
  if (autres <= 0) return enumeres
  return `${enumeres} et ${autres} ${autres > 1 ? 'autres' : 'autre'}`
}

function intervalles({ montrees, autres }: PlagesAffectees): string {
  return enumeration(montrees.map(intervalle), autres, ' ; ')
}

function versionsTouchees({ plages, versions }: PaquetTouche): string {
  const parIntervalles = intervalles(plages)
  const enumerees = enumeration(versions.montrees, versions.autres, ', ')
  return [parIntervalles, enumerees].filter(Boolean).join(' ; ') || 'non précisées par la source'
}

/** Version corrigée, et ce pour quoi la source n'en donne aucune alors qu'elle en donne pour le reste. */
function correctif({ plages, versions, corrigees, sansCorrectif }: PaquetTouche): string {
  if (!corrigees.montrees.length) return 'Aucune version corrigée connue de la source'
  const titre = corrigees.montrees.length + corrigees.autres > 1 ? 'Versions corrigées' : 'Version corrigée'
  const connues = `${titre} : ${enumeration(corrigees.montrees, corrigees.autres, ', ')}`
  const horsIntervalles = plages.montrees.length ? enumeration(versions.montrees, versions.autres, ', ') : ''
  const ouvertes = [intervalles(sansCorrectif), horsIntervalles].filter(Boolean).join(' ; ')
  return ouvertes ? `${connues}. Aucune version corrigée connue de la source pour : ${ouvertes}` : connues
}

function paquetAffiche(paquet: PaquetTouche): PaquetAffiche {
  return {
    nom: paquet.ecosysteme ? `${paquet.paquet} (${paquet.ecosysteme})` : paquet.paquet,
    versions: versionsTouchees(paquet),
    correctif: correctif(paquet),
  }
}

function precision(type: string, faits: FaitsElementVeille): string | null {
  if (type === 'AVIS_SECURITE' && !faits.paquets.length) return 'Aucun paquet touché identifié : voir la source.'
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
