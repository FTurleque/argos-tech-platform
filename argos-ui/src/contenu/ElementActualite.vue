<script setup lang="ts">
// Un élément de la page « Actualités » (PRF-20) : actualité d'une source web ou, dans le thème « Cinéma et séries »,
// article ou sortie d'une entité suivie (PRF-16). Titres, extraits, noms de médias et liens viennent de sources
// externes : texte échappé, lien `http` ou `https` seulement. Le niveau du titre dépend de la place de l'élément.
import { computed } from 'vue'
import type { ActualiteWeb } from '../api/actualites'
import { faitsActualite, motifsActualite, natureActualite } from './actualite-affichee'
import { urlSure } from './liens'
import ASavoir from '../mises-en-page/ASavoir.vue'
import ResumeAbsent from '../mises-en-page/ResumeAbsent.vue'

const props = defineProps<{
  actualite: ActualiteWeb
  /** Niveau du titre : `h2` dans la liste, `h3` sous le titre d'une section. */
  niveauTitre: 'h2' | 'h3'
  /** Vrai avec le contenu « faits et résumé » (IAG-06) : une actualité de source web sans résumé l'annonce. */
  resumeAttendu?: boolean
}>()

/** Le résumé du modèle n'est produit que pour une actualité de source web qui porte un texte, pas pour un élément d'entité suivie. */
const resumeAnnonce = computed(
  () =>
    props.resumeAttendu === true &&
    !props.actualite.resume &&
    !props.actualite.section &&
    (props.actualite.contenu?.texte?.trim() ?? '') !== '',
)

function sources(actualite: ActualiteWeb): string {
  return actualite.sources.map((source) => source.libelle ?? 'Source sans nom').join(', ')
}

function jour(iso: string | null): string {
  return iso === null ? '' : new Date(iso).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })
}
</script>

<template>
  <li class="card" data-actualite>
    <p class="actualite-nature" data-champ="nature">{{ natureActualite(actualite.type) }}</p>
    <component :is="niveauTitre">{{ actualite.titre }}</component>
    <p class="muted">
      <time v-if="actualite.publieLe" :datetime="actualite.publieLe">{{ jour(actualite.publieLe) }}</time>
      <span data-champ="source" class="actualite-source">{{ actualite.sources.length > 1 ? 'Sources' : 'Source' }} : {{ sources(actualite) }}</span>
    </p>
    <p v-if="actualite.rapportePar" class="muted" data-champ="rapporte-par">Rapporté par : {{ actualite.rapportePar }}</p>
    <p v-if="actualite.attribution" class="muted" data-champ="attribution">Données : {{ actualite.attribution }}</p>
    <p v-if="motifsActualite(actualite)" class="muted" data-champ="motifs">Suivi pour : {{ motifsActualite(actualite) }}</p>
    <ASavoir :faits="faitsActualite(actualite)" />
    <template v-if="actualite.resume">
      <p class="actualite-resume" data-champ="resume">{{ actualite.resume }}</p>
      <p class="muted" data-champ="mention-ia">{{ actualite.mentionIa ?? 'produit par l’IA' }}, à vérifier à la source.</p>
    </template>
    <ResumeAbsent v-if="resumeAnnonce" />
    <p v-if="urlSure(actualite.lien)">
      <a :href="urlSure(actualite.lien) ?? undefined" target="_blank" rel="noopener noreferrer">
        Lire l’article<span class="sr-only"> « {{ actualite.titre }} » (nouvelle fenêtre)</span>
      </a>
    </p>
  </li>
</template>
