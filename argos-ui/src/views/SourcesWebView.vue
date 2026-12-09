<script setup lang="ts">
// « Sources » (WEB-08, PRF-13) : sources web visibles de l'utilisateur, personnelles ou de ses espaces, avec leur état et
// leur thème, et le rangement de chacune dans un thème (nouveau thème, changement, retrait). Le thème rangé est celui
// que « Actualités » propose dans son menu. Le serveur décide des droits, valide le thème et renvoie la source à jour :
// la page affiche sa réponse ou son refus, sans rien contrôler elle-même.
import { onMounted, onUnmounted, ref } from 'vue'
import { ApiError } from '../api/client'
import { STATUT_INTROUVABLE } from '../api/statuts-http'
import { lireSourcesWeb, rangerSourceWeb, type SourceWebLue } from '../api/sources-web'
import {
  annonceRangement,
  libelleEtatSource,
  libellePortee,
  messageErreurSources,
  nomSource,
  remplacerSource,
  themeSaisi,
} from '../contenu/sources-web'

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
    <h1 id="titre-sources" tabindex="-1">Sources</h1>
    <p class="muted">
      Rangez une source dans un thème : « Actualités » le propose alors dans son menu. Laissez le thème vide pour
      retirer la source de son thème.
    </p>
    <output v-if="chargement && !sources" class="muted">Chargement de vos sources…</output>
    <p v-if="erreurLecture" class="status status-down" role="alert">
      {{ erreurLecture }}
      <button type="button" class="secondary" @click="charger">Réessayer</button>
    </p>
    <p v-if="erreurAction" class="status status-down" role="alert">{{ erreurAction }}</p>
    <output class="muted" aria-live="polite" data-annonce>{{ annonce }}</output>
    <p v-if="sources && sources.length === 0" data-aucune-source>Aucune source web visible pour l’instant.</p>
    <ul v-else-if="sources" class="sources">
      <li v-for="source in sources" :key="source.id" class="source" :data-source="source.id">
        <span class="nom">{{ nomSource(source) }}</span>
        <span class="portee">{{ libellePortee(source.portee) }}</span>
        <span class="etat" :class="{ erreur: source.etat === 'EN_ERREUR' }">{{ libelleEtatSource(source.etat) }}</span>
        <span v-if="!source.theme" class="muted">Sans thème</span>
        <form class="rangement" @submit.prevent="ranger(source)">
          <label :for="`theme-${source.id}`" class="sr-only">Thème de {{ nomSource(source) }}</label>
          <input
            :id="`theme-${source.id}`"
            v-model="saisies[source.id]"
            name="theme"
            type="text"
            maxlength="80"
            autocomplete="off"
            placeholder="Thème"
          />
          <button type="submit" :disabled="rangementEnCours !== null">Ranger</button>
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
