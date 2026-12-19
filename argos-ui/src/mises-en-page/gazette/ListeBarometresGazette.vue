<script setup lang="ts">
// Vignettes des baromètres (EMP-03, EMP-07) dans la mise en page « gazette » : annonces encadrées en petites capitales sur papier
// ancien (ARCH-0023). Couche mise en page : aucun appel réseau, aucun filtrage, aucun tri ; le bouton de suivi est celui de la
// couche contenu, reçu dans le créneau `action` (une mise en page ne porte aucune commande).
import '@fontsource/alfa-slab-one/latin-400.css'
import '@fontsource/playfair-display-sc/latin-400.css'
import '@fontsource/playfair-display-sc/latin-700.css'
import '@fontsource/im-fell-english/latin-400.css'
import '@fontsource/im-fell-english/latin-400-italic.css'
import { computed, useId } from 'vue'
import { variablesCss } from '../contraste'
import IconeSujet from '../IconeSujet.vue'
import type { ProprietesListeBarometres, VignetteBarometre } from '../modele'
import { bornerNiveauTitre } from '../selection'
import Titre from '../Titre.vue'
import { COULEURS } from './palette'

const props = defineProps<ProprietesListeBarometres>()
defineSlots<{
  action?(portee: { barometre: VignetteBarometre }): unknown
}>()
const id = useId()
const jetons = variablesCss(COULEURS)
const niveau = computed(() => bornerNiveauTitre(props.niveauTitre))
</script>

<template>
  <ul class="liste" :style="jetons" data-liste-barometres="gazette">
    <li v-for="(barometre, rang) in barometres" :key="barometre.identifiant">
      <article class="vignette" :aria-labelledby="`${id}-b${rang} ${id}-t${rang}`" :data-barometre="barometre.identifiant">
        <div class="tete">
          <span class="icone"><IconeSujet :nom="barometre.icone" /></span>
          <Titre :id="`${id}-b${rang}`" :niveau="niveau" class="titre" data-champ="libelle">{{ barometre.libelle }}</Titre>
        </div>
        <p class="etat">
          <span :id="`${id}-t${rang}`" class="etiquette" data-champ="territoire">{{ barometre.territoire }}</span>
        </p>
        <p v-if="barometre.appellation" class="description" data-champ="appellation">{{ barometre.appellation }}</p>
        <p v-if="barometre.suiveurs" class="indicateur" data-champ="suiveurs">{{ barometre.suiveurs }}</p>
        <p v-if="barometre.precision" class="description" data-champ="precision">{{ barometre.precision }}</p>
        <div v-if="$slots.action" class="action"><slot name="action" :barometre="barometre" /></div>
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
  padding: 0.9rem;
  display: grid;
  /* Trois colonnes au plus, puis deux et une quand la largeur diminue (AFF-08-S4) : une colonne mesure au moins le tiers de la largeur, gouttières déduites. */
  grid-template-columns: repeat(auto-fill, minmax(min(100%, max(18rem, calc((100% - 2 * 2.8rem) / 3))), 1fr));
  gap: 1.2rem;
  background: var(--papier);
  font-family: 'IM Fell English', Georgia, serif;
  line-height: 1.5;
}
.vignette {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
  height: 100%;
  box-sizing: border-box;
  padding: 0.9rem 1rem;
  background: var(--papierClair);
  color: var(--encre);
  border: 3px double var(--encre);
}
.tete {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}
.icone {
  display: inline-flex;
  color: var(--rouge);
}
.titre {
  margin: 0;
  font-family: 'Playfair Display SC', serif;
  font-weight: 700;
  font-size: 1.3rem;
  letter-spacing: 0.04em;
  overflow-wrap: anywhere;
}
.description {
  margin: 0;
  overflow-wrap: anywhere;
}
.indicateur {
  margin: 0;
  font-size: 0.9rem;
  font-style: italic;
  color: var(--discret);
}
.etat {
  margin: 0;
}
.etiquette {
  display: inline-block;
  padding: 0.05rem 0.6rem;
  border: 1px solid var(--rouge);
  color: var(--rouge);
  font-family: 'Playfair Display SC', serif;
  font-weight: 700;
  letter-spacing: 0.08em;
}
.action {
  margin-top: auto;
  padding-top: 0.35rem;
}
.liste :deep(.bouton-suivi) {
  font: inherit;
  font-family: 'Alfa Slab One', serif;
  padding: 0.35rem 0.95rem;
  border: 2px solid var(--encre);
  border-radius: 0;
  background: var(--encre);
  color: var(--papier);
  cursor: pointer;
}
.liste :deep(.bouton-suivi[data-etat='SUIVI']) {
  background: var(--papierClair);
  color: var(--encre);
}
.liste :deep(.bouton-suivi[aria-disabled='true']) {
  cursor: progress;
}
.liste :deep(.bouton-suivi:focus-visible) {
  outline: 3px solid var(--focusBouton);
  outline-offset: 2px;
}
</style>
