<script setup lang="ts">
// « Gérer l'actualité » (SUJ-13, ENT-02, EMP-03) : ce qui n'alimente qu'« Actualités ». D'abord une vignette par thème
// des sources web, avec son nombre de sources, qui mène à « Sources » restreinte à ce thème ; puis la recherche des
// entités du cinéma et des séries (`RechercheEntites.vue`) et le suivi du marché du travail (`SuiviMarche.vue`), ouverts
// par deux boutons. Le catalogue des sujets, qui alimente « Ma veille », est dans « Gérer ma veille ». Vue de la couche
// contenu : les thèmes sont ceux que le serveur renvoie avec les sources ; la mise en page des vignettes d'entités et de
// métiers est celle de la préférence, « classique » quand elle est illisible (AFF-04).
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import { ApiError } from '../api/client'
import { lireSourcesWeb } from '../api/sources-web'
import { lirePreferences } from '../api/veille'
import { MISE_EN_PAGE_PAR_DEFAUT, resoudreMiseEnPage } from '../contenu/resolution'
import { messageErreurSources, nombreDeSources, themesDesSources, type ThemeDeSources } from '../contenu/sources-web'
import { IDENTIFIANTS_MISES_EN_PAGE } from '../mises-en-page/registre'
import RechercheEntites from './RechercheEntites.vue'
import SuiviMarche from './SuiviMarche.vue'

type Famille = 'entites' | 'marche'

const famille = ref<Famille>('entites')
const miseEnPage = ref(MISE_EN_PAGE_PAR_DEFAUT)
/** Thèmes lus ; `null` tant qu'aucune lecture n'a abouti, pour ne pas annoncer une liste vide à tort. */
const themes = ref<ThemeDeSources[] | null>(null)
const erreurThemes = ref('')
const titre = ref<HTMLHeadingElement | null>(null)
const annulation = new AbortController()

const titreThemes = ref<HTMLHeadingElement | null>(null)

/** « Réessayer » disparaît avec le message d'échec : le focus revient au titre de la section, puis la lecture repart. */
async function reessayerThemes(): Promise<void> {
  erreurThemes.value = ''
  await nextTick()
  titreThemes.value?.focus()
  await lireThemes()
}

async function lireThemes(): Promise<void> {
  erreurThemes.value = ''
  try {
    themes.value = themesDesSources(await lireSourcesWeb(annulation.signal))
  } catch (echec) {
    if (annulation.signal.aborted) return
    themes.value = null
    erreurThemes.value = echec instanceof ApiError ? messageErreurSources(echec.status, echec.message) : 'Erreur inattendue.'
  }
}

async function lireMiseEnPage(): Promise<void> {
  try {
    miseEnPage.value = resoudreMiseEnPage(await lirePreferences(annulation.signal), IDENTIFIANTS_MISES_EN_PAGE).identifiant
  } catch {
    // Préférence illisible : « classique » reste affichée (AFF-04).
  }
}

/** Adresse de « Sources » restreinte à un thème. */
function adresseTheme(theme: string): { path: string; query: { theme: string } } {
  return { path: '/sources', query: { theme } }
}

/** Une page d'entités ou de métiers change : le focus revient au titre de la vue. */
async function pageDeFamilleChangee(): Promise<void> {
  await nextTick()
  titre.value?.focus({ preventScroll: true })
  titre.value?.scrollIntoView({ block: 'start' })
}

onMounted(() => {
  void lireThemes()
  void lireMiseEnPage()
})
onUnmounted(() => annulation.abort())
</script>

<template>
  <section class="card" aria-labelledby="titre-gerer-actualite">
    <h1 id="titre-gerer-actualite" ref="titre" tabindex="-1">Gérer l’actualité</h1>
    <p class="muted" data-champ="repartition">
      Ce que vous suivez ici n’alimente qu’« Actualités » : les articles de vos sources web, rangés par thème, les
      films, les séries et la musique, et les baromètres de l’emploi. Les sujets techniques, qui alimentent
      « Ma veille », se suivent dans <RouterLink to="/abonner/veille">Gérer ma veille</RouterLink>.
    </p>
  </section>

  <section class="card" aria-labelledby="titre-themes-sources" data-section="themes-sources">
    <h2 id="titre-themes-sources" ref="titreThemes" tabindex="-1">Thèmes de vos sources web</h2>
    <output v-if="themes === null && !erreurThemes" class="muted">Chargement des thèmes…</output>
    <p v-if="erreurThemes" class="status status-down" role="alert">
      {{ erreurThemes }}
      <button type="button" class="secondary" @click="reessayerThemes">Réessayer</button>
    </p>
    <p v-if="themes && themes.length === 0" data-champ="aucun-theme">
      Aucune source rangée dans un thème pour l’instant. Rangez vos sources dans
      <RouterLink to="/sources">Sources</RouterLink>.
    </p>
    <ul v-else-if="themes" class="vignettes-themes">
      <li v-for="entree in themes" :key="entree.theme" :data-theme="entree.theme">
        <RouterLink :to="adresseTheme(entree.theme)" class="vignette-theme">
          <span class="vignette-theme-nom">{{ entree.theme }}</span>
          <span class="muted" data-champ="nombre-sources">{{ nombreDeSources(entree.sources) }}</span>
        </RouterLink>
      </li>
    </ul>
  </section>

  <section class="card" aria-labelledby="titre-suivre-actualite">
    <h2 id="titre-suivre-actualite">Films, séries, musique et emploi</h2>
    <fieldset class="familles">
      <legend class="sr-only">Famille suivie</legend>
      <button
        type="button"
        data-famille="entites"
        :class="{ secondary: famille !== 'entites' }"
        :aria-pressed="famille === 'entites' ? 'true' : 'false'"
        @click="famille = 'entites'"
      >
        Entités du cinéma et des séries
      </button>
      <button
        type="button"
        data-famille="marche"
        :class="{ secondary: famille !== 'marche' }"
        :aria-pressed="famille === 'marche' ? 'true' : 'false'"
        @click="famille = 'marche'"
      >
        Suivre le marché
      </button>
    </fieldset>
    <p v-if="famille === 'entites'" class="muted">
      Suivez une personne, une œuvre, un univers ou un média du cinéma et des séries, un artiste ou un label pour recevoir
      ses actualités, ses sorties et ses parutions dans « Actualités ».
    </p>
    <p v-else class="muted">
      Suivez un métier sur un territoire de France pour lire dans « Actualités », thème « Emploi », les indicateurs du
      marché du travail publiés par France Travail.
    </p>
  </section>
  <RechercheEntites v-if="famille === 'entites'" :mise-en-page="miseEnPage" @page-changee="pageDeFamilleChangee" />
  <SuiviMarche v-else :mise-en-page="miseEnPage" @page-changee="pageDeFamilleChangee" />
</template>

<style scoped>
.familles {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin: 0.75rem 0;
  border: 0;
  padding: 0;
  min-inline-size: 0;
}
/* Trois vignettes par ligne au plus, puis deux et une quand la largeur diminue (AFF-08-S4). */
.vignettes-themes {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, max(14rem, calc((100% - 2 * 0.75rem) / 3))), 1fr));
  gap: 0.75rem;
}
.vignette-theme {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  height: 100%;
  padding: 0.75rem 1rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  color: var(--navy);
  text-decoration: none;
}
.vignette-theme:hover .vignette-theme-nom {
  text-decoration: underline;
}
.vignette-theme-nom {
  font-weight: 600;
  overflow-wrap: anywhere;
}
</style>
