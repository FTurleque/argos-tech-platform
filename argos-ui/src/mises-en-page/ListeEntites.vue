<script setup lang="ts">
// Sélecteur central des vignettes d'entités (ARCH-0023, ENT-02, ENT-03) : affiche, pour les entités reçues, la liste de la
// mise en page de la préférence ; un identifiant inconnu de cette IHM affiche « classique ». Le bouton de suivi et le
// panneau d'options, reçus dans les créneaux `action` et `options`, sont transmis tels quels à la mise en page : elle ne
// porte aucune commande. Ne lit ni l'API ni la préférence.
import { computed } from 'vue'
import type { VignetteEntite } from './modele'
import { LISTES_ENTITES } from './registre'
import { choisirComposant } from './selection'

const props = defineProps<{
  /** Identifiant de mise en page résolu par la couche contenu (`contenu/resolution.ts`). */
  identifiant: string
  entites: readonly VignetteEntite[]
  niveauTitre?: number
}>()
defineSlots<{
  action?(portee: { entite: VignetteEntite }): unknown
  options?(portee: { entite: VignetteEntite }): unknown
}>()

const choix = computed(() => choisirComposant(props.identifiant, LISTES_ENTITES))
</script>

<template>
  <component :is="choix.composant" :entites="entites" :niveau-titre="niveauTitre">
    <template v-if="$slots.action" #action="{ entite }"><slot name="action" :entite="entite" /></template>
    <template v-if="$slots.options" #options="{ entite }"><slot name="options" :entite="entite" /></template>
  </component>
</template>
