<script setup lang="ts">
// Sélecteur central des vignettes de baromètres (ARCH-0023, EMP-03) : affiche, pour les baromètres reçus, la liste de la mise en
// page de la préférence ; un identifiant inconnu de cette IHM affiche « classique ». Le bouton de suivi, reçu dans le créneau
// `action`, est transmis tel quel à la mise en page : elle ne porte aucune commande. Ne lit ni l'API ni la préférence.
import { computed } from 'vue'
import type { VignetteBarometre } from './modele'
import { LISTES_BAROMETRES } from './registre'
import { choisirComposant } from './selection'

const props = defineProps<{
  /** Identifiant de mise en page résolu par la couche contenu (`contenu/resolution.ts`). */
  identifiant: string
  barometres: readonly VignetteBarometre[]
  niveauTitre?: number
}>()
defineSlots<{
  action?(portee: { barometre: VignetteBarometre }): unknown
}>()

const choix = computed(() => choisirComposant(props.identifiant, LISTES_BAROMETRES))
</script>

<template>
  <component :is="choix.composant" :barometres="barometres" :niveau-titre="niveauTitre">
    <template v-if="$slots.action" #action="{ barometre }"><slot name="action" :barometre="barometre" /></template>
  </component>
</template>
