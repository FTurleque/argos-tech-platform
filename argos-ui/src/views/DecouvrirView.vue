<script setup lang="ts">
// « Découvrir » (SUJ-02 à SUJ-05, SUJ-07, ENT-02) : le catalogue des sujets en vignettes, avec un onglet par catégorie, la
// recherche et le filtre « Suivis » ; la famille des entités (`RechercheEntites.vue`) et celle du marché du travail
// (`SuiviMarche.vue`, EMP-03) s'ouvrent par un second et un troisième bouton. Vue de la couche contenu : elle lit l'API
// page par page, transpose chaque sujet vers le modèle de vignette (`contenu/sujets.ts`) et le transmet au sélecteur
// central des mises en page, qui reçoit aussi le bouton de suivi (une mise en page ne porte aucune commande). L'état de
// suivi, « inclus » compris, les indicateurs et le seuil du nombre de comptes sont ceux du serveur ; seule la dernière
// lecture lancée est retenue, et un suivi qui aboutit pendant une lecture reste affiché quand celle-ci arrive. Un élément
// qui porte le focus et disparaît le cède à un message ou au champ de recherche. Titres et descriptions viennent du catalogue : texte échappé, aucune image, les icônes sont celles
// de l'IHM.
import { computed, nextTick, onUnmounted, reactive, ref, type Ref } from 'vue'
import { ApiError } from '../api/client'
import { nombrePages } from '../api/pagination'
import {
  lireSujets,
  nePlusSuivreSujet,
  suivreSujet,
  TAILLE_PAGE_SUJETS,
  type EtatSuiviSujet,
  type PageSujets,
  type SujetVue,
} from '../api/sujets'
import { lirePreferences } from '../api/veille'
import BoutonSuivi from '../contenu/BoutonSuivi.vue'
import PaginationListe from '../contenu/PaginationListe.vue'
import RechercheEntites from './RechercheEntites.vue'
import SuiviMarche from './SuiviMarche.vue'
import { resoudreMiseEnPage, MISE_EN_PAGE_PAR_DEFAUT } from '../contenu/resolution'
import { syntheseListe } from '../contenu/synthese-liste'
import { CATEGORIE_PAR_DEFAUT, echecDeCatalogue, messageEchecSuivi, ONGLETS_SUJETS, vignetteSujet } from '../contenu/sujets'
import type { VignetteSujet } from '../mises-en-page/modele'
import ListeSujets from '../mises-en-page/ListeSujets.vue'
import { IDENTIFIANTS_MISES_EN_PAGE } from '../mises-en-page/registre'

type FamilleCatalogue = 'sujets' | 'entites' | 'marche'

const famille = ref<FamilleCatalogue>('sujets')
const categorie = ref(CATEGORIE_PAR_DEFAUT)
const texteSaisi = ref('')
const texteApplique = ref('')
const suivis = ref(false)
const lue = ref<PageSujets | null>(null)
const chargement = ref(false)
const erreur = ref('')
const echecSuivi = ref('')
const annonce = ref('')
const pageDemandee = ref(0)
const miseEnPage = ref(MISE_EN_PAGE_PAR_DEFAUT)
const occupes = reactive(new Set<string>())
const titre = ref<HTMLHeadingElement | null>(null)
const champRecherche = ref<HTMLInputElement | null>(null)
const alerteSuivi = ref<HTMLParagraphElement | null>(null)
const alerteErreur = ref<HTMLParagraphElement | null>(null)

/** Suivi changé depuis le départ de la lecture en cours : cette lecture a pu partir avant et ne pas en tenir compte. */
interface ChangementSuivi {
  readonly etatSuivi: EtatSuiviSujet
  /** Sujet renvoyé par le serveur après un suivi ; absent après la fin d'un suivi. */
  readonly recu?: SujetVue
}
const changements = new Map<string, ChangementSuivi>()
let lectureCourante: AbortController | null = null
let preferenceLue = false

const vignettes = computed(() => (lue.value?.items ?? []).map(vignetteSujet))
const pages = computed(() => nombrePages(lue.value?.total ?? 0, lue.value?.size ?? TAILLE_PAGE_SUJETS))
const filtresActifs = computed(() => texteApplique.value !== '' || suivis.value)
const synthese = computed(() => syntheseListe(lue.value?.total ?? 0, 'sujet', 'sujets'))
const aucunResultat = computed(() => lue.value !== null && !chargement.value && lue.value.total === 0)

