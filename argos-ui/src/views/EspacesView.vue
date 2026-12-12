<script setup lang="ts">
// « Espaces » (ACC-23) : invitations reçues et acceptation, espaces de la personne avec son rôle, création d'un espace.
// Les invitations et les espaces se lisent indépendamment : l'échec de l'une n'empêche pas l'affichage des autres.
import { nextTick, onMounted, ref } from 'vue'
import {
  accepterInvitation,
  creerEspace,
  fetchEspaces,
  type EspaceDeCompte,
  type InvitationEspace,
  type PageInvitations,
} from '../api/espaces'
import { nombrePages } from '../api/pagination'
import { messageEchec } from '../contenu/alimentation'
import { dateCourte, libelleRole } from '../contenu/espaces'
import { lireInvitationsRecues } from '../contenu/invitations-recues'
import { lectureDeVue } from '../contenu/lecture-vue'
import PaginationListe from '../contenu/PaginationListe.vue'
import { redonnerFocusSiPerdu } from '../focus'

/** `null` tant qu'aucune lecture n'a abouti, pour ne pas annoncer une liste vide à tort. */
const espaces = ref<EspaceDeCompte[] | null>(null)
const invitations = ref<PageInvitations | null>(null)
const pageInvitations = ref(0)
const erreurAction = ref('')
const annonce = ref('')
const nom = ref('')
const enCours = ref(false)
const titre = ref<HTMLElement | null>(null)
const titreEspaces = ref<HTMLElement | null>(null)

const {
  erreur: erreurEspaces,
  charger: chargerEspaces,
  reessayer: relireEspaces,
} = lectureDeVue(fetchEspaces, (lus) => (espaces.value = lus))
const {
  erreur: erreurInvitations,
  enCours: lectureInvitations,
  charger: chargerInvitations,
  reessayer: relireInvitations,
} = lectureDeVue(
  () => lireInvitationsRecues(pageInvitations.value),
  (lues) => {
    invitations.value = lues
    pageInvitations.value = lues.page
  },
)

/** Lit une page d'invitations ; celle déjà affichée le reste pendant la lecture et après son échec. */
async function allerPage(page: number): Promise<void> {
  pageInvitations.value = page
  await chargerInvitations()
  // La pagination disparaît quand il ne reste qu'une page.
  await redonnerFocusSiPerdu(titre)
}

/** Nom affiché d'une invitation : l'espace n'est plus lisible si elle a expiré depuis la lecture. */
function nomInvitation(invitation: InvitationEspace): string {
  return invitation.espaceNom ?? 'Espace sans nom lisible'
}

async function rejoindre(invitation: InvitationEspace): Promise<void> {
  if (enCours.value) return
  enCours.value = true
  erreurAction.value = ''
  annonce.value = ''
  try {
    const rejoint = await accepterInvitation(invitation.id)
    annonce.value = `Vous avez rejoint « ${rejoint.nom} », comme ${libelleRole(rejoint.role).toLowerCase()}.`
  } catch (error_) {
    erreurAction.value = messageEchec(error_)
  }
  // Relit la page affichée, pas celle dont la lecture aurait échoué.
  pageInvitations.value = invitations.value?.page ?? 0
  await Promise.all([chargerInvitations(), chargerEspaces()])
  enCours.value = false
  // L'invitation acceptée quitte la liste avec le bouton qui portait le focus.
  await nextTick()
  titre.value?.focus()
}

async function creer(): Promise<void> {
  if (enCours.value) return
  erreurAction.value = ''
  annonce.value = ''
  if (!nom.value.trim()) {
    erreurAction.value = 'Saisissez le nom de l’espace.'
    return
  }
  enCours.value = true
  try {
    const cree = await creerEspace(nom.value.trim())
    nom.value = ''
    annonce.value = `Espace « ${cree.nom} » créé. Vous en êtes administrateur.`
    await chargerEspaces()
  } catch (error_) {
    erreurAction.value = messageEchec(error_)
  } finally {
    enCours.value = false
  }
}

