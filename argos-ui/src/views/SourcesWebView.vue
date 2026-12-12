<script setup lang="ts">
// « Sources » (WEB-08, PRF-13, SUJ-13-S3) : sources web visibles de l'utilisateur, personnelles ou de ses espaces, avec
// leur état et leur thème. Le thème de chaque source est une valeur modifiable : un thème existant, proposé par la liste,
// ou un nouveau nom ; vide, il retire la source de son thème. Sa provenance est affichée : attribué par la règle
// automatique du serveur, ou choisi (WEB-11). Le thème rangé est celui que le filtre d'« Actualités »
// propose. La requête `?theme=` restreint la liste aux sources d'un thème (vignette de « Gérer l'actualité »). Le
// serveur décide des droits, valide le thème et renvoie la source à jour : la page affiche sa réponse ou son refus, sans
// rien contrôler elle-même.
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError } from '../api/client'
import { STATUT_INTROUVABLE } from '../api/statuts-http'
import { lireSourcesWeb, rangerSourceWeb, type SourceWebLue } from '../api/sources-web'
import {
  annonceRangement,
  libelleEtatSource,
  libellePortee,
  messageErreurSources,
  nomSource,
  provenanceTheme,
  remplacerSource,
  sourcesDuTheme,
  themeSaisi,
  themesDesSources,
} from '../contenu/sources-web'

const route = useRoute()

/** Sources lues ; `null` tant qu'aucune lecture n'a abouti, pour ne pas annoncer une liste vide à tort. */
const sources = ref<SourceWebLue[] | null>(null)
/** Thème saisi pour chaque source, par identifiant ; initialisé au thème rangé. */
const saisies = ref<Record<string, string>>({})
const chargement = ref(false)
const erreurLecture = ref('')
const erreurAction = ref('')
const annonce = ref('')
const rangementEnCours = ref<string | null>(null)
const annulation = new AbortController()
const titre = ref<HTMLHeadingElement | null>(null)

/** Thème de la requête `?theme=`, `null` sans restriction. */
const themeFiltre = computed(() => (typeof route.query.theme === 'string' && route.query.theme !== '' ? route.query.theme : null))
const sourcesAffichees = computed(() => (sources.value === null ? null : sourcesDuTheme(sources.value, themeFiltre.value)))
/** Thèmes existants, proposés par la liste de chaque champ. */
const themesExistants = computed(() => themesDesSources(sources.value ?? []).map((entree) => entree.theme))

function message(echec: unknown): string {
  return echec instanceof ApiError ? messageErreurSources(echec.status, echec.message) : 'Erreur inattendue.'
}

function initialiserSaisies(lues: readonly SourceWebLue[]): void {
  saisies.value = Object.fromEntries(lues.map((source) => [source.id, source.theme ?? '']))
}

async function charger(): Promise<void> {
  chargement.value = true
  erreurLecture.value = ''
  try {
    const lues = await lireSourcesWeb(annulation.signal)
    sources.value = lues
    initialiserSaisies(lues)
  } catch (error_) {
    if (annulation.signal.aborted) return
    sources.value = null
    erreurLecture.value = message(error_)
  } finally {
    chargement.value = false
  }
}

async function ranger(source: SourceWebLue): Promise<void> {
  rangementEnCours.value = source.id
  erreurAction.value = ''
  annonce.value = ''
  try {
    const modifiee = await rangerSourceWeb(source.id, themeSaisi(saisies.value[source.id] ?? ''))
    sources.value = remplacerSource(sources.value ?? [], modifiee)
    saisies.value = { ...saisies.value, [modifiee.id]: modifiee.theme ?? '' }
    annonce.value = annonceRangement(modifiee)
    // Rangée hors du thème affiché, la source quitte la liste avec le bouton qui portait le focus : il revient au titre.
    if (!(sourcesAffichees.value ?? []).some((affichee) => affichee.id === modifiee.id)) {
      await nextTick()
      titre.value?.focus()
    }
  } catch (error_) {
    erreurAction.value = message(error_)
    if (error_ instanceof ApiError && error_.status === STATUT_INTROUVABLE) await charger()
  } finally {
    rangementEnCours.value = null
  }
}

onMounted(charger)
onUnmounted(() => annulation.abort())
</script>

<template>
  <section class="card" aria-labelledby="titre-sources">
    <h1 id="titre-sources" ref="titre" tabindex="-1">{{ themeFiltre === null ? 'Sources' : `Sources : ${themeFiltre}` }}</h1>
    <p class="muted">
      Le thème d’une source regroupe ses articles dans « Actualités ». Choisissez un thème existant ou saisissez un
      nouveau nom ; videz le champ pour retirer la source de son thème. Un thème « automatique » vient du sujet de la
      source ou de la catégorie de son flux ; un thème que vous choisissez ou retirez n’est plus recalculé.
    </p>
    <p v-if="themeFiltre !== null" data-restriction>
      Sources du thème « {{ themeFiltre }} ». <RouterLink to="/sources">Toutes les sources</RouterLink>
    </p>
    <output v-if="chargement && !sources" class="muted">Chargement de vos sources…</output>
    <p v-if="erreurLecture" class="status status-down" role="alert">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="charger">Réessayer</button>
    </p>
    <p v-if="erreurAction" class="status status-down" role="alert">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce>{{ annonce }}</output>
    <datalist id="themes-existants">
      <option v-for="existant in themesExistants" :key="existant" :value="existant" />
    </datalist>
    <p v-if="sourcesAffichees && sourcesAffichees.length === 0" data-aucune-source>
      {{ themeFiltre === null ? 'Aucune source web visible pour l’instant.' : 'Aucune source dans ce thème.' }}
    </p>
    <ul v-else-if="sourcesAffichees" class="sources">
      <li v-for="source in sourcesAffichees" :key="source.id" class="source" :data-source="source.id">
        <span class="nom">{{ nomSource(source) }}</span>
        <span class="portee">{{ libellePortee(source.portee) }}</span>
        <span class="etat" :class="{ erreur: source.etat === 'EN_ERREUR' }">{{ libelleEtatSource(source.etat) }}</span>
        <span v-if="!source.theme" class="muted" data-champ="sans-theme">Sans thème</span>
        <span v-if="provenanceTheme(source)" :id="`provenance-${source.id}`" class="muted" data-champ="provenance">
          {{ provenanceTheme(source) }}
        </span>
        <form class="rangement" @submit.prevent="ranger(source)">
          <label :for="`theme-${source.id}`">Thème<span class="sr-only"> de {{ nomSource(source) }}</span></label>
          <input
            :id="`theme-${source.id}`"
            v-model="saisies[source.id]"
            name="theme"
            type="text"
            list="themes-existants"
            maxlength="40"
            autocomplete="off"
            placeholder="Sans thème"
            :aria-describedby="provenanceTheme(source) ? `provenance-${source.id}` : undefined"
            :data-theme-actuel="source.theme ?? ''"
          />
          <button type="submit" :disabled="rangementEnCours !== null">Enregistrer</button>
        </form>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.sources {
  list-style: none;
  padding: 0;
  margin: 0;
}
.source {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem 1rem;
  align-items: center;
  padding: 0.5rem 0;
  border-top: 1px solid var(--border);
}
.nom {
  flex: 1 1 16rem;
  overflow-wrap: anywhere;
}
.etat {
  font-weight: 600;
}
.etat.erreur {
  font-style: italic;
}
.rangement {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
}
</style>
