<script setup lang="ts">
// Page des dettes de version d'un espace (RAD-05, PERF-04) : total de l'espace, dettes de la page et pagination.
// Composant de présentation, sans appel réseau : la vue lit la page et en demande une autre par l'événement `page`.
// Valeurs issues des inventaires rendues comme texte, par interpolation.
import { computed } from 'vue'
import type { PageDettes } from '../api/radar'
import { nombrePages } from '../api/pagination'
import PaginationListe from './PaginationListe.vue'

const props = defineProps<{
  page: PageDettes
  /** Vrai pendant la lecture d'une autre page : les boutons ne déclenchent rien. */
  chargement?: boolean
}>()

const emit = defineEmits<{ page: [numero: number] }>()

const pages = computed(() => nombrePages(props.page.total, props.page.size))
const synthese = computed(() => (props.page.total === 1 ? '1 dette de version.' : `${props.page.total} dettes de version.`))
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
    <PaginationListe
      :page="page.page"
      :pages="pages"
      :chargement="chargement"
      libelle="Pagination des dettes de version"
      champ="position-dettes"
      annonce
      @page="(numero) => emit('page', numero)"
    />
  </template>
</template>
