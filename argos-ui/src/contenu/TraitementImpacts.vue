<script setup lang="ts">
// Impacts d'un signal cité par une alerte, avec leur état de traitement, leur historique et les actions de transition
// (COR-09, COR-10, COR-12 ; décision J5 du porteur du projet, 2026-11-19). Les actions sont celles que le serveur
// renvoie pour l'utilisateur (`transitionsPossibles`) : aucune pour un lecteur. Écarter demande un motif. Les textes
// venus du serveur (projet, composant, motif, commentaire, auteur) sont rendus comme texte, par interpolation.
import { ref, watch } from 'vue'
import { demanderTransition, fetchImpact, fetchImpactsSignal } from '../api/impacts'
import { LONGUEUR_MAX_TEXTE } from '../api/impacts-modele.ts'
import { suiteDeLectures } from './lectures'
import { appliquerTransition, impactAffiche, type ActionTransition, type ImpactAffiche } from './traitement-impact.ts'

const props = defineProps<{ signalId: string }>()

/** `undefined` tant que les impacts du signal ne sont pas lus : ils ne sont dits absents qu'après la réponse. */
const impacts = ref<ImpactAffiche[] | undefined>(undefined)
const erreur = ref('')
const ouvert = ref<string | null>(null)
/** Transition en cours de saisie : son formulaire est ouvert sous l'impact concerné. */
const enCours = ref<{ impactId: string; action: ActionTransition } | null>(null)
/** Vrai entre l'envoi d'une demande de transition et sa réponse : une seule demande part à la fois. */
const envoiEnCours = ref(false)
// Le détail affiché est celui du dernier impact demandé ; la réponse d'une demande dépassée est ignorée.
const ouvrirLectureDetail = suiteDeLectures()
const motif = ref('')
const commentaire = ref('')
const message = ref('')

function date(iso: string | null): string {
  return iso ? new Date(iso).toLocaleString('fr-FR') : ''
}

async function charger(): Promise<void> {
  erreur.value = ''
  try {
    const page = await fetchImpactsSignal(props.signalId)
    impacts.value = page.items.map(impactAffiche)
  } catch {
    erreur.value = 'Impacts indisponibles.'
  }
}

async function detailler(id: string): Promise<void> {
  const estDerniere = ouvrirLectureDetail()
  if (ouvert.value === id) {
    ouvert.value = null
    return
  }
  message.value = ''
  enCours.value = null
  try {
    const impact = impactAffiche(await fetchImpact(id))
    if (!estDerniere()) return
    remplacer(impact)
    ouvert.value = id
  } catch {
    if (estDerniere()) message.value = 'Détail de l’impact indisponible.'
  }
}

function remplacer(impact: ImpactAffiche): void {
  impacts.value = impacts.value?.map((courant) => (courant.id === impact.id ? impact : courant))
}

function choisir(impactId: string, action: ActionTransition): void {
  enCours.value = { impactId, action }
  motif.value = ''
  commentaire.value = ''
  message.value = ''
}

async function envoyer(): Promise<void> {
  const demande = enCours.value
  if (!demande || envoiEnCours.value) return
  envoiEnCours.value = true
  message.value = 'Envoi en cours…'
  try {
    const issue = await appliquerTransition(demande.impactId, demande.action.vers, motif.value, commentaire.value, demanderTransition)
    if ('erreur' in issue) {
      message.value = issue.erreur
      return
    }
    remplacer(issue.impact)
    // Le formulaire ouvert pendant l'envoi pour un autre impact, ou une autre action, reste ouvert avec sa saisie.
    if (enCours.value === demande) enCours.value = null
    message.value = `Impact ${issue.impact.etat}.`
  } finally {
    envoiEnCours.value = false
  }
}

watch(() => props.signalId, charger, { immediate: true })
</script>

<template>
  <section class="traitement-impacts" data-traitement-impacts>
    <h2>Impacts et traitement</h2>
    <p v-if="erreur" class="status status-down" role="alert">{{ erreur }}</p>
    <output v-else-if="!impacts" class="muted">Chargement des impacts…</output>
    <p v-else-if="impacts.length === 0" class="muted">Aucun impact visible pour ce signal.</p>
    <ul v-else>
      <li v-for="impact in impacts" :key="impact.id" data-impact>
        <p>
          <strong>{{ impact.projet }}</strong> · {{ impact.composant }}
          · niveau <span data-champ="niveau">{{ impact.niveau }}</span>
          · état <span data-champ="etat">{{ impact.etat }}</span>
          <button type="button" class="secondary" :aria-expanded="ouvert === impact.id" @click="detailler(impact.id)">
            {{ ouvert === impact.id ? 'Masquer le détail' : 'Historique et actions' }}
          </button>
        </p>
        <div v-if="ouvert === impact.id" data-detail-impact>
          <h3>Historique</h3>
          <p v-if="impact.historique.length === 0" class="muted">Aucune transition : impact {{ impact.etat }} depuis sa création.</p>
          <ol v-else>
            <li v-for="(ligne, rang) in impact.historique" :key="rang" data-transition>
              {{ date(ligne.date) }} · {{ ligne.de }} → {{ ligne.vers }} · par {{ ligne.auteur }}
              <template v-if="ligne.motif"> · motif : {{ ligne.motif }}</template>
              <template v-if="ligne.commentaire"> · {{ ligne.commentaire }}</template>
            </li>
          </ol>
          <div v-if="impact.actions.length > 0" class="actions" data-actions>
            <button v-for="action in impact.actions" :key="action.vers" type="button" @click="choisir(impact.id, action)">
              {{ action.libelle }}
            </button>
          </div>
          <form v-if="enCours && enCours.impactId === impact.id" @submit.prevent="envoyer">
            <label>
              Motif<template v-if="enCours.action.motifObligatoire"> (obligatoire)</template>
              <textarea v-model="motif" :maxlength="LONGUEUR_MAX_TEXTE" :required="enCours.action.motifObligatoire" rows="2" />
            </label>
            <label>
              Commentaire
              <textarea v-model="commentaire" :maxlength="LONGUEUR_MAX_TEXTE" rows="2" />
            </label>
            <button type="submit" :aria-disabled="envoiEnCours ? 'true' : undefined">{{ enCours.action.libelle }}</button>
            <button type="button" class="secondary" @click="enCours = null">Annuler</button>
          </form>
        </div>
      </li>
    </ul>
    <p v-if="message" class="muted" role="status">{{ message }}</p>
  </section>
</template>

<style scoped>
ul, ol { padding-left: 1.2rem; }
label { display: block; margin: 0.4rem 0; }
textarea { display: block; width: 100%; }
.actions button, form button { margin-right: 0.5rem; }
form button[aria-disabled='true'] { opacity: 0.55; cursor: not-allowed; }
</style>
