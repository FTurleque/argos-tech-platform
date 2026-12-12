<script setup lang="ts">
// Membres d'un espace (ACC-23) : nom, rôle et ancienneté pour tous ; changement de rôle et retrait pour l'administrateur.
// Baisser son propre rôle se confirme : la personne perd aussitôt la gestion de l'espace. Le retrait de soi-même passe
// par « Quitter l'espace ». Le serveur garde un administrateur : son refus est affiché tel quel.
import { nextTick, onMounted, ref } from 'vue'
import { changerRole, fetchMembres, retirerMembre, ROLES_ESPACE, type MembreEspace, type RoleEspace } from '../../api/espaces'
import { messageEchec } from '../../contenu/alimentation'
import ConfirmationAction from '../../contenu/ConfirmationAction.vue'
import { dateCourte, droitsChanges, libelleRole, nomMembre } from '../../contenu/espaces'
import { lectureDeVue } from '../../contenu/lecture-vue'
import { redonnerFocusSiPerdu } from '../../focus'
import { etatSession } from '../../session/session'

const props = defineProps<{
  espaceId: string
  administrateur: boolean
  /** Relit l'espace et le rôle de la personne, même si cette partie a quitté la page entre-temps. */
  relireEspace: () => Promise<void>
}>()

const membres = ref<MembreEspace[] | null>(null)
/** Rôle choisi pour chaque membre, par identifiant de compte ; initialisé au rôle enregistré. */
const choix = ref<Record<string, RoleEspace>>({})
const erreurAction = ref('')
const annonce = ref('')
const enCours = ref(false)
const titre = ref<HTMLElement | null>(null)

function estMoi(membre: MembreEspace): boolean {
  return membre.compteId === etatSession.compte?.id
}

/** Vrai si la personne a choisi pour elle-même un rôle inférieur au sien. */
function baisseSonRole(membre: MembreEspace): boolean {
  const choisi = choix.value[membre.compteId]
  return estMoi(membre) && ROLES_ESPACE.indexOf(choisi) < ROLES_ESPACE.indexOf(membre.role)
}

function afficher(lus: MembreEspace[]): void {
  membres.value = lus
  choix.value = Object.fromEntries(lus.map((membre) => [membre.compteId, membre.role]))
}

const { erreur: erreurLecture, charger, reessayer } = lectureDeVue(() => fetchMembres(props.espaceId), afficher)

/** Affiche un refus et relit ce qui a pu changer : la liste, ou l'espace si les droits ne sont plus les mêmes. */
async function refuser(echec: unknown): Promise<void> {
  erreurAction.value = messageEchec(echec)
  await (droitsChanges(echec) ? props.relireEspace() : charger())
}

async function enregistrerRole(membre: MembreEspace): Promise<void> {
  if (enCours.value) {
    annonce.value = 'Un autre changement de rôle est en cours : attendez sa fin, puis recommencez.'
    return
  }
  enCours.value = true
  erreurAction.value = ''
  annonce.value = ''
  try {
    const modifie = await changerRole(props.espaceId, membre.compteId, choix.value[membre.compteId])
    membres.value = (membres.value ?? []).map((affiche) => (affiche.compteId === modifie.compteId ? modifie : affiche))
    annonce.value = `${nomMembre(modifie)} : ${libelleRole(modifie.role).toLowerCase()}.`
    if (estMoi(modifie)) await props.relireEspace()
  } catch (error_) {
    choix.value = { ...choix.value, [membre.compteId]: membre.role }
    await refuser(error_)
  } finally {
    enCours.value = false
  }
  // La confirmation disparaît avec la baisse de rôle, faite ou refusée.
  await redonnerFocusSiPerdu(titre)
}

async function retirer(membre: MembreEspace): Promise<void> {
  erreurAction.value = ''
  annonce.value = ''
  try {
    await retirerMembre(props.espaceId, membre.compteId)
  } catch (error_) {
    await refuser(error_)
    return
  }
  membres.value = (membres.value ?? []).filter((affiche) => affiche.compteId !== membre.compteId)
  annonce.value = `${nomMembre(membre)} ne fait plus partie de l’espace.`
  await nextTick()
  titre.value?.focus()
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-membres">
    <h2 id="titre-membres" ref="titre" tabindex="-1">Membres</h2>
    <p class="muted">
      Un lecteur consulte, un contributeur traite aussi les impacts, un administrateur gère en plus les membres, les projets
      et les réglages.
    </p>
    <p v-if="erreurLecture" class="status status-down" role="alert" data-erreur="membres">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!membres" class="muted">Chargement des membres…</output>
    <p v-if="erreurAction" class="status status-down" role="alert" data-erreur="action-membres">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce-membres>{{ annonce }}</output>
    <ul v-if="membres" class="lignes" data-liste="membres">
      <li v-for="membre in membres" :key="membre.compteId" class="ligne" :data-membre="membre.compteId">
        <span class="nom">
          {{ nomMembre(membre) }}<template v-if="estMoi(membre)"> (vous)</template>
          <span class="muted"> · depuis le {{ dateCourte(membre.depuis) }}</span>
        </span>
        <form v-if="administrateur" class="saisie" @submit.prevent="enregistrerRole(membre)">
          <label :for="`role-${membre.compteId}`">Rôle<span class="sr-only"> de {{ nomMembre(membre) }}</span></label>
          <select :id="`role-${membre.compteId}`" v-model="choix[membre.compteId]">
            <option v-for="role in ROLES_ESPACE" :key="role" :value="role">{{ libelleRole(role) }}</option>
          </select>
          <ConfirmationAction
            v-if="baisseSonRole(membre)"
            libelle="Enregistrer"
            precision="votre rôle"
            :question="`Devenir ${libelleRole(choix[membre.compteId]).toLowerCase()} ? Vous ne pourrez plus gérer cet espace ; seul un autre administrateur pourra vous rendre ce rôle.`"
            confirmer="Confirmer le changement"
            :agir="() => enregistrerRole(membre)"
          />
          <button v-else type="submit" :aria-disabled="enCours ? 'true' : undefined">
            Enregistrer<span class="sr-only"> le rôle de {{ nomMembre(membre) }}</span>
          </button>
        </form>
        <span v-else data-champ="role">{{ libelleRole(membre.role) }}</span>
        <ConfirmationAction
          v-if="administrateur && !estMoi(membre)"
          libelle="Retirer"
          :precision="nomMembre(membre)"
          :question="`Retirer ${nomMembre(membre)} de l’espace ? Son accès cesse aussitôt.`"
          confirmer="Confirmer le retrait"
          :agir="() => retirer(membre)"
        />
      </li>
    </ul>
  </section>
</template>

<style scoped src="./listes.css"></style>
