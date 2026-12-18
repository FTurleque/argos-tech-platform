<script setup lang="ts">
// Recherche dans la veille de l'utilisateur et vues enregistrées (RCH-01 à RCH-04), dans le portail
// web comme dans le client desktop. Un même champ cherche aussi les sujets du catalogue (RCH-08) : la section
// « Sujets à suivre », lue en parallèle avec sa propre erreur, précède la section « Éléments de veille ». L'IHM ne fait
// que saisir, appeler l'API et afficher : la validation, les droits et la sémantique des filtres restent dans
// argos-server (arc42 §5.1). La vue tient l'état qui relie les sections (critères, résultats, vue rappelée) ; chaque
// section du dossier `recherche/` affiche une partie de l'écran.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { lireVue, rechercher, resultatsVue, type ResultatsRecherche, type VueEnregistree } from '../api/recherche'
import {
  TAILLE_PAGE,
  annonceResultats,
  criteresDuFormulaire,
  estUuid,
  formulaireDesCriteres,
  formulaireVide,
  projetsConnus,
  type CriteresRecherche,
  type FormulaireRecherche,
  type ProjetVise,
} from '../api/recherche-criteres'
import { estAnnule, texteErreur } from './recherche/erreurs'
import SectionCriteres from './recherche/SectionCriteres.vue'
import SectionResultats from './recherche/SectionResultats.vue'
import SectionSujets from './recherche/SectionSujets.vue'
import SectionVues from './recherche/SectionVues.vue'
import { useSujetsTrouves } from './recherche/sujets-trouves'

type Source = { nature: 'recherche'; criteres: CriteresRecherche } | { nature: 'vue'; id: string }

const route = useRoute()
const router = useRouter()
const idVue = computed(() => (typeof route.params.id === 'string' ? route.params.id : null))

const formulaire = ref<FormulaireRecherche>(formulaireVide())
const projets = ref<ProjetVise[]>([])

const resultats = ref<ResultatsRecherche | null>(null)
const source = ref<Source | null>(null)
const chargement = ref(false)
const erreur = ref('')
const annonce = ref('')
const sectionResultats = ref<InstanceType<typeof SectionResultats> | null>(null)
const vueCourante = ref<VueEnregistree | null>(null)
const sujets = useSujetsTrouves()

/**
 * Chargement en cours : un nouveau chargement (recherche, page, vue rappelée) annule le précédent,
 * dont la réponse tardive ne peut plus écraser l'écran.
 */
let chargementCourant: AbortController | null = null

function nouveauChargement(): AbortSignal {
  chargementCourant?.abort()
  chargementCourant = new AbortController()
  return chargementCourant.signal
}

async function afficher(
  nouvelle: Source,
  page: number,
  deplacerFocus: boolean,
  signal: AbortSignal = nouveauChargement(),
): Promise<void> {
  chargement.value = true
  erreur.value = ''
  annonce.value = 'Recherche en cours…'
  try {
    const reponse =
      nouvelle.nature === 'vue'
        ? await resultatsVue(nouvelle.id, page, TAILLE_PAGE, signal)
        : await rechercher(nouvelle.criteres, page, TAILLE_PAGE, signal)
    if (signal.aborted) return
    resultats.value = reponse
    source.value = nouvelle
    projets.value = projetsConnus(projets.value, reponse.elements.flatMap((element) => element.projets))
    annonce.value = annonceResultats(reponse.total, reponse.page, reponse.taille, reponse.totalPlafonne)
  } catch (echec) {
    if (signal.aborted || estAnnule(echec)) return
    resultats.value = null
    erreur.value = texteErreur(nouvelle.nature === 'vue' ? 'vue' : 'recherche', echec)
    annonce.value = ''
  } finally {
    if (!signal.aborted) chargement.value = false
  }
  if (signal.aborted) return
  if (deplacerFocus) {
    await nextTick()
    sectionResultats.value?.focaliserTitre()
  }
}

async function soumettre(): Promise<void> {
  const criteres = criteresDuFormulaire(formulaire.value)
  void sujets.chercher(formulaire.value.texte)
  if (idVue.value) {
    // Une recherche modifiée n'est plus la vue rappelée.
    await router.push('/recherche')
  }
  await afficher({ nature: 'recherche', criteres }, 0, true)
}

function changerPage(page: number): void {
  if (source.value) void afficher(source.value, page, true)
}

/** Vide les résultats affichés (vue supprimée, vue introuvable) et abandonne tout chargement. */
function viderResultats(): void {
  chargementCourant?.abort()
  chargementCourant = null
  chargement.value = false
  resultats.value = null
  source.value = null
  annonce.value = ''
}

/** Une vue supprimée ne laisse pas ses résultats à l'écran. */
function vueSupprimee(id: string): void {
  const affichee = idVue.value === id || (source.value?.nature === 'vue' && source.value.id === id)
  if (affichee) viderResultats()
}

async function rappeler(id: string): Promise<void> {
  vueCourante.value = null
  if (!estUuid(id)) {
    viderResultats()
    erreur.value = 'Vue introuvable.'
    return
  }
  const signal = nouveauChargement()
  try {
    const vue = await lireVue(id, signal)
    if (signal.aborted) return
    vueCourante.value = vue
    formulaire.value = formulaireDesCriteres(vue.criteres)
    void sujets.chercher(formulaire.value.texte)
  } catch (echec) {
    if (signal.aborted || estAnnule(echec)) return
    resultats.value = null
    erreur.value = texteErreur('vue', echec)
    return
  }
  await afficher({ nature: 'vue', id }, 0, false, signal)
}

watch(
  idVue,
  (id) => {
    if (id) void rappeler(id)
    else vueCourante.value = null
  },
  { immediate: true },
)

// La vue quittée n'affiche plus rien : le chargement en cours est abandonné, et les résultats ne sont pas demandés.
onBeforeUnmount(() => {
  chargementCourant?.abort()
  sujets.abandonner()
})
</script>

<template>
  <SectionCriteres
    v-model="formulaire"
    :projets="projets"
    :chargement="chargement"
    :nom-vue-rappelee="vueCourante?.nom ?? null"
    :annonce="annonce"
    @soumettre="soumettre"
  />
  <SectionSujets
    :sujets-trouves="sujets.sujetsTrouves.value"
    :chargement="sujets.chargement.value"
    :erreur="sujets.erreur.value"
    :annonce="sujets.annonce.value"
    :occupes="sujets.occupes"
    @suivre="sujets.changerSuivi($event, true)"
    @ne-plus-suivre="sujets.changerSuivi($event, false)"
  />
  <SectionResultats ref="sectionResultats" :resultats="resultats" :chargement="chargement" :erreur="erreur" @page="changerPage" />
  <SectionVues :formulaire="formulaire" :id-vue="idVue" @supprimee="vueSupprimee" />
</template>
