<script setup lang="ts">
// Rappels du radar d'un espace (RAD-11) : jours avant l'échéance où un rappel part, lus par tout membre et remplacés par
// l'administrateur. Le serveur contrôle leur nombre et leurs bornes ; son refus laisse la saisie et les rappels en place.
import { computed, onMounted, ref } from 'vue'
import { fetchParametresRadar, modifierParametresRadar } from '../../api/radar'
import { messageEchec } from '../../contenu/alimentation'
import { droitsChanges, joursDecroissants, joursDeSaisie, libelleRappels } from '../../contenu/espaces'
import { lectureDeVue } from '../../contenu/lecture-vue'

const props = defineProps<{
  espaceId: string
  administrateur: boolean
  /** Relit l'espace et le rôle de la personne, même si cette partie a quitté la page entre-temps. */
  relireEspace: () => Promise<void>
}>()

const rappels = ref<number[] | null>(null)
const saisie = ref('')
const erreurAction = ref('')
const annonce = ref('')
const enCours = ref(false)
const titre = ref<HTMLElement | null>(null)

const libelle = computed(() => libelleRappels(rappels.value ?? []))

function afficher(jours: number[]): void {
  rappels.value = jours
  saisie.value = joursDecroissants(jours).join(', ')
}

const {
  erreur: erreurLecture,
  charger,
  reessayer,
} = lectureDeVue(
  () => fetchParametresRadar(props.espaceId),
  (lus) => afficher(lus.rappelsJours),
)

async function enregistrer(): Promise<void> {
  if (enCours.value) return
  erreurAction.value = ''
  annonce.value = ''
  const jours = joursDeSaisie(saisie.value)
  if (!jours) {
    erreurAction.value = 'Saisissez des nombres de jours entiers, séparés par des virgules.'
    return
  }
  enCours.value = true
  try {
    afficher((await modifierParametresRadar(props.espaceId, jours)).rappelsJours)
    annonce.value = 'Rappels enregistrés.'
  } catch (echec) {
    erreurAction.value = messageEchec(echec)
    if (droitsChanges(echec)) await props.relireEspace()
  } finally {
    enCours.value = false
  }
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-rappels">
    <h2 id="titre-rappels" ref="titre" tabindex="-1">Rappels du radar</h2>
    <p class="muted">
      Un rappel part ce nombre de jours avant chaque échéance des technologies de l’espace ; 0 désigne le jour même.
      <RouterLink :to="`/espaces/${espaceId}/radar`">Ouvrir le radar de l’espace</RouterLink>
    </p>
    <p v-if="erreurLecture" class="status status-down" role="alert" data-erreur="rappels">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!rappels" class="muted">Chargement des rappels…</output>
    <template v-if="rappels">
      <p>Rappels enregistrés : <strong data-champ="rappels">{{ libelle }}</strong></p>
      <form v-if="administrateur" novalidate class="saisie" data-formulaire="rappels" @submit.prevent="enregistrer">
        <label for="rappels-jours">Jours avant l’échéance</label>
        <input id="rappels-jours" v-model="saisie" type="text" autocomplete="off" aria-describedby="aide-rappels" required />
        <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Enregistrer</button>
        <p id="aide-rappels" class="muted aide">De 1 à 10 nombres distincts, de 0 à 365, séparés par des virgules.</p>
      </form>
    </template>
    <p v-if="erreurAction" class="status status-down" role="alert" data-erreur="action-rappels">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce-rappels>{{ annonce }}</output>
  </section>
</template>

<style scoped src="./listes.css"></style>
<style scoped>
.aide { flex: 1 0 100%; margin: 0; }
</style>
