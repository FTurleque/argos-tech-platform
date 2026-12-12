<script setup lang="ts">
// Liste déroulante qui choisit un profil et l'enregistre aussitôt : profil affiché dans la barre (PRF-22), profil d'un
// abonnement (ABO-14). Au clavier, chaque flèche change le choix : pendant un enregistrement, seul le dernier choix est
// envoyé ensuite. La liste n'est jamais désactivée, pour garder le focus, et revient à la valeur enregistrée après un
// refus.
import { ref } from 'vue'
import type { ProfilCatalogue } from '../api/veille'
import { libelleProfil } from './veille-profils'

const props = defineProps<{
  /** Profil enregistré. */
  valeur: string
  /** Profils proposés. */
  profils: readonly string[]
  catalogue: readonly ProfilCatalogue[]
  /** Nom de ce que la liste règle, ajouté au libellé « Profil » pour les aides techniques. */
  precision?: string
  /** Enregistre le choix ; rend faux quand il est refusé. */
  enregistrer: (profil: string) => Promise<boolean>
}>()

const liste = ref<HTMLSelectElement | null>(null)
let souhaite = ''
let enCours = false

async function choisir(): Promise<void> {
  if (!liste.value) return
  souhaite = liste.value.value
  if (enCours) return
  enCours = true
  try {
    let demande: string
    do {
      demande = souhaite
      if (!(await props.enregistrer(demande))) break
    } while (souhaite !== demande)
  } finally {
    enCours = false
    if (liste.value) liste.value.value = props.valeur
  }
}
</script>

<template>
  <label class="liste-profils">
    <span>Profil<span v-if="precision" class="sr-only">{{ ` ${precision}` }}</span></span>
    <select ref="liste" :value="valeur" @change="choisir">
      <option v-for="profil in profils" :key="profil" :value="profil">{{ libelleProfil(profil, catalogue) }}</option>
    </select>
  </label>
</template>

<style scoped>
.liste-profils { display: inline-flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
select { font: inherit; }
</style>
