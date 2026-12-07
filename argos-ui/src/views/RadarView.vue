<script setup lang="ts">
// Vue radar d'un espace (RAD-09, ALR-09) : échéances par horizon, dettes de version des projets, référentiel des
// standards et suggestions de l'IA en attente. Adresse des rappels du radar : `/#/espaces/{id}/radar`. La décision
// sur une suggestion n'est proposée qu'à l'administrateur de l'espace (rôle lu par `GET /api/v1/espaces/{id}`) ; le
// serveur reste seul juge des droits. Les sections se chargent indépendamment : l'échec de l'une n'empêche pas
// l'affichage des autres.
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { fetchEspace, type EspaceDeCompte } from '../api/espaces'
import { nombrePages } from '../api/pagination'
import {
  deciderSuggestion,
  fetchDettes,
  fetchEcheances,
  fetchStandards,
  fetchSuggestions,
  HORIZONS,
  type DecisionSuggestion,
  type EntreeReferentiel,
  type Horizon,
  type PageDettes,
  type PageSuggestions,
  type Radar,
  type SuggestionReferentiel,
} from '../api/radar'
import { messageEchec } from '../contenu/alimentation'
import DettesVersion from '../contenu/DettesVersion.vue'
import { suiteDeLectures } from '../contenu/lectures'
import SuggestionsEnAttente from '../contenu/SuggestionsEnAttente.vue'

const LIBELLES_HORIZON: Readonly<Record<Horizon, string>> = { '30j': '30 jours', '6m': '6 mois', '1a': '1 an' }
const LIBELLES_NATURE: Readonly<Record<string, string>> = {
  SORTIE: 'sortie',
  CORRECTIF: 'correctif',
  FIN_DE_SUPPORT: 'fin de support',
}

const route = useRoute()
const espaceId = computed(() => (typeof route.params.id === 'string' ? route.params.id : ''))

const espace = ref<EspaceDeCompte | undefined>(undefined)
const erreurEspace = ref('')
const horizon = ref<Horizon>('30j')
const radar = ref<Radar | undefined>(undefined)
const erreurRadar = ref('')
const dettes = ref<PageDettes | undefined>(undefined)
const erreurDettes = ref('')
const chargementDettes = ref(false)
/** `undefined` tant que le référentiel de l'espace n'est pas lu. */
const standards = ref<EntreeReferentiel[] | undefined>(undefined)
const erreurStandards = ref('')
const suggestions = ref<PageSuggestions | undefined>(undefined)
const erreurSuggestions = ref('')
const chargementSuggestions = ref(false)
/** Espaces dont une décision attend sa réponse : leurs commandes de décision sont bloquées, pas celles des autres. */
const espacesEnDecision = reactive(new Set<string>())
const decisionEnCours = computed(() => espacesEnDecision.has(espaceId.value))
const issueDecision = ref('')
const erreurDecision = ref('')
let annulation = new AbortController()
// Sections relues pendant qu'une lecture est en cours : l'horizon change, une décision est prise.
const lectureEcheances = suiteDeLectures()
const lectureStandards = suiteDeLectures()

const administrateur = computed(() => espace.value?.role === 'ADMINISTRATEUR')

function nature(code: string): string {
  return LIBELLES_NATURE[code] ?? code
}

/**
 * Lit une section ; son erreur est rangée à part. La réponse est ignorée si le chargement a été remplacé entre-temps, ou
 * si `estDerniere` désigne une lecture plus récente de la section.
 */
async function section<T>(
  lire: () => Promise<T>,
  appliquer: (valeur: T) => void,
  erreur: { value: string },
  estDerniere: () => boolean = () => true,
): Promise<void> {
  const signal = annulation.signal
  const attendue = (): boolean => !signal.aborted && estDerniere()
  erreur.value = ''
  try {
    const valeur = await lire()
    if (attendue()) appliquer(valeur)
  } catch (echec) {
    if (attendue()) erreur.value = messageEchec(echec)
  }
}

/** Lit les échéances de l'horizon choisi ; celles d'une lecture précédente ne restent pas sous son libellé. */
function chargerEcheances(): Promise<void> {
  radar.value = undefined
  return section(
    () => fetchEcheances(espaceId.value, horizon.value, annulation.signal),
    (valeur) => (radar.value = valeur),
    erreurRadar,
    lectureEcheances(),
  )
}

