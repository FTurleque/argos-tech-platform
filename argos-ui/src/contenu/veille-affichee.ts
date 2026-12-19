// Transposition de la veille restituée par le serveur (`GET /api/v1/me/veille`, schéma `VeilleProfils`)
// vers le modèle commun des mises en page (`mises-en-page/modele.ts`, ARCH-0023 point 1, AFF-02).
// Module pur de la couche contenu, sans appel réseau ni dépendance à Vue : testé par `node --test`.
//
// Conversion de forme uniquement (arc42 §5.1) : chaque élément reçu donne exactement un élément affiché,
// dans l'ordre reçu ; aucun n'est retiré, ajouté, trié ni fusionné. L'union des profils actifs et des
// abonnements personnels, le dédoublonnage, les garde-fous et les droits sont calculés par le serveur.
// Les mentions reçues (validation, garde-fous, « produit par l'IA », paternité de la source) sont toutes
// transmises. Le catalogue des profils et la liste des abonnements ne servent qu'à nommer.
import { nombrePages } from '../api/pagination.ts'
import type {
  Abonnement,
  ContenuVeille,
  EcheanceProduitVeille,
  ElementVeilleProfils,
  ProfilCatalogue,
  VeilleProfils,
} from '../api/veille'
import type {
  CodeGravite,
  CodeNature,
  ElementAffiche,
  Libelle,
  MentionsElement,
  ProjetConcerne,
  RubriqueAffichee,
  RubriqueSommaire,
  VeilleAffichee,
} from '../mises-en-page/modele'
import {
  entree,
  faitsAffiches,
  libelleGravite,
  libelleNatureEcheance,
  libelleType,
  originesElement,
  sujetsElement,
  titreEcheance,
} from './veille-profils.ts'

const NATURES: Readonly<Record<string, CodeNature>> = {
  AVIS_SECURITE: 'avis-securite',
  FICHE_REGLEMENTAIRE: 'fiche-reglementaire',
}

const NATURES_ECHEANCE: Readonly<Record<string, CodeNature>> = {
  SORTIE: 'nouvelle-version',
  CORRECTIF: 'nouvelle-version',
  FIN_DE_SUPPORT: 'fin-de-support',
}

const TYPE_ECHEANCE_PRODUIT = 'ECHEANCE_PRODUIT'

/** Nature d'une échéance de produit : sa sortie, son correctif ou sa fin de support ; `echeance` si le serveur ne la dit pas. */
function natureEcheance(echeance: EcheanceProduitVeille | null | undefined): Libelle<CodeNature> {
  const libelle = libelleNatureEcheance(echeance?.nature)
  if (!libelle || !echeance) return { code: 'echeance', libelle: libelleType(TYPE_ECHEANCE_PRODUIT) }
  return { code: entree(NATURES_ECHEANCE, echeance.nature) ?? 'echeance', libelle }
}

/**
 * Nature affichée d'un type d'élément du serveur ; un type inconnu garde son libellé, sous la nature `actualite`.
 * Une échéance de produit prend la nature de son détail (`echeance`).
 */
export function nature(type: string, echeance?: EcheanceProduitVeille | null): Libelle<CodeNature> {
  if (type === TYPE_ECHEANCE_PRODUIT) return natureEcheance(echeance)
  return { code: entree(NATURES, type) ?? 'actualite', libelle: libelleType(type) }
}

const GRAVITES: Readonly<Record<string, CodeGravite>> = {
  CRITICAL: 'critique',
  HIGH: 'elevee',
  MEDIUM: 'moyenne',
  MODERATE: 'moyenne',
  LOW: 'faible',
}

/**
 * Gravité affichée ; une gravité hors de l'échelle garde le libellé de la source (`non-classee`), sauf un vecteur
 * CVSS seul, qui est nommé.
 */
