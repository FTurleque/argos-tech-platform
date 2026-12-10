// Modèle de données des mises en page (ADR-0023 point 1, exigence AFF-02).
//
// Contrat unique entre la couche contenu et la couche mise en page : les quatre mises en page
// reçoivent exactement ce modèle et n'en reçoivent pas d'autre. Il ne contient que des éléments
// déjà autorisés, déjà filtrés par profils et garde-fous côté serveur, avec leurs mentions
// obligatoires et des libellés prêts à afficher. Une mise en page n'y ajoute aucun fait et n'en
// retire aucun : seule la forme change.
//
// Module de types seulement, sans import : utilisable par les tests `node --test`.

/**
 * Gravité d'un élément, fixée par la source ou par le moteur d'impact. `non-classee` porte une gravité
 * que la source exprime hors de cette échelle : son libellé reste celui de la source, sauf pour un vecteur
 * CVSS seul, que la couche contenu nomme.
 */
export type CodeGravite = 'critique' | 'elevee' | 'moyenne' | 'faible' | 'non-classee'

/** Nature d'un élément de veille ; une mise en page peut s'en servir pour choisir un style. */
export type CodeNature =
  | 'avis-securite'
  | 'fiche-reglementaire'
  | 'nouvelle-version'
  | 'fin-de-support'
  | 'echeance'
  | 'actualite'

/** Valeur codée accompagnée de son libellé, fourni par la couche contenu. */
export interface Libelle<C extends string = string> {
  readonly code: C
  readonly libelle: string
}

/** Mentions qu'aucune mise en page ne peut omettre (dossier v2.4 §A.3, ADR-0013, ADR-0023 point 4). */
export interface MentionsElement {
  /** Source d'origine ; `url` n'est rendue cliquable que si elle est `http` ou `https`. */
  readonly source: { readonly nom: string; readonly url?: string | null }
  /** Date de publication par la source (ISO 8601), ou null si la source n'en donne pas. */
  readonly publieLe: string | null
  /** Niveau de confiance d'un impact, absent pour une simple information. */
  readonly niveauConfiance: Libelle | null
  /** Vrai si le résumé affiché a été produit par l'IA : la mention « résumé IA » est alors affichée. */
  readonly resumeProduitParIA: boolean
  /**
   * Mention de paternité et de licence exigée par la source (par exemple la Licence Ouverte des textes
   * de la DILA), telle que fournie par le serveur ; null si la source n'en exige pas.
   */
  readonly attribution: string | null
  /** Mention de validation humaine exigée par un garde-fou de profil (PRF-06-S2), texte fourni par le serveur. */
  readonly validation: string | null
  /** Textes des garde-fous des profils actifs qui s'appliquent à l'élément (PRF-06), dans l'ordre reçu. */
  readonly gardeFous: readonly string[]
  /**
   * Origine de l'élément : profils actifs dont il relève, puis abonnements personnels qui l'ont retenu
   * (décision Q-3), sous forme de libellés prêts à afficher ; vide pour un jeu d'exemple sans origine.
   */
  readonly origines: readonly string[]
  /**
   * Sujets suivis pour lesquels l'élément est restitué (SUJ-10), par le libellé de leur fiche ; un élément retenu par
   * deux sujets les porte tous les deux. Vide si aucun sujet ne l'a retenu.
   */
  readonly sujets: readonly string[]
}

/** Rubrique d'un profil actif (PRF-02). */
export interface RubriqueAffichee {
  readonly profil: string
  readonly identifiant: string
  readonly libelle: string
}

/** Rubrique du sommaire d'une veille. */
export interface RubriqueSommaire extends RubriqueAffichee {
  /** Nombre d'éléments de toute la veille dans la rubrique ; absent, le sommaire compte parmi `elements`. */
  readonly nombre?: number
}

/** Projet concerné par un élément, avec le niveau de correspondance calculé sans IA (ADR-0013). */
export interface ProjetConcerne {
  readonly nom: string
  readonly niveau: Libelle | null
}

/** Paquet touché par un avis, prêt à afficher. */
export interface PaquetAffiche {
  readonly nom: string
  readonly versions: string
  /** Version corrigée donnée par la source, ou la mention qu'elle n'en donne aucune. */
  readonly correctif: string
}

/** Faits de la source d'un élément (rubrique « À savoir », PRF-11) : données externes, toujours rendues comme texte. */
export interface FaitsElement {
  readonly extrait: string | null
  readonly paquets: readonly PaquetAffiche[]
  /** Complément sur les paquets : ceux qui ne sont pas détaillés, ou ce que la source ne donne pas. */
  readonly precision: string | null
}

/** Élément de veille prêt à afficher. */
export interface ElementAffiche {
  readonly identifiant: string
  /** Titre venu de la source : donnée externe, toujours rendue comme texte. */
  readonly titre: string
  readonly resume: string | null
  /**
   * Vrai quand l'utilisateur a choisi « faits et résumé » (IAG-06) et que le résumé de cet élément n'est pas produit :
   * la mise en page l'annonce sous les faits, qui restent affichés. Absent ou faux sinon.
   */
  readonly resumeAttendu?: boolean
  /** Faits de la source, ou null s'il n'y en a aucun. */
  readonly faits: FaitsElement | null
  readonly type: Libelle<CodeNature>
  readonly gravite: Libelle<CodeGravite> | null
  /** Rubriques des profils actifs dont relève l'élément, sans doublon (calcul serveur). */
  readonly rubriques: readonly RubriqueAffichee[]
  /** Projets visibles par l'utilisateur et concernés par l'élément (calcul serveur, sous droits). */
  readonly projets: readonly ProjetConcerne[]
  /** Action recommandée, ou null. */
  readonly action: string | null
  readonly mentions: MentionsElement
}

