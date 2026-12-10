<script setup lang="ts">
// Bouton de suivi d'une vignette de sujet, d'entité ou de baromètre (SUJ-02-S5, SUJ-05, ENT-03, EMP-03) : « Suivre »,
// « Suivi » qui devient « Ne plus suivre » au survol et au focus clavier, « Reprendre le suivi » pour un suivi suspendu
// (EMP-03-S6), qui émet « suivre » comme « Suivre », aucun bouton pour un sujet inclus par l'équipe.
// Le nom accessible est le libellé affiché suivi du nom (le libellé visible fait partie du nom, RGAA 6.1). Une demande en
// cours (`occupe`) laisse le bouton focalisable et ignore le clic : le focus n'est jamais perdu. Le style vient de la mise
// en page qui le reçoit (`.bouton-suivi`). `nom`
// remplace le libellé de la vignette dans le nom accessible quand celui-ci ne suffit pas (métier et territoire).
import { computed, ref } from 'vue'
import type { VignetteBarometre, VignetteEntite, VignetteSujet } from '../mises-en-page/modele'
import { libelleBouton } from './sujets'

const props = defineProps<{
  sujet: Pick<VignetteSujet | VignetteEntite | VignetteBarometre, 'etat' | 'libelle'>
  occupe: boolean
  nom?: string
}>()
const emit = defineEmits<{ suivre: []; nePlusSuivre: [] }>()

/** Vrai tant que le pointeur survole le bouton ou qu'il porte le focus. */
const actif = ref(false)
const libelle = computed(() => libelleBouton(props.sujet.etat.code, actif.value))

function agir(): void {
  if (props.occupe) return
  // Après le geste, le bouton redit l'état obtenu (« Suivi ») jusqu'à un nouveau survol ou un nouveau focus.
  actif.value = false
  if (props.sujet.etat.code === 'SUIVI') emit('nePlusSuivre')
  else emit('suivre')
}
</script>

<template>
  <button
    v-if="libelle !== null"
    type="button"
    class="bouton-suivi"
    data-action="suivi"
    :data-etat="sujet.etat.code"
    :aria-disabled="occupe ? 'true' : undefined"
    @click="agir"
    @mouseenter="actif = true"
    @mouseleave="actif = false"
    @focus="actif = true"
    @blur="actif = false"
  >
    {{ libelle }} <span class="sr-only">{{ nom ?? sujet.libelle }}</span>
  </button>
</template>