onMounted(() => Promise.all([chargerInvitations(), chargerEspaces()]))
</script>

<template>
  <section class="card" aria-labelledby="titre-espaces">
    <h1 id="titre-espaces" ref="titre" tabindex="-1">Espaces</h1>
    <p class="muted">
      Un espace réunit des membres autour de projets, d’un radar et d’abonnements d’équipe. Ouvrez un espace pour voir ses
      membres et ses réglages.
    </p>
    <p v-if="erreurAction" class="status status-down" role="alert" data-erreur="action">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce>{{ annonce }}</output>
    <p v-if="erreurInvitations" class="status status-down" role="alert" data-erreur="invitations">
      {{ erreurInvitations }}
      <button type="button" class="secondary" @click="relireInvitations(titre)">Relire les invitations</button>
    </p>
    <output v-if="!invitations && !erreurInvitations" class="muted">Chargement de vos invitations…</output>
    <p v-if="invitations && invitations.total === 0" class="muted" data-aucune-invitation>
      Aucune invitation en attente. Une invitation vous parvient par l’adresse e-mail vérifiée de votre compte.
    </p>
    <template v-else-if="invitations">
      <h2>Invitations reçues</h2>
      <ul class="lignes" data-liste="invitations-recues">
        <li v-for="invitation in invitations.items" :key="invitation.id" class="ligne" :data-invitation="invitation.id">
          <span class="nom">
            <strong>{{ nomInvitation(invitation) }}</strong>, comme {{ libelleRole(invitation.role).toLowerCase() }}
          </span>
          <span class="muted">
            <template v-if="invitation.invitePar">Invitation de {{ invitation.invitePar }}, valable</template>
            <template v-else>Valable</template>
            jusqu’au {{ dateCourte(invitation.expireLe) }}
          </span>
          <button type="button" :aria-disabled="enCours ? 'true' : undefined" @click="rejoindre(invitation)">
            Rejoindre<span class="sr-only"> {{ nomInvitation(invitation) }}</span>
          </button>
        </li>
      </ul>
      <PaginationListe
        :page="invitations.page"
        :pages="nombrePages(invitations.total, invitations.size)"
        :chargement="lectureInvitations"
        libelle="Pagination des invitations reçues"
        champ="position-invitations-recues"
        annonce
        @page="allerPage"
      />
    </template>
  </section>

  <section class="card" aria-labelledby="titre-mes-espaces">
    <h2 id="titre-mes-espaces" ref="titreEspaces" tabindex="-1">Mes espaces</h2>
    <p v-if="erreurEspaces" class="status status-down" role="alert" data-erreur="espaces">
      {{ erreurEspaces }}
      <button type="button" class="secondary" @click="relireEspaces(titreEspaces)">Réessayer</button>
    </p>
    <output v-if="!espaces && !erreurEspaces" class="muted">Chargement de vos espaces…</output>
    <p v-if="espaces && espaces.length === 0" data-aucun-espace>Vous n’êtes membre d’aucun espace.</p>
    <ul v-else-if="espaces" class="lignes" data-liste="espaces">
      <li v-for="espace in espaces" :key="espace.id" class="ligne" :data-espace="espace.id">
        <RouterLink class="nom" :to="`/espaces/${espace.id}`">{{ espace.nom }}</RouterLink>
        <span data-champ="role">{{ libelleRole(espace.role) }}</span>
      </li>
    </ul>
  </section>

  <section class="card" aria-labelledby="titre-creation-espace">
    <h2 id="titre-creation-espace">Créer un espace</h2>
    <form novalidate class="saisie" data-formulaire="creation-espace" @submit.prevent="creer">
      <label for="nom-espace">Nom de l’espace</label>
      <input id="nom-espace" v-model="nom" type="text" maxlength="120" autocomplete="off" required />
      <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Créer l’espace</button>
    </form>
  </section>
</template>

<style scoped src="./espace/listes.css"></style>