function chargerStandards(): Promise<void> {
  return section(
    () => fetchStandards(espaceId.value, annulation.signal),
    (valeur) => (standards.value = valeur),
    erreurStandards,
    lectureStandards(),
  )
}

/** Lit une page des dettes ; la page déjà affichée le reste pendant la lecture et après son échec. */
async function chargerDettes(page: number): Promise<void> {
  chargementDettes.value = true
  await section(() => fetchDettes(espaceId.value, page, annulation.signal), (valeur) => (dettes.value = valeur), erreurDettes)
  chargementDettes.value = false
}

/** Lit une page des suggestions ; la page déjà affichée le reste pendant la lecture et après son échec. */
async function chargerSuggestions(page: number): Promise<void> {
  chargementSuggestions.value = true
  let lue: PageSuggestions | undefined
  await section(() => fetchSuggestions(espaceId.value, page, annulation.signal), (valeur) => (lue = valeur), erreurSuggestions)
  chargementSuggestions.value = false
  if (lue) await afficherSuggestions(lue)
}

/** Affiche une page reçue ; au-delà de la dernière page qui porte des suggestions en attente, celle-ci est relue. */
async function afficherSuggestions(recue: PageSuggestions): Promise<void> {
  const derniere = nombrePages(recue.enAttente, recue.size) - 1
  if (recue.page > derniere) await chargerSuggestions(derniere)
  else suggestions.value = recue
}

async function charger(): Promise<void> {
  annulation.abort()
  annulation = new AbortController()
  espace.value = undefined
  dettes.value = undefined
  standards.value = undefined
  suggestions.value = undefined
  issueDecision.value = ''
  erreurDecision.value = ''
  await Promise.all([
    section(() => fetchEspace(espaceId.value, annulation.signal), (valeur) => (espace.value = valeur), erreurEspace),
    chargerEcheances(),
    chargerDettes(0),
    chargerStandards(),
    chargerSuggestions(0),
  ])
}

async function decider(suggestion: SuggestionReferentiel, decision: DecisionSuggestion): Promise<void> {
  if (decisionEnCours.value) return
  const espaceDecide = espaceId.value
  espacesEnDecision.add(espaceDecide)
  issueDecision.value = ''
  erreurDecision.value = ''
  // La réponse arrivée après un changement d'espace ne s'affiche pas dans celui qui est ouvert.
  const signal = annulation.signal
  try {
    const page = await deciderSuggestion(espaceDecide, suggestion.id, decision, suggestions.value?.page ?? 0)
    if (signal.aborted) return
    const verbe = decision === 'ACCEPTER' ? 'acceptée' : 'refusée'
    issueDecision.value = `Suggestion ${verbe} pour ${suggestion.cle}.`
    await afficherSuggestions(page)
    await chargerStandards()
  } catch (echec) {
    if (!signal.aborted) erreurDecision.value = messageEchec(echec)
  } finally {
    espacesEnDecision.delete(espaceDecide)
  }
}

watch(espaceId, charger, { immediate: true })
watch(horizon, () => void chargerEcheances())
onBeforeUnmount(() => annulation.abort())
</script>

