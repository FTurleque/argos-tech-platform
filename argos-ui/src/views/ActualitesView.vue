<script setup lang="ts">
// « Actualités » (PRF-20) : les éléments qui informent sur les sujets suivis, par thème, à côté de « Ma veille » qui
// restitue ce qui peut demander une action (PRF-21). Vue de la couche contenu : elle lit l'API page par page et
// affiche ce que le serveur renvoie (visibilité, dédoublonnage, thème et tri sont les siens) ; seule la dernière
// lecture lancée est retenue. Titres, extraits et liens viennent des sources : texte échappé, liens `http` et `https`
// seulement. Le thème est celui de la requête `?theme=` : le sous-menu « Actualités » y mène.
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { lireActualites, TAILLE_PAGE_ACTUALITES, type PageActualites } from '../api/actualites'
import { ApiError } from '../api/client'
import PaginationListe from '../contenu/PaginationListe.vue'
import { urlSure } from '../contenu/liens'
import { nombrePages } from '../api/pagination'
import { rafraichirThemesActualites } from '../contenu/menu-actualites'
import { faitsActualite, natureActualite } from '../contenu/actualite-affichee'
import ASavoir from '../mises-en-page/ASavoir.vue'

const route = useRoute()
const lue = ref<PageActualites | null>(null)
const chargement = ref(false)
const erreur = ref('')
const pageDemandee = ref(0)
const titre = ref<HTMLHeadingElement | null>(null)
let lectureCourante: AbortController | null = null

const theme = computed(() => (typeof route.query.theme === 'string' && route.query.theme !== '' ? route.query.theme : null))
const titrePage = computed(() => (theme.value === null ? 'Actualités' : `Actualités : ${theme.value}`))
const pages = computed(() => nombrePages(lue.value?.total ?? 0, lue.value?.size ?? TAILLE_PAGE_ACTUALITES))
const synthese = computed(() => {
  const total = lue.value?.total ?? 0
  return `${total.toLocaleString('fr-FR')} ${total > 1 ? 'actualités' : 'actualité'}`
})

function message(echec: unknown): string {
  return echec instanceof ApiError ? echec.message : 'Erreur inattendue.'
}

/** Lit la page demandée ; une page vide au-delà de la dernière (liste réduite entre deux lectures) est remplacée par la dernière. */
async function lirePage(numero: number, signal: AbortSignal): Promise<PageActualites> {
  const demandee = await lireActualites(numero, theme.value, signal)
  if (demandee.items.length === 0 && demandee.page > 0 && demandee.total > 0) {
    return lireActualites(nombrePages(demandee.total, demandee.size) - 1, theme.value, signal)
  }
  return demandee
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente. */
async function charger(numero: number): Promise<boolean> {
  lectureCourante?.abort()
  const controleur = new AbortController()
  lectureCourante = controleur
  pageDemandee.value = numero
  chargement.value = true
  erreur.value = ''
  try {
    const page = await lirePage(numero, controleur.signal)
    if (controleur.signal.aborted) return false
    lue.value = page
  } catch (error_) {
    if (controleur.signal.aborted) return false
    lue.value = null
    erreur.value = message(error_)
  }
  chargement.value = false
  return true
}

/** Change de page : le focus revient au titre de la vue, au-dessus de la page lue. */
async function allerPage(numero: number): Promise<void> {
  if (!(await charger(numero))) return
  await nextTick()
  titre.value?.focus({ preventScroll: true })
  titre.value?.scrollIntoView({ block: 'start' })
}

// Un autre thème relit la première page, sans garder la liste de l'ancien ; le sous-menu relit ses nombres avec la page.
watch(
  theme,
  async () => {
    lue.value = null
    if (await charger(0)) void rafraichirThemesActualites()
  },
  { immediate: true },
)
onUnmounted(() => lectureCourante?.abort())

function sources(actualite: PageActualites['items'][number]): string {
  return actualite.sources.map((source) => source.libelle ?? 'Source sans nom').join(', ')
}

function jour(iso: string | null): string {
  return iso === null ? '' : new Date(iso).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })
}
</script>

<template>
  <section class="card" aria-labelledby="titre-actualites">
    <h1 id="titre-actualites" ref="titre" tabindex="-1">{{ titrePage }}</h1>
    <p v-if="lue && lue.total > 0" class="muted" data-champ="synthese-actualites">{{ synthese }}</p>
    <output v-if="chargement" class="muted" data-champ="chargement">Chargement des actualités…</output>
    <p v-if="erreur" class="status status-down" role="alert">
      {{ erreur }}
      <button type="button" class="secondary" @click="allerPage(pageDemandee)">Réessayer</button>
    </p>
    <output v-if="lue && !chargement && lue.total === 0" class="vide" data-champ="vide">
      <template v-if="theme === null">
        Aucune actualité pour l’instant. Choisissez des sujets à suivre pour en recevoir.
        <RouterLink to="/abonnements">Gérer mes sujets</RouterLink>
      </template>
      <template v-else>
        Aucune actualité dans le thème « {{ theme }} ».
        <RouterLink to="/actualites">Toutes les actualités</RouterLink>
      </template>
    </output>
  </section>
  <ul v-if="lue && lue.items.length > 0" class="liste-actualites" aria-label="Actualités">
    <li v-for="actualite in lue.items" :key="actualite.id" class="card" data-actualite>
      <p class="actualite-nature" data-champ="nature">{{ natureActualite(actualite.type) }}</p>
      <h2>{{ actualite.titre }}</h2>
      <p class="muted">
        <time v-if="actualite.publieLe" :datetime="actualite.publieLe">{{ jour(actualite.publieLe) }}</time>
        <span data-champ="source" class="actualite-source">{{ actualite.sources.length > 1 ? 'Sources' : 'Source' }} : {{ sources(actualite) }}</span>
      </p>
      <ASavoir :faits="faitsActualite(actualite)" />
      <p v-if="urlSure(actualite.lien)">
        <a :href="urlSure(actualite.lien) ?? undefined" target="_blank" rel="noopener noreferrer">
          Lire l’article<span class="sr-only"> « {{ actualite.titre }} » (nouvelle fenêtre)</span>
        </a>
      </p>
    </li>
  </ul>
  <PaginationListe
    v-if="lue"
    :page="lue.page"
    :pages="pages"
    libelle="Pagination des actualités"
    champ="position-actualites"
    :chargement="chargement"
    @page="allerPage"
  />
</template>
