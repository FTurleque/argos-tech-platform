<script setup lang="ts">
// « Suivre le marché » de « Découvrir » (EMP-03, EMP-07) : l'utilisateur cherche un métier par intitulé ou appellation, choisit
// un territoire de France dans une liste fixe, suit ou ne suit plus le baromètre de ce métier sur ce territoire d'un clic, et
// retrouve la liste de ses baromètres suivis. Le nombre de personnes qui suivent un baromètre n'est écrit que s'il est restitué
// par le serveur, à partir de 5. Vue de la couche contenu : elle lit l'API (`api/marche.ts`), transpose métiers et baromètres
// vers le modèle de vignette (`contenu/marche.ts`) et le transmet au sélecteur central des mises en page, qui reçoit aussi le
// bouton de suivi (une mise en page ne porte aucune commande). Métiers et territoires viennent de référentiels externes :
// texte échappé, aucune image. Aucun code de métier ni territoire n'est écrit dans un journal du client. Seule la dernière
// lecture lancée est retenue ; un élément qui porte le focus et disparaît le cède à un titre.
import { computed, nextTick, onUnmounted, reactive, ref, watch, type Ref } from 'vue'
import {
  lireBarometresSuivis,
  lireTerritoires,
  nePlusSuivreBarometre,
  rechercherMetiers,
  suivreBarometre,
  TAILLE_PAGE_METIERS,
  type BarometreVue,
  type PageMetiers,
  type TerritoireVue,
} from '../api/marche'
import { texteRecherchable, TEXTE_MAX_METIERS, TEXTE_MIN_METIERS } from '../api/marche-criteres'
import { nombrePages } from '../api/pagination'
import BoutonSuivi from '../contenu/BoutonSuivi.vue'
import {
  groupesTerritoires,
  identifiantBarometre,
  MENTION_SOURCE_EMPLOI,
  messageEchecMarche,
  vignetteBarometre,
  vignetteMetier,
} from '../contenu/marche'
import PaginationListe from '../contenu/PaginationListe.vue'
import ListeBarometres from '../mises-en-page/ListeBarometres.vue'
import type { VignetteBarometre } from '../mises-en-page/modele'

/** Identifiant du message d'erreur de saisie, que le champ de recherche désigne par `aria-describedby`. */
const IDENTIFIANT_ERREUR_SAISIE = 'erreur-saisie-metiers'
const RESULTATS_MASQUES = 'Les résultats ne s’affichent pas :'

const props = defineProps<{ miseEnPage: string }>()
const emit = defineEmits<{ pageChangee: [] }>()

const territoires = ref<readonly TerritoireVue[]>([])
const territoireChoisi = ref('')
const chargementTerritoires = ref(false)
const erreurTerritoires = ref('')

const suivis = ref<readonly BarometreVue[]>([])
const suivisLus = ref(false)
const chargementSuivis = ref(false)
const erreurSuivis = ref('')

const texteSaisi = ref('')
const texteApplique = ref('')
const lue = ref<PageMetiers | null>(null)
const chargement = ref(false)
const erreur = ref('')
const erreurSaisie = ref('')
const pageDemandee = ref(0)

const echecSuivi = ref('')
const annonce = ref('')
const occupes = reactive(new Set<string>())

const champRecherche = ref<HTMLInputElement | null>(null)
const champTerritoire = ref<HTMLSelectElement | null>(null)
const titreSuivis = ref<HTMLHeadingElement | null>(null)
const alerteTerritoires = ref<HTMLParagraphElement | null>(null)
const alerteLectureSuivis = ref<HTMLParagraphElement | null>(null)

let lectureTerritoires: AbortController | null = null
let lectureSuivis: AbortController | null = null
let lectureMetiers: AbortController | null = null

function identifiantDe(barometre: BarometreVue): string {
  return identifiantBarometre(barometre.codeRome, barometre.territoire)
}