function message(echec: unknown): string {
  return echec instanceof ApiError ? echec.message : 'Erreur inattendue.'
}

/** La mise en page vient de la préférence, lue une fois ; une préférence illisible laisse « classique » (AFF-04). */
async function lirePreferenceUneFois(signal: AbortSignal): Promise<void> {
  if (preferenceLue) return
  try {
    miseEnPage.value = resoudreMiseEnPage(await lirePreferences(signal), IDENTIFIANTS_MISES_EN_PAGE).identifiant
    preferenceLue = true
  } catch {
    // Préférence illisible : « classique » reste affichée ; une lecture abandonnée sera refaite par la suivante.
    preferenceLue = !signal.aborted
  }
}

/** Lit la page demandée ; une page vide au-delà de la dernière (liste réduite entre deux lectures) est remplacée par la dernière. */
async function lirePage(numero: number, signal: AbortSignal): Promise<PageSujets> {
  const criteres = { categorie: categorie.value, texte: texteApplique.value, suivis: suivis.value }
  const demandee = await lireSujets({ ...criteres, page: numero }, signal)
  if (demandee.items.length === 0 && demandee.page > 0 && demandee.total > 0) {
    return lireSujets({ ...criteres, page: nombrePages(demandee.total, demandee.size) - 1 }, signal)
  }
  return demandee
}

/** Sujet tel que le suivi qui vient d'aboutir le laisse ; sans réponse du serveur, le nombre de comptes n'est plus exact. */
function apresSuivi(sujet: SujetVue, changement: ChangementSuivi): SujetVue {
  if (changement.recu !== undefined) return { ...changement.recu, etatSuivi: changement.etatSuivi }
  return { ...sujet, etatSuivi: changement.etatSuivi, comptes: undefined }
}

function avecChangements(lecture: PageSujets): PageSujets {
  if (changements.size === 0) return lecture
  const items = lecture.items.map((sujet) => {
    const changement = changements.get(sujet.id)
    return changement === undefined ? sujet : apresSuivi(sujet, changement)
  })
  return { ...lecture, items }
}