<template>
  <section class="card" aria-labelledby="titre-radar">
    <h1 id="titre-radar">Radar de l’espace {{ espace?.nom ?? '' }}</h1>
    <p class="muted">
      Sorties, correctifs et fins de support des technologies du référentiel de l’espace, dettes de version de ses
      projets et suggestions de l’IA en attente de décision.
    </p>
    <p v-if="erreurEspace" class="status status-down" role="alert" data-erreur="espace">{{ erreurEspace }}</p>
  </section>

  <section class="card" aria-labelledby="titre-echeances">
    <h2 id="titre-echeances">Échéances</h2>
    <label for="horizon-radar">Horizon</label>
    <select id="horizon-radar" v-model="horizon">
      <option v-for="valeur in HORIZONS" :key="valeur" :value="valeur">{{ LIBELLES_HORIZON[valeur] }}</option>
    </select>
    <p v-if="erreurRadar" class="status status-down" role="alert" data-erreur="echeances">{{ erreurRadar }}</p>
    <template v-else-if="radar">
      <p v-if="radar.echeances.length === 0" class="muted">Aucune échéance du {{ radar.depuis }} au {{ radar.jusqua }}.</p>
      <ul v-else data-liste="echeances">
        <li v-for="echeance in radar.echeances" :key="`${echeance.cle}-${echeance.version}-${echeance.nature}-${echeance.date}`">
          <strong>{{ echeance.date }}</strong> · {{ echeance.libelle ?? echeance.cle }}
          <template v-if="echeance.version"> {{ echeance.version }}</template> · {{ nature(echeance.nature) }}
          <span v-if="echeance.source" class="muted"> · source : {{ echeance.source }}</span>
          <span v-if="echeance.note" class="muted"> · {{ echeance.note }}</span>
        </li>
      </ul>
      <p v-for="produit in radar.sources.filter((source) => source.derniereErreur)" :key="produit.produit" class="muted">
        Calendrier de {{ produit.produit }} : {{ produit.derniereErreur }}
      </p>
    </template>
    <output v-else class="muted">Chargement des échéances…</output>
  </section>

  <section class="card" aria-labelledby="titre-dettes">
    <h2 id="titre-dettes">Dettes de version</h2>
    <p v-if="erreurDettes" class="status status-down" role="alert" data-erreur="dettes">{{ erreurDettes }}</p>
    <DettesVersion v-if="dettes" :page="dettes" :chargement="chargementDettes" @page="chargerDettes" />
    <output v-else-if="!erreurDettes" class="muted">Chargement des dettes de version…</output>
  </section>

  <section class="card" aria-labelledby="titre-referentiel">
    <h2 id="titre-referentiel">Référentiel des standards</h2>
    <p v-if="erreurStandards" class="status status-down" role="alert">{{ erreurStandards }}</p>
    <output v-else-if="!standards" class="muted">Chargement du référentiel…</output>
    <p v-else-if="standards.length === 0" class="muted">Référentiel vide.</p>
    <table v-else data-tableau="referentiel">
      <caption class="sr-only">Technologies du référentiel et leur statut</caption>
      <thead>
        <tr>
          <th scope="col">Technologie</th>
          <th scope="col">Statut</th>
          <th scope="col">Version recommandée</th>
          <th scope="col">Responsable</th>
          <th scope="col">Revue</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="entree in standards" :key="entree.id" :data-standard="entree.cle">
          <td>{{ entree.libelle ?? entree.cle }}</td>
          <td>{{ entree.statut }}</td>
          <td>{{ entree.versionRecommandee ?? '—' }}</td>
          <td>{{ entree.responsable ?? '—' }}</td>
          <td>{{ entree.dateRevue ?? '—' }}</td>
        </tr>
      </tbody>
    </table>
  </section>

  <section class="card" aria-labelledby="titre-suggestions" :aria-busy="decisionEnCours ? 'true' : undefined">
    <h2 id="titre-suggestions">Suggestions en attente</h2>
    <output class="muted" aria-live="polite" data-issue="decision">{{ issueDecision }}</output>
    <p v-if="erreurDecision" class="status status-down" role="alert" data-erreur="decision">{{ erreurDecision }}</p>
    <p v-if="erreurSuggestions" class="status status-down" role="alert">{{ erreurSuggestions }}</p>
    <SuggestionsEnAttente
      v-if="suggestions"
      :page="suggestions"
      :administrateur="administrateur"
      :occupe="decisionEnCours || chargementSuggestions"
      @decider="decider"
      @page="chargerSuggestions"
    />
    <output v-else-if="!erreurSuggestions" class="muted">Chargement des suggestions…</output>
  </section>
</template>

<style scoped>
[data-tableau='referentiel'] { width: 100%; border-collapse: collapse; font-size: 0.9rem; }
[data-tableau='referentiel'] th, [data-tableau='referentiel'] td {
  text-align: left; padding: 0.3rem 0.5rem; border-bottom: 1px solid var(--border); overflow-wrap: anywhere;
}
</style>
