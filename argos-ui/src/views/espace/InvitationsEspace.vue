<script setup lang="ts">
// Invitations d'un espace (ACC-05, ACC-23), réservées à son administrateur : inviter une adresse avec un rôle, suivre les
// invitations par pages, révoquer une invitation en attente. ARGOS n'envoie aucun e-mail : la page le dit.
import { nextTick, onMounted, ref } from 'vue'
import {
  fetchInvitations,
  inviter,
  revoquerInvitation,
  ROLES_ESPACE,
  type InvitationEspace,
  type PageInvitations,
  type RoleEspace,
} from '../../api/espaces'
import { nombrePages } from '../../api/pagination'
import { messageEchec } from '../../contenu/alimentation'
import ConfirmationAction from '../../contenu/ConfirmationAction.vue'
import { dateCourte, droitsChanges, libelleEtatInvitation, libelleRole } from '../../contenu/espaces'
import { lectureDeVue } from '../../contenu/lecture-vue'
import PaginationListe from '../../contenu/PaginationListe.vue'

const props = defineProps<{
  espaceId: string
  /** Relit l'espace et le rôle de la personne, même si cette partie a quitté la page entre-temps. */
  relireEspace: () => Promise<void>
}>()

const liste = ref<PageInvitations | null>(null)
const pageDemandee = ref(0)
const email = ref('')
const role = ref<RoleEspace>('LECTEUR')
const enCours = ref(false)
const erreurAction = ref('')
const annonce = ref('')
const titre = ref<HTMLElement | null>(null)

const {
  erreur: erreurLecture,
  enCours: chargement,
  charger,
  reessayer,
} = lectureDeVue(
  () => fetchInvitations(props.espaceId, pageDemandee.value),
  (lue) => (liste.value = lue),
)

/** Lit une page ; celle déjà affichée le reste pendant la lecture et après son échec. */
async function allerPage(page: number): Promise<void> {
  pageDemandee.value = page
  await charger()
}

/** Montre l'invitation émise : le serveur range les invitations de la plus ancienne à la plus récente. */
async function allerDernierePage(): Promise<void> {
  const connue = liste.value
  await allerPage(connue ? Math.floor(connue.total / connue.size) : 0)
  const derniere = liste.value ? nombrePages(liste.value.total, liste.value.size) - 1 : 0
  if (derniere > pageDemandee.value) await allerPage(derniere)
}

async function refuser(echec: unknown): Promise<void> {
  erreurAction.value = messageEchec(echec)
  if (droitsChanges(echec)) await props.relireEspace()
}

async function envoyer(): Promise<void> {
  if (enCours.value) return
  erreurAction.value = ''
  annonce.value = ''
  if (!email.value.trim()) {
    erreurAction.value = 'Saisissez l’adresse e-mail de la personne.'
    return
  }
  enCours.value = true
  try {
    const creee = await inviter(props.espaceId, { email: email.value.trim(), role: role.value })
    email.value = ''
    annonce.value = `${creee.email} : invitation émise, valable jusqu’au ${dateCourte(creee.expireLe)}.`
    await allerDernierePage()
  } catch (error_) {
    await refuser(error_)
  } finally {
    enCours.value = false
  }
}

async function revoquer(invitation: InvitationEspace): Promise<void> {
  erreurAction.value = ''
  annonce.value = ''
  try {
    await revoquerInvitation(props.espaceId, invitation.id)
    annonce.value = `${invitation.email} : invitation révoquée.`
  } catch (error_) {
    await refuser(error_)
  }
  await charger()
  await nextTick()
  titre.value?.focus()
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-invitations">
    <h2 id="titre-invitations" ref="titre" tabindex="-1">Invitations</h2>
    <p data-aucun-courriel>
      ARGOS n’envoie aucun e-mail : prévenez vous-même la personne. Elle trouvera l’invitation dans « Paramètres », puis
      « Espaces », une fois connectée à un compte dont cette adresse est vérifiée.
    </p>
    <form novalidate class="saisie" data-formulaire="invitation" @submit.prevent="envoyer">
      <label for="invitation-email">Adresse e-mail</label>
      <input id="invitation-email" v-model="email" type="email" autocomplete="off" required />
      <label for="invitation-role">Rôle</label>
      <select id="invitation-role" v-model="role">
        <option v-for="propose in ROLES_ESPACE" :key="propose" :value="propose">{{ libelleRole(propose) }}</option>
      </select>
      <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Inviter</button>
    </form>
    <p v-if="erreurAction" class="status status-down" role="alert" data-erreur="action-invitations">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce-invitations>{{ annonce }}</output>
    <p v-if="erreurLecture" class="status status-down" role="alert" data-erreur="liste-invitations">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!liste" class="muted">Chargement des invitations…</output>
    <template v-if="liste">
      <p v-if="liste.total === 0" class="muted">Aucune invitation émise.</p>
      <ul v-else class="lignes" data-liste="invitations">
        <li v-for="invitation in liste.items" :key="invitation.id" class="ligne" :data-invitation="invitation.id">
          <span class="nom">{{ invitation.email }}</span>
          <span data-champ="role">{{ libelleRole(invitation.role) }}</span>
          <span data-champ="etat">{{ libelleEtatInvitation(invitation, new Date()) }}</span>
          <span v-if="invitation.etat === 'EN_ATTENTE'" class="muted" data-champ="expiration">
            jusqu’au {{ dateCourte(invitation.expireLe) }}
          </span>
          <ConfirmationAction
            v-if="invitation.etat === 'EN_ATTENTE'"
            libelle="Révoquer"
            :precision="`l’invitation de ${invitation.email}`"
            :question="`Révoquer l’invitation de ${invitation.email} ?`"
            confirmer="Confirmer la révocation"
            :agir="() => revoquer(invitation)"
          />
        </li>
      </ul>
      <PaginationListe
        :page="liste.page"
        :pages="nombrePages(liste.total, liste.size)"
        :chargement="chargement"
        libelle="Pagination des invitations"
        champ="position-invitations"
        annonce
        @page="allerPage"
      />
    </template>
  </section>
</template>

<style scoped src="./listes.css"></style>