const groupes = computed(() => groupesTerritoires(territoires.value))
const territoireActif = computed(() => territoires.value.find((territoire) => territoire.code === territoireChoisi.value))
const suivisParIdentifiant = computed(() => new Map(suivis.value.map((barometre) => [identifiantDe(barometre), barometre])))
const vignettesSuivies = computed(() => suivis.value.map(vignetteBarometre))
/** Les métiers trouvés ne deviennent des baromètres qu'une fois le territoire connu et la liste des suivis lue. */
const vignettesTrouvees = computed(() => {
  const territoire = territoireActif.value
  if (territoire === undefined || !suivisLus.value) return []
  return (lue.value?.items ?? []).map((metier) => vignetteMetier(metier, territoire, suivisParIdentifiant.value))
})
const pages = computed(() => nombrePages(lue.value?.total ?? 0, lue.value?.size ?? TAILLE_PAGE_METIERS))
const syntheseMetiers = computed(() => {
  const total = lue.value?.total ?? 0
  return total === 0 ? '' : `${total.toLocaleString('fr-FR')} ${total > 1 ? 'métiers' : 'métier'}`
})
const syntheseSuivis = computed(() => {
  const total = suivis.value.length
  return total === 0 ? '' : `${total.toLocaleString('fr-FR')} ${total > 1 ? 'baromètres suivis' : 'baromètre suivi'}`
})
const aucunResultat = computed(() => lue.value !== null && !chargement.value && lue.value.total === 0)
const aucunSuivi = computed(() => suivisLus.value && suivis.value.length === 0)
/**
 * Les métiers trouvés ne s'affichent qu'avec le territoire et la liste des suivis : quand l'une de ces lectures a échoué, la
 * section dit pourquoi aucun résultat n'apparaît, le message d'échec et « Réessayer » étant plus haut dans la page.
 */
const raisonResultatsMasques = computed(() => {
  const territoiresEnEchec = erreurTerritoires.value !== ''
  const suivisEnEchec = erreurSuivis.value !== ''
  if (territoiresEnEchec && suivisEnEchec) {
    return `${RESULTATS_MASQUES} ni la liste des territoires ni vos baromètres suivis n’ont pu être lus.`
  }
  if (territoiresEnEchec) return `${RESULTATS_MASQUES} la liste des territoires n’a pas pu être lue.`
  return suivisEnEchec ? `${RESULTATS_MASQUES} vos baromètres suivis n’ont pas pu être lus.` : ''
})

