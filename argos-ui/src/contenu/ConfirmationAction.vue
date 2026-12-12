<script setup lang="ts">
// Action confirmée dans la page (ACC-23-S4) : le bouton laisse place à une question qui nomme ce qui est touché, avec
// « Annuler » en focus. Pendant l'action, les boutons gardent le focus et ne répondent pas. L'annulation et un refus rendent
// le focus au bouton. Quand l'action retire la ligne qui porte ce composant, l'appelant choisit la cible du focus.
import { nextTick, ref } from 'vue'

const props = defineProps<{
  /** Texte du bouton ; `precision` le complète pour les aides techniques. */
  libelle: string
  precision?: string
  question: string
  confirmer: string
  /** Action à mener ; elle affiche elle-même son refus. */
  agir: () => Promise<void>
}>()

const demandee = ref(false)
const enCours = ref(false)
const bouton = ref<HTMLButtonElement | null>(null)
const annulation = ref<HTMLButtonElement | null>(null)

async function demander(): Promise<void> {
  demandee.value = true
  await nextTick()
  annulation.value?.focus()
}

async function annuler(): Promise<void> {
  if (!enCours.value) await refermer()
}

async function refermer(): Promise<void> {
  demandee.value = false
  await nextTick()
  bouton.value?.focus()
}

async function confirmerAction(): Promise<void> {
  if (enCours.value) return
  enCours.value = true
  try {
    await props.agir()
  } finally {
    enCours.value = false
    await refermer()
  }
}
</script>

<template>
  <fieldset v-if="demandee" class="confirmation" data-confirmation>
    <legend>{{ question }}</legend>
    <button type="button" data-action="CONFIRMER" :aria-disabled="enCours ? 'true' : undefined" @click="confirmerAction">
      {{ confirmer }}
    </button>
    <button
      ref="annulation"
      type="button"
      class="secondary"
      data-action="ANNULER"
      :aria-disabled="enCours ? 'true' : undefined"
      @click="annuler"
    >
      Annuler
    </button>
  </fieldset>
  <button v-else ref="bouton" type="button" class="secondary" data-action="DEMANDER" @click="demander">
    {{ libelle }}<span v-if="precision" class="sr-only"> {{ precision }}</span>
  </button>
</template>

<style scoped>
.confirmation {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
  border: 1px solid var(--border);
  border-radius: 8px;
  min-width: 0;
}
legend { overflow-wrap: anywhere; }
button[aria-disabled='true'] { opacity: 0.55; cursor: not-allowed; }
</style>
