<script setup lang="ts">
// « Mes abonnements » (ABO-13) : abonnements de l'utilisateur avec leur état (actif ou suspendu), suspension,
// réactivation et suppression d'un abonnement personnel (ABO-07, ABO-08). La suppression, définitive, est confirmée
// dans la page avant l'appel. Le serveur décide des droits et renvoie l'état affiché. Une action remplace ou retire
// le bouton utilisé : le focus passe à celui qui lui succède, sinon au titre. Un abonnement à un sujet que le catalogue
// ne contient plus est listé avec une phrase qui le dit (SUJ-08) ; il garde ses actions. Le profil d'un abonnement
// personnel se choisit sur sa ligne, et un abonnement dont le profil est inactif est signalé comme masqué (ABO-14).
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import { ApiError } from '../api/client'
import { STATUT_INTROUVABLE } from '../api/statuts-http'
import {
  lireAbonnements,
  lireCatalogueProfils,
  rattacherAbonnement,
  reactiverAbonnement,
  supprimerAbonnement,
  suspendreAbonnement,
  type Abonnement,
  type ProfilCatalogue,
} from '../api/veille'
import {
  actionsAbonnement,
  confirmationSuppression,
  libelleAction,
  libelleEtat,
  messageErreurAbonnement,
  mentionProfilInactif,
  mentionSujetsRetires,
  messageErreurLectureAbonnements,
  nomAbonnement,
  profilsProposes,
  remplacerAbonnement,
  retirerAbonnement,
  type ActionAbonnement,
} from '../contenu/abonnements'
import ListeProfils from '../contenu/ListeProfils.vue'
import { lireProfils } from '../contenu/profil-affiche'
import { libelleProfil } from '../contenu/veille-profils'

/** Abonnements lus ; `null` tant qu'aucune lecture n'a abouti, pour ne pas annoncer une liste vide à tort. */
const abonnements = ref<Abonnement[] | null>(null)
/** Profils actifs du compte ; `null` tant qu'ils ne sont pas lus : ni choix ni signalement de profil. */
const profilsActifs = ref<readonly string[] | null>(null)
const catalogue = ref<ProfilCatalogue[]>([])
const chargement = ref(false)
const erreurLecture = ref('')
const actionEnCours = ref<string | null>(null)
const suppressionDemandee = ref<string | null>(null)
const erreurAction = ref('')
const annonce = ref('')
const racine = ref<HTMLElement | null>(null)
const titre = ref<HTMLElement | null>(null)
const annulation = new AbortController()

function message(echec: unknown, formuler = messageErreurAbonnement): string {
  return echec instanceof ApiError ? formuler(echec.status, echec.message) : 'Erreur inattendue.'
}

async function charger(): Promise<void> {
  chargement.value = true
  erreurLecture.value = ''
  try {
    abonnements.value = await lireAbonnements(annulation.signal)
  } catch (error_) {
    if (annulation.signal.aborted) return
    abonnements.value = null
    erreurLecture.value = message(error_, messageErreurLectureAbonnements)
  } finally {
    chargement.value = false
  }
}

/** Profils actifs et catalogue : un échec ne retire que le choix du profil, pas la liste. */
async function lireProfilsDuCompte(): Promise<void> {
  const [preferences, publies] = await Promise.allSettled([
    lireProfils(annulation.signal),
    lireCatalogueProfils(annulation.signal),
  ])
  if (preferences.status === 'fulfilled') profilsActifs.value = preferences.value.profilsActifs
  if (publies.status === 'fulfilled') catalogue.value = publies.value
}

