<script setup lang="ts">
// Recherche d'entités de « Gérer l’actualité » (ENT-02, ENT-03, ENT-10, ENT-11, ENT-21) : texte et type, résultats en vignettes avec
// leur type et leur indice de désambiguïsation, invitation à préciser une recherche dont plus de 200 fiches locales correspondent,
// suivi d'un clic aux options par défaut, panneau d'options (types, territoire, fonctions), mentions de TMDB et de JustWatch, avec
// le logo de TMDB. Vue de la couche contenu : elle lit l'API page par page, transpose chaque entité
// vers le modèle de vignette (`contenu/entites.ts`) et le transmet au sélecteur central des mises en page, qui reçoit aussi
// les boutons et le panneau (une mise en page ne porte aucune commande). Nom, indice et alias viennent de sources externes :
// texte échappé, aucune image. Le contrat n'offre aucune route pour modifier les options d'un suivi : les changer supprime le
// suivi puis le recrée, et rétablit l'ancien si le nouveau est refusé. Seule la dernière lecture lancée est retenue.
import { computed, nextTick, onUnmounted, reactive, ref } from 'vue'
import {
  lireEntite,
  nePlusSuivreEntite,
  rechercherEntites,
  suivreEntite,
  TAILLE_PAGE_ENTITES,
  type DemandeSuivi,
  type EntiteDetail,
  type EntiteVue,
  type OptionsChoisies,
  type PageEntites,
} from '../api/entites'
import { texteRecherchable, TEXTE_MIN_ENTITES } from '../api/entites-criteres'
import { nombrePages } from '../api/pagination'
import BoutonSuivi from '../contenu/BoutonSuivi.vue'
import LogoTmdb from '../contenu/LogoTmdb.vue'
import {
  demandeSuivi,
  echecEntiteDePeremption,
  libelleType,
  MENTIONS_SOURCE,
  mentionListeLocaleIncomplete,
  mentionRechercheExterne,
  messageEchecEntite,
  TYPES_ENTITE,
  SuiviPerdu,
  vignetteEntite,
} from '../contenu/entites'
import PaginationListe from '../contenu/PaginationListe.vue'
import PanneauOptionsEntite from '../contenu/PanneauOptionsEntite.vue'
import { syntheseListe } from '../contenu/synthese-liste'
import type { VignetteEntite } from '../mises-en-page/modele'
import ListeEntites from '../mises-en-page/ListeEntites.vue'

const props = defineProps<{ miseEnPage: string }>()
const emit = defineEmits<{ pageChangee: [] }>()

const texteSaisi = ref('')
const texteApplique = ref('')
const type = ref('')
const lue = ref<PageEntites | null>(null)
const chargement = ref(false)
const erreur = ref('')
const erreurSaisie = ref('')
const echecSuivi = ref('')
const annonce = ref('')
const pageDemandee = ref(0)
const occupes = reactive(new Set<string>())
const racine = ref<HTMLElement | null>(null)
const champRecherche = ref<HTMLInputElement | null>(null)
const alerteSuivi = ref<HTMLParagraphElement | null>(null)

const panneauOuvert = ref<string | null>(null)
const detailOuvert = ref<EntiteDetail | null>(null)
const optionsEnChargement = ref(false)
const optionsErreur = ref('')

/** Suivi changé depuis le départ de la lecture en cours : cette lecture a pu partir avant et ne pas en tenir compte. */
interface ChangementSuivi {
  readonly etatSuivi: EntiteVue['etatSuivi']
  readonly comptes?: number
}
const changements = new Map<string, ChangementSuivi>()
let lectureCourante: AbortController | null = null
let lectureOptions: AbortController | null = null
/** Vrai quand le dernier échec de suivi vient d'une liste périmée : le message garde sa place et le focus. */
let echecDePeremption = false

const entites = computed(() => (lue.value?.items ?? []).map(vignetteEntite))
const pages = computed(() => nombrePages(lue.value?.total ?? 0, lue.value?.size ?? TAILLE_PAGE_ENTITES))
const synthese = computed(() => syntheseListe(lue.value?.total ?? 0, 'entité', 'entités'))
const aucunResultat = computed(() => lue.value !== null && !chargement.value && lue.value.total === 0)
const externeIndisponible = computed(() => mentionRechercheExterne(lue.value?.items ?? []))
const localesIncompletes = computed(() => mentionListeLocaleIncomplete(lue.value?.items ?? []))

