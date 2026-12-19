<script setup lang="ts">
// Boutons de pagination d'une liste (ARCH-0059). Composant de présentation : la vue lit la page demandée par
// l'événement `page`. Les boutons restent focalisables à la première et à la dernière page (`aria-disabled`) : le
// focus clavier n'est jamais perdu. Rien n'est rendu quand la liste tient sur une page. La position (« Page N sur M »
// par défaut) peut être fournie par la liste ; avec `annonce`, elle est rendue dans une région vivante.
import { computed } from 'vue'

const props = defineProps<{
  /** Numéro de la page affichée, à partir de 0. */
  page: number
  /** Nombre de pages de la liste. */
  pages: number
  /** Nom accessible de la navigation. */
  libelle: string
  /** Valeur de `data-champ` de la position affichée. */
  champ: string
  /** Vrai pendant la lecture d'une autre page : les boutons ne déclenchent rien. */
  chargement?: boolean
  /** Texte de la position, à défaut « Page N sur M ». */
  position?: string
  /** Vrai : la position est rendue dans une région vivante (`output`, `aria-live="polite"`). */
  annonce?: boolean
}>()

const emit = defineEmits<{ page: [numero: number] }>()

const premiere = computed(() => props.page <= 0)
const derniere = computed(() => props.page >= props.pages - 1)
const libellePosition = computed(() => props.position ?? `Page ${props.page + 1} sur ${props.pages}`)

function aller(numero: number, bloque: boolean): void {
  if (bloque || props.chargement) return
  emit('page', numero)
}
</script>

<template>
  <nav v-if="pages > 1" class="pagination" :aria-label="libelle">
    <button
      type="button"
      class="secondary"
      data-page="precedente"
      :aria-disabled="premiere || chargement ? 'true' : undefined"
      @click="aller(page - 1, premiere)"
    >
      Page précédente
    </button>
    <output v-if="annonce" :data-champ="champ" aria-live="polite">{{ libellePosition }}</output>
    <span v-else :data-champ="champ">{{ libellePosition }}</span>
    <button
      type="button"
      class="secondary"
      data-page="suivante"
      :aria-disabled="derniere || chargement ? 'true' : undefined"
      @click="aller(page + 1, derniere)"
    >
      Page suivante
    </button>
  </nav>
</template>

<style scoped>
.pagination { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-top: 0.5rem; }
.pagination button[aria-disabled='true'] { opacity: 0.55; cursor: not-allowed; }
</style>
