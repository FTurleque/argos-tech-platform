<script setup lang="ts">
// Fiches réglementaires d'un espace (REG-13) : le serveur ne rend que les fiches validées, et à un expert celles de ses
// domaines avant leur validation. Le filtre par état n'est proposé qu'à un expert désigné, seul à voir d'autres états.
// L'annonce des fiches restantes s'affiche sur le signalement du serveur (REG-22).
import { computed, onMounted, ref, watch } from 'vue'
import {
  fetchFiches,
  type DomaineMetier,
  type EtatValidation,
  type FicheAnalyse,
} from '../../api/reglementaire'
import { lectureDeVue } from '../../contenu/lecture-vue'
import { estExpert, libelleSuivi, LIBELLES_VALIDATION } from '../../contenu/reglementaire'
import { dateLisible } from '../../contenu/veille-profils'
import { etatSession } from '../../session/session'

const ETATS = Object.keys(LIBELLES_VALIDATION) as EtatValidation[]

const props = defineProps<{ espaceId: string; domaines: readonly DomaineMetier[] | null }>()
// Filtres tenus par l'appelant : ils restent au retour d'une fiche.
const etat = defineModel<EtatValidation | ''>('etat', { required: true })
const domaine = defineModel<string>('domaine', { required: true })

const fiches = ref<FicheAnalyse[] | null>(null)
const restantes = ref(false)
const titre = ref<HTMLElement | null>(null)

const expert = computed(() => estExpert(props.domaines ?? [], etatSession.compte?.id))
/** Ce dont la liste dépend dans les domaines : leurs noms et l'expertise de la personne sur chacun. */
const visibilite = computed(() =>
  props.domaines === null
    ? null
    : JSON.stringify(props.domaines.map((propose) => [propose.code, propose.libelle, estExpert([propose], etatSession.compte?.id)])),
)

const { erreur, enCours, charger, reessayer } = lectureDeVue(
  () => fetchFiches(props.espaceId, { etat: etat.value, domaine: domaine.value }),
  (lues) => {
    fiches.value = lues.fiches
    restantes.value = lues.restantes
  },
)

watch([etat, domaine], () => void charger())
/** Lève un filtre dont le choix n'est plus proposé ; vrai si l'un d'eux l'a été. */
function leverFiltresRetires(): boolean {
  const etatRetire = etat.value !== '' && !expert.value
  const domaineRetire = domaine.value !== '' && !props.domaines?.some(({ code }) => code === domaine.value)
  if (etatRetire) etat.value = ''
  if (domaineRetire) domaine.value = ''
  return etatRetire || domaineRetire
}

// Un domaine renommé ou supprimé change les rattachements affichés, une désignation les fiches visibles : la liste est
// relue, par le filtre levé ou directement. La première lecture des domaines ne change rien à la liste.
watch(visibilite, (_, precedente) => {
  if (!leverFiltresRetires() && precedente !== null) void charger()
})
onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-fiches" :aria-busy="enCours">
    <h2 id="titre-fiches" ref="titre" tabindex="-1">Fiches réglementaires</h2>
    <p class="muted">
      Textes du Journal officiel rattachés aux domaines de l’espace. Une fiche paraît pour tous quand un expert l’a validée.
    </p>
    <div v-if="domaines && domaines.length > 0" class="saisie" data-filtres="fiches">
      <template v-if="expert">
        <label for="filtre-etat">État</label>
        <select id="filtre-etat" v-model="etat">
          <option value="">Tous</option>
          <option v-for="propose in ETATS" :key="propose" :value="propose">{{ LIBELLES_VALIDATION[propose] }}</option>
        </select>
      </template>
      <label for="filtre-domaine">Domaine</label>
      <select id="filtre-domaine" v-model="domaine">
        <option value="">Tous</option>
        <option v-for="propose in domaines" :key="propose.code" :value="propose.code">{{ propose.libelle }}</option>
      </select>
    </div>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="fiches">
      {{ erreur }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!fiches" class="muted">Chargement des fiches…</output>
    <p v-if="fiches && fiches.length === 0" class="muted" data-aucune-fiche>Aucune fiche à afficher.</p>
    <ul v-else-if="fiches" class="lignes" data-liste="fiches">
      <li v-for="fiche in fiches" :key="fiche.id" class="ligne" :data-fiche="fiche.id">
        <span class="nom">
          <RouterLink :to="{ path: `/espaces/${espaceId}`, query: { partie: 'reglementaire', fiche: fiche.id } }">
            {{ fiche.texte.titre }}
          </RouterLink>
          <span class="muted">
            · publié le {{ dateLisible(fiche.texte.datePublication) }} ·
            {{ fiche.domaines.map((rattache) => rattache.libelle).join(', ') || 'sans domaine' }}
          </span>
        </span>
        <span data-champ="etat">
          {{ LIBELLES_VALIDATION[fiche.etatValidation]
          }}<template v-if="fiche.etatValidation === 'VALIDEE'"> · {{ libelleSuivi(fiche.etatSuivi) }}</template>
        </span>
      </li>
    </ul>
    <p v-if="fiches && restantes" class="muted" data-limite>
      Les {{ fiches.length }} fiches les plus récentes sont affichées ; un filtre montre les plus anciennes.
    </p>
  </section>
</template>

<style scoped src="./listes.css"></style>
