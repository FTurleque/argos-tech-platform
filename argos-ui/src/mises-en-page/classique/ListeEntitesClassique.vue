<script setup lang="ts">
// Vignettes des entités (ENT-02, ENT-03) dans la mise en page « classique » : cartes sobres, trois par ligne au plus, comme le fil de
// veille (ARCH-0023). Couche mise en page :
// aucun appel réseau, aucun filtrage, aucun tri ; le bouton de suivi et le panneau d'options sont ceux de la couche
// contenu, reçus dans les créneaux `action` et `options` (une mise en page ne porte aucune commande).
import '@fontsource/inter/latin-400.css'
import '@fontsource/inter/latin-600.css'
import '@fontsource/inter/latin-700.css'
import '@fontsource/space-grotesk/latin-700.css'
import { computed, useId } from 'vue'
import { variablesCss } from '../contraste'
import IconeSujet from '../IconeSujet.vue'
import type { ProprietesListeEntites, VignetteEntite } from '../modele'
import { bornerNiveauTitre } from '../selection'
import Titre from '../Titre.vue'
import { COULEURS } from './palette'

const props = defineProps<ProprietesListeEntites>()
defineSlots<{
  action?(portee: { entite: VignetteEntite }): unknown
  options?(portee: { entite: VignetteEntite }): unknown
}>()
const id = useId()
const jetons = variablesCss(COULEURS)
const niveau = computed(() => bornerNiveauTitre(props.niveauTitre))
</script>

<template>
  <ul class="liste" :style="jetons" data-liste-entites="classique">
    <li v-for="(entite, rang) in entites" :key="entite.identifiant">
      <article class="vignette" :aria-labelledby="`${id}-e${rang}`" :data-entite="entite.identifiant">
        <div class="tete">
          <span class="icone"><IconeSujet :nom="entite.icone" /></span>
          <Titre :id="`${id}-e${rang}`" :niveau="niveau" class="titre" data-champ="libelle">{{ entite.libelle }}</Titre>
        </div>
        <p class="etat">
          <span class="etiquette" data-champ="type">{{ entite.type }}</span>
        </p>
        <p class="description" data-champ="indice">{{ entite.indice }}</p>
        <p v-if="entite.suiveurs" class="indicateur" data-champ="suiveurs">{{ entite.suiveurs }}</p>
        <div v-if="$slots.action" class="action"><slot name="action" :entite="entite" /></div>
        <div v-if="$slots.options" class="options"><slot name="options" :entite="entite" /></div>
      </article>
    </li>
  </ul>
</template>

<style scoped>
.liste {
  container-type: inline-size;
  /* Un marqueur de largeur nulle garde la sémantique de liste dans Safari, que la valeur « none » du style de liste retire. */
  list-style-type: "\200B";
  margin: 0;
  padding: 0;
  display: grid;
  /* Trois colonnes au plus, puis deux et une quand la largeur diminue (AFF-08-S4) : une colonne mesure au moins le tiers de la largeur, gouttières déduites. */
  grid-template-columns: repeat(auto-fill, minmax(min(100%, max(18rem, calc((100% - 2 * 0.75rem) / 3))), 1fr));
  gap: 0.75rem;
  font-family: Inter, system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif;
  line-height: 1.45;
}
.vignette {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  height: 100%;
  box-sizing: border-box;
  padding: 1rem 1.15rem;
  background: var(--carte);
  color: var(--encre);
  border: 1px solid var(--bordure);
  border-radius: 10px;
}
.tete {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}
.icone {
  display: inline-flex;
  color: var(--marine);
}
.titre {
  margin: 0;
  font-family: 'Space Grotesk', Inter, sans-serif;
  font-weight: 700;
  font-size: 1.15rem;
  color: var(--marine);
  overflow-wrap: anywhere;
}
.description {
  margin: 0;
  font-size: 0.95rem;
  color: var(--encreDouce);
  overflow-wrap: anywhere;
}
.indicateur {
  margin: 0;
  font-size: 0.85rem;
  color: var(--discret);
}
.etat {
  margin: 0;
}
.etiquette {
  display: inline-block;
  padding: 0.15rem 0.6rem;
  border-radius: 999px;
  background: var(--rubriqueFond);
  color: var(--marine);
  font-size: 0.8rem;
  font-weight: 700;
}
.action {
  margin-top: auto;
  padding-top: 0.35rem;
}
.liste :deep(.bouton-suivi) {
  font: inherit;
  font-weight: 600;
  padding: 0.4rem 0.95rem;
  border: 2px solid var(--marine);
  border-radius: 8px;
  background: var(--marine);
  color: var(--surMarine);
  cursor: pointer;
}
.liste :deep(.bouton-suivi[data-etat='SUIVI']) {
  background: var(--carte);
  color: var(--marine);
}
.liste :deep(.bouton-suivi[aria-disabled='true']) {
  cursor: progress;
}
.liste :deep(.bouton-suivi:focus-visible) {
  outline: 3px solid var(--focusBouton);
  outline-offset: 2px;
}
.liste :deep(.panneau-options) {
  margin-top: 0.35rem;
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
}
.liste :deep(.panneau-options fieldset) {
  margin: 0;
  padding: 0.4rem 0.75rem 0.6rem;
  border: 1px solid var(--encre);
}
.liste :deep(.panneau-options legend) {
  padding: 0 0.35rem;
  font-weight: 700;
}
.liste :deep(.panneau-options label) {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  margin-right: 0.9rem;
}
.liste :deep(.panneau-options select) {
  font: inherit;
  padding: 0.3rem 0.5rem;
  border: 1px solid var(--encre);
  background: var(--carte);
  color: var(--encre);
}
.liste :deep(.panneau-options input:focus-visible), .liste :deep(.panneau-options select:focus-visible) {
  outline: 3px solid var(--focusBouton);
  outline-offset: 2px;
}
.liste :deep(.panneau-options .actions) {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
}
</style>
