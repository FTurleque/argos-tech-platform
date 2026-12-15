// Échec de chargement d'une vue chargée à la demande (arc42 §8.10, décision du porteur du projet du 2026-12-15) : un
// portail resté ouvert pendant une mise à jour du serveur demande un fichier qui n'existe plus, ou le réseau est coupé.
// La vue affiche alors un message et un bouton « Recharger » ; aucun rechargement automatique, qui perdrait la session
// tenue en mémoire (ADR-0033).
import { reactive } from 'vue'
import type { RouteLocationNormalized, Router } from 'vue-router'

/** Adresse de la vue dont le fichier n'a pas pu se charger, tant qu'aucune autre navigation n'a abouti. */
export const etatChargementVues = reactive({ adresseEnEchec: null as string | null })

/**
 * Une vue de la cible est encore sa fonction d'importation : le routeur remplace cette fonction par la vue chargée, son
 * échec la laisse en place.
 */
export function vueNonChargee(cible: RouteLocationNormalized): boolean {
  return cible.matched.some((enregistrement) =>
    Object.values(enregistrement.components ?? {}).some((composant) => typeof composant === 'function'))
}

/**
 * Retient l'adresse d'une navigation qui échoue faute d'avoir chargé sa vue ; toute navigation menée à son terme
 * l'oublie. Une autre erreur reste signalée comme le routeur le fait sans gestionnaire. Renvoie l'arrêt du suivi.
 */
export function suivreChargementVues(router: Router): () => void {
  const retirerErreur = router.onError((erreur: unknown, cible: RouteLocationNormalized) => {
    if (vueNonChargee(cible)) etatChargementVues.adresseEnEchec = cible.fullPath
    else console.error(erreur)
  })
  const retirerSuite = router.afterEach(() => {
    etatChargementVues.adresseEnEchec = null
  })
  return () => {
    retirerErreur()
    retirerSuite()
  }
}

/**
 * Issue de la première navigation : un échec retenu par le suivi laisse l'application se monter et afficher son
 * message ; toute autre erreur est relancée.
 */
export function relancerSaufEchecDeChargement(erreur: unknown): void {
  if (etatChargementVues.adresseEnEchec === null) throw erreur
}

/** Recharge l'application à l'adresse dont la vue n'a pas pu se charger : la page charge les fichiers à jour. */
export function rechargerA(router: Router, adresse: string): void {
  window.history.replaceState(window.history.state, '', router.resolve(adresse).href)
  window.location.reload()
}