/** Rattache l'abonnement au profil choisi (ABO-14) ; un refus laisse celui enregistré et le dit. */
async function rattacher(abonnement: Abonnement, profil: string): Promise<void> {
  erreurAction.value = ''
  annonce.value = ''
  try {
    const modifie = await rattacherAbonnement(abonnement.id, profil)
    abonnements.value = remplacerAbonnement(abonnements.value ?? [], modifie)
    annonce.value = `${nomAbonnement(modifie)} : profil ${libelleProfil(profil, catalogue.value)}.`
  } catch (error_) {
    const ligneChoisie = ligne(abonnement.id)
    erreurAction.value = message(error_)
    if (error_ instanceof ApiError && error_.status === STATUT_INTROUVABLE) {
      await charger()
      await rendreFocus(ligneChoisie, () => null)
    }
  }
}

/**
 * Applique l'action sur le serveur, reporte sa réponse dans la liste et l'annonce. La liste est lue après la réponse : le
 * profil d'un autre abonnement a pu changer pendant l'attente.
 */
async function appliquer(abonnement: Abonnement, action: ActionAbonnement): Promise<void> {
  if (action === 'SUPPRIMER') {
    await supprimerAbonnement(abonnement.id)
    abonnements.value = retirerAbonnement(abonnements.value ?? [], abonnement.id)
    annonce.value = `${nomAbonnement(abonnement)} : supprimé.`
    return
  }
  const modifie =
    action === 'SUSPENDRE' ? await suspendreAbonnement(abonnement.id) : await reactiverAbonnement(abonnement.id)
  abonnements.value = remplacerAbonnement(abonnements.value ?? [], modifie)
  annonce.value = `${nomAbonnement(modifie)} : ${libelleEtat(modifie.state).toLowerCase()}.`
}

function ligne(id: string): HTMLElement | null {
  return racine.value?.querySelector<HTMLElement>(`[data-abonnement="${id}"]`) ?? null
}

function bouton(id: string, action: ActionAbonnement | 'ANNULER'): HTMLElement | null {
  return ligne(id)?.querySelector<HTMLElement>(`[data-action="${action}"]`) ?? null
}

/**
 * Après une action : le bouton actionné s'il reste (refus), sinon le premier du même abonnement (action inverse), sinon
 * le premier de celui qui a pris sa place au rang `rang`.
 */
function successeur(id: string, action: ActionAbonnement, rang: number): HTMLElement | null {
  const affiches = abonnements.value ?? []
  const voisin = ligne(id) ? id : affiches[Math.min(rang, affiches.length - 1)]?.id
  if (voisin === undefined) return null
  return bouton(id, action) ?? ligne(voisin)?.querySelector('button') ?? null
}

/**
 * Donne le focus à `cible`, ou au titre sans cible, une fois la page à jour. Le focus que l'utilisateur a porté hors de
 * la ligne actionnée pendant l'action y reste.
 */
async function rendreFocus(ligneActionnee: HTMLElement | null, cible: () => HTMLElement | null): Promise<void> {
  await nextTick()
  const actif = document.activeElement
  const perdu = !actif || actif === document.body || !actif.isConnected
  if (perdu || ligneActionnee?.contains(actif)) (cible() ?? titre.value)?.focus()
}

async function agir(abonnement: Abonnement, action: ActionAbonnement): Promise<void> {
  const ligneActionnee = ligne(abonnement.id)
  if (action === 'SUPPRIMER' && suppressionDemandee.value !== abonnement.id) {
    suppressionDemandee.value = abonnement.id
    await rendreFocus(ligneActionnee, () => bouton(abonnement.id, 'ANNULER'))
    return
  }
  const rang = abonnements.value?.indexOf(abonnement) ?? 0
  actionEnCours.value = abonnement.id
  erreurAction.value = ''
  annonce.value = ''
  try {
    await appliquer(abonnement, action)
  } catch (error_) {
    erreurAction.value = message(error_)
    if (error_ instanceof ApiError && error_.status === STATUT_INTROUVABLE) await charger()
  } finally {
    actionEnCours.value = null
    suppressionDemandee.value = null
  }
  await rendreFocus(ligneActionnee, () => successeur(abonnement.id, action, rang))
}

async function annulerSuppression(id: string): Promise<void> {
  const ligneActionnee = ligne(id)
  suppressionDemandee.value = null
  await rendreFocus(ligneActionnee, () => bouton(id, 'SUPPRIMER'))
}

