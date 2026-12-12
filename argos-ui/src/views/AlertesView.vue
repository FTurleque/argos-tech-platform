<script setup lang="ts">
// Alertes du poste (canal DESKTOP) de l'utilisateur : la liste, ou le détail d'une alerte quand la
// route porte son identifiant (NOT-01-S2 : une alerte non notifiée reste visible ici ; NOT-02 :
// le clic sur une notification ouvre cette vue sur l'alerte).
// Chaque projet cité mène à sa vue d'inventaire (`/inventaire/{id}`, décision E4 du 2026-11-19), qui
// affiche notamment ses composants écartés faute de PURL.
// Un rappel sans signal (radar, opportunité, fiche réglementaire) mène à la vue que désigne son lien (ALR-09, REG-14).
// Sous chaque signal, les impacts visibles de l'utilisateur avec leur état de traitement, leur historique et les
// transitions qu'il peut demander (COR-09, COR-10, COR-12 ; changement automatiser-chaine-veille, tâche 3.5). Une
// alerte `ANNULEE` (impacts écartés ou résolus avant la remise, ALR-07) reste listée avec cette mention.
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, fetchAlerte, fetchAlertesPoste, type AlerteVue } from '../api/client'
import { STATUT_INTROUVABLE, STATUT_NON_AUTHENTIFIE } from '../api/statuts-http'
import { estUuid } from '../api/recherche-criteres'
import { messageEchec } from '../contenu/alimentation'
import { suiteDeLectures } from '../contenu/lectures'
import { cheminDeVue, urlSure } from '../contenu/liens'
import { alerteConsultee } from '../contenu/suivi-poste'
import { entree, libelleVecteurCvss } from '../contenu/veille-profils'
import { resumeIaAffiche } from '../contenu/resume-ia'
import TraitementImpacts from '../contenu/TraitementImpacts.vue'

const GRAVITES: Record<string, string> = {
  CRITICAL: 'critique',
  HIGH: 'élevée',
  MEDIUM: 'moyenne',
  MODERATE: 'modérée',
  LOW: 'faible',
}

const route = useRoute()
const id = computed(() => (typeof route.params.id === 'string' ? route.params.id : null))
/** `null` tant que la liste n'est pas lue : elle n'est dite vide qu'après la réponse du serveur. */
const liste = ref<AlerteVue[] | null>(null)
const alerte = ref<AlerteVue | null>(null)
const erreur = ref('')
const ouvrirLecture = suiteDeLectures()
// Résumé IA du détail : toujours avec sa mention et après les sources sur lesquelles il s'appuie (IAG-05).
const resumeIa = computed(() => resumeIaAffiche(alerte.value?.contenu))

function gravite(code: string | null): string {
  return code ? (libelleVecteurCvss(code) ?? entree(GRAVITES, code) ?? code) : 'non précisée'
}

function date(iso: string | null): string {
  return iso ? new Date(iso).toLocaleString('fr-FR') : ''
}

function message(echec: unknown): string {
  if (echec instanceof ApiError && echec.status === STATUT_NON_AUTHENTIFIE) return 'Connectez-vous pour consulter vos alertes.'
  if (echec instanceof ApiError && echec.status === STATUT_INTROUVABLE) return 'Alerte introuvable.'
  return messageEchec(echec)
}

async function charger(): Promise<void> {
  const estDerniere = ouvrirLecture()
  const demandee = id.value
  erreur.value = ''
  // Seul ce qui répond à l'adresse demandée s'affiche : rien de la lecture précédente ne reste pendant celle-ci.
  alerte.value = null
  liste.value = null
  try {
    if (demandee) {
      const lue = await fetchAlerte(demandee)
      if (!estDerniere()) return
      alerte.value = lue
      alerteConsultee(demandee)
    } else {
      const lues = await fetchAlertesPoste()
      if (estDerniere()) liste.value = lues
    }
  } catch (echec) {
    if (estDerniere()) erreur.value = message(echec)
  }
}

watch(id, charger, { immediate: true })
// La vue quittée n'affiche plus rien : la lecture en cours est dépassée.
onBeforeUnmount(ouvrirLecture)
</script>

<template>
  <section class="card">
    <template v-if="id">
      <p><RouterLink to="/alertes">← Toutes les alertes</RouterLink></p>
      <p v-if="erreur" class="status status-down" role="alert">{{ erreur }}</p>
      <article v-else-if="alerte">
        <h1>{{ alerte.titre }}</h1>
        <p class="muted">Gravité {{ gravite(alerte.gravite) }} · {{ date(alerte.creeLe) }}</p>
        <div v-for="element in alerte.contenu?.elements ?? []" :key="element.signalId">
          <p v-if="estUuid(element.signalId)"><RouterLink :to="`/signaux/${element.signalId}`">Voir le signal</RouterLink></p>
          <p v-else-if="cheminDeVue(element.lien)" data-lien-rappel>
            <RouterLink :to="cheminDeVue(element.lien) ?? ''">Ouvrir dans ARGOS</RouterLink>
          </p>
          <h2 v-if="element.projets.length > 0">Projets concernés</h2>
          <ul v-if="element.projets.length > 0">
            <li v-for="projet in element.projets" :key="projet.id">
              <RouterLink v-if="estUuid(projet.id)" :to="`/inventaire/${projet.id}`">{{ projet.nom }}</RouterLink>
              <template v-else>{{ projet.nom }}</template>
              ({{ projet.niveau }})
            </li>
          </ul>
          <h2>Sources</h2>
          <ul>
            <li v-for="source in element.sources" :key="`${source.nom}-${source.identifiant}`">
              <a v-if="urlSure(source.url)" :href="urlSure(source.url) ?? undefined" target="_blank" rel="noopener noreferrer">
                {{ source.nom }} {{ source.identifiant }}
              </a>
              <span v-else>{{ source.nom }} {{ source.identifiant }}</span>
            </li>
          </ul>
          <!-- État de traitement, historique et transitions des impacts du signal (COR-09, COR-10, COR-12). -->
          <TraitementImpacts v-if="estUuid(element.signalId)" :signal-id="element.signalId" />
        </div>
        <div v-if="resumeIa" class="resume-ia">
          <h2>Résumé</h2>
          <p class="muted" data-mention="ia">{{ resumeIa.mention }}, à vérifier sur les sources ci-dessus</p>
          <p>{{ resumeIa.texte }}</p>
        </div>
      </article>
      <output v-else class="muted">Chargement de l’alerte…</output>
    </template>
    <template v-else>
      <h1>Alertes du poste</h1>
      <p v-if="erreur" class="status status-down" role="alert">{{ erreur }}</p>
      <output v-else-if="!liste" class="muted">Chargement de vos alertes…</output>
      <p v-else-if="liste.length === 0" class="muted">Aucune alerte.</p>
      <ul v-else>
        <li v-for="alerteListee in liste" :key="alerteListee.id">
          <RouterLink :to="`/alertes/${alerteListee.id}`">{{ alerteListee.titre }}</RouterLink>
          <span class="muted"> · gravité {{ gravite(alerteListee.gravite) }} · {{ date(alerteListee.creeLe) }}</span>
          <span v-if="alerteListee.etat === 'ANNULEE'" class="muted"> · sans objet : impacts écartés ou résolus avant la remise</span>
        </li>
      </ul>
    </template>
  </section>
</template>
