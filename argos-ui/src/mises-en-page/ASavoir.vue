<script setup lang="ts">
// Rubrique « À savoir » d'un élément de veille : les faits de sa source (PRF-11, AFF-02).
// Composant commun : chaque mise en page l'affiche tel quel et peut seulement l'habiller par sa propre feuille de
// style (classes `a-savoir*`). Les textes viennent de sources externes : ils sont rendus comme texte (PRF-11-S4).
// L'extrait se montre sur quatre lignes au plus, « Lire la suite » l'affiche en entier (AFF-09) : le repli est un
// habillage, le texte reste entier dans le document. Paquets et précision ne se replient pas.
import { nextTick, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'
import type { FaitsElement } from './modele'

const props = defineProps<{ faits: FaitsElement }>()

const identifiantExtrait = useId()
const blocExtrait = ref<HTMLElement | null>(null)
const boutonSuite = ref<HTMLButtonElement | null>(null)
const deplie = ref(false)
const depasse = ref(false)
let observateur: ResizeObserver | null = null
let monte = false

/**
 * Le texte dépasse-t-il les lignes montrées ? Ne se mesure que replié. Le bouton qui a le focus reste en place :
 * la mesure reprend quand il le perd.
 */
function mesurer(): void {
  const bloc = blocExtrait.value
  if (!monte || !bloc || deplie.value) return
  const deborde = bloc.scrollHeight > bloc.clientHeight
  if (deborde || document.activeElement !== boutonSuite.value) depasse.value = deborde
}

onMounted(() => {
  monte = true
  mesurer()
  // La largeur des colonnes et l'arrivée des polices embarquées changent le nombre de lignes.
  if (blocExtrait.value && typeof ResizeObserver !== 'undefined') {
    observateur = new ResizeObserver(mesurer)
    observateur.observe(blocExtrait.value)
  }
  void document.fonts?.ready.then(mesurer)
})
onBeforeUnmount(() => {
  monte = false
  observateur?.disconnect()
})

watch(
  () => props.faits.extrait,
  async () => {
    deplie.value = false
    await nextTick()
    mesurer()
  },
)

async function basculer(): Promise<void> {
  deplie.value = !deplie.value
  await nextTick()
  mesurer()
}
</script>

<template>
  <div class="a-savoir" data-a-savoir>
    <p class="a-savoir-titre">À savoir</p>
    <p
      v-if="faits.extrait"
      :id="identifiantExtrait"
      ref="blocExtrait"
      class="a-savoir-extrait"
      :class="{ replie: !deplie }"
    >
      Extrait de la source : <span data-champ="extrait">{{ faits.extrait }}</span>
    </p>
    <button
      v-if="faits.extrait && depasse"
      ref="boutonSuite"
      type="button"
      class="a-savoir-suite"
      :aria-expanded="deplie"
      :aria-controls="identifiantExtrait"
      @click="basculer"
      @blur="mesurer"
    >
      {{ deplie ? 'Réduire l’extrait' : 'Lire la suite' }}
    </button>
    <ul v-if="faits.paquets.length" role="list" class="a-savoir-paquets">
      <li v-for="(paquet, rang) in faits.paquets" :key="rang">
        <span class="a-savoir-paquet" data-champ="paquet">{{ paquet.nom }}</span>
        <span class="a-savoir-detail">Versions touchées : <span data-champ="versions">{{ paquet.versions }}</span></span>
        <span class="a-savoir-detail" data-champ="correctif">{{ paquet.correctif }}</span>
      </li>
    </ul>
    <p v-if="faits.precision" class="a-savoir-precision" data-champ="precision">{{ faits.precision }}</p>
  </div>
</template>

<style scoped>
.a-savoir {
  margin: 0.5rem 0 0;
  min-width: 0;
  font-size: 0.95em;
  overflow-wrap: anywhere;
}
.a-savoir p {
  margin: 0.25rem 0 0;
}
.a-savoir-titre {
  font-weight: 700;
}
.a-savoir-extrait.replie {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 4;
  line-clamp: 4;
  overflow: hidden;
}
.a-savoir-suite {
  min-height: 1.5rem;
  margin: 0.15rem 0 0;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  font-weight: 600;
  text-decoration: underline;
  cursor: pointer;
}
.a-savoir-suite:focus-visible {
  outline: 2px solid var(--focus, currentColor);
  outline-offset: 2px;
}
.a-savoir-paquets {
  margin: 0.25rem 0 0;
  padding: 0;
  list-style: none;
}
.a-savoir-paquets li {
  margin-top: 0.35rem;
}
.a-savoir-paquet {
  display: block;
  font-weight: 600;
}
.a-savoir-detail {
  display: block;
}
</style>
