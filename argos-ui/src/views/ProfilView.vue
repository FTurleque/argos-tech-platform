<script setup lang="ts">
// Page « Profils » (PRF-19) : choix des profils actifs, puis les sections du profil artiste quand ce profil est actif
// ou quand l'adresse désigne une opportunité (lien d'un rappel). Hors de ces deux cas, aucune donnée du profil
// artiste n'est demandée à l'API. Le serveur décide seul des droits et des refus.
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import BlocArtiste from './profil/BlocArtiste.vue'
import ChoixProfils from './profil/ChoixProfils.vue'

const PROFIL_ARTISTE = 'artiste'

const route = useRoute()
/** Profils actifs lus sur le serveur : `undefined` avant la réponse, `null` quand elle manque. */
const profilsActifs = ref<readonly string[] | null | undefined>(undefined)

const artisteActif = computed(() => profilsActifs.value?.includes(PROFIL_ARTISTE) === true)
const opportuniteDemandee = computed(() => typeof route.params.id === 'string')
const blocArtisteVisible = computed(() => profilsActifs.value !== undefined && (artisteActif.value || opportuniteDemandee.value))
</script>

<template>
  <ChoixProfils @lus="profilsActifs = $event" />
  <!-- La clé fait relire le bloc quand l'activation change pendant qu'une opportunité est affichée. -->
  <BlocArtiste v-if="blocArtisteVisible" :key="artisteActif ? 'actif' : 'inactif'" :profils-actifs="profilsActifs ?? []" />
</template>
