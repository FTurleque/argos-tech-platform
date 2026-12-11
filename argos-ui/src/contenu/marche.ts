// « Suivre le marché » de la page « Gérer l’actualité » (EMP-03, EMP-05, EMP-07) : modèle de vignette d'un baromètre, groupes de
// territoires, messages d'échec et mention de source. Conversion de forme et libellés seulement : la recherche de métiers, les
// territoires de France, l'état de suivi et le seuil du nombre de personnes sont ceux du serveur (arc42 §5.1). Module pur,
// sans dépendance au framework (seul import exécuté : `statuts-http.ts`) : testé par `node --test`.
import type { BarometreVue, MetierVue, TerritoireVue } from '../api/marche.ts'
import { STATUT_TROP_DE_DEMANDES } from '../api/statuts-http.ts'
import type { CodeEtatBarometre, Libelle, VignetteBarometre } from '../mises-en-page/modele.ts'

/** Mention de source des baromètres, en texte et sans logo : chiffres de France Travail, sans calcul d'ARGOS (EMP-05, EMP-06). */
export const MENTION_SOURCE_EMPLOI = 'Source : France Travail. Les chiffres des baromètres sont ceux publiés par France Travail.'

/** Icône du jeu embarqué de l'IHM, décorative ; le métier et le territoire sont écrits en toutes lettres à côté. */
const ICONE_BAROMETRE = 'base-de-donnees'

const LIBELLE_AUTRES_TERRITOIRES = 'Autres territoires'

/** Groupes de la liste des territoires, dans l'ordre d'affichage : le niveau du serveur et le titre du groupe. */
const GROUPES_TERRITOIRES: readonly { readonly niveau: string; readonly libelle: string }[] = [
  { niveau: 'FRANCE', libelle: 'France' },
  { niveau: 'REGION', libelle: 'Régions' },
  { niveau: 'DEPARTEMENT', libelle: 'Départements' },
]

/** Territoires d'un même niveau, sous le titre de leur groupe dans la liste de choix. */
export interface GroupeTerritoires {
  readonly libelle: string
  readonly territoires: readonly TerritoireVue[]
}

/** Territoire dont un baromètre porte le nom : son code et son libellé suffisent. */
export type TerritoireChoisi = Pick<TerritoireVue, 'code' | 'libelle'>

/** Identifiant d'un baromètre, tel que le serveur le désigne pour mettre fin à son suivi. */
export function identifiantBarometre(codeRome: string, territoire: string): string {
  return `${codeRome}:${territoire}`
}

/** Le serveur ne restitue le nombre de personnes qu'à partir de 5 (EMP-07) : absent, aucune phrase, jamais « 0 ». */
function phraseSuiveurs(comptes: number | undefined): string | null {
  return comptes === undefined ? null : `${comptes.toLocaleString('fr-FR')} personnes suivent`
}

/** Phrase d'un suivi suspendu : il compte dans le plafond de 50 baromètres sans donner d'élément (EMP-03-S6). */
export const PRECISION_SUIVI_SUSPENDU =
  'Suivi suspendu : ce baromètre ne donne aucun élément dans « Actualités » tant que vous ne reprenez pas son suivi.'

/** État de la vignette : non suivi, suivi, ou suivi suspendu ; un suivi sans état est actif. */
function etatSuivi(suivi: BarometreVue | undefined): Libelle<CodeEtatBarometre> {
  if (suivi === undefined) return { code: 'NON_SUIVI', libelle: 'Non suivi' }
  if (suivi.etat === 'SUSPENDU') return { code: 'SUSPENDU', libelle: 'Suivi suspendu' }
  return { code: 'SUIVI', libelle: 'Suivi' }
}

interface ElementsVignette {
  readonly codeRome: string
  readonly intitule: string
  readonly territoire: TerritoireChoisi
  readonly appellation: string | null
  readonly suivi: BarometreVue | undefined
}

function vignette(elements: ElementsVignette): VignetteBarometre {
  const { codeRome, intitule, territoire, appellation, suivi } = elements
  const etat = etatSuivi(suivi)
  return {
    identifiant: identifiantBarometre(codeRome, territoire.code),
    codeRome,
    codeTerritoire: territoire.code,
    libelle: intitule,
    nom: `${intitule}, ${territoire.libelle}`,
    territoire: `Territoire : ${territoire.libelle}`,
    appellation: appellation === null ? null : `Appellation : ${appellation}`,
    icone: ICONE_BAROMETRE,
    etat,
    suiveurs: phraseSuiveurs(suivi?.comptes),
    precision: etat.code === 'SUSPENDU' ? PRECISION_SUIVI_SUSPENDU : null,
  }
}

/** Baromètre que l'utilisateur suit, transposé vers le modèle commun des vignettes. */
export function vignetteBarometre(barometre: BarometreVue): VignetteBarometre {
  return vignette({
    codeRome: barometre.codeRome,
    intitule: barometre.intitule,
    territoire: { code: barometre.territoire, libelle: barometre.territoireLibelle },
    appellation: null,
    suivi: barometre,
  })
}

/**
 * Métier trouvé, transposé en vignette du baromètre du territoire choisi : suivi ou non selon la liste des baromètres suivis,
 * indexée par identifiant (`<code ROME>:<territoire>`).
 */
export function vignetteMetier(
  metier: MetierVue,
  territoire: TerritoireChoisi,
  suivis: ReadonlyMap<string, BarometreVue>,
): VignetteBarometre {
  return vignette({
    codeRome: metier.codeRome,
    intitule: metier.intitule,
    territoire,
    appellation: metier.appellation ? metier.appellation : null,
    suivi: suivis.get(identifiantBarometre(metier.codeRome, territoire.code)),
  })
}

/** Territoires regroupés par niveau (France, régions, départements), sans groupe vide, dans l'ordre reçu du serveur. */
export function groupesTerritoires(territoires: readonly TerritoireVue[]): readonly GroupeTerritoires[] {
  const connus = GROUPES_TERRITOIRES.map(({ niveau, libelle }) => ({
    libelle,
    territoires: territoires.filter((territoire) => territoire.type === niveau),
  }))
  const niveauxConnus = new Set(GROUPES_TERRITOIRES.map(({ niveau }) => niveau))
  const autres = territoires.filter((territoire) => !niveauxConnus.has(territoire.type))
  const groupes = autres.length > 0 ? [...connus, { libelle: LIBELLE_AUTRES_TERRITOIRES, territoires: autres }] : connus
  return groupes.filter((groupe) => groupe.territoires.length > 0)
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

/**
 * Phrase qui dit pourquoi une lecture, un suivi ou une fin de suivi a échoué : la limite de débit a sa phrase, tout autre
 * refus (400 pour un métier ou un territoire refusé) garde le message du serveur.
 */
export function messageEchecMarche(echec: unknown): string {
  const lecture = lireEchec(echec)
  if (lecture === null) return 'Erreur inattendue.'
  if (lecture.status === STATUT_TROP_DE_DEMANDES) return 'Trop de demandes en peu de temps : réessayez dans un instant.'
  return lecture.message
}
