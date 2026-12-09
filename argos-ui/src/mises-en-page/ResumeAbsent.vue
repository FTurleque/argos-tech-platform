<script setup lang="ts">
// Avis donné sous les faits d'un élément quand l'utilisateur a choisi « faits et résumé » et que le résumé n'est pas encore
// produit (IAG-06-S2) : la page ne l'attend pas, il paraîtra à une consultation suivante. Composant commun : chaque mise
// en page l'affiche tel quel et peut seulement l'habiller par sa propre feuille de style (classe `resume-absent`).
</script>

<template>
  <p class="resume-absent" data-champ="resume-indisponible">Résumé non disponible pour le moment.</p>
</template>

<style scoped>
.resume-absent {
  margin: 0.5rem 0 0;
  font-style: italic;
  color: inherit;
}
</style>
