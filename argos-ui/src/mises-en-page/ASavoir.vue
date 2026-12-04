<script setup lang="ts">
// Rubrique « À savoir » d'un élément de veille : les faits de sa source (PRF-11, AFF-02).
// Composant commun : chaque mise en page l'affiche tel quel et peut seulement l'habiller par sa propre feuille de
// style (classes `a-savoir*`). Les textes viennent de sources externes : ils sont rendus comme texte (PRF-11-S4).
import type { FaitsElement } from './modele'

defineProps<{ faits: FaitsElement }>()
</script>

<template>
  <div class="a-savoir" data-a-savoir>
    <p class="a-savoir-titre">À savoir</p>
    <p v-if="faits.extrait" class="a-savoir-extrait">
      Extrait de la source : <span data-champ="extrait">{{ faits.extrait }}</span>
    </p>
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