/** Veille à afficher : même modèle pour toutes les mises en page. */
export interface VeilleAffichee {
  /** Vrai pour un jeu de démonstration : chaque mise en page l'annonce comme exemple. */
  readonly exemple: boolean
  /** Date de composition de la veille (ISO 8601), ou null. */
  readonly composeeLe: string | null
  /** Rubriques des profils actifs, dans l'ordre fourni par le serveur. */
  readonly rubriques: readonly RubriqueSommaire[]
  /** Éléments, tous, dans l'ordre reçu : une mise en page n'en retire et n'en ajoute aucun. */
  readonly elements: readonly ElementAffiche[]
}

/** Propriétés communes à toutes les mises en page du catalogue. */
export interface ProprietesMiseEnPage {
  readonly veille: VeilleAffichee
  /**
   * Niveau du titre principal de la mise en page (1 à 5) ; les titres des éléments sont au niveau
   * suivant. Permet d'insérer la mise en page dans un écran qui a déjà ses propres titres.
   */
  readonly niveauTitre?: number
}

/** État de suivi d'un sujet pour l'utilisateur : suivi par lui, inclus par l'abonnement de son équipe, ou non suivi. */
export type CodeEtatSujet = 'NON_SUIVI' | 'SUIVI' | 'INCLUS'

/** Sujet du catalogue prêt à afficher en vignette (SUJ-02) : même modèle pour toutes les mises en page. */
export interface VignetteSujet {
  readonly identifiant: string
  readonly libelle: string
  readonly description: string
  /** Nom de l'icône du jeu embarqué (`icones-sujets.ts`). */
  readonly icone: string
  readonly etat: Libelle<CodeEtatSujet>
  /** Phrase qui complète l'état (« Votre équipe suit ce sujet. » pour un sujet inclus), ou null. */
  readonly precision: string | null
  /** Éléments rapprochés sur les 30 derniers jours. */
  readonly activite: string
  /** Nombre de personnes qui suivent le sujet, ou null quand le serveur ne le restitue pas (SUJ-06). */
  readonly suiveurs: string | null
}

/** Propriétés communes aux listes de vignettes des quatre mises en page ; le bouton est celui du créneau `action`. */
export interface ProprietesListeSujets {
  readonly sujets: readonly VignetteSujet[]
  /** Niveau des titres des vignettes (1 à 6) ; 2 par défaut, sous le titre de la page. */
  readonly niveauTitre?: number
}

/** Entité trouvée par la recherche, prête à afficher en vignette (ENT-02) : même modèle pour toutes les mises en page. */
export interface VignetteEntite {
  readonly identifiant: string
  /** Nom de l'entité, texte d'une source externe (donnée non fiable, rendu échappé). */
  readonly libelle: string
  /** Type en toutes lettres (« Personne », « Film », « Univers »…). */
  readonly type: string
  /** Nom de l'icône du jeu embarqué (`icones-sujets.ts`). */
  readonly icone: string
  /** Indice de désambiguïsation : métier, œuvre connue, années ou nature de la fiche locale (ENT-02-S3). */
  readonly indice: string
  readonly etat: Libelle<CodeEtatSujet>
  /** Nombre de personnes qui suivent l'entité, ou null quand le serveur ne le restitue pas (ENT-11). */
  readonly suiveurs: string | null
}

/** Propriétés communes aux listes de vignettes d'entités ; le bouton et le panneau d'options sont ceux des créneaux. */
export interface ProprietesListeEntites {
  readonly entites: readonly VignetteEntite[]
  /** Niveau des titres des vignettes (1 à 6) ; 2 par défaut, sous le titre de la page. */
  readonly niveauTitre?: number
}

/** Baromètre du marché du travail prêt à afficher en vignette (EMP-03, EMP-07) : même modèle pour toutes les mises en page. */
/** État d'une vignette de baromètre : non suivi, suivi, ou suivi suspendu (EMP-03-S6). */
export type CodeEtatBarometre = 'NON_SUIVI' | 'SUIVI' | 'SUSPENDU'

export interface VignetteBarometre {
  /** Identifiant `<code ROME>:<territoire>` : celui d'un suivi, que le serveur retrouve dans l'adresse de sa suppression. */
  readonly identifiant: string
  readonly codeRome: string
  /** Code du territoire : `FR`, `REG-<code>` ou `DEP-<code>`. */
  readonly codeTerritoire: string
  /** Intitulé du métier, texte du référentiel ROME (rendu échappé). */
  readonly libelle: string
  /** Métier et territoire en une expression (« Développeur, Rhône ») : nom accessible du bouton et texte des annonces. */
  readonly nom: string
  /** Territoire en toutes lettres, avec son intitulé (« Territoire : Rhône »). */
  readonly territoire: string
  /** Appellation qui a fait trouver le métier, avec son intitulé, ou null quand l'intitulé a suffi. */
  readonly appellation: string | null
  /** Nom de l'icône du jeu embarqué (`icones-sujets.ts`). */
  readonly icone: string
  readonly etat: Libelle<CodeEtatBarometre>
  /** Nombre de personnes qui suivent le baromètre, ou null quand le serveur ne le restitue pas, sous 5 (EMP-07). */
  readonly suiveurs: string | null
  /** Phrase qui complète l'état d'un suivi suspendu, ou null. */
  readonly precision: string | null
}

/** Propriétés communes aux listes de vignettes de baromètres ; le bouton de suivi est celui du créneau `action`. */
export interface ProprietesListeBarometres {
  readonly barometres: readonly VignetteBarometre[]
  /** Niveau des titres des vignettes (1 à 6) ; 2 par défaut, sous le titre de la page. */
  readonly niveauTitre?: number
}
