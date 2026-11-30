<script setup lang="ts">
// Page des dettes de version d'un espace (RAD-05, PERF-04) : total de l'espace, dettes de la page et pagination.
// Composant de présentation, sans appel réseau : la vue lit la page et en demande une autre par l'événement `page`.
// Valeurs issues des inventaires rendues comme texte, par interpolation. Les boutons de pagination restent
// focalisables à la première et à la dernière page (`aria-disabled`) : le focus clavier n'est jamais perdu.
import { computed } from 'vue'
import type { PageDettes } from '../api/radar'

const props = defineProps<{
  page: PageDettes
  /** Vrai pendant la lecture d'une autre page : les boutons ne déclenchent rien. */
  chargement?: boolean
}>()

const emit = defineEmits<{ page: [numero: number] }>()

const pages = computed(() => Math.max(1, Math.ceil(props.page.total / Math.max(1, props.page.size))))
const synthese = computed(() => (props.page.total === 1 ? '1 dette de version.' : `${props.page.total} dettes de version.`))
const premiere = computed(() => props.page.page <= 0)
const derniere = computed(() => props.page.page >= pages.value - 1)

function aller(numero: number, bloque: boolean): void {
  if (bloque || props.chargement) return
  emit('page', numero)
}
</script>

<template>
  <p v-if="page.total === 0" class="muted">Aucune dette de version.</p>
  <template v-else>
    <p class="muted" data-champ="total-dettes">{{ synthese }}</p>
    <ul data-liste="dettes">
      <li v-for="dette in page.items" :key="dette.id">
        <RouterLink :to="`/inventaire/${dette.projetId}`">{{ dette.projet ?? dette.projetId }}</RouterLink> :
        {{ dette.cle }} {{ dette.version }}
        <span class="muted">
          <template v-if="dette.finSupport"> · fin de support le {{ dette.finSupport }}</template>
          <template v-if="dette.versionStandard"> · standard de l’espace : {{ dette.versionStandard }}</template>
        </span>
      </li>
    </ul>
    <nav v-if="pages > 1" class="pagination" aria-label="Pagination des dettes de version">
      <button
        type="button"
        class="secondary"
        data-page="precedente"
        :aria-disabled="premiere || chargement ? 'true' : undefined"
        @click="aller(page.page - 1, premiere)"
      >
        Page précédente
      </button>
      <span data-champ="position-dettes">Page {{ page.page + 1 }} sur {{ pages }}</span>
      <button
        type="button"
        class="secondary"
        data-page="suivante"
        :aria-disabled="derniere || chargement ? 'true' : undefined"
        @click="aller(page.page + 1, derniere)"
      >
        Page suivante
      </button>
    </nav>
  </template>
</template>

<style scoped>
.pagination { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-top: 0.5rem; }
.pagination button[aria-disabled='true'] { opacity: 0.55; cursor: not-allowed; }
</style>
