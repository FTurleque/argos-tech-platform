// Ce que les entrées de l'historique de navigation retiennent d'une session (ACC-08-S4). Les marques sont dans l'état
// des entrées : elles les suivent au rechargement du portail web, que sa déconnexion provoque. Aucune donnée de
// l'utilisateur ni de sa session n'y est écrite.
import type { Router, RouterHistory } from 'vue-router'

/** Marque d'une entrée qui retient une vue de la session : vue protégée affichée, ou « session expirée » avec retour. */
const VUE_RETENUE = 'argosVueRetenue'

/** Marque de l'entrée que la déconnexion donne à l'écran de connexion. */
const DECONNEXION = 'argosDeconnexion'

/** État à donner à la navigation de la déconnexion. */
export const ETAT_DECONNEXION = { [DECONNEXION]: true }

/** État à donner à l'écran de connexion qui remplace ou suit la vue d'une session expirée. */
export const ETAT_VUE_RETENUE = { [VUE_RETENUE]: true }

/**
 * Historique donné à `createRouter`, état des entrées compris : le type de `router.options.history` ne déclare pas
 * `state`, que portent les historiques de vue-router (par « hash » et en mémoire).
 */
function historiqueComplet(router: Router): RouterHistory {
  return router.options.history as RouterHistory
}

/**
 * L'entrée courante est l'écran de connexion qu'une déconnexion a mis à la place d'une vue. La marque suit l'entrée quand
 * une autre adresse la remplace : l'adresse est donc contrôlée aussi.
 */
export function entreeDeDeconnexion(router: Router): boolean {
  const historique = historiqueComplet(router)
  return historique.state[DECONNEXION] === true && historique.location === router.resolve({ name: 'connexion' }).fullPath
}

/** Marque l'entrée de chaque vue protégée affichée. */
export function marquerVuesProtegees(router: Router): void {
  router.afterEach((destination, _depart, echec) => {
    const historique = historiqueComplet(router)
    if (echec || destination.meta.public === true || historique.state[VUE_RETENUE]) return
    historique.replace(historique.location, { ...historique.state, ...ETAT_VUE_RETENUE })
  })
}

/**
 * La navigation retrouve une entrée qui retient une vue (retour, avance, rechargement) : l'historique est déjà à la
 * destination et l'entrée porte la marque. Une adresse que la personne ouvre n'a pas cette marque.
 */
export function retrouveUneVueRetenue(router: Router, destination: string): boolean {
  const historique = historiqueComplet(router)
  return historique.location === destination && historique.state[VUE_RETENUE] === true
}
