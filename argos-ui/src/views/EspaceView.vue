<script setup lang="ts">
// Page d'un espace (ACC-23) : ses parties, choisies par `?partie=` pour que l'adresse se partage et que le retour du
// navigateur fonctionne, puis le changement de nom (administrateur) et le départ (tout membre). Le serveur décide des
// droits ; le rôle lu ne sert qu'à ne pas proposer une commande refusée. L'espace est relu quand la personne change son propre
// rôle et quand un refus montre que ses droits ont changé ; un échec passager de cette relecture laisse la page en place.
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchParametresRadar, modifierParametresRadar } from '../api/radar'
import { fetchEspace, quitterEspace, renommerEspace, type EspaceDeCompte } from '../api/espaces'
import { messageEchec } from '../contenu/alimentation'
import { naviguerSansErreur } from '../contenu/chargement-vues'
import ConfirmationAction from '../contenu/ConfirmationAction.vue'
import { droitsChanges, libelleRole, LIBELLES_PARTIE, partieDemandee, partiesProposees } from '../contenu/espaces'
import { lectureDeVue } from '../contenu/lecture-vue'
import { suivreDemontage } from '../contenu/suivi-demontage'
import { focaliserVueOuverte, redonnerFocusSiPerdu } from '../focus'
import InvitationsEspace from './espace/InvitationsEspace.vue'
import MembresEspace from './espace/MembresEspace.vue'
import RappelsJours from './espace/RappelsJours.vue'
import ReglementaireEspace from './espace/ReglementaireEspace.vue'

const route = useRoute()
const router = useRouter()
const espaceId = computed(() => (typeof route.params.id === 'string' ? route.params.id : ''))

const espace = ref<EspaceDeCompte | null>(null)
const erreurAction = ref('')
const annonce = ref('')
const nom = ref('')
const enCours = ref(false)
const titre = ref<HTMLElement | null>(null)
const estDemontee = suivreDemontage()

const administrateur = computed(() => espace.value?.role === 'ADMINISTRATEUR')
const parties = computed(() => (espace.value ? partiesProposees(espace.value.role) : []))
const partie = computed(() => (espace.value ? partieDemandee(route.query.partie, espace.value.role) : null))

/** Affiche l'espace lu ; un nom en cours de saisie est gardé. */
function afficher(recu: EspaceDeCompte): void {
  if (nom.value === (espace.value?.nom ?? '')) nom.value = recu.nom
  espace.value = recu
}

/** Lit l'espace de l'adresse ; un espace qui n'est plus accessible quitte la page. */
async function lireEspace(): Promise<EspaceDeCompte> {
  const identifiant = espaceId.value
  try {
    return await fetchEspace(identifiant)
  } catch (error_) {
    if (droitsChanges(error_) && identifiant === espaceId.value) espace.value = null
    throw error_
  }
}

const { erreur: erreurLecture, charger, reessayer } = lectureDeVue(lireEspace, afficher)

/** Relit le rôle de la personne ; les commandes retirées cèdent le focus au titre. */
async function relireEspace(): Promise<void> {
  if (await charger()) await redonnerFocusSiPerdu(titre)
}

/** Vrai si la personne est toujours sur la page de cet espace. */
function encoreAffiche(identifiant: string): boolean {
  return !estDemontee() && identifiant === espaceId.value
}

async function renommer(): Promise<void> {
  if (enCours.value) return
  const identifiant = espaceId.value
  erreurAction.value = ''
  annonce.value = ''
  enCours.value = true
  try {
    const renomme = await renommerEspace(identifiant, nom.value.trim())
    if (!encoreAffiche(identifiant)) return
    espace.value = renomme
    nom.value = renomme.nom
    annonce.value = `Espace renommé « ${renomme.nom} ».`
  } catch (error_) {
    if (!encoreAffiche(identifiant)) return
    erreurAction.value = messageEchec(error_)
    if (droitsChanges(error_)) await relireEspace()
  } finally {
    enCours.value = false
  }
}

