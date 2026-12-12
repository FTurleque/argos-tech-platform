// Lecture d'une donnée affichée par une vue : seule la dernière lecture lancée compte, un échec donne un message, et rien
// n'est appliqué après le démontage de la vue.
import { ref, type Ref } from 'vue'
import { redonnerFocusSiPerdu } from '../focus'
import { messageEchec } from './alimentation'
import { droitsChanges } from './espaces'
import { suiteDeLectures } from './lectures'
import { suivreDemontage } from './suivi-demontage'

export interface LectureVue {
  /** Message de l'échec de la dernière lecture, vide sinon. */
  erreur: Ref<string>
  enCours: Ref<boolean>
  /** Lit et applique la donnée ; faux si la lecture a été dépassée ou la vue démontée. */
  charger: () => Promise<boolean>
  /** Relit à la demande : le bouton disparaît avec le message, la cible reçoit alors le focus. */
  reessayer: (cible: HTMLElement | null) => Promise<void>
}

/** À appeler à la création d'un composant ; `retirer` ôte la donnée affichée quand un refus montre que le droit a été perdu. */
export function lectureDeVue<Valeur>(
  lire: () => Promise<Valeur>,
  appliquer: (valeur: Valeur) => void,
  retirer?: () => void,
): LectureVue {
  const erreur = ref('')
  const enCours = ref(false)
  const nouvelleLecture = suiteDeLectures()
  const estDemontee = suivreDemontage()

  async function charger(): Promise<boolean> {
    const estDerniere = nouvelleLecture()
    erreur.value = ''
    enCours.value = true
    let recue: { valeur: Valeur } | null = null
    let message = ''
    let droitPerdu = false
    try {
      recue = { valeur: await lire() }
    } catch (error_) {
      message = messageEchec(error_)
      droitPerdu = droitsChanges(error_)
    }
    if (!estDerniere() || estDemontee()) return false
    if (recue) appliquer(recue.valeur)
    else if (droitPerdu) retirer?.()
    erreur.value = message
    enCours.value = false
    return true
  }

  async function reessayer(cible: HTMLElement | null): Promise<void> {
    if (await charger()) await redonnerFocusSiPerdu({ value: cible })
  }

  return { erreur, enCours, charger, reessayer }
}
