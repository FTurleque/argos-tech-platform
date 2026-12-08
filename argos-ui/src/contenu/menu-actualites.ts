// Thèmes du sous-menu « Actualités » (PRF-20) : lus sur le serveur à l'ouverture de la session et relus quand la page
// « Actualités » change de thème, leurs nombres évoluant avec la veille. Une lecture dépassée par une plus récente est
// ignorée ; un échec de lecture laisse le sous-menu tel qu'il est (« Toutes les actualités » et « Gérer mes sujets »
// restent proposés).
import { reactive } from 'vue'
import { lireThemesActualites, type ThemeActualitesLu } from '../api/actualites'
import { ApiError } from '../api/client'
import { suiteDeLectures } from './lectures'

/** Thèmes non vides vus par la personne connectée. */
export const etatThemesActualites = reactive<{ themes: readonly ThemeActualitesLu[] }>({ themes: [] })

const ouvrirLecture = suiteDeLectures()

/** Relit les thèmes ; un refus ou une panne du serveur laisse les thèmes déjà lus. */
export async function rafraichirThemesActualites(): Promise<void> {
  const estLaDerniere = ouvrirLecture()
  try {
    const themes = await lireThemesActualites()
    if (estLaDerniere()) etatThemesActualites.themes = themes
  } catch (error_) {
    if (!(error_ instanceof ApiError)) throw error_
  }
}

/** Retire les thèmes d'une session qui se termine, et ignore la lecture qui serait encore en cours. */
export function oublierThemesActualites(): void {
  ouvrirLecture()
  etatThemesActualites.themes = []
}
