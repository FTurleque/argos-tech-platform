<script setup lang="ts">
// Veille réglementaire d'un espace (REG-12, REG-13) : fiches, calendrier, domaines et rappels ; ou une seule fiche, que
// `?fiche=` désigne pour que son adresse se partage. Les domaines, lus ici, servent au filtre, à l'expertise et aux réglages.
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  fetchDomaines,
  fetchRappelsReglementaires,
  modifierRappelsReglementaires,
  type DomaineMetier,
  type EtatValidation,
} from '../../api/reglementaire'
import { lectureDeVue } from '../../contenu/lecture-vue'
import CalendrierReglementaire from './CalendrierReglementaire.vue'
import DomainesReglementaires from './DomainesReglementaires.vue'
import FicheReglementaire from './FicheReglementaire.vue'
import FichesReglementaires from './FichesReglementaires.vue'
import RappelsJours from './RappelsJours.vue'

const props = defineProps<{
  espaceId: string
  administrateur: boolean
  /** Relit l'espace et le rôle de la personne, même si cette partie a quitté la page entre-temps. */
  relireEspace: () => Promise<void>
}>()

const route = useRoute()
const ficheId = computed(() => (typeof route.query.fiche === 'string' ? route.query.fiche : ''))
const domaines = ref<DomaineMetier[] | null>(null)
const filtreEtat = ref<EtatValidation | ''>('')
const filtreDomaine = ref('')

const {
  erreur: erreurDomaines,
  charger: chargerDomaines,
  reessayer: reessayerDomaines,
} = lectureDeVue(
  () => fetchDomaines(props.espaceId),
  (lus) => (domaines.value = lus),
)

// De la liste à une fiche, et retour, le lien suivi quitte la page : le titre affiché reçoit le focus.
watch(ficheId, (ouverte) => document.getElementById(ouverte ? 'titre-fiche' : 'titre-fiches')?.focus(), { flush: 'post' })

onMounted(chargerDomaines)
</script>

<template>
  <FicheReglementaire
    v-if="ficheId"
    :key="ficheId"
    :espace-id="espaceId"
    :fiche-id="ficheId"
    :domaines="domaines"
    :erreur-domaines="erreurDomaines"
    :reessayer-domaines="reessayerDomaines"
    :relire-espace="relireEspace"
  />
  <template v-else>
    <FichesReglementaires
      v-model:etat="filtreEtat"
      v-model:domaine="filtreDomaine"
      :espace-id="espaceId"
      :domaines="domaines"
    />
    <CalendrierReglementaire :espace-id="espaceId" />
    <DomainesReglementaires
      :espace-id="espaceId"
      :administrateur="administrateur"
      :domaines="domaines"
      :erreur-lecture="erreurDomaines"
      :relire="chargerDomaines"
      :reessayer="reessayerDomaines"
      :relire-espace="relireEspace"
    />
    <RappelsJours
      titre="Rappels réglementaires"
      libelle-saisie="Jours avant l’entrée en vigueur"
      :administrateur="administrateur"
      :lire="() => fetchRappelsReglementaires(espaceId)"
      :modifier="(jours) => modifierRappelsReglementaires(espaceId, jours)"
      :relire-espace="relireEspace"
    >
      Les experts d’un texte et les membres dont le profil « Expert métier » est actif reçoivent un rappel ce nombre de jours
      avant son entrée en vigueur ; 0 désigne le jour même.
    </RappelsJours>
  </template>
</template>
