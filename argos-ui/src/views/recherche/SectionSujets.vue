<script setup lang="ts">
// Section « Sujets à suivre » de l'écran de recherche (RCH-08) : sujets du catalogue trouvés par les mots saisis, avec
// leur bouton de suivi (SUJ-03 à SUJ-05). Elle affiche l'état reçu et rend les demandes de suivi à l'écran.
import { computed } from 'vue'
import BoutonSuivi from '../../contenu/BoutonSuivi.vue'
import { syntheseListe } from '../../contenu/synthese-liste'
import { vignetteSujet } from '../../contenu/sujets'
import type { VignetteSujet } from '../../mises-en-page/modele'
import type { SujetsTrouves } from './sujets-trouves'

const props = defineProps<{
  /** `null` tant qu'aucune recherche n'a porté de mots. */
  sujetsTrouves: SujetsTrouves | null
  chargement: boolean
  erreur: string
  annonce: string
  /** Identifiants des sujets dont un suivi est en cours. */
  occupes: ReadonlySet<string>
}>()

defineEmits<{
  suivre: [sujet: VignetteSujet]
  nePlusSuivre: [sujet: VignetteSujet]
}>()

const vignettes = computed(() => (props.sujetsTrouves?.sujets ?? []).map(vignetteSujet))
</script>

<template>
  <section class="card" aria-labelledby="titre-sujets-trouves" data-section="sujets">
    <h2 id="titre-sujets-trouves">Sujets à suivre</h2>
    <p v-if="erreur" class="status status-down" role="alert">{{ erreur }}</p>
    <p v-if="chargement" class="muted">Recherche des sujets…</p>
    <p v-else-if="!sujetsTrouves" class="muted">Saisissez des mots pour trouver des sujets à suivre.</p>
    <p v-else-if="sujetsTrouves.total === 0" class="muted" data-champ="aucun-sujet">Aucun sujet ne correspond à votre recherche.</p>
    <template v-else>
      <p class="muted" data-champ="nombre-sujets">{{ syntheseListe(sujetsTrouves.total, 'sujet trouvé', 'sujets trouvés') }}</p>
      <ul class="sujets-trouves">
        <li v-for="sujet in vignettes" :key="sujet.identifiant" :data-sujet="sujet.identifiant">
          <span class="sujet-texte">
            <strong>{{ sujet.libelle }}</strong>
            <span class="muted">{{ sujet.description }}</span>
            <span v-if="sujet.etat.code === 'INCLUS'" class="muted">{{ sujet.precision }}</span>
          </span>
          <BoutonSuivi
            :sujet="sujet"
            :occupe="occupes.has(sujet.identifiant)"
            @suivre="$emit('suivre', sujet)"
            @ne-plus-suivre="$emit('nePlusSuivre', sujet)"
          />
        </li>
      </ul>
      <p v-if="sujetsTrouves.total > sujetsTrouves.sujets.length">
        <RouterLink to="/abonner/veille">Tous les sujets dans « Gérer ma veille »</RouterLink>
      </p>
    </template>
    <output class="sr-only" aria-live="polite" data-annonce-sujets>{{ annonce }}</output>
  </section>
</template>

<style scoped>
.sujets-trouves { list-style: none; padding: 0; margin: 0; display: grid; gap: 0.5rem; }
.sujets-trouves li { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem 1rem; }
.sujet-texte { display: grid; gap: 0.15rem; min-width: 0; flex: 1 1 16rem; }
a:focus-visible { outline: 2px solid var(--navy); outline-offset: 2px; }
button:disabled { opacity: 0.6; cursor: default; }
</style>