function identifiantPanneau(identifiant: string): string {
  return `options-${identifiant.replaceAll(/[^\w-]/g, '-')}`
}

function avecChangements(lecture: PageEntites): PageEntites {
  if (changements.size === 0) return lecture
  const items = lecture.items.map((entite) => {
    const changement = changements.get(entite.id)
    return changement === undefined ? entite : { ...entite, etatSuivi: changement.etatSuivi, comptes: changement.comptes }
  })
  return { ...lecture, items }
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente. */
async function charger(numero: number): Promise<boolean> {
  lectureCourante?.abort()
  const controleur = new AbortController()
  lectureCourante = controleur
  changements.clear()
  pageDemandee.value = numero
  chargement.value = true
  erreur.value = ''
  try {
    const criteres = { texte: texteApplique.value, type: type.value, page: numero }
    const lecture = await rechercherEntites(criteres, controleur.signal)
    if (controleur.signal.aborted) return false
    lue.value = avecChangements(lecture)
  } catch (echec) {
    if (controleur.signal.aborted) return false
    lue.value = null
    erreur.value = messageEchecEntite(echec, 'La recherche')
  }
  chargement.value = false
  return true
}

function fermerPanneau(): void {
  lectureOptions?.abort()
  panneauOuvert.value = null
  detailOuvert.value = null
  optionsErreur.value = ''
  optionsEnChargement.value = false
}

/** Une autre recherche (texte, type) remplace la liste : le panneau ouvert sur l'ancienne n'a plus lieu d'être. */
function rechercher(): void {
  fermerPanneau()
  echecSuivi.value = ''
  annonce.value = ''
  void charger(0)
}

function chercher(): void {
  const texte = texteSaisi.value.trim()
  if (!texteRecherchable(texte)) {
    erreurSaisie.value = `Saisissez au moins ${TEXTE_MIN_ENTITES} caractères.`
    return
  }
  erreurSaisie.value = ''
  texteApplique.value = texte
  rechercher()
}

function changerType(): void {
  if (texteRecherchable(texteApplique.value)) rechercher()
}

async function reessayer(): Promise<void> {
  if (!(await charger(pageDemandee.value))) return
  await nextTick()
  champRecherche.value?.focus({ preventScroll: true })
}

async function allerPage(numero: number): Promise<void> {
  fermerPanneau()
  echecSuivi.value = ''
  annonce.value = ''
  if (await charger(numero)) emit('pageChangee')
}

/** Retient le suivi qui vient d'aboutir et l'applique à la page lue ; la vignette garde sa place. */
function enregistrerSuivi(identifiant: string, changement: ChangementSuivi): void {
  changements.set(identifiant, changement)
  if (lue.value !== null) lue.value = avecChangements(lue.value)
}

/** Message d'un échec de suivi ; une entité disparue relit la recherche et le message prend le focus. */
async function traiterEchec(echec: unknown, nom: string): Promise<void> {
  echecSuivi.value = messageEchecEntite(echec, nom)
  echecDePeremption = echecEntiteDePeremption(echec)
  if (echecDePeremption && (await charger(pageDemandee.value))) {
    await nextTick()
    alerteSuivi.value?.focus({ preventScroll: true })
  }
}

/** Exécute `action` pendant que l'entité est marquée occupée, puis annonce son issue ou dit son échec. */
async function enOccupant(entite: VignetteEntite, action: () => Promise<string>): Promise<boolean> {
  if (occupes.has(entite.identifiant)) return false
  occupes.add(entite.identifiant)
  echecSuivi.value = ''
  annonce.value = ''
  try {
    annonce.value = await action()
    return true
  } catch (echec) {
    await traiterEchec(echec, entite.libelle)
    return false
  } finally {
    occupes.delete(entite.identifiant)
  }
}

/** Suit ou ne suit plus l'entité aux options par défaut (ENT-03-S1, S2). */
async function changerSuivi(entite: VignetteEntite, suivre: boolean): Promise<void> {
  await enOccupant(entite, async () => {
    if (suivre) {
      const suivi = await suivreEntite(entite.identifiant, {})
      enregistrerSuivi(entite.identifiant, { etatSuivi: 'SUIVI', comptes: suivi.comptes })
      return `Vous suivez « ${entite.libelle} ».`
    }
    await nePlusSuivreEntite(entite.identifiant)
    enregistrerSuivi(entite.identifiant, { etatSuivi: 'NON_SUIVI' })
    return `Vous ne suivez plus « ${entite.libelle} ».`
  })
}

/** Rend le focus au bouton « Options » d'une vignette. */
async function focaliserOptions(identifiant: string): Promise<void> {
  await nextTick()
  const vignette = [...(racine.value?.querySelectorAll<HTMLElement>('[data-entite]') ?? [])].find(
    (element) => element.dataset.entite === identifiant,
  )
  vignette?.querySelector<HTMLElement>('[data-action-options]')?.focus({ preventScroll: true })
}

async function fermerOptions(identifiant: string): Promise<void> {
  fermerPanneau()
  await focaliserOptions(identifiant)
}

/** Ouvre ou referme le panneau d'une vignette ; l'ouverture lit au serveur les options de son type et celles choisies. */
async function basculerOptions(entite: VignetteEntite): Promise<void> {
  if (panneauOuvert.value === entite.identifiant) {
    await fermerOptions(entite.identifiant)
    return
  }
  fermerPanneau()
  panneauOuvert.value = entite.identifiant
  optionsEnChargement.value = true
  const controleur = new AbortController()
  lectureOptions = controleur
  try {
    const detailLu = await lireEntite(entite.identifiant, controleur.signal)
    if (!controleur.signal.aborted) detailOuvert.value = detailLu
  } catch (echec) {
    if (!controleur.signal.aborted) optionsErreur.value = messageEchecEntite(echec, entite.libelle)
  }
  if (!controleur.signal.aborted) optionsEnChargement.value = false
}

/** Demande qui rétablit les options choisies d'un suivi. */
function demandeDepuis(choisies: OptionsChoisies | undefined): DemandeSuivi {
  if (choisies === undefined) return {}
  return { evenements: choisies.evenements, territoire: choisies.territoire, fonctions: choisies.fonctions, formats: choisies.formats }
}

/** Remplace le suivi par un suivi aux nouvelles options ; si celui-ci est refusé, l'ancien est rétabli puis le refus remonte, et si le rétablissement échoue aussi le suivi perdu est dit. */
async function remplacerSuivi(identifiant: string, demande: DemandeSuivi, precedentes: OptionsChoisies | undefined): Promise<void> {
  await nePlusSuivreEntite(identifiant)
  try {
    await suivreEntite(identifiant, demande)
  } catch (refus) {
    try {
      await suivreEntite(identifiant, demandeDepuis(precedentes))
    } catch (retablissement) {
      throw new SuiviPerdu(refus, retablissement)
    }
    throw refus
  }
}

/** Suit l'entité avec les options choisies, ou remplace celles du suivi existant (ENT-03). */
async function enregistrerOptions(entite: VignetteEntite, selection: Required<OptionsChoisies>): Promise<void> {
  const detail = detailOuvert.value
  if (detail === null) return
  const demande = demandeSuivi(selection, detail.options)
  const suivi = detail.etatSuivi === 'SUIVI'
  const abouti = await enOccupant(entite, async () => {
    if (suivi) await remplacerSuivi(entite.identifiant, demande, detail.optionsChoisies)
    else await suivreEntite(entite.identifiant, demande)
    enregistrerSuivi(entite.identifiant, { etatSuivi: 'SUIVI' })
    return suivi ? `Options de « ${entite.libelle} » enregistrées.` : `Vous suivez « ${entite.libelle} ».`
  })
  if (abouti) {
    await fermerOptions(entite.identifiant)
    return
  }
  if (!echecDePeremption && echecSuivi.value !== '') {
    optionsErreur.value = echecSuivi.value
    echecSuivi.value = ''
  }
  if (suivi) await charger(pageDemandee.value)
}

onUnmounted(() => {
  lectureCourante?.abort()
  lectureOptions?.abort()
})
</script>

<template>
  <div ref="racine" id="panneau-entites">
    <div class="card">
      <form class="recherche" role="search" data-famille="entites" @submit.prevent="chercher">
        <label for="recherche-entites">Rechercher une entité</label>
        <input
          id="recherche-entites"
          ref="champRecherche"
          v-model="texteSaisi"
          type="search"
          maxlength="100"
          autocomplete="off"
          aria-describedby="aide-entites"
        />
        <label for="type-entite">Type</label>
        <select id="type-entite" v-model="type" @change="changerType">
          <option value="">Tous les types</option>
          <option v-for="valeur in TYPES_ENTITE" :key="valeur" :value="valeur">{{ libelleType(valeur) }}</option>
        </select>
        <button type="submit">Rechercher</button>
      </form>
      <p id="aide-entites" class="muted">
        Une personne, un film, une collection, une série, une société, une plateforme, un univers ou un média du cinéma
        et des séries, un artiste ou un label de la musique : deux caractères au moins.
      </p>
      <p v-if="erreurSaisie" class="status status-down" role="alert" data-champ="erreur-saisie">{{ erreurSaisie }}</p>
      <output class="muted" data-champ="synthese-entites">{{ synthese }}</output>
      <output v-if="chargement" class="muted" data-champ="chargement-entites">Recherche en cours…</output>
      <output class="muted" data-champ="externe-indisponible">{{ externeIndisponible }}</output>
      <output class="muted" data-champ="locales-incompletes">{{ localesIncompletes }}</output>
      <output class="muted" data-champ="annonce-entites">{{ annonce }}</output>
      <p v-if="echecSuivi" ref="alerteSuivi" class="status status-down" role="alert" tabindex="-1">{{ echecSuivi }}</p>
      <p v-if="erreur" class="status status-down" role="alert" tabindex="-1">
        {{ erreur }}
        <button type="button" class="secondary" @click="reessayer">Réessayer</button>
      </p>
      <output class="vide" data-champ="vide-entites">
        <template v-if="aucunResultat">Aucune entité ne correspond.</template>
      </output>
      <p class="muted" data-champ="mentions-source"><LogoTmdb /> {{ MENTIONS_SOURCE }}</p>
    </div>
    <ListeEntites v-if="entites.length > 0" :identifiant="props.miseEnPage" :entites="entites" :niveau-titre="2">
      <template #action="{ entite }">
        <div class="gestes">
          <BoutonSuivi
            :sujet="entite"
            :occupe="occupes.has(entite.identifiant)"
            @suivre="changerSuivi(entite, true)"
            @ne-plus-suivre="changerSuivi(entite, false)"
          />
          <button
            type="button"
            class="bouton-suivi"
            data-etat="SUIVI"
            data-action-options
            :aria-expanded="panneauOuvert === entite.identifiant ? 'true' : 'false'"
            :aria-controls="panneauOuvert === entite.identifiant ? identifiantPanneau(entite.identifiant) : undefined"
            @click="basculerOptions(entite)"
          >
            Options <span class="sr-only">{{ entite.libelle }}</span>
          </button>
        </div>
      </template>
      <template #options="{ entite }">
        <PanneauOptionsEntite
          v-if="panneauOuvert === entite.identifiant"
          :nom="entite.libelle"
          :identifiant="identifiantPanneau(entite.identifiant)"
          :detail="detailOuvert"
          :chargement="optionsEnChargement"
          :erreur="optionsErreur"
          :occupe="occupes.has(entite.identifiant)"
          @valider="enregistrerOptions(entite, $event)"
          @fermer="fermerOptions(entite.identifiant)"
        />
      </template>
    </ListeEntites>
    <PaginationListe
      v-if="lue"
      :page="lue.page"
      :pages="pages"
      libelle="Pagination des entités"
      champ="position-entites"
      :chargement="chargement"
      @page="allerPage"
    />
  </div>
</template>

<style scoped>
.recherche {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem 0.75rem;
}
.recherche input[type='search'] {
  flex: 1 1 14rem;
  min-width: 0;
  padding: 0.4rem 0.6rem;
}
.gestes {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
}
</style>
