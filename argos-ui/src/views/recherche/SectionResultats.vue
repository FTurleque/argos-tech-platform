<script setup lang="ts">
// Section « Éléments de veille » de l'écran de recherche (RCH-01 à RCH-04) : résultats paginés, liens sources filtrés par
// `urlSure`, annonces. Le titre reçoit le focus après un chargement demandé par la personne.
import { computed, ref } from 'vue'
import type { ResultatsRecherche } from '../../api/recherche'
import { annonceResultats, libelleGravite, libelleType } from '../../api/recherche-criteres'
import { nombrePages } from '../../api/pagination'
import PaginationListe from '../../contenu/PaginationListe.vue'
import { urlSure } from '../../contenu/liens'
import { libelleVecteurCvss } from '../../contenu/veille-profils'

const props = defineProps<{
  resultats: ResultatsRecherche | null
  chargement: boolean
  erreur: string
}>()

defineEmits<{ page: [page: number] }>()

const titre = ref<HTMLElement | null>(null)
const pages = computed(() => (props.resultats ? nombrePages(props.resultats.total, props.resultats.taille) : 0))

function date(iso: string | null): string {
  return iso ? new Date(iso).toLocaleDateString('fr-FR') : ''
}

/** Place le focus sur le titre de la section, que la liste remplacée ne porte plus. */
function focaliserTitre(): void {
  titre.value?.focus()
}

defineExpose({ focaliserTitre })
</script>

<template>
  <section class="card" aria-labelledby="titre-resultats" data-section="elements">
    <h2 id="titre-resultats" ref="titre" tabindex="-1">Éléments de veille</h2>
    <p v-if="erreur" class="status status-down" role="alert">{{ erreur }}</p>
    <p v-else-if="chargement" class="muted">Recherche en cours…</p>
    <p v-else-if="!resultats" class="muted">Lancez une recherche ou rappelez une vue enregistrée.</p>
    <p v-else-if="resultats.elements.length === 0" class="muted">
      {{ resultats.message ?? 'Aucun élément ne correspond à votre recherche.' }}
    </p>
    <template v-else>
      <p class="muted">{{ annonceResultats(resultats.total, resultats.page, resultats.taille, resultats.totalPlafonne) }}</p>
      <ol class="resultats" :start="resultats.page * resultats.taille + 1">
        <li v-for="element in resultats.elements" :key="`${element.type}-${element.id}`" class="resultat">
          <h3>
            <a
              v-if="urlSure(element.lien)"
              :href="urlSure(element.lien) ?? undefined"
              target="_blank"
              rel="noopener noreferrer"
            >{{ element.titre ?? element.identifiant ?? 'Sans titre' }}<span class="sr-only"> (source externe, nouvelle fenêtre)</span></a>
            <span v-else>{{ element.titre ?? element.identifiant ?? 'Sans titre' }}</span>
          </h3>
          <p class="muted">
            {{ libelleType(element.type) }}
            <template v-if="element.source"> · {{ element.source }}</template>
            <template v-if="element.identifiant"> {{ element.identifiant }}</template>
            <template v-if="element.gravite">
              · gravité {{ libelleVecteurCvss(element.gravite) ?? libelleGravite(element.gravite) }}</template>
            <template v-if="element.date"> · {{ date(element.date) }}</template>
          </p>
          <p v-if="element.extrait">{{ element.extrait }}</p>
          <p v-if="element.projets.length > 0" class="muted">
            Projets : {{ element.projets.map((projet) => projet.projet ?? projet.projetId).join(', ') }}
          </p>
        </li>
      </ol>
      <PaginationListe
        :page="resultats.page"
        :pages="pages"
        libelle="Pagination des résultats"
        champ="position-resultats"
        :chargement="chargement"
        @page="$emit('page', $event)"
      />
    </template>
  </section>
</template>

<style scoped>
.resultats { padding-left: 1.25rem; display: grid; gap: 0.75rem; }
.resultat h3 { margin: 0; font-size: 1rem; }
.resultat p { margin: 0.2rem 0; }
a:focus-visible, h2:focus-visible { outline: 2px solid var(--navy); outline-offset: 2px; }
</style>
