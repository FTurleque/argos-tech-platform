<script setup lang="ts">
// Liste des profils actifs, à gauche de la barre (PRF-22) : elle choisit le profil affiché dans « Ma veille » et
// « Actualités ». Absente quand un seul profil est actif. Montée avec la session ouverte, elle relit les préférences à
// chaque changement de page : un suivi peut activer un profil (SUJ-03), un autre client du compte peut changer le choix.
// Une lecture en échec laisse la liste telle quelle ; un choix refusé revient au profil affiché et le dit.
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError } from '../api/client'
import { lireCatalogueProfils, type ProfilCatalogue } from '../api/veille'
import ListeProfils from './ListeProfils.vue'
import { afficherProfil, etatProfilAffiche, lireProfils, oublierProfils } from './profil-affiche'
import { libelleProfil, profilsOrdonnes } from './veille-profils'

const route = useRoute()
const catalogue = ref<ProfilCatalogue[]>([])
const annonce = ref('')
const erreur = ref('')
let lectureCourante: AbortController | null = null

const proposes = computed(() => profilsOrdonnes(etatProfilAffiche.actifs, catalogue.value))

async function lireCatalogue(signal: AbortSignal): Promise<void> {
  if (catalogue.value.length === 0) catalogue.value = await lireCatalogueProfils(signal)
}

async function relire(): Promise<void> {
  lectureCourante?.abort()
  const controleur = new AbortController()
  lectureCourante = controleur
  await Promise.allSettled([lireProfils(controleur.signal), lireCatalogue(controleur.signal)])
}

async function enregistrer(choisi: string): Promise<void> {
  erreur.value = ''
  annonce.value = ''
  try {
    await afficherProfil(choisi)
    annonce.value = `Profil affiché : ${libelleProfil(choisi, catalogue.value)}.`
  } catch (error_) {
    erreur.value = `Profil affiché inchangé. ${error_ instanceof ApiError ? error_.message : 'Erreur inattendue.'}`
  }
}

watch(
  () => route.path,
  () => {
    erreur.value = ''
    void relire()
  },
)
onMounted(relire)
onUnmounted(() => {
  lectureCourante?.abort()
  oublierProfils()
})
</script>

<template>
  <div class="profil-affiche">
    <ListeProfils
      v-if="etatProfilAffiche.affiche !== null && proposes.length > 1"
      data-champ="profil-affiche"
      precision="affiché"
      libelle-masque
      :valeur="etatProfilAffiche.affiche"
      :profils="proposes"
      :catalogue="catalogue"
      :enregistrer="enregistrer"
    />
    <!-- Toujours en place : les aides techniques annoncent ce qui change dans la zone. -->
    <output class="sr-only" data-annonce-profil>{{ annonce }}</output>
    <p v-if="erreur" role="alert">{{ erreur }}</p>
  </div>
</template>

<style scoped>
.profil-affiche { display: flex; flex-wrap: wrap; align-items: center; gap: 0.25rem 0.75rem; min-width: 0; }
.profil-affiche :deep(select) {
  color: var(--sur-barre); background: var(--barre); border: 1px solid var(--sur-barre); border-radius: 6px; padding: 0.15rem 0.35rem;
}
.profil-affiche :deep(select:focus-visible) { outline: 2px solid var(--sur-barre); outline-offset: 2px; }
p { margin: 0; }
</style>
