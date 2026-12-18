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
      const criteres = { categorie: CATEGORIE_PAR_DEFAUT, texte, suivis: false, page: 0, taille: TAILLE_SUJETS_RECHERCHE }
      const page = await lireSujets(criteres, controleur.signal)
      if (controleur.signal.aborted) return
      sujetsTrouves.value = { sujets: page.items, total: page.total }
    } catch (error_) {
      if (controleur.signal.aborted || estAnnule(error_)) return
      sujetsTrouves.value = null
      erreur.value = error_ instanceof ApiError ? error_.message : 'Erreur inattendue.'
    }
    chargement.value = false
  }

  /** Remplace un sujet trouvé par son état après un suivi, sans relancer la recherche (RCH-08-S2). */
  function remplacer(identifiant: string, remplacement: (sujet: SujetVue) => SujetVue): void {
    if (sujetsTrouves.value === null) return
    const sujets = sujetsTrouves.value.sujets.map((sujet) => (sujet.id === identifiant ? remplacement(sujet) : sujet))
    sujetsTrouves.value = { ...sujetsTrouves.value, sujets }
  }

  /** Suit ou ne suit plus un sujet trouvé (SUJ-03, SUJ-04), puis annonce le résultat. */
  async function changerSuivi(sujet: VignetteSujet, suivre: boolean): Promise<void> {
    if (occupes.has(sujet.identifiant)) return
    occupes.add(sujet.identifiant)
    erreur.value = ''
    annonce.value = ''
    try {
      if (suivre) {
        const recu = await suivreSujet(sujet.identifiant)
        remplacer(sujet.identifiant, () => ({ ...recu, etatSuivi: 'SUIVI' }))
      } else {
        await nePlusSuivreSujet(sujet.identifiant)
        remplacer(sujet.identifiant, (precedent) => ({ ...precedent, etatSuivi: 'NON_SUIVI', comptes: undefined }))
      }
      annonce.value = suivre ? `Vous suivez « ${sujet.libelle} ».` : `Vous ne suivez plus « ${sujet.libelle} ».`
    } catch (error_) {
      erreur.value = messageEchecSuivi(error_, sujet.libelle)
    } finally {
      occupes.delete(sujet.identifiant)
    }
  }

  return { sujetsTrouves, chargement, erreur, annonce, occupes, chercher, changerSuivi, abandonner }
}
