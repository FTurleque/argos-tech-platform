<script setup lang="ts">
// Fiche d'analyse d'un texte officiel (REG-13) : texte et liens, résumé, date d'effet, domaines, suivi, historique et
// mentions obligatoires (source, IA, avis juridique). Les commandes de l'expert sont dans `ExpertiseFiche`.
import { onMounted, ref } from 'vue'
import { ApiError } from '../../api/client'
import { fetchFiche, type DomaineMetier, type FicheAnalyse } from '../../api/reglementaire'
import { STATUT_INTROUVABLE } from '../../api/statuts-http'
import { dateCourte, droitsChanges } from '../../contenu/espaces'
import { lectureDeVue } from '../../contenu/lecture-vue'
import { urlSure } from '../../contenu/liens'
import {
  libelleDateEffet,
  libelleDemande,
  libelleDomaineRattache,
  libelleEvenement,
  libelleSuivi,
  LIBELLES_VALIDATION,
  precisionEvenement,
} from '../../contenu/reglementaire'
import { dateLisible } from '../../contenu/veille-profils'
import { redonnerFocusSiPerdu } from '../../focus'
import ExpertiseFiche from './ExpertiseFiche.vue'

const props = defineProps<{
  espaceId: string
  ficheId: string
  domaines: readonly DomaineMetier[] | null
  erreurDomaines: string
  reessayerDomaines: (cible: HTMLElement | null) => Promise<void>
  /** Relit l'espace et le rôle de la personne, même si cette partie a quitté la page entre-temps. */
  relireEspace: () => Promise<void>
}>()

const fiche = ref<FicheAnalyse | null>(null)
const titre = ref<HTMLElement | null>(null)
/** Refus d'une action dont la commande a quitté la page avec son message. */
const refus = ref('')

/** Lit la fiche de l'adresse ; celle d'un autre espace, ou qui n'est plus visible, n'est pas montrée. */
async function lireFiche(): Promise<FicheAnalyse> {
  try {
    const lue = await fetchFiche(props.ficheId)
    if (lue.espaceId !== props.espaceId) throw new ApiError('Fiche introuvable dans cet espace.', STATUT_INTROUVABLE)
    return lue
  } catch (error_) {
    if (droitsChanges(error_)) fiche.value = null
    throw error_
  }
}

const { erreur, charger, reessayer } = lectureDeVue(lireFiche, (lue) => (fiche.value = lue))

/** Montre la fiche après une action ; les commandes retirées cèdent le focus au titre. */
async function remplacer(modifiee: FicheAnalyse): Promise<void> {
  refus.value = ''
  fiche.value = modifiee
  await redonnerFocusSiPerdu(titre)
}

