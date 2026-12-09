<script setup lang="ts">
// Icône neutre d'un sujet (SUJ-07), dessinée sur place d'après `icones-sujets.ts` : décorative, le libellé du sujet
// suit toujours. Aucune image, aucune adresse. La couleur est celle du texte (`currentColor`).
import { computed } from 'vue'
import { nomIcone, tracesIcone } from './icones-sujets'

const props = defineProps<{ nom: string }>()
const nomDessine = computed(() => nomIcone(props.nom))
const traces = computed(() => tracesIcone(props.nom))
</script>

<template>
  <svg
    viewBox="0 0 24 24"
    width="24"
    height="24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.8"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
    focusable="false"
    :data-icone="nomDessine"
  >
    <path v-for="trace in traces" :key="trace" :d="trace" />
  </svg>
</template>