/** Quitte l'espace ; une personne passée à une autre page y reste. */
async function quitter(): Promise<void> {
  const identifiant = espaceId.value
  erreurAction.value = ''
  annonce.value = ''
  try {
    await quitterEspace(identifiant)
  } catch (error_) {
    if (!encoreAffiche(identifiant)) return
    erreurAction.value = messageEchec(error_)
    if (droitsChanges(error_)) await relireEspace()
    return
  }
  if (!encoreAffiche(identifiant)) return
  if (!(await naviguerSansErreur(router.push('/espaces')))) return
  focaliserVueOuverte()
}

watch(
  espaceId,
  () => {
    espace.value = null
    nom.value = ''
    erreurAction.value = ''
    annonce.value = ''
    void charger()
  },
  { immediate: true },
)
</script>

<template>
  <section class="card" aria-labelledby="titre-espace">
    <p><RouterLink to="/espaces">Tous les espaces</RouterLink></p>
    <h1 id="titre-espace" ref="titre" tabindex="-1">{{ espace?.nom ?? 'Espace' }}</h1>
    <p v-if="erreurLecture" class="status status-down" role="alert" data-erreur="espace">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!espace" class="muted">Chargement de l’espace…</output>
    <template v-if="espace">
      <p class="muted" data-champ="role">Votre rôle : {{ libelleRole(espace.role).toLowerCase() }}.</p>
      <nav aria-label="Parties de l’espace">
        <ul class="parties">
          <li v-for="proposee in parties" :key="proposee">
            <RouterLink v-slot="{ href, navigate }" :to="{ path: `/espaces/${espace.id}`, query: { partie: proposee } }" custom>
              <a :href="href" :aria-current="proposee === partie ? 'page' : undefined" @click="navigate">
                {{ LIBELLES_PARTIE[proposee] }}
              </a>
            </RouterLink>
          </li>
        </ul>
      </nav>
    </template>
  </section>

  <template v-if="espace">
    <MembresEspace
      v-if="partie === 'membres'"
      :key="espace.id"
      :espace-id="espace.id"
      :administrateur="administrateur"
      :relire-espace="relireEspace"
    />
    <InvitationsEspace
      v-else-if="partie === 'invitations'"
      :key="espace.id"
      :espace-id="espace.id"
      :relire-espace="relireEspace"
    />
    <RappelsJours
      v-else-if="partie === 'radar'"
      :key="espace.id"
      titre="Rappels du radar"
      libelle-saisie="Jours avant l’échéance"
      :administrateur="administrateur"
      :lire="() => fetchParametresRadar(espaceId)"
      :modifier="(jours) => modifierParametresRadar(espaceId, jours)"
      :relire-espace="relireEspace"
    >
      Un rappel part ce nombre de jours avant chaque échéance des technologies de l’espace ; 0 désigne le jour même.
      <RouterLink :to="`/espaces/${espace.id}/radar`">Ouvrir le radar de l’espace</RouterLink>
    </RappelsJours>
    <ReglementaireEspace
      v-else
      :key="espace.id"
      :espace-id="espace.id"
      :administrateur="administrateur"
      :relire-espace="relireEspace"
    />

    <section class="card" aria-labelledby="titre-reglages-espace">
      <h2 id="titre-reglages-espace">{{ administrateur ? 'Nom et départ' : 'Départ' }}</h2>
      <form v-if="administrateur" novalidate class="saisie" data-formulaire="nom-espace" @submit.prevent="renommer">
        <label for="nom-espace">Nom de l’espace</label>
        <input id="nom-espace" v-model="nom" type="text" maxlength="120" autocomplete="off" required />
        <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Renommer</button>
      </form>
      <p v-if="erreurAction" class="status status-down" role="alert" data-erreur="action">{{ erreurAction }}</p>
      <output class="muted" aria-live="polite" data-annonce>{{ annonce }}</output>
      <div data-depart>
        <ConfirmationAction
          :key="espace.id"
          libelle="Quitter l’espace"
          :question="`Quitter « ${espace.nom} » ? Vous perdrez l’accès à ses projets ; seule une nouvelle invitation vous le rendra.`"
          confirmer="Confirmer le départ"
          :agir="quitter"
        />
      </div>
    </section>
  </template>
</template>

<style scoped src="./espace/listes.css"></style>
<style scoped>
h1 { overflow-wrap: anywhere; }
.parties { display: flex; flex-wrap: wrap; gap: 0.5rem 1.25rem; list-style: none; margin: 0; padding: 0; }
.parties a[aria-current] { font-weight: 700; }
</style>