async function relireFiche(): Promise<void> {
  if (await charger()) await redonnerFocusSiPerdu(titre)
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-fiche">
    <p>
      <RouterLink :to="{ path: `/espaces/${espaceId}`, query: { partie: 'reglementaire' } }">Toutes les fiches</RouterLink>
    </p>
    <h2 id="titre-fiche" ref="titre" tabindex="-1">{{ fiche?.texte.titre ?? 'Fiche réglementaire' }}</h2>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="fiche">
      {{ erreur }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <p v-else-if="refus" class="status status-down" role="alert" data-erreur="refus">{{ refus }}</p>
    <output v-else-if="!fiche" class="muted">Chargement de la fiche…</output>
    <template v-if="fiche">
      <dl class="champs">
        <dt>État</dt>
        <dd data-champ="etat">{{ LIBELLES_VALIDATION[fiche.etatValidation] }} ({{ fiche.mentionValidation }})</dd>
        <template v-if="fiche.etatValidation === 'VALIDEE'">
          <dt>Suivi</dt>
          <dd data-champ="suivi">{{ libelleSuivi(fiche.etatSuivi) }}</dd>
        </template>
        <dt>Texte</dt>
        <dd>
          {{ [fiche.texte.nature, fiche.texte.numero, fiche.texte.ministere].filter(Boolean).join(' · ') || 'nature inconnue' }}
          <span class="muted">
            · publié le {{ dateLisible(fiche.texte.datePublication)
            }}<template v-if="fiche.texte.nor"> · NOR {{ fiche.texte.nor }}</template>
          </span>
        </dd>
        <dt>Entrée en vigueur</dt>
        <dd data-champ="date-effet">
          {{ libelleDateEffet(fiche) }}
          <span v-if="fiche.motifDateEffet" class="muted"> · {{ fiche.motifDateEffet }}</span>
        </dd>
        <dt>Domaines</dt>
        <dd data-champ="domaines">{{ fiche.domaines.map(libelleDomaineRattache).join(' ; ') || 'aucun' }}</dd>
        <template v-if="fiche.texte.codesModifies.length > 0">
          <dt>Codes modifiés</dt>
          <dd>{{ fiche.texte.codesModifies.map((code) => code.libelle ?? code.identifiant).join(' ; ') }}</dd>
        </template>
        <template v-if="fiche.articlesModifies.length > 0">
          <dt>Articles modifiés</dt>
          <dd>{{ fiche.articlesModifies.join(' ; ') }}</dd>
        </template>
        <template v-if="fiche.demande">
          <dt>Demande d’évolution</dt>
          <dd data-champ="demande">
            <a
              v-if="urlSure(fiche.demande.adresse)"
              :href="urlSure(fiche.demande.adresse) ?? undefined"
              rel="noopener noreferrer"
              target="_blank"
            >{{ fiche.demande.adresse }}</a>
            <template v-else>{{ fiche.demande.adresse }}</template>
            <span class="muted"> · {{ libelleDemande(fiche.demande.etat) }}</span>
          </dd>
        </template>
      </dl>
      <h3>Résumé</h3>
      <p class="resume" data-champ="resume">{{ fiche.resume ?? 'Résumé à rédiger par un expert.' }}</p>
      <p v-if="fiche.mentionIa" class="muted" data-mention="ia">{{ fiche.mentionIa }}</p>
      <ul class="liens">
        <li v-if="urlSure(fiche.texte.lienPublie)">
          <a :href="urlSure(fiche.texte.lienPublie) ?? undefined" rel="noopener noreferrer" target="_blank">
            Texte publié au Journal officiel
          </a>
        </li>
        <li v-if="urlSure(fiche.texte.lienConsolide)">
          <a :href="urlSure(fiche.texte.lienConsolide) ?? undefined" rel="noopener noreferrer" target="_blank">
            Version consolidée
          </a>
        </li>
      </ul>
      <p class="muted" data-mention="avis-juridique">{{ fiche.mentionAvisJuridique }}</p>
      <p class="muted" data-mention="source">{{ fiche.mentionSource }}</p>

      <ExpertiseFiche
        v-if="fiche.peutExpertiser"
        :fiche="fiche"
        :domaines="domaines"
        :erreur-domaines="erreurDomaines"
        :reessayer-domaines="reessayerDomaines"
        :signaler="(message) => (refus = message)"
        :remplacer="remplacer"
        :relire-fiche="relireFiche"
        :relire-espace="relireEspace"
      />

      <details v-if="fiche.historique.length > 0">
        <summary>Historique ({{ fiche.historique.length }})</summary>
        <ul data-liste="historique">
          <li v-for="(evenement, rang) in fiche.historique" :key="rang">
            {{ dateCourte(evenement.le) }} · {{ libelleEvenement(evenement)
            }}<template v-if="precisionEvenement(evenement)"> : {{ precisionEvenement(evenement) }}</template>
          </li>
        </ul>
      </details>
    </template>
  </section>
</template>

<style scoped>
h2 { overflow-wrap: anywhere; }
h3 { margin: 1rem 0 0.35rem; font-size: 1rem; }
.champs { display: grid; grid-template-columns: minmax(0, 12rem) minmax(0, 1fr); gap: 0.35rem 1rem; margin: 0; }
.champs dt { font-weight: 600; }
.champs dd { margin: 0; overflow-wrap: anywhere; }
.resume { white-space: pre-line; overflow-wrap: anywhere; }
.liens { display: flex; flex-wrap: wrap; gap: 0.35rem 1.25rem; list-style: none; margin: 0; padding: 0; }
summary { cursor: pointer; }
@media (max-width: 40rem) {
  .champs { grid-template-columns: minmax(0, 1fr); }
  .champs dd { margin-bottom: 0.5rem; }
}
</style>
