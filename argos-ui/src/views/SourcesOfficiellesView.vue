<script setup lang="ts">
// Écran d'exploitation « Sources officielles » (COL-18) : adresse `/#/exploitation/sources`. Le serveur reste seul juge du
// droit : un compte qui n'est pas administrateur plateforme voit son refus, sans aucune donnée. Le Journal officiel n'est
// demandé qu'une fois les sources d'avis lues.
import { onMounted, ref } from 'vue'
import { fetchSourcesAvis, type EtatSourceAvis } from '../api/exploitation'
import { lectureDeVue } from '../contenu/lecture-vue'
import JournalOfficiel from './exploitation/JournalOfficiel.vue'
import SourceAvis from './exploitation/SourceAvis.vue'

const sources = ref<EtatSourceAvis[] | null>(null)
const titre = ref<HTMLElement | null>(null)

const annonce = ref('')

const { erreur, enCours, charger, reessayer } = lectureDeVue(
  fetchSourcesAvis,
  (lues) => (sources.value = lues),
  () => (sources.value = null),
)

async function actualiser(): Promise<void> {
  if (enCours.value) return
  annonce.value = ''
  if ((await charger()) && !erreur.value) annonce.value = `État lu à ${new Date().toLocaleTimeString('fr-FR')}.`
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-sources-officielles" :aria-busy="enCours ? 'true' : undefined">
    <h1 id="titre-sources-officielles" ref="titre" tabindex="-1">Sources officielles</h1>
    <p class="muted">Les sources d’avis de sécurité et le Journal officiel, communs à tous les espaces.</p>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="sources-officielles">
      {{ erreur }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!sources" class="muted">Chargement des sources…</output>
    <template v-if="sources">
      <h2>Avis de sécurité</h2>
      <p v-if="sources.length === 0" class="muted">Aucune source d’avis.</p>
      <ul v-else class="lignes" data-liste="sources-avis">
        <li v-for="source in sources" :key="source.sourceId" class="bloc" :data-source="source.sourceId">
          <SourceAvis :source="source" />
        </li>
      </ul>
      <button type="button" class="secondary" data-action="actualiser" :aria-disabled="enCours ? 'true' : undefined" @click="actualiser">
        Actualiser l’état des sources d’avis
      </button>
      <output class="muted" aria-live="polite" data-annonce-lecture>{{ annonce }}</output>
    </template>
  </section>
  <JournalOfficiel v-if="sources" />
</template>

<style scoped src="./espace/listes.css"></style>
<style scoped>
.bloc { padding: 0.5rem 0 0.75rem; border-top: 1px solid var(--border); }
</style>
