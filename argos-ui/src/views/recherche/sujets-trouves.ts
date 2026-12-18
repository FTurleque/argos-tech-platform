// Sujets du catalogue trouvés par les mots de la recherche (RCH-08) : lecture annulable, suivi et fin de suivi d'un sujet
// trouvé sans relancer la recherche (RCH-08-S2).
import { reactive, ref } from 'vue'
import { ApiError } from '../../api/client'
import { lireSujets, nePlusSuivreSujet, suivreSujet, type SujetVue } from '../../api/sujets'
import { TAILLE_SUJETS_RECHERCHE } from '../../api/sujets-criteres'
import { CATEGORIE_PAR_DEFAUT, messageEchecSuivi } from '../../contenu/sujets'
import type { VignetteSujet } from '../../mises-en-page/modele'
import { estAnnule } from './erreurs'

/** Sujets trouvés et total du catalogue pour la recherche. */
export interface SujetsTrouves {
  sujets: SujetVue[]
  total: number
}

type Remplacement = (sujet: SujetVue) => SujetVue

/** Lit les sujets du catalogue dont le libellé, la description ou les mots-clés contiennent `texte`. */
async function lireSujetsTrouves(texte: string, signal: AbortSignal): Promise<SujetsTrouves> {
  const criteres = { categorie: CATEGORIE_PAR_DEFAUT, texte, suivis: false, page: 0, taille: TAILLE_SUJETS_RECHERCHE }
  const page = await lireSujets(criteres, signal)
  return { sujets: page.items, total: page.total }
}

function texteEchecLecture(echecLecture: unknown): string {
  return echecLecture instanceof ApiError ? echecLecture.message : 'Erreur inattendue.'
}

/** Remplace un sujet trouvé par son état après un suivi, sans relancer la recherche (RCH-08-S2). */
function remplacerSujet(trouves: SujetsTrouves | null, identifiant: string, remplacement: Remplacement): SujetsTrouves | null {
  if (trouves === null) return null
  return { ...trouves, sujets: trouves.sujets.map((sujet) => (sujet.id === identifiant ? remplacement(sujet) : sujet)) }
}

/** Suit ou ne suit plus le sujet côté serveur (SUJ-03, SUJ-04) et rend le remplacement de son état. */
async function enregistrerSuivi(identifiant: string, suivre: boolean): Promise<Remplacement> {
  if (suivre) {
    const recu = await suivreSujet(identifiant)
    return () => ({ ...recu, etatSuivi: 'SUIVI' })
  }
  await nePlusSuivreSujet(identifiant)
  return (precedent) => ({ ...precedent, etatSuivi: 'NON_SUIVI', comptes: undefined })
}

function annonceSuivi(libelle: string, suivre: boolean): string {
  return suivre ? `Vous suivez « ${libelle} ».` : `Vous ne suivez plus « ${libelle} ».`
}

export function useSujetsTrouves() {
  /** `null` tant qu'aucune recherche n'a porté de mots. */
  const sujetsTrouves = ref<SujetsTrouves | null>(null)
  const chargement = ref(false)
  const erreur = ref('')
  const annonce = ref('')
  const occupes = reactive(new Set<string>())
  let lecture: AbortController | null = null

  /** Abandonne la lecture en cours : sa réponse tardive n'écrase plus l'écran. */
  function abandonner(): void {
    lecture?.abort()
  }

  /** Cherche les sujets du catalogue dont le libellé, la description ou les mots-clés contiennent `texte`. */
  async function chercher(texte: string): Promise<void> {
    abandonner()
    erreur.value = ''
    annonce.value = ''
    if (texte.trim() === '') {
      lecture = null
      sujetsTrouves.value = null
      chargement.value = false
      return
    }
    const controleur = new AbortController()
    lecture = controleur
    chargement.value = true
    try {
      const trouves = await lireSujetsTrouves(texte, controleur.signal)
      if (controleur.signal.aborted) return
      sujetsTrouves.value = trouves
    } catch (error_) {
      if (controleur.signal.aborted || estAnnule(error_)) return
      sujetsTrouves.value = null
      erreur.value = texteEchecLecture(error_)
    }
    chargement.value = false
  }

  /** Suit ou ne suit plus un sujet trouvé, puis annonce le résultat. */
  async function changerSuivi(sujet: VignetteSujet, suivre: boolean): Promise<void> {
    if (occupes.has(sujet.identifiant)) return
    occupes.add(sujet.identifiant)
    erreur.value = ''
    annonce.value = ''
    try {
      const remplacement = await enregistrerSuivi(sujet.identifiant, suivre)
      sujetsTrouves.value = remplacerSujet(sujetsTrouves.value, sujet.identifiant, remplacement)
      annonce.value = annonceSuivi(sujet.libelle, suivre)
    } catch (error_) {
      erreur.value = messageEchecSuivi(error_, sujet.libelle)
    } finally {
      occupes.delete(sujet.identifiant)
    }
  }

  return { sujetsTrouves, chargement, erreur, annonce, occupes, chercher, changerSuivi, abandonner }
}
