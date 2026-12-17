<script setup lang="ts">
// « Guide utilisateur » (APR-02), lisible sans session : sommaire, répartition entre « Ma veille » et « Actualités »
// (rubrique « S'abonner »), une rubrique par page de la navigation avec ses actions et sa capture légendée, puis celle
// du message d'échec de chargement d'une page. Le texte vient de `contenu/guide.ts` ; les captures sont des fichiers de l'IHM, lus sans le serveur (APR-02-S2). Les
// liens du sommaire et « Retour au sommaire » déplacent le focus dans la page sans changer l'adresse ; leur adresse,
// `#/a-propos/guide?rubrique=<id>` (l'IHM est routée par le fragment), ouverte telle quelle, mène à la rubrique.
import { nextTick, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CHARGEMENT_GUIDE, INTRODUCTION_GUIDE, LIBELLES_RESERVE, REPARTITION_GUIDE, RUBRIQUES_GUIDE } from '../contenu/guide'

/** Adresse de chaque capture livrée, par nom de fichier. */
const CAPTURES: Readonly<Record<string, string>> = Object.fromEntries(
  Object.entries(
    import.meta.glob<string>('../assets/guide/*.webp', { eager: true, query: '?url', import: 'default' }),
  ).map(([chemin, adresse]) => [chemin.slice(chemin.lastIndexOf('/') + 1), adresse]),
)

const ID_SOMMAIRE = 'guide-sommaire'
const ID_ABONNER = 'guide-abonner'
const ID_CHARGEMENT = 'guide-chargement'
/** La rubrique « S'abonner » précède la première page de ce menu. */
const PREMIERE_PAGE_ABONNER = RUBRIQUES_GUIDE.find((rubrique) => rubrique.sousMenu === 'S’abonner')?.id

const route = useRoute()
const router = useRouter()

/** Adresse d'une rubrique, pour un lien ouvert hors de la page (nouvel onglet, adresse copiée). */
function adresse(id: string): string {
  return router.resolve({ path: '/a-propos/guide', query: { rubrique: id } }).href
}

/** Amène le titre visé sous la barre de navigation et lui donne le focus. */
async function aller(id: string): Promise<void> {
  await nextTick()
  const cible = document.getElementById(id)
  cible?.focus({ preventScroll: true })
  cible?.scrollIntoView({ block: 'start' })
}
// Page ouverte sur l'adresse d'une rubrique : le focus va à cette rubrique.
onMounted(() => {
  const rubrique = route.query.rubrique
  if (typeof rubrique === 'string' && rubrique.startsWith('guide-')) void aller(rubrique)
})
</script>

<template>
  <section class="card guide" aria-labelledby="titre-guide" data-guide>
    <h1 id="titre-guide">Guide utilisateur</h1>
    <p v-for="paragraphe in INTRODUCTION_GUIDE" :key="paragraphe">{{ paragraphe }}</p>

    <nav :aria-labelledby="ID_SOMMAIRE" data-sommaire-guide>
      <h2 :id="ID_SOMMAIRE" tabindex="-1">Sommaire</h2>
      <ol class="sommaire">
        <template v-for="rubrique in RUBRIQUES_GUIDE" :key="rubrique.id">
          <li v-if="rubrique.id === PREMIERE_PAGE_ABONNER">
            <a :href="adresse(ID_ABONNER)" @click.prevent="aller(ID_ABONNER)">S’abonner : ce qui va où</a>
          </li>
          <li>
            <a :href="adresse(rubrique.id)" @click.prevent="aller(rubrique.id)">{{ rubrique.menu }}</a>
          </li>
        </template>
        <li>
          <a :href="adresse(ID_CHARGEMENT)" @click.prevent="aller(ID_CHARGEMENT)">Quand une page ne se charge pas</a>
        </li>
      </ol>
    </nav>
  </section>

  <template v-for="rubrique in RUBRIQUES_GUIDE" :key="rubrique.id">
    <section v-if="rubrique.id === PREMIERE_PAGE_ABONNER" class="card guide" :aria-labelledby="ID_ABONNER" data-repartition>
      <h2 :id="ID_ABONNER" tabindex="-1">S’abonner : ce qui va où</h2>
      <p v-for="paragraphe in REPARTITION_GUIDE" :key="paragraphe">{{ paragraphe }}</p>
      <p><a :href="adresse(ID_SOMMAIRE)" @click.prevent="aller(ID_SOMMAIRE)">Retour au sommaire</a></p>
    </section>
    <section class="card guide" :aria-labelledby="rubrique.id" data-rubrique-guide :data-adresse="rubrique.adresse">
      <h2 :id="rubrique.id" tabindex="-1">{{ rubrique.menu }}</h2>
      <p v-if="rubrique.sousMenu" class="muted" data-sous-menu-guide>Menu « {{ rubrique.sousMenu }} »</p>
      <p v-if="rubrique.reserve" class="muted" data-reserve>{{ LIBELLES_RESERVE[rubrique.reserve] }}</p>
      <p v-for="paragraphe in rubrique.paragraphes" :key="paragraphe">{{ paragraphe }}</p>
      <h3>Pas à pas</h3>
      <ol data-etapes>
        <li v-for="etape in rubrique.etapes" :key="etape">{{ etape }}</li>
      </ol>
      <figure class="capture" data-capture>
        <img
          :src="CAPTURES[rubrique.capture.fichier]"
          :alt="rubrique.capture.alternative"
          width="1440"
          height="900"
          loading="lazy"
          decoding="async"
        />
        <figcaption class="muted">{{ rubrique.capture.legende }}</figcaption>
      </figure>
      <p><a :href="adresse(ID_SOMMAIRE)" @click.prevent="aller(ID_SOMMAIRE)">Retour au sommaire</a></p>
    </section>
  </template>

  <section class="card guide" :aria-labelledby="ID_CHARGEMENT" data-chargement>
    <h2 :id="ID_CHARGEMENT" tabindex="-1">Quand une page ne se charge pas</h2>
    <p v-for="paragraphe in CHARGEMENT_GUIDE.paragraphes" :key="paragraphe">{{ paragraphe }}</p>
    <h3>Pas à pas</h3>
    <ol data-etapes>
      <li v-for="etape in CHARGEMENT_GUIDE.etapes" :key="etape">{{ etape }}</li>
    </ol>
    <p><a :href="adresse(ID_SOMMAIRE)" @click.prevent="aller(ID_SOMMAIRE)">Retour au sommaire</a></p>
  </section>
</template>

<style scoped>
.guide h3 { font-size: 1rem; margin: 1rem 0 0.25rem; color: var(--navy); }
.guide p { margin: 0.35rem 0; }
.sommaire { columns: 16rem 3; column-gap: 2rem; margin: 0.5rem 0 0; }
.sommaire li { break-inside: avoid; margin: 0.15rem 0; }
.capture { margin: 1rem 0 0.5rem; }
.capture img {
  display: block; width: 100%; max-width: 72rem; height: auto;
  border: 1px solid var(--border); border-radius: 6px;
}
.capture figcaption { margin-top: 0.35rem; }
</style>
