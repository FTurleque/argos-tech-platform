<script setup lang="ts">
// Liste déroulante qui choisit un profil et l'enregistre aussitôt : profil affiché dans la barre (PRF-22), profil d'un
// abonnement (ABO-14). Au clavier, chaque flèche change le choix : pendant un enregistrement, seul le dernier choix est
// envoyé ensuite, même si le précédent est refusé. La liste n'est jamais désactivée, pour garder le focus, et revient à la
// valeur enregistrée après un refus. Retirée de la page, elle n'envoie plus rien : la session a pu changer de compte.
import { onUnmounted, ref } from 'vue'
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
  /** Enregistre le choix, ou traite son refus. */
  enregistrer: (profil: string) => Promise<void>
}>()

const liste = ref<HTMLSelectElement | null>(null)
let souhaite = ''
let enCours = false
let retiree = false
onUnmounted(() => (retiree = true))

/** Envoie ce choix, puis le dernier fait pendant son enregistrement. */
async function envoyer(demande: string): Promise<void> {
  await props.enregistrer(demande)
  if (!retiree && souhaite !== demande) await envoyer(souhaite)
}

async function choisir(): Promise<void> {
  if (!liste.value) return
  souhaite = liste.value.value
  if (enCours) return
  enCours = true
  try {
    await envoyer(souhaite)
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