export function gravite(valeur: string | null | undefined): Libelle<CodeGravite> | null {
  const libelle = libelleGravite(valeur)
  if (!valeur || !libelle) return null
  return { code: entree(GRAVITES, valeur.toUpperCase()) ?? 'non-classee', libelle }
}

const NIVEAUX: Readonly<Record<string, string>> = {
  EXACT: 'correspondance exacte',
  PROBABLE: 'correspondance probable',
  A_VERIFIER: 'à vérifier',
}

function projet(concerne: ElementVeilleProfils['projets'][number]): ProjetConcerne {
  return {
    nom: concerne.projet ?? concerne.projetId,
    niveau: concerne.niveau
      ? { code: concerne.niveau, libelle: entree(NIVEAUX, concerne.niveau.toUpperCase()) ?? concerne.niveau.toLowerCase() }
      : null,
  }
}

function texte(valeur: string | null | undefined): string | null {
  const nettoye = valeur?.trim()
  return nettoye || null
}

function rubriquesDe(element: ElementVeilleProfils): RubriqueAffichee[] {
  return (element.rubriques ?? []).map((rubrique) => (
    { profil: rubrique.profil, identifiant: rubrique.identifiant, libelle: rubrique.libelle }
  ))
}

/** Type des éléments dont le serveur produit le résumé en arrière-plan (IAG-06) : les avis de sécurité qui portent un extrait. */
const TYPE_AVEC_RESUME_IA = 'AVIS_SECURITE'

/**
 * Élément affiché correspondant à un élément de la veille. Les faits reçus sont repris ; un vecteur CVSS seul et les
 * « package URL » des abonnements sont nommés par leur libellé d'usage. Avec le contenu `FAITS_ET_RESUME`, un avis sans
 * résumé est marqué `resumeAttendu` : la mise en page annonce que le résumé n'est pas disponible (IAG-06-S2).
 */
export function elementAffiche(
  element: ElementVeilleProfils,
  catalogue: readonly ProfilCatalogue[] = [],
  abonnements: readonly Abonnement[] = [],
  contenu: ContenuVeille = 'FAITS',
): ElementAffiche {
  const resume = texte(element.resume)
  const resumeAttendu = resumeEstAttendu(element, resume, contenu)
  return {
    identifiant: `${element.type}:${element.id}`,
    titre: titreEcheance(element.echeance) ?? element.titre ?? element.identifiant ?? element.id,
    resume,
    ...(resumeAttendu ? { resumeAttendu } : {}),
    faits: faitsAffiches(element),
    type: nature(element.type, element.echeance),
    gravite: gravite(element.gravite),
    rubriques: rubriquesDe(element),
    projets: (element.projets ?? []).map(projet),
    action: texte(element.faits?.action),
    mentions: mentionsDe(element, resume, catalogue, abonnements),
  }
}

/** Vrai si le contenu demande le résumé d'un avis qui porte un extrait mais n'a pas encore de résumé (IAG-06-S2). */
function resumeEstAttendu(element: ElementVeilleProfils, resume: string | null, contenu: ContenuVeille): boolean {
  return (
    contenu === 'FAITS_ET_RESUME' &&
    resume === null &&
    element.type === TYPE_AVEC_RESUME_IA &&
    texte(element.faits?.extrait) !== null
  )
}

/** Mentions reçues de l'élément, toutes transmises ; « produit par l'IA » seulement avec un résumé affiché. */
function mentionsDe(
  element: ElementVeilleProfils,
  resume: string | null,
  catalogue: readonly ProfilCatalogue[],
  abonnements: readonly Abonnement[],
): MentionsElement {
  return {
    source: { nom: element.source ?? 'source non précisée', url: element.lien },
    publieLe: element.date,
    niveauConfiance: null,
    resumeProduitParIA: resume !== null && texte(element.mentionIa) !== null,
    attribution: texte(element.mentionSource),
    validation: texte(element.mentionValidation),
    gardeFous: [...(element.gardeFous ?? [])],
    origines: originesElement(element, catalogue, abonnements),
    sujets: sujetsElement(element),
  }
}

