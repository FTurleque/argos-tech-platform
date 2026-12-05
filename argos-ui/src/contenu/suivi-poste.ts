// Branchement du suivi des alertes du poste sur l'API, le pont desktop et l'état réactif de l'IHM
// (changement notifier-sur-le-poste). La logique est dans alertes-poste.ts.
import { reactive } from 'vue'
import { confirmerRemise, fetchAlertesPosteEnAttente } from '../api/client'
import { afficherCompteur, isDesktop, notifierAlerte } from '../platform'
import { SuiviAlertesPoste, type DependancesSuivi, type EtatSuivi, type StockageOuvertes } from './alertes-poste'

/**
 * Une liste gardée sur le poste sans compte, sous `nom`, revient au premier compte qui la lit, puis disparaît : les
 * comptes suivants ne la voient pas.
 */
function reprendreListeSansCompte(nom: string, cleDuCompte: string): void {
  const sansCompte = window.localStorage.getItem(nom)
  if (sansCompte === null) return
  if (window.localStorage.getItem(cleDuCompte) === null) window.localStorage.setItem(cleDuCompte, sansCompte)
  window.localStorage.removeItem(nom)
}

/** Mémoire locale de l'IHM pour un compte : identifiants d'alertes seulement, jamais leur contenu. */
function stockageLocal(nom: string, compteId: string): StockageOuvertes {
  const cle = `${nom}.${compteId}`
  return {
    lire() {
      reprendreListeSansCompte(nom, cle)
      const brut = window.localStorage.getItem(cle)
      return brut ? (JSON.parse(brut) as string[]) : []
    },
    ecrire(ids) {
      window.localStorage.setItem(cle, JSON.stringify(ids))
    },
  }
}

/**
 * Mémoires des alertes ouvertes et traitées, propres au compte : un autre compte du même poste ne les lit pas. Compte
 * illisible : aucune mémoire locale, la liste vit le temps de la session.
 */
function memoiresDuCompte(compteId: string | undefined): Pick<DependancesSuivi, 'stockage' | 'stockageTraitees'> {
  if (compteId === undefined) return {}
  return {
    stockage: stockageLocal('argos.alertes-ouvertes', compteId),
    stockageTraitees: stockageLocal('argos.alertes-traitees', compteId),
  }
}

const ETAT_SANS_SUIVI: EtatSuivi = { connexion: 'INCONNUE', ouvertes: 0, recuesPendantCoupure: 0 }

export const etatPoste = reactive<EtatSuivi>({ ...ETAT_SANS_SUIVI })

let suivi: SuiviAlertesPoste | null = null

/** Démarre le suivi des alertes du compte dans le client desktop ; sans effet dans le navigateur. */
export function demarrerSuiviPoste(compteId: string | undefined): void {
  if (!isDesktop || suivi) return
  suivi = new SuiviAlertesPoste({
    lister: fetchAlertesPosteEnAttente,
    remettre: confirmerRemise,
    notifier: notifierAlerte,
    compteur: afficherCompteur,
    surEtat: (etat) => Object.assign(etatPoste, etat),
    ...memoiresDuCompte(compteId),
  })
  suivi.demarrer()
}

/**
 * Arrête le suivi (fin de session, changement connecter-ihm-oidc) et remet à zéro compteur et bandeaux ; il reprendra
 * à la connexion suivante.
 */
export function arreterSuiviPoste(): void {
  suivi?.arreter()
  suivi = null
  Object.assign(etatPoste, ETAT_SANS_SUIVI)
  afficherCompteur(0)
}

/** L'alerte a été affichée dans l'application : elle n'est plus ouverte. */
export function alerteConsultee(id: string): void {
  suivi?.marquerConsultee(id)
}

export function oublierCoupure(): void {
  suivi?.oublierCoupure()
}