onMounted(() => Promise.all([charger(), lireProfilsDuCompte()]))
onUnmounted(() => annulation.abort())
</script>

<template>
  <section ref="racine" class="card" aria-labelledby="titre-abonnements">
    <h1 id="titre-abonnements" ref="titre" tabindex="-1">Mes abonnements</h1>
    <p class="muted">
      Un abonnement suspendu garde ses critères et ne produit plus aucune notification ; la suppression est
      définitive.
    </p>
    <output v-if="chargement && !abonnements" class="muted">Chargement de vos abonnements…</output>
    <p v-if="erreurLecture" class="status status-down" role="alert">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="charger">Réessayer</button>
    </p>
    <p v-if="erreurAction" class="status status-down" role="alert">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce>{{ annonce }}</output>
    <p v-if="abonnements && abonnements.length === 0" data-aucun-abonnement>Vous n’avez aucun abonnement.</p>
    <ul v-else-if="abonnements" class="abonnements">
      <li v-for="abonnement in abonnements" :key="abonnement.id" class="abonnement" :data-abonnement="abonnement.id">
        <span class="nom">{{ nomAbonnement(abonnement) }}</span>
        <span class="etat" :class="{ suspendu: abonnement.state === 'SUSPENDED' }">
          {{ libelleEtat(abonnement.state) }}
        </span>
        <ListeProfils
          v-if="profilsProposes(abonnement, profilsActifs, catalogue).length > 0"
          :precision="`de ${nomAbonnement(abonnement)}`"
          :valeur="abonnement.profil ?? ''"
          :profils="profilsProposes(abonnement, profilsActifs, catalogue)"
          :catalogue="catalogue"
          :enregistrer="(profil) => rattacher(abonnement, profil)"
        />
        <fieldset v-if="suppressionDemandee === abonnement.id" class="confirmation">
          <legend class="sr-only">Confirmer la suppression</legend>
          <span :id="`confirmation-${abonnement.id}`">{{ confirmationSuppression(abonnement) }}</span>
          <button type="button" :disabled="actionEnCours !== null" @click="agir(abonnement, 'SUPPRIMER')">
            Confirmer la suppression
          </button>
          <button
            type="button"
            class="secondary"
            data-action="ANNULER"
            :aria-describedby="`confirmation-${abonnement.id}`"
            :disabled="actionEnCours !== null"
            @click="annulerSuppression(abonnement.id)"
          >
            Annuler
          </button>
        </fieldset>
        <span v-else class="actions">
          <button
            v-for="action in actionsAbonnement(abonnement)"
            :key="action"
            type="button"
            :class="{ secondary: action === 'SUPPRIMER' }"
            :data-action="action"
            :disabled="actionEnCours !== null"
            @click="agir(abonnement, action)"
          >
            {{ libelleAction(action) }}
          </button>
        </span>
        <p v-if="mentionProfilInactif(abonnement, profilsActifs, catalogue)" class="mention muted" data-profil-inactif>
          {{ mentionProfilInactif(abonnement, profilsActifs, catalogue) }}
        </p>
        <p v-if="mentionSujetsRetires(abonnement)" class="mention muted" data-sujets-retires>
          {{ mentionSujetsRetires(abonnement) }}
        </p>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.abonnements {
  list-style: none;
  padding: 0;
  margin: 0;
}
.abonnement {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem 1rem;
  align-items: center;
  padding: 0.5rem 0;
  border-top: 1px solid var(--border);
}
.nom {
  flex: 1 1 16rem;
  overflow-wrap: anywhere;
}
.etat {
  font-weight: 600;
}
.mention {
  flex: 1 0 100%;
  margin: 0;
}
.etat.suspendu {
  font-style: italic;
}
.confirmation {
  border: 0;
  padding: 0;
  margin: 0;
  min-width: 0;
}
.actions,
.confirmation {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
  margin-top: 0;
}
</style>
