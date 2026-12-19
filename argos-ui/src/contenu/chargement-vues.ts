// Échec de chargement d'une vue chargée à la demande (arc42 §8.10, décision du porteur du projet du 2026-12-15) : un
// portail resté ouvert pendant une mise à jour du serveur demande un fichier qui n'existe plus, ou le réseau est coupé.
// La vue affiche alors un message et un bouton « Recharger » ; aucun rechargement automatique, qui perdrait la session
// tenue en mémoire (SEC-0057).
import { reactive } from 'vue'
import type { RouteLocationNormalized, Router } from 'vue-router'

/** Le fichier d'une vue chargée à la demande n'a pas pu se charger (réponse 404, réseau coupé, module en erreur). */
export class EchecChargementVue extends Error {
  constructor(cause: unknown) {
    super('Le fichier d’une vue chargée à la demande n’a pas pu se charger.', { cause })
    this.name = 'EchecChargementVue'
  }
}

/** Fonction d'importation d'une vue dont l'échec se reconnaît comme un échec de chargement. */
export function chargerVue<Vue>(importer: () => Promise<Vue>): () => Promise<Vue> {
  return () =>
    importer().catch((error_: unknown) => {
      throw new EchecChargementVue(error_)
    })
}

/**
 * Adresse de la vue dont le fichier n'a pas pu se charger, tant qu'aucune autre navigation n'a eu lieu ; nombre
 * d'échecs, qui renouvelle le message à chaque échec pour qu'il soit annoncé de nouveau.
 */
export const etatChargementVues = reactive({ adresseEnEchec: null as string | null, echecs: 0 })

/**
 * Retient l'adresse de la dernière navigation demandée quand elle échoue faute d'avoir chargé sa vue : l'échec tardif
 * d'une navigation dépassée par une plus récente ne change pas l'écran. Toute navigation suivante, aboutie ou arrêtée
 * (vue déjà affichée, navigation interrompue), oublie l'échec. Chaque erreur reste écrite dans la console, comme le
 * routeur le fait sans gestionnaire. Renvoie l'arrêt du suivi.
 */
export function suivreChargementVues(router: Router): () => void {
  let derniereCible: RouteLocationNormalized | null = null
  const retirerDepart = router.beforeEach((cible) => {
    derniereCible = cible
  })
  const retirerErreur = router.onError((erreur: unknown, cible: RouteLocationNormalized) => {
    console.error(erreur)
    if (!(erreur instanceof EchecChargementVue) || cible !== derniereCible) return
    etatChargementVues.adresseEnEchec = cible.fullPath
    etatChargementVues.echecs += 1
  })
  const retirerSuite = router.afterEach(() => {
    etatChargementVues.adresseEnEchec = null
  })
  return () => {
    retirerDepart()
    retirerErreur()
    retirerSuite()
  }
}

/**
 * Issue de la première navigation (`main.ts`) : un échec de chargement laisse l'application se monter sur son message.
 * Le montage navigue vers l'adresse de l'historique, qui devient celle de la vue en échec. Toute autre erreur est relancée.
 */
export function retenirEchecInitial(router: Router): (erreur: unknown) => void {
  return (erreur) => {
    if (etatChargementVues.adresseEnEchec === null) throw erreur
    router.options.history.replace(etatChargementVues.adresseEnEchec)
  }
}

/**
 * Navigation lancée par une vue : `true` si elle s'est déroulée sans erreur. Une erreur est déjà traitée par le suivi
 * (message de chargement, console) : la vue s'arrête là.
 */
export function naviguerSansErreur(navigation: Promise<unknown>): Promise<boolean> {
  return navigation.then(
    () => true,
    () => false,
  )
}

/**
 * Recharge l'application à l'adresse dont la vue n'a pas pu se charger, dans une nouvelle entrée de l'historique : la
 * page charge les fichiers à jour et « Précédent » ramène à la vue d'avant.
 */
export function rechargerA(router: Router, adresse: string): void {
  const cible = new URL(router.resolve(adresse).href, window.location.href).href
  if (cible !== window.location.href) window.history.pushState(null, '', cible)
  window.location.reload()
}