/** Rubriques du sommaire du serveur, avec leur nombre sur toute la veille. */
function rubriquesComptees(veille: VeilleProfils): RubriqueSommaire[] {
  return (veille.sommaire ?? []).map((rubrique) => (
    { profil: rubrique.profil, identifiant: rubrique.identifiant, libelle: rubrique.libelle, nombre: rubrique.nombre }
  ))
}

/**
 * Rubriques, d'après le catalogue, des profils que couvre la veille : ceux du sommaire du serveur, qui ne porte que sur le
 * profil affiché (PRF-22), ou tous les profils actifs pour un serveur qui n'en rend pas.
 */
function rubriquesDesProfils(veille: VeilleProfils, catalogue: readonly ProfilCatalogue[]): RubriqueAffichee[] {
  const couverts = veille.sommaire ? [...new Set(veille.sommaire.map((rubrique) => rubrique.profil))] : (veille.profilsActifs ?? [])
  return couverts.flatMap((profil) => {
    const connu = catalogue.find((profilCatalogue) => profilCatalogue.identifiant === profil)
    return (connu?.rubriques ?? []).map((rubrique) => (
      { profil, identifiant: rubrique.identifiant, libelle: rubrique.libelle }
    ))
  })
}

/**
 * Rubriques du sommaire : celles du sommaire du serveur, puis celles des profils couverts d'après le catalogue et celles
 * que portent les éléments, dans l'ordre de première apparition. Sans doublon (clé profil et identifiant).
 */
export function rubriquesDuSommaire(
  veille: VeilleProfils,
  catalogue: readonly ProfilCatalogue[] = [],
): RubriqueSommaire[] {
  const parCle = new Map<string, RubriqueSommaire>()
  const candidates = [
    ...rubriquesComptees(veille),
    ...rubriquesDesProfils(veille, catalogue),
    ...(veille.items ?? []).flatMap(rubriquesDe),
  ]
  for (const rubrique of candidates) {
    const cle = `${rubrique.profil}/${rubrique.identifiant}`
    if (!parCle.has(cle)) parCle.set(cle, rubrique)
  }
  return [...parCle.values()]
}

/** Veille réelle de l'utilisateur au format des mises en page (`exemple` vaut toujours faux). */
export function veilleAffichee(
  veille: VeilleProfils,
  catalogue: readonly ProfilCatalogue[] = [],
  abonnements: readonly Abonnement[] = [],
  composeeLe: string | null = null,
  contenu: ContenuVeille = 'FAITS',
): VeilleAffichee {
  return {
    exemple: false,
    composeeLe,
    rubriques: rubriquesDuSommaire(veille, catalogue),
    elements: (veille.items ?? []).map((element) => elementAffiche(element, catalogue, abonnements, contenu)),
  }
}

/** Position d'une page de la veille (PRF-09) : numéro de page, nombre de pages, libellés du total et de la position. */
export interface PositionVeille {
  page: number
  /** Nombre de pages (au moins 1). */
  pages: number
  /** Nombre total d'éléments de la veille, toutes pages confondues. */
  synthese: string
  /** « Page n sur m ». */
  libelle: string
}

/** Position de la page reçue, d'après la page, la taille et le total établis par le serveur. */
export function positionVeille(veille: VeilleProfils): PositionVeille {
  const total = Math.max(0, veille.total ?? 0)
  const taille = Math.max(1, veille.size ?? 1)
  const pages = nombrePages(total, taille)
  const page = Math.min(Math.max(0, veille.page ?? 0), pages - 1)
  return {
    page,
    pages,
    synthese: total > 1 ? `${total} éléments dans votre veille` : `${total} élément dans votre veille`,
    libelle: `Page ${page + 1} sur ${pages}`,
  }
}
