<script setup lang="ts">
// Domaines d'un espace (REG-12) : leurs règles et leurs experts pour tout membre, leur création et leur modification pour
// l'administrateur. Les noms des experts et les personnes proposées viennent des membres de l'espace.
import { onMounted, ref } from 'vue'
import { fetchMembres, type MembreEspace } from '../../api/espaces'
import { enregistrerDomaine, supprimerDomaine, type DomaineMetier } from '../../api/reglementaire'
import { messageEchec } from '../../contenu/alimentation'
import { droitsChanges } from '../../contenu/espaces'
import { lectureDeVue } from '../../contenu/lecture-vue'
import { codeDomaine } from '../../contenu/reglementaire'
import { redonnerFocusSiPerdu } from '../../focus'
import DomaineReglementaire from './DomaineReglementaire.vue'

const props = defineProps<{
  espaceId: string
  administrateur: boolean
  domaines: readonly DomaineMetier[] | null
  erreurLecture: string
  /** Relit les domaines. */
  relire: () => Promise<boolean>
  reessayer: (cible: HTMLElement | null) => Promise<void>
  /** Relit l'espace et le rôle de la personne, même si cette partie a quitté la page entre-temps. */
  relireEspace: () => Promise<void>
}>()

const membres = ref<MembreEspace[] | null>(null)
const nom = ref('')
const erreurAction = ref('')
const annonce = ref('')
const enCours = ref(false)
const titre = ref<HTMLElement | null>(null)

const {
  erreur: erreurMembres,
  charger: chargerMembres,
  reessayer: reessayerMembres,
} = lectureDeVue(
  () => fetchMembres(props.espaceId),
  (lus) => (membres.value = lus),
)

async function refuser(echec: unknown): Promise<void> {
  erreurAction.value = messageEchec(echec)
  if (droitsChanges(echec)) await props.relireEspace()
  await props.relire()
  await redonnerFocusSiPerdu(titre)
}

/** Montre le refus d'une action sur un domaine que la relecture a retiré de la liste. */
async function signaler(message: string): Promise<void> {
  annonce.value = ''
  erreurAction.value = message
  await redonnerFocusSiPerdu(titre)
}

/** Crée un domaine ; son code vient du nom, et un code déjà pris n'est pas réécrit. */
async function creer(): Promise<void> {
  if (enCours.value) return
  erreurAction.value = ''
  annonce.value = ''
  const libelle = nom.value.trim()
  const code = codeDomaine(libelle)
  if (!code) {
    erreurAction.value = 'Saisissez un nom qui contient des lettres ou des chiffres.'
    return
  }
  const semblable = props.domaines?.find((domaine) => domaine.code === code)
  if (semblable) {
    erreurAction.value = `Le domaine « ${semblable.libelle} » existe déjà sous le code ${code}.`
    return
  }
  enCours.value = true
  try {
    const cree = await enregistrerDomaine(props.espaceId, code, libelle)
    nom.value = ''
    annonce.value = `Domaine « ${cree.libelle} » créé : ajoutez ses règles et ses experts.`
    await props.relire()
  } catch (error_) {
    await refuser(error_)
  } finally {
    enCours.value = false
  }
}

async function supprimer(domaine: DomaineMetier): Promise<void> {
  erreurAction.value = ''
  annonce.value = ''
  try {
    await supprimerDomaine(props.espaceId, domaine.code)
  } catch (error_) {
    await refuser(error_)
    return
  }
  annonce.value = `Domaine « ${domaine.libelle} » supprimé.`
  await props.relire()
  await redonnerFocusSiPerdu(titre)
}

onMounted(chargerMembres)
</script>

<template>
  <section class="card" aria-labelledby="titre-domaines">
    <h2 id="titre-domaines" ref="titre" tabindex="-1">Domaines</h2>
    <p class="muted">
      Un domaine rassemble les textes qui suivent ses règles ; si aucune règle de l’espace ne s’applique à un texte, l’IA peut
      lui proposer un domaine. Ses experts, contributeurs ou administrateurs de l’espace, relisent ses fiches avant leur
      diffusion. Un changement ne vaut que pour les textes collectés ensuite.
    </p>
    <p v-if="erreurLecture" class="status status-down" role="alert" data-erreur="domaines">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!domaines" class="muted">Chargement des domaines…</output>
    <p v-if="erreurMembres" class="status status-down" role="alert" data-erreur="experts-possibles">
      {{ erreurMembres }}
      <button type="button" class="secondary" @click="reessayerMembres(titre)">Réessayer</button>
    </p>
    <p v-if="erreurAction" class="status status-down" role="alert" data-erreur="action-domaines">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce-domaines>{{ annonce }}</output>
    <p v-if="domaines && domaines.length === 0" class="muted" data-aucun-domaine>
      Aucun domaine : aucun texte n’est rattaché à cet espace.
    </p>
    <ul v-else-if="domaines" class="lignes" data-liste="domaines">
      <li v-for="domaine in domaines" :key="domaine.code" class="ligne" :data-domaine="domaine.code">
        <DomaineReglementaire
          :espace-id="espaceId"
          :administrateur="administrateur"
          :domaine="domaine"
          :membres="membres"
          :relire="relire"
          :relire-espace="relireEspace"
          :supprimer="() => supprimer(domaine)"
          :signaler="signaler"
        />
      </li>
    </ul>
    <form
      v-if="administrateur && domaines"
      novalidate
      class="saisie"
      data-formulaire="creation-domaine"
      @submit.prevent="creer"
    >
      <label for="nom-domaine">Nom du domaine</label>
      <input id="nom-domaine" v-model="nom" type="text" maxlength="200" autocomplete="off" required />
      <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Créer le domaine</button>
    </form>
  </section>
</template>

<style scoped src="./listes.css"></style>
