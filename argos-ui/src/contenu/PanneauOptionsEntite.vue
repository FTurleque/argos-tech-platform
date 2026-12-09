<script setup lang="ts">
// Panneau d'options de suivi d'une entité (ENT-03, ENT-07, ENT-14) : types d'événements, territoire, fonctions d'une personne
// et formats d'édition d'un artiste ou d'un label.
// Les options proposées sont celles que le serveur donne pour le type (`detail.options`) ; celles cochées sont les options
// choisies si l'entité est suivie, sinon celles par défaut (ENT-03-S4). Le panneau ne parle pas au serveur : il rend la
// sélection à la vue qui l'enregistre. Le style vient de la mise en page qui l'accueille (`.panneau-options`).
import { computed, ref, useId, watch } from 'vue'
import type { EntiteDetail } from '../api/entites'
import { libelleEvenement, libelleFonction, libelleFormat, optionsInitiales, territoiresProposes } from './entites'

const props = defineProps<{
  /** Nom de l'entité, qui nomme le formulaire. */
  nom: string
  /** Identifiant du formulaire, cible de l'attribut `aria-controls` du bouton qui l'ouvre. */
  identifiant: string
  /** Détail lu au serveur ; absent tant qu'il charge ou si sa lecture a échoué. */
  detail: EntiteDetail | null
  chargement: boolean
  /** Phrase d'échec de la lecture des options. */
  erreur: string
  /** Vrai tant qu'un enregistrement est en cours : le bouton reste focalisable et ignore le clic. */
  occupe: boolean
}>()
const emit = defineEmits<{
  valider: [selection: { evenements: string[]; territoire: string; fonctions: string[]; formats: string[] }]
  fermer: []
}>()

const prefixe = useId()
const evenements = ref<string[]>([])
const fonctions = ref<string[]>([])
const formats = ref<string[]>([])
const territoire = ref('')
const manque = ref('')

const suivie = computed(() => props.detail?.etatSuivi === 'SUIVI')
const territoires = computed(() =>
  props.detail === null
    ? []
    : territoiresProposes(props.detail.options.territoireParDefaut, props.detail.optionsChoisies?.territoire),
)
const formatsProposes = computed(() => props.detail?.options.formats ?? [])
const message = computed(() => manque.value || props.erreur)

watch(
  () => props.detail,
  (detail) => {
    if (detail === null) return
    const initiales = optionsInitiales(detail.options, detail.optionsChoisies)
    evenements.value = initiales.evenements
    fonctions.value = initiales.fonctions
    formats.value = initiales.formats
    territoire.value = initiales.territoire
    manque.value = ''
  },
  { immediate: true },
)

/** Valeurs cochées, dans l'ordre où le serveur les propose. */
function dansLOrdre(proposees: readonly string[], cochees: readonly string[]): string[] {
  return proposees.filter((valeur) => cochees.includes(valeur))
}

function valider(): void {
  if (props.occupe || props.detail === null) return
  const selection = {
    evenements: dansLOrdre(props.detail.options.evenements, evenements.value),
    territoire: territoire.value,
    fonctions: dansLOrdre(props.detail.options.fonctions, fonctions.value),
    formats: dansLOrdre(formatsProposes.value, formats.value),
  }
  if (selection.evenements.length === 0) {
    manque.value = 'Cochez au moins un type d’événement.'
    return
  }
  manque.value = ''
  emit('valider', selection)
}
</script>

<template>
  <form :id="identifiant" class="panneau-options" :aria-label="`Options de suivi de ${nom}`" @submit.prevent="valider">
    <output v-if="chargement" class="muted" data-champ="chargement-options">Chargement des options…</output>
    <p v-if="message" class="status status-down" role="alert" data-champ="erreur-options">{{ message }}</p>
    <template v-if="detail">
      <fieldset>
        <legend>Types d’événements</legend>
        <label v-for="valeur in detail.options.evenements" :key="valeur">
          <input v-model="evenements" type="checkbox" :value="valeur" />
          {{ libelleEvenement(valeur) }}
        </label>
      </fieldset>
      <div>
        <label :for="`${prefixe}-territoire`">Territoire</label>
        <select :id="`${prefixe}-territoire`" v-model="territoire">
          <option v-for="proposition in territoires" :key="proposition.code" :value="proposition.code">
            {{ proposition.libelle }}
          </option>
        </select>
      </div>
      <fieldset v-if="detail.options.fonctions.length > 0">
        <legend>Fonctions</legend>
        <label v-for="valeur in detail.options.fonctions" :key="valeur">
          <input v-model="fonctions" type="checkbox" :value="valeur" />
          {{ libelleFonction(valeur) }}
        </label>
      </fieldset>
      <fieldset v-if="formatsProposes.length > 0">
        <legend>Formats d’édition</legend>
        <label v-for="valeur in formatsProposes" :key="valeur">
          <input v-model="formats" type="checkbox" :value="valeur" />
          {{ libelleFormat(valeur) }}
        </label>
      </fieldset>
    </template>
    <div class="actions">
      <button v-if="detail" type="submit" class="bouton-suivi" :aria-disabled="occupe ? 'true' : undefined">
        {{ suivie ? 'Enregistrer les options' : 'Suivre avec ces options' }}
      </button>
      <button type="button" class="bouton-suivi" data-etat="SUIVI" data-action-fermer @click="emit('fermer')">Fermer</button>
    </div>
  </form>
</template>
