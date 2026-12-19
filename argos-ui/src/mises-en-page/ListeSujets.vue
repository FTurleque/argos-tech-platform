<script setup lang="ts">
// Sélecteur central des vignettes de sujets (ARCH-0023, SUJ-02-S3) : affiche, pour les sujets reçus, la liste de la mise en
// page de la préférence ; un identifiant inconnu de cette IHM affiche « classique ». Le bouton de suivi, reçu dans le
// créneau `action`, est transmis tel quel à la mise en page : elle ne porte aucune commande. Ne lit ni l'API ni la préférence.
import { computed } from 'vue'
import type { VignetteSujet } from './modele'
import { LISTES_SUJETS } from './registre'
import { choisirComposant } from './selection'

const props = defineProps<{
  /** Identifiant de mise en page résolu par la couche contenu (`contenu/resolution.ts`). */
  identifiant: string
  sujets: readonly VignetteSujet[]
  niveauTitre?: number
}>()
defineSlots<{ action?(portee: { sujet: VignetteSujet }): unknown }>()

const choix = computed(() => choisirComposant(props.identifiant, LISTES_SUJETS))
</script>

<template>
  <component :is="choix.composant" :sujets="sujets" :niveau-titre="niveauTitre">
    <template v-if="$slots.action" #action="{ sujet }"><slot name="action" :sujet="sujet" /></template>
  </component>
</template>
