<script setup lang="ts">
// « Abonnements » (ABO-13) : abonnements de l'utilisateur avec leur état (actif ou suspendu), suspension,
// réactivation et suppression d'un abonnement personnel (ABO-07, ABO-08). La suppression, définitive, est confirmée
// dans la page avant l'appel. Le serveur décide des droits et renvoie l'état affiché.
import { onMounted, onUnmounted, ref } from 'vue'
import { ApiError } from '../api/client'
import { STATUT_INTROUVABLE } from '../api/statuts-http'
import {
  lireAbonnements,
  reactiverAbonnement,
  supprimerAbonnement,
  suspendreAbonnement,
  type Abonnement,
} from '../api/veille'
import {
  actionsAbonnement,
  confirmationSuppression,
  libelleAction,
  libelleEtat,
  messageErreurAbonnement,
  messageErreurLectureAbonnements,
  nomAbonnement,
  remplacerAbonnement,
  retirerAbonnement,
  type ActionAbonnement,
} from '../contenu/abonnements'

/** Abonnements lus ; `null` tant qu'aucune lecture n'a abouti, pour ne pas annoncer une liste vide à tort. */
const abonnements = ref<Abonnement[] | null>(null)
const chargement = ref(false)
const erreurLecture = ref('')
const actionEnCours = ref<string | null>(null)
const suppressionDemandee = ref<string | null>(null)
const erreurAction = ref('')
const annonce = ref('')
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

/** Applique l'action sur le serveur, reporte sa réponse dans la liste et l'annonce. */
async function appliquer(abonnement: Abonnement, action: ActionAbonnement): Promise<void> {
  const affiches = abonnements.value ?? []
  if (action === 'SUPPRIMER') {
    await supprimerAbonnement(abonnement.id)
    abonnements.value = retirerAbonnement(affiches, abonnement.id)
    annonce.value = `${nomAbonnement(abonnement)} : supprimé.`
    return
  }
  const modifie =
    action === 'SUSPENDRE' ? await suspendreAbonnement(abonnement.id) : await reactiverAbonnement(abonnement.id)
  abonnements.value = remplacerAbonnement(affiches, modifie)
  annonce.value = `${nomAbonnement(modifie)} : ${libelleEtat(modifie.state).toLowerCase()}.`
}

async function agir(abonnement: Abonnement, action: ActionAbonnement): Promise<void> {
  if (action === 'SUPPRIMER' && suppressionDemandee.value !== abonnement.id) {
    suppressionDemandee.value = abonnement.id
    return
  }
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
}

function annulerSuppression(): void {
  suppressionDemandee.value = null
}

onMounted(charger)
onUnmounted(() => annulation.abort())
</script>

<template>
  <section class="card" aria-labelledby="titre-abonnements">
    <h1 id="titre-abonnements">Mes abonnements</h1>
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
      <li v-for="abonnement in abonnements" :key="abonnement.id" class="abonnement">
        <span class="nom">{{ nomAbonnement(abonnement) }}</span>
        <span class="etat" :class="{ suspendu: abonnement.state === 'SUSPENDED' }">
          {{ libelleEtat(abonnement.state) }}
        </span>
        <fieldset v-if="suppressionDemandee === abonnement.id" class="confirmation">
          <legend class="sr-only">Confirmer la suppression</legend>
          <span>{{ confirmationSuppression(abonnement) }}</span>
          <button type="button" :disabled="actionEnCours !== null" @click="agir(abonnement, 'SUPPRIMER')">
            Confirmer la suppression
          </button>
          <button type="button" class="secondary" @click="annulerSuppression">Annuler</button>
        </fieldset>
        <span v-else class="actions">
          <button
            v-for="action in actionsAbonnement(abonnement)"
            :key="action"
            type="button"
            :class="{ secondary: action === 'SUPPRIMER' }"
            :disabled="actionEnCours !== null"
            @click="agir(abonnement, action)"
          >
            {{ libelleAction(action) }}
          </button>
        </span>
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