/** Rend le focus à `cible` quand l'élément qui le portait a disparu de la page. */
async function redonnerFocusSiPerdu(cible: Ref<HTMLElement | null>): Promise<void> {
  await nextTick()
  const actif = document.activeElement
  if (actif !== null && actif !== document.body && actif.isConnected) return
  cible.value?.focus({ preventScroll: true })
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente ; `vider` retire la liste de l'ancien choix. */
async function charger(numero: number, vider = false): Promise<boolean> {
  lectureCourante?.abort()
  const controleur = new AbortController()
  lectureCourante = controleur
  changements.clear()
  pageDemandee.value = numero
  chargement.value = true
  erreur.value = ''
  if (vider) lue.value = null
  try {
    const [page] = await Promise.all([lirePage(numero, controleur.signal), lirePreferenceUneFois(controleur.signal)])
    if (controleur.signal.aborted) return false
    lue.value = avecChangements(page)
  } catch (echec) {
    if (controleur.signal.aborted) return false
    lue.value = null
    erreur.value = message(echec)
  }
  chargement.value = false
  return true
}

/** Le message d'un suivi précédent n'a plus lieu d'être dès que la page lue change. */
function effacerMessagesSuivi(): void {
  echecSuivi.value = ''
  annonce.value = ''
}

/** Un autre choix (onglet, recherche, filtre) relit la première page. */
function recharger(): void {
  effacerMessagesSuivi()
  void charger(0, true)
}

/** Passe d'une famille à l'autre : les sujets se relisent au retour, la lecture en cours est abandonnée au départ. */
function choisirFamille(choisie: FamilleCatalogue): void {
  if (choisie === famille.value) return
  famille.value = choisie
  if (choisie !== 'sujets') {
    lectureCourante?.abort()
    chargement.value = false
    effacerMessagesSuivi()
  } else {
    recharger()
  }
}

/** Une page d'entités ou de métiers change : le focus revient au titre de la vue. */
async function pageDeFamilleChangee(): Promise<void> {
  await nextTick()
  titre.value?.focus({ preventScroll: true })
  titre.value?.scrollIntoView({ block: 'start' })
}

function choisirOnglet(choisie: string): void {
  if (choisie === categorie.value) return
  categorie.value = choisie
  recharger()
}

function chercher(): void {
  texteApplique.value = texteSaisi.value.trim()
  recharger()
}

/** Le bouton d'effacement disparaît avec les filtres : le focus passe au champ de recherche. */
async function effacerFiltres(): Promise<void> {
  texteSaisi.value = ''
  texteApplique.value = ''
  suivis.value = false
  recharger()
  await redonnerFocusSiPerdu(champRecherche)
}

/** Le bouton « Réessayer » disparaît avec le message : le focus passe au titre, ou au nouveau message si la lecture échoue. */
async function reessayer(): Promise<void> {
  if (!(await charger(pageDemandee.value))) return
  await redonnerFocusSiPerdu(erreur.value === '' ? titre : alerteErreur)
}

/** Change de page : le focus revient au titre de la vue, au-dessus de la page lue. */
async function allerPage(numero: number): Promise<void> {
  effacerMessagesSuivi()
  if (!(await charger(numero))) return
  await nextTick()
  titre.value?.focus({ preventScroll: true })
  titre.value?.scrollIntoView({ block: 'start' })
}

const TOUCHES_ONGLETS = new Set(['ArrowLeft', 'ArrowRight', 'Home', 'End'])

/** Flèches, début et fin parcourent les onglets (modèle WAI-ARIA) : l'onglet atteint s'ouvre et prend le focus. */
async function parcourirOnglets(evenement: KeyboardEvent, rang: number): Promise<void> {
  if (!TOUCHES_ONGLETS.has(evenement.key)) return
  evenement.preventDefault()
  const dernier = ONGLETS_SUJETS.length - 1
  const cibles: Record<string, number> = {
    ArrowLeft: rang <= 0 ? dernier : rang - 1,
    ArrowRight: rang >= dernier ? 0 : rang + 1,
    Home: 0,
    End: dernier,
  }
  const cible = ONGLETS_SUJETS[cibles[evenement.key] as number]
  choisirOnglet(cible.categorie)
  await nextTick()
  document.getElementById(`onglet-${cible.categorie}`)?.focus()
}

/** Retient le suivi qui vient d'aboutir et l'applique à la page lue ; la vignette garde sa place et le focus du bouton. */
function enregistrerSuivi(identifiant: string, changement: ChangementSuivi): void {
  changements.set(identifiant, changement)
  if (lue.value !== null) lue.value = avecChangements(lue.value)
}

/** Suit ou ne suit plus un sujet (SUJ-03, SUJ-04), puis annonce le résultat ; un catalogue périmé est relu. */
async function changerSuivi(sujet: VignetteSujet, suivre: boolean): Promise<void> {
  if (occupes.has(sujet.identifiant)) return
  occupes.add(sujet.identifiant)
  echecSuivi.value = ''
  annonce.value = ''
  try {
    if (suivre) enregistrerSuivi(sujet.identifiant, { etatSuivi: 'SUIVI', recu: await suivreSujet(sujet.identifiant) })
    else {
      await nePlusSuivreSujet(sujet.identifiant)
      enregistrerSuivi(sujet.identifiant, { etatSuivi: 'NON_SUIVI' })
    }
    annonce.value = suivre ? `Vous suivez « ${sujet.libelle} ».` : `Vous ne suivez plus « ${sujet.libelle} ».`
  } catch (echec) {
    echecSuivi.value = messageEchecSuivi(echec, sujet.libelle)
    if (echecDeCatalogue(echec) && (await charger(pageDemandee.value))) await redonnerFocusSiPerdu(alerteSuivi)
  } finally {
    occupes.delete(sujet.identifiant)
  }
}

void charger(0)
onUnmounted(() => lectureCourante?.abort())
</script>

<template>
  <section class="card" aria-labelledby="titre-decouvrir">
    <h1 id="titre-decouvrir" ref="titre" tabindex="-1">Découvrir</h1>
    <p v-if="famille === 'sujets'" class="muted">
      Suivez un sujet pour recevoir ses avis, ses versions et ses actualités dans « Ma veille » et « Actualités ».
    </p>
    <p v-else-if="famille === 'entites'" class="muted">
      Suivez une personne, une œuvre, un univers ou un média du cinéma et des séries pour recevoir ses actualités, ses
      sorties et ses disponibilités dans « Actualités ».
    </p>
    <p v-else class="muted">
      Suivez un métier sur un territoire de France pour lire dans « Actualités », thème « Emploi », les indicateurs du
      marché du travail publiés par France Travail.
    </p>
    <fieldset class="familles">
      <legend class="sr-only">Famille du catalogue</legend>
      <button
        type="button"
        data-famille="sujets"
        :class="{ secondary: famille !== 'sujets' }"
        :aria-pressed="famille === 'sujets' ? 'true' : 'false'"
        @click="choisirFamille('sujets')"
      >
        Sujets
      </button>
      <button
        type="button"
        data-famille="entites"
        :class="{ secondary: famille !== 'entites' }"
        :aria-pressed="famille === 'entites' ? 'true' : 'false'"
        @click="choisirFamille('entites')"
      >
        Entités du cinéma et des séries
      </button>
      <button
        type="button"
        data-famille="marche"
        :class="{ secondary: famille !== 'marche' }"
        :aria-pressed="famille === 'marche' ? 'true' : 'false'"
        @click="choisirFamille('marche')"
      >
        Suivre le marché
      </button>
    </fieldset>
    <div v-if="famille === 'sujets'" class="onglets" role="tablist" aria-label="Catégories de sujets">
      <button
        v-for="(onglet, rang) in ONGLETS_SUJETS"
        :id="`onglet-${onglet.categorie}`"
        :key="onglet.categorie"
        type="button"
        role="tab"
        class="onglet"
        :class="{ secondary: onglet.categorie !== categorie }"
        :aria-selected="onglet.categorie === categorie ? 'true' : 'false'"
        aria-controls="panneau-sujets"
        :tabindex="onglet.categorie === categorie ? 0 : -1"
        @click="choisirOnglet(onglet.categorie)"
        @keydown="parcourirOnglets($event, rang)"
      >
        {{ onglet.libelle }}
      </button>
    </div>
  </section>
  <RechercheEntites v-if="famille === 'entites'" :mise-en-page="miseEnPage" @page-changee="pageDeFamilleChangee" />
  <SuiviMarche v-else-if="famille === 'marche'" :mise-en-page="miseEnPage" @page-changee="pageDeFamilleChangee" />
  <div v-else id="panneau-sujets" role="tabpanel" :aria-labelledby="`onglet-${categorie}`">
    <div class="card">
      <form class="recherche" role="search" @submit.prevent="chercher">
        <label for="recherche-sujets">Rechercher un sujet</label>
        <input id="recherche-sujets" ref="champRecherche" v-model="texteSaisi" type="search" maxlength="100" autocomplete="off" />
        <button type="submit">Rechercher</button>
        <span class="filtre">
          <input id="filtre-suivis" v-model="suivis" type="checkbox" data-filtre="suivis" @change="recharger" />
          <label for="filtre-suivis">Suivis</label>
        </span>
      </form>
      <output class="muted" data-champ="synthese">{{ synthese }}</output>
      <output v-if="chargement" class="muted" data-champ="chargement">Chargement des sujets…</output>
      <output class="muted" data-champ="annonce">{{ annonce }}</output>
      <p v-if="echecSuivi" ref="alerteSuivi" class="status status-down" role="alert" tabindex="-1">{{ echecSuivi }}</p>
      <p v-if="erreur" ref="alerteErreur" class="status status-down" role="alert" tabindex="-1">
        {{ erreur }}
        <button type="button" class="secondary" @click="reessayer">Réessayer</button>
      </p>
      <output class="vide" data-champ="vide">
        <template v-if="aucunResultat">
          Aucun sujet ne correspond.
          <button v-if="filtresActifs" type="button" class="secondary" @click="effacerFiltres">
            Effacer la recherche et les filtres
          </button>
        </template>
      </output>
    </div>
    <ListeSujets v-if="vignettes.length > 0" :identifiant="miseEnPage" :sujets="vignettes" :niveau-titre="2">
      <template #action="{ sujet }">
        <BoutonSuivi
          :sujet="sujet"
          :occupe="occupes.has(sujet.identifiant)"
          @suivre="changerSuivi(sujet, true)"
          @ne-plus-suivre="changerSuivi(sujet, false)"
        />
      </template>
    </ListeSujets>
    <PaginationListe
      v-if="lue"
      :page="lue.page"
      :pages="pages"
      libelle="Pagination des sujets"
      champ="position-sujets"
      :chargement="chargement"
      @page="allerPage"
    />
  </div>
</template>

<style scoped>
/* Groupe de boutons sans cadre : le fieldset perd la bordure, la marge et le retrait par défaut du navigateur. */
.familles {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin: 0.75rem 0;
  border: 0;
  padding: 0;
  min-inline-size: 0;
}
.onglets {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin: 0.75rem 0;
}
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
.filtre {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
}
</style>
