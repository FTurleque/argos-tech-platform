<script setup lang="ts">
// Suggestions de l'IA en attente d'une décision (RAD-02, PERF-06). Le serveur les place en tête de sa liste paginée :
// les pages affichées ne couvrent que les suggestions en attente, d'après leur nombre `enAttente`. Composant de
// présentation, sans appel réseau ; les commandes ne sont proposées qu'à l'administrateur de l'espace.
import { computed } from 'vue'
import type { DecisionSuggestion, PageSuggestions, SuggestionReferentiel } from '../api/radar'
import { nombrePages } from '../api/pagination'
import PaginationListe from './PaginationListe.vue'
import { MENTION_IA } from './resume-ia'

const props = defineProps<{
  page: PageSuggestions
  administrateur: boolean
  /** Vrai pendant une décision ou la lecture d'une autre page : aucune commande ne déclenche rien. */
  occupe: boolean
}>()

const emit = defineEmits<{
  decider: [suggestion: SuggestionReferentiel, decision: DecisionSuggestion]
  page: [numero: number]
}>()

const affichees = computed(() => props.page.items.filter((suggestion) => suggestion.etat === 'EN_ATTENTE'))
const pages = computed(() => nombrePages(props.page.enAttente, props.page.size))
</script>

<template>
  <p v-if="page.enAttente === 0" class="muted">Aucune suggestion en attente.</p>
  <template v-else>
    <ul data-liste="suggestions">
      <li v-for="suggestion in affichees" :key="suggestion.id" :data-suggestion="suggestion.id">
        <strong>{{ suggestion.cle }}</strong> : passer en {{ suggestion.statut }}
        <template v-if="suggestion.versionRecommandee"> (version {{ suggestion.versionRecommandee }})</template>
        <p v-if="suggestion.justification">
          <span class="muted" data-mention="ia">{{ MENTION_IA }} :</span> {{ suggestion.justification }}
        </p>
        <span v-if="administrateur" class="actions">
          <button type="button" :disabled="occupe" data-decision="ACCEPTER" @click="emit('decider', suggestion, 'ACCEPTER')">
            Accepter
          </button>
          <button
            type="button"
            class="secondary"
            :disabled="occupe"
            data-decision="REJETER"
            @click="emit('decider', suggestion, 'REJETER')"
          >
            Refuser
          </button>
        </span>
      </li>
    </ul>
    <PaginationListe
      :page="page.page"
      :pages="pages"
      :chargement="occupe"
      libelle="Pagination des suggestions en attente"
      champ="position-suggestions"
      annonce
      @page="(numero) => emit('page', numero)"
    />
  </template>
</template>