/** Rend le focus à `cible` quand l'élément qui le portait a disparu de la page. */
async function redonnerFocusSiPerdu(cible: Ref<HTMLElement | null>): Promise<void> {
  await nextTick()
  const actif = document.activeElement
  if (actif !== null && actif !== document.body && actif.isConnected) return
  cible.value?.focus({ preventScroll: true })
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente. */
async function chargerTerritoires(): Promise<boolean> {
  lectureTerritoires?.abort()
  const controleur = new AbortController()
  lectureTerritoires = controleur
  chargementTerritoires.value = true
  erreurTerritoires.value = ''
  try {
    const lus = await lireTerritoires(controleur.signal)
    if (controleur.signal.aborted) return false
    territoires.value = lus
    if (territoireActif.value === undefined) {
      territoireChoisi.value = (lus.find((territoire) => territoire.type === 'FRANCE') ?? lus[0])?.code ?? ''
    }
  } catch (echec) {
    if (controleur.signal.aborted) return false
    erreurTerritoires.value = messageEchecMarche(echec)
  }
  chargementTerritoires.value = false
  return true
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente. */
async function chargerSuivis(): Promise<boolean> {
  lectureSuivis?.abort()
  const controleur = new AbortController()
  lectureSuivis = controleur
  chargementSuivis.value = true
  erreurSuivis.value = ''
  try {
    const lus = await lireBarometresSuivis(controleur.signal)
    if (controleur.signal.aborted) return false
    suivis.value = lus
    suivisLus.value = true
  } catch (echec) {
    if (controleur.signal.aborted) return false
    erreurSuivis.value = messageEchecMarche(echec)
  }
  chargementSuivis.value = false
  return true
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente. */
async function charger(numero: number): Promise<boolean> {
  lectureMetiers?.abort()
  const controleur = new AbortController()
  lectureMetiers = controleur
  pageDemandee.value = numero
  chargement.value = true
  erreur.value = ''
  try {
    const lecture = await rechercherMetiers({ texte: texteApplique.value, page: numero }, controleur.signal)
    if (controleur.signal.aborted) return false
    lue.value = lecture
  } catch (echec) {
    if (controleur.signal.aborted) return false
    lue.value = null
    erreur.value = messageEchecMarche(echec)
  }
  chargement.value = false
  return true
}

function chercher(): void {
  const texte = texteSaisi.value.trim()
  if (!texteRecherchable(texte)) {
    erreurSaisie.value =
      texte.length < TEXTE_MIN_METIERS
        ? `Saisissez au moins ${TEXTE_MIN_METIERS} caractères.`
        : `Saisissez ${TEXTE_MAX_METIERS} caractères au plus.`
    champRecherche.value?.focus({ preventScroll: true })
    return
  }
  erreurSaisie.value = ''
  texteApplique.value = texte
  echecSuivi.value = ''
  annonce.value = ''
  void charger(0)
}

/** Le bouton « Réessayer » disparaît avec le message : le focus passe au champ de recherche, ou au nouveau message. */
async function reessayer(): Promise<void> {
  if (!(await charger(pageDemandee.value))) return
  await nextTick()
  champRecherche.value?.focus({ preventScroll: true })
}

async function reessayerTerritoires(): Promise<void> {
  if (!(await chargerTerritoires())) return
  await redonnerFocusSiPerdu(erreurTerritoires.value === '' ? champTerritoire : alerteTerritoires)
}

async function reessayerSuivis(): Promise<void> {
  if (!(await chargerSuivis())) return
  await redonnerFocusSiPerdu(erreurSuivis.value === '' ? titreSuivis : alerteLectureSuivis)
}

async function allerPage(numero: number): Promise<void> {
  echecSuivi.value = ''
  annonce.value = ''
  if (await charger(numero)) emit('pageChangee')
}

/** Baromètre que le serveur vient de confirmer : il remplace le sien dans la liste, ou s'y ajoute en dernier. */
function enregistrerSuivi(recu: BarometreVue): void {
  const identifiant = identifiantDe(recu)
  const concerne = (barometre: BarometreVue): boolean => identifiantDe(barometre) === identifiant
  if (suivis.value.some(concerne)) suivis.value = suivis.value.map((barometre) => (concerne(barometre) ? recu : barometre))
  else suivis.value = [...suivis.value, recu]
}

function retirerSuivi(identifiant: string): void {
  suivis.value = suivis.value.filter((barometre) => identifiantDe(barometre) !== identifiant)
}

/** Suit ou ne suit plus un baromètre (EMP-03), puis annonce le résultat ; une vignette retirée de « Mes baromètres » cède le focus. */
async function changerSuivi(vignette: VignetteBarometre, suivre: boolean): Promise<void> {
  if (occupes.has(vignette.identifiant)) return
  occupes.add(vignette.identifiant)
  echecSuivi.value = ''
  annonce.value = ''
  try {
    if (suivre) {
      enregistrerSuivi(await suivreBarometre({ codeRome: vignette.codeRome, territoire: vignette.codeTerritoire }))
    } else {
      await nePlusSuivreBarometre(vignette.identifiant)
      retirerSuivi(vignette.identifiant)
    }
    annonce.value = suivre ? `Vous suivez « ${vignette.nom} ».` : `Vous ne suivez plus « ${vignette.nom} ».`
    await redonnerFocusSiPerdu(titreSuivis)
  } catch (echec) {
    echecSuivi.value = messageEchecMarche(echec)
  } finally {
    occupes.delete(vignette.identifiant)
  }
}

/**
 * Un autre territoire change le baromètre de chaque métier trouvé : l'annonce du dernier suivi ne vaut plus, elle cède la
 * place au territoire des résultats affichés, ou à rien quand aucun résultat n'est affiché.
 */
watch(territoireChoisi, () => {
  const libelle = territoireActif.value?.libelle
  annonce.value = lue.value !== null && libelle !== undefined ? `Résultats pour ${libelle}.` : ''
})

void chargerTerritoires()
void chargerSuivis()
onUnmounted(() => {
  lectureTerritoires?.abort()
  lectureSuivis?.abort()
  lectureMetiers?.abort()
})
</script>

<template>
  <div id="panneau-marche">
    <div class="card">
      <p class="muted" data-champ="mentions-source">{{ MENTION_SOURCE_EMPLOI }}</p>
      <form class="recherche" role="search" data-famille="marche" @submit.prevent="chercher">
        <label for="recherche-metiers">Rechercher un métier</label>
        <input
          id="recherche-metiers"
          ref="champRecherche"
          v-model="texteSaisi"
          type="search"
          :maxlength="TEXTE_MAX_METIERS"
          autocomplete="off"
          :aria-invalid="erreurSaisie ? 'true' : undefined"
          :aria-describedby="erreurSaisie ? `aide-metiers ${IDENTIFIANT_ERREUR_SAISIE}` : 'aide-metiers'"
        />
        <label for="territoire-marche">Territoire</label>
        <select id="territoire-marche" ref="champTerritoire" v-model="territoireChoisi" :disabled="territoires.length === 0">
          <option v-if="territoires.length === 0" value="">Territoires indisponibles</option>
          <optgroup v-for="groupe in groupes" :key="groupe.libelle" :label="groupe.libelle">
            <option v-for="territoire in groupe.territoires" :key="territoire.code" :value="territoire.code">
              {{ territoire.libelle }}
            </option>
          </optgroup>
        </select>
        <button type="submit">Rechercher</button>
      </form>
      <p id="aide-metiers" class="muted">
        Un intitulé ou une appellation de métier : {{ TEXTE_MIN_METIERS }} caractères au moins. Choisissez ensuite le territoire :
        la France entière, une région ou un département. Votre suivi reste personnel.
      </p>
      <p v-if="erreurSaisie" :id="IDENTIFIANT_ERREUR_SAISIE" class="status status-down" role="alert" data-champ="erreur-saisie">
        {{ erreurSaisie }}
      </p>
      <output class="muted" data-champ="synthese-metiers">{{ syntheseMetiers }}</output>
      <output v-if="chargement" class="muted" data-champ="chargement-metiers">Recherche en cours…</output>
      <output v-if="chargementTerritoires" class="muted" data-champ="chargement-territoires">Chargement des territoires…</output>
      <output v-if="chargementSuivis" class="muted" data-champ="chargement-suivis">Chargement de vos baromètres…</output>
      <output class="muted" data-champ="annonce-marche">{{ annonce }}</output>
      <p v-if="echecSuivi" class="status status-down" role="alert" data-champ="echec-suivi">{{ echecSuivi }}</p>
      <p v-if="erreurTerritoires" ref="alerteTerritoires" class="status status-down" role="alert" tabindex="-1">
        {{ erreurTerritoires }}
        <button type="button" class="secondary" @click="reessayerTerritoires">Réessayer</button>
      </p>
      <p v-if="erreurSuivis" ref="alerteLectureSuivis" class="status status-down" role="alert" tabindex="-1">
        {{ erreurSuivis }}
        <button type="button" class="secondary" @click="reessayerSuivis">Réessayer</button>
      </p>
      <p v-if="erreur" class="status status-down" role="alert" tabindex="-1">
        {{ erreur }}
        <button type="button" class="secondary" @click="reessayer">Réessayer</button>
      </p>
      <output class="vide" data-champ="vide-metiers">
        <template v-if="aucunResultat">Aucun métier ne correspond.</template>
      </output>
    </div>
    <section v-if="lue" class="zone" data-zone="resultats" aria-labelledby="titre-metiers-trouves">
      <h2 id="titre-metiers-trouves">Métiers trouvés</h2>
      <p v-if="raisonResultatsMasques" class="muted" data-champ="resultats-indisponibles">{{ raisonResultatsMasques }}</p>
      <ListeBarometres
        v-if="vignettesTrouvees.length > 0"
        :identifiant="props.miseEnPage"
        :barometres="vignettesTrouvees"
        :niveau-titre="3"
      >
        <template #action="{ barometre }">
          <BoutonSuivi
            :sujet="barometre"
            :nom="barometre.nom"
            :occupe="occupes.has(barometre.identifiant)"
            @suivre="changerSuivi(barometre, true)"
            @ne-plus-suivre="changerSuivi(barometre, false)"
          />
        </template>
      </ListeBarometres>
      <PaginationListe
        :page="lue.page"
        :pages="pages"
        libelle="Pagination des métiers"
        champ="position-metiers"
        :chargement="chargement"
        @page="allerPage"
      />
    </section>
    <section class="zone" data-zone="suivis" aria-labelledby="titre-barometres-suivis">
      <h2 id="titre-barometres-suivis" ref="titreSuivis" tabindex="-1">Mes baromètres</h2>
      <output class="muted" data-champ="synthese-suivis">{{ syntheseSuivis }}</output>
      <output class="vide" data-champ="vide-suivis">
        <template v-if="aucunSuivi">Vous ne suivez aucun baromètre.</template>
      </output>
      <ListeBarometres
        v-if="vignettesSuivies.length > 0"
        :identifiant="props.miseEnPage"
        :barometres="vignettesSuivies"
        :niveau-titre="3"
      >
        <template #action="{ barometre }">
          <BoutonSuivi
            :sujet="barometre"
            :nom="barometre.nom"
            :occupe="occupes.has(barometre.identifiant)"
            @suivre="changerSuivi(barometre, true)"
            @ne-plus-suivre="changerSuivi(barometre, false)"
          />
        </template>
      </ListeBarometres>
    </section>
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
.zone {
  margin-top: 1rem;
}
.zone h2 {
  margin: 0 0 0.5rem;
}
</style>
