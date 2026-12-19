// Profil affiché dans « Ma veille » et « Actualités » (PRF-22, ARCH-0060) : état partagé par la liste de la barre et les
// vues, tenu des préférences du compte que renvoie le serveur. Le serveur seul décide du profil affiché et de son repli
// quand un profil est désactivé ; sans profil affiché (serveur antérieur, préférences illisibles), les vues lisent l'union
// des profils actifs.
import { reactive, readonly } from 'vue'
import { choisirProfilAffiche, choisirProfils, lirePreferences, type PreferencesEffectives } from '../api/veille'
import { suivreSession } from '../session/session'

interface EtatProfilAffiche {
  /** Profils actifs du compte. */
  actifs: readonly string[]
  /** Profil affiché ; `null` tant qu'il n'est pas connu. */
  affiche: string | null
}

const etat = reactive<EtatProfilAffiche>({ actifs: [], affiche: null })

/** Enregistrements et fins de session : une lecture lancée avant l'un d'eux rend des profils dépassés. */
let changements = 0

/** État en lecture seule : il ne change que par les préférences reçues du serveur. */
export const etatProfilAffiche = readonly(etat)

function poser(actifs: readonly string[], affiche: string | null): void {
  etat.actifs = [...actifs]
  etat.affiche = affiche
}

/** Retient les profils que rend un enregistrement, sauf si la session qui l'a envoyé s'est close entre-temps. */
async function retenir(enregistrement: Promise<PreferencesEffectives>): Promise<PreferencesEffectives> {
  const sessionClose = suivreSession()
  const preferences = await enregistrement
  if (!sessionClose()) {
    changements += 1
    poser(preferences.profilsActifs, preferences.profilAffiche ?? null)
  }
  return preferences
}

/** Oublie les profils du compte : sa session est terminée. */
export function oublierProfils(): void {
  changements += 1
  poser([], null)
}

/** Profil à demander au serveur ; absent quand il n'est pas connu. */
export function profilDemande(): string | undefined {
  return etat.affiche ?? undefined
}

/** Lit les préférences du compte et en retient les profils, sauf si un changement les a dépassés entre-temps. */
export async function lireProfils(signal?: AbortSignal): Promise<PreferencesEffectives> {
  const changementsConnus = changements
  const preferences = await lirePreferences(signal)
  if (!signal?.aborted && changementsConnus === changements) {
    poser(preferences.profilsActifs, preferences.profilAffiche ?? null)
  }
  return preferences
}

/** Enregistre le profil choisi, puis le retient : les vues ouvertes se relisent. */
export async function afficherProfil(profil: string): Promise<void> {
  await retenir(choisirProfilAffiche(profil))
}

/** Enregistre l'ensemble des profils actifs, puis le retient. */
export function activerProfils(profils: string[]): Promise<PreferencesEffectives> {
  return retenir(choisirProfils(profils))
}
