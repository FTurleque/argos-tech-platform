// Thème d'affichage (AFF-12) : « Système » (défaut), « Clair » ou « Sombre », préférence du compte lue avec les autres
// préférences et partagée entre le portail web et le desktop. L'attribut `data-theme` de la racine (`clair` ou
// `sombre`) choisit les variables du cadre (assets/theme.css) et la variante des palettes des mises en page, par la
// propriété `color-scheme` qu'il fixe. Sans session ou avant la lecture de la préférence, l'IHM suit le système, comme
// le fait public/theme-initial.js avant le premier rendu.
import { reactive, readonly, watch } from 'vue'
import { choisirTheme, lirePreferences, type ChoixTheme } from './api/veille'
import { suiteDeLectures } from './contenu/lectures'
import { etatSession, sessionOuverte } from './session/session'

export type { ChoixTheme }

/** Thème réellement appliqué, valeur de l'attribut `data-theme` de la racine. */
export type ThemeApplique = 'clair' | 'sombre'

export const CHOIX_THEMES: readonly ChoixTheme[] = ['SYSTEME', 'CLAIR', 'SOMBRE']

export const LIBELLES_THEMES: Readonly<Record<ChoixTheme, string>> = {
  SYSTEME: 'Système',
  CLAIR: 'Clair',
  SOMBRE: 'Sombre',
}

/** Requête média du thème sombre du système (AFF-12-S2). */
export const REQUETE_SYSTEME_SOMBRE = '(prefers-color-scheme: dark)'

/** Vrai pour une valeur de thème connue du contrat ; un serveur antérieur n'en envoie aucune. */
export function estChoixTheme(valeur: unknown): valeur is ChoixTheme {
  return typeof valeur === 'string' && (CHOIX_THEMES as readonly string[]).includes(valeur)
}

/** Thème appliqué pour un choix, selon que le système est réglé en sombre. */
export function themeApplique(choix: ChoixTheme, systemeSombre: boolean): ThemeApplique {
  if (choix === 'SYSTEME') return systemeSombre ? 'sombre' : 'clair'
  return choix === 'SOMBRE' ? 'sombre' : 'clair'
}

interface EtatTheme {
  choix: ChoixTheme
  applique: ThemeApplique
}

const etat = reactive<EtatTheme>({ choix: 'SYSTEME', applique: 'clair' })

/** Choix courant et thème appliqué, en lecture seule. */
export const etatTheme = readonly(etat)

let requeteSysteme: MediaQueryList | undefined

/**
 * Lectures du compte et choix de l'utilisateur forment une même suite : seule la réponse de la dernière demande
 * s'applique. Une lecture du compte arrivée après un choix, ou la réponse d'un choix dépassé par un autre, est ignorée.
 */
const suiteDuTheme = suiteDeLectures()

function rendre(): void {
  etat.applique = themeApplique(etat.choix, requeteSysteme?.matches ?? false)
  document.documentElement.dataset.theme = etat.applique
}

/**
 * Applique un choix sans rechargement (AFF-12-S1). Le desktop le reçoit pour ouvrir sa prochaine fenêtre dans ce thème,
 * sauf le retour au système de la fin de session : le poste garde le dernier thème du compte.
 */
export function appliquerTheme(choix: ChoixTheme, transmettreAuPoste = true): void {
  etat.choix = choix
  rendre()
  if (transmettreAuPoste) void window.argosDesktop?.setTheme?.(choix)
}

/** Enregistre le choix sur le compte, puis applique le thème que renvoie le serveur. Un refus laisse le thème courant. */
export async function choisirEtAppliquerTheme(choix: ChoixTheme): Promise<void> {
  const estDerniere = suiteDuTheme()
  const preferences = await choisirTheme(choix)
  if (estDerniere()) appliquerTheme(estChoixTheme(preferences.theme) ? preferences.theme : choix)
}

/**
 * Suit le système et la session : le thème du compte s'applique dès que sa session est ouverte et son compte vérifié,
 * celui du système à la fin de la session. Renvoie de quoi arrêter le suivi.
 */
export function installerTheme(): () => void {
  requeteSysteme = typeof window.matchMedia === 'function' ? window.matchMedia(REQUETE_SYSTEME_SOMBRE) : undefined
  const suivreSysteme = (): void => {
    if (etat.choix === 'SYSTEME') rendre()
  }
  requeteSysteme?.addEventListener('change', suivreSysteme)
  rendre()
  const arreterSuivi = watch(
    () => (sessionOuverte() && etatSession.compteVerifie ? etatSession.compte?.id ?? null : null),
    (compte) => {
      const estDerniere = suiteDuTheme()
      if (compte === null) {
        appliquerTheme('SYSTEME', false)
        return
      }
      lirePreferences().then((preferences) => {
        if (!estDerniere() || etatSession.compte?.id !== compte) return
        appliquerTheme(estChoixTheme(preferences.theme) ? preferences.theme : 'SYSTEME')
      }, () => {
        // Préférences illisibles : le thème du système reste appliqué ; les vues qui en dépendent signalent l'erreur.
      })
    },
    { immediate: true },
  )
  return () => {
    requeteSysteme?.removeEventListener('change', suivreSysteme)
    arreterSuivi()
  }
}
