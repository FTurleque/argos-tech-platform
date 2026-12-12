<script setup lang="ts">
// « Ma veille » (PRF-02, PRF-22, AFF-01, AFF-02) : veille de l'utilisateur restituée par le serveur pour le profil
// affiché et les abonnements PERSONAL qui lui sont rattachés, sans doublon et sous ses droits, affichée dans la mise en
// page de sa préférence. Elle se relit quand le profil affiché change, sans garder la veille du précédent ; sans profil
// affiché connu, elle est l'union des profils actifs. Vue de la couche contenu : elle lit l'API, transpose la réponse vers
// le modèle commun (`contenu/veille-affichee.ts`, conversion de forme seulement) et la transmet au sélecteur
// central des mises en page. Elle ne filtre, ne dédoublonne ni ne retire aucun élément ni aucune mention
// (arc42 §5.1). La veille est lue page par page (PRF-09) : la vue affiche le total, la position et les boutons
// de page ; la mise en page reçoit les éléments de la page affichée ; seule la dernière lecture lancée est
// retenue. L'en-tête montre les profils actifs et le nombre d'éléments (PRF-18) ; les abonnements ne sont lus que
// pour nommer l'origine des éléments, leur gestion est dans AbonnementsView.
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { ApiError } from '../api/client'
import {
  choisirContenu,
  choisirPresentation,
  lireAbonnements,
  lireCatalogueProfils,
  lireVeille,
  type Abonnement,
  type ContenuVeille,
  type PreferencesEffectives,
  type PresentationVeille,
  type ProfilCatalogue,
  type VeilleProfils,
} from '../api/veille'
import PaginationListe from '../contenu/PaginationListe.vue'
import { etatProfilAffiche, lireProfils, profilDemande } from '../contenu/profil-affiche'
import { resoudreMiseEnPage } from '../contenu/resolution'
import { positionVeille, veilleAffichee } from '../contenu/veille-affichee'
import { libelleProfil, messageErreurVeille } from '../contenu/veille-profils'
import MiseEnPage from '../mises-en-page/MiseEnPage.vue'
import { IDENTIFIANTS_MISES_EN_PAGE } from '../mises-en-page/registre'

const veille = ref<VeilleProfils | null>(null)
const catalogue = ref<ProfilCatalogue[]>([])
const abonnements = ref<Abonnement[]>([])
const preferences = ref<PreferencesEffectives | null>(null)
const composeeLe = ref<string | null>(null)
const chargement = ref(false)
const erreur = ref('')

const miseEnPage = computed(() => resoudreMiseEnPage(preferences.value, IDENTIFIANTS_MISES_EN_PAGE))
const affichee = computed(() =>
  veille.value ? veilleAffichee(veille.value, catalogue.value, abonnements.value, composeeLe.value, contenuLu.value) : null,
)
const position = computed(() => (veille.value ? positionVeille(veille.value) : null))
const changementDePage = ref(false)
const presentation = computed<PresentationVeille>(() => preferences.value?.presentation ?? 'DATE')
const choixDePresentation = ref(false)
/** Bouton coché : la présentation enregistrée, ou celle qu'on vient de choisir tant que le serveur n'a pas répondu. */
const presentationCochee = ref<PresentationVeille>('DATE')
watch(presentation, (enregistree) => (presentationCochee.value = enregistree), { immediate: true })
const contenu = computed<ContenuVeille>(() => preferences.value?.contenu ?? 'FAITS')
const choixDeContenu = ref(false)
/** Un seul enregistrement de préférence à la fois : deux réponses croisées ne recouvrent pas la plus récente. */
const choixEnCours = computed(() => choixDePresentation.value || choixDeContenu.value)
/** Contenu de la page lue : l'avis « résumé non disponible » suit la page affichée, pas la préférence en cours d'envoi. */
const contenuLu = ref<ContenuVeille>('FAITS')
/** Bouton coché : le contenu enregistré, ou celui qu'on vient de choisir tant que le serveur n'a pas répondu. */
const contenuCoche = ref<ContenuVeille>('FAITS')
watch(contenu, (enregistre) => (contenuCoche.value = enregistre), { immediate: true })
const profilsActifs = computed(() =>
  (veille.value?.profilsActifs ?? []).map((profil) => libelleProfil(profil, catalogue.value)).join(', '),
)

/** Profil affiché, nommé quand plusieurs sont actifs : lui seul fournit alors les éléments. */
const nomProfilAffiche = computed(() =>
  etatProfilAffiche.affiche !== null && etatProfilAffiche.actifs.length > 1
    ? libelleProfil(etatProfilAffiche.affiche, catalogue.value)
    : null,
)

/** Profil de la dernière lecture lancée. */
let profilLu: string | undefined
/** Vrai tant qu'une lecture attend le profil affiché : elle prendra celui qui arrive, sans être relancée. */
let attendProfil = true
let chargementCourant: AbortController | null = null
let lectureCourante: AbortController | null = null

/** Annule le chargement complet et la lecture de page en cours : seule la lecture suivante sera retenue. */
function annulerLectures(): void {
  chargementCourant?.abort()
  lectureCourante?.abort()
}

/** Lit une page pour le profil affiché. */
function lireVeilleDuProfil(numero: number, signal: AbortSignal): Promise<VeilleProfils> {
  attendProfil = false
  profilLu = profilDemande()
  return lireVeille(numero, signal, profilLu)
}

/** Première page : elle attend les préférences quand elles seules disent le profil affiché. */
async function lirePremierePage(preferencesLues: Promise<unknown>, signal: AbortSignal): Promise<VeilleProfils> {
  if (etatProfilAffiche.affiche === null) await preferencesLues.catch(() => undefined)
  return lireVeilleDuProfil(0, signal)
}

async function charger(): Promise<void> {
  annulerLectures()
  const controleur = new AbortController()
  chargementCourant = controleur
  attendProfil = etatProfilAffiche.affiche === null
  chargement.value = true
  erreur.value = ''
  // Le catalogue et les abonnements ne servent qu'à nommer profils et origines, les préférences qu'à choisir le profil et
  // la mise en page : leur échec n'empêche pas d'afficher la veille (identifiants lisibles, union des profils actifs,
  // mise en page « classique » par défaut, AFF-04).
  const lecturePreferences = lireProfils(controleur.signal)
  const [resultatVeille, resultatCatalogue, resultatAbonnements, resultatPreferences] = await Promise.allSettled([
    lirePremierePage(lecturePreferences, controleur.signal),
    lireCatalogueProfils(controleur.signal),
    lireAbonnements(controleur.signal),
    lecturePreferences,
  ])
  if (controleur.signal.aborted) return
  chargement.value = false
  catalogue.value = resultatCatalogue.status === 'fulfilled' ? resultatCatalogue.value : []
  abonnements.value = resultatAbonnements.status === 'fulfilled' ? resultatAbonnements.value : []
  preferences.value = resultatPreferences.status === 'fulfilled' ? resultatPreferences.value : null
  if (resultatVeille.status === 'fulfilled') {
    veille.value = resultatVeille.value
    contenuLu.value = contenu.value
    composeeLe.value = new Date().toISOString()
  } else {
    veille.value = null
    const echec = resultatVeille.reason
    erreur.value =
      echec instanceof ApiError ? messageErreurVeille('veille', echec.status, echec.message) : 'Erreur inattendue.'
  }
}

/**
 * Lit la page demandée de « Ma veille » ; une page devenue vide au-delà de la dernière (veille réduite entre deux
 * lectures) est remplacée par la dernière page. Un échec laisse le contenu affiché et le signale. Rend faux quand
 * la lecture est abandonnée : ni la page ni l'alerte n'en résultent.
 */
async function lirePage(numero: number): Promise<boolean> {
  annulerLectures()
  const controleur = new AbortController()
  lectureCourante = controleur
  try {
    let lue = await lireVeilleDuProfil(numero, controleur.signal)
    if (lue.items.length === 0 && lue.page > 0 && lue.total > 0) {
      lue = await lireVeilleDuProfil(positionVeille(lue).pages - 1, controleur.signal)
    }
    if (controleur.signal.aborted) return false
    veille.value = lue
    contenuLu.value = contenu.value
    composeeLe.value = new Date().toISOString()
    erreur.value = ''
  } catch (echec) {
    if (controleur.signal.aborted) return false
    erreur.value =
      echec instanceof ApiError ? messageErreurVeille('veille', echec.status, echec.message) : 'Erreur inattendue.'
  }
  return true
}

/** Relit depuis la première page, par un chargement complet si celui en cours n'a pas abouti. */
async function relire(): Promise<void> {
  if (chargement.value) await charger()
  else await lirePage(0)
}

const titreVeille = ref<HTMLHeadingElement | null>(null)

/** Place l'affichage et le focus sur le titre de « Ma veille », au-dessus de la page lue et de l'alerte d'échec. */
function revenirEnTete(): void {
  titreVeille.value?.focus({ preventScroll: true })
  titreVeille.value?.scrollIntoView({ block: 'start' })
}

/** Passe à une autre page ; sans effet pendant un chargement (les bornes sont gardées par PaginationListe). */
async function allerPage(numero: number): Promise<void> {
  if (changementDePage.value || chargement.value) return
  changementDePage.value = true
  try {
    if (await lirePage(numero)) revenirEnTete()
  } finally {
    changementDePage.value = false
  }
}

/**
 * Enregistre la présentation choisie (PRF-14-S3), puis relit la veille depuis sa première page : le serveur applique
 * la préférence à toute lecture sans paramètre. Un refus laisse la présentation affichée et le signale.
 */
async function changerPresentation(choisie: PresentationVeille): Promise<void> {
  if (choixEnCours.value || choisie === presentation.value) return
  choixDePresentation.value = true
  try {
    preferences.value = await choisirPresentation(choisie)
    erreur.value = ''
    await relire()
  } catch (error_) {
    presentationCochee.value = presentation.value
    erreur.value =
      error_ instanceof ApiError ? messageErreurVeille('presentation', error_.status, error_.message) : 'Erreur inattendue.'
  } finally {
    choixDePresentation.value = false
  }
}

/**
 * Enregistre le contenu choisi (IAG-06-S4), puis relit la veille depuis sa première page : le serveur n'ajoute un résumé
 * qu'avec « faits et résumé » et le demande alors en arrière-plan, sans attendre le modèle. Un refus laisse le contenu
 * affiché et le signale.
 */
async function changerContenu(choisi: ContenuVeille): Promise<void> {
  if (choixEnCours.value || choisi === contenu.value) return
  choixDeContenu.value = true
  try {
    preferences.value = await choisirContenu(choisi)
    erreur.value = ''
    await relire()
  } catch (error_) {
    contenuCoche.value = contenu.value
    erreur.value =
      error_ instanceof ApiError ? messageErreurVeille('contenu', error_.status, error_.message) : 'Erreur inattendue.'
  } finally {
    choixDeContenu.value = false
  }
}

// Le focus reste sur la liste de la barre, qui annonce le profil choisi.
watch(
  () => etatProfilAffiche.affiche,
  (affiche) => {
    if (attendProfil || affiche === null || affiche === profilLu) return
    veille.value = null
    void charger()
  },
)
onMounted(charger)
onUnmounted(annulerLectures)
</script>

<template>
  <section class="card entete" aria-labelledby="titre-veille">
    <h1 id="titre-veille" ref="titreVeille" class="sr-only" tabindex="-1">Ma veille</h1>
    <p v-if="veille" class="muted">
      Profils actifs : {{ profilsActifs }}<template v-if="nomProfilAffiche">. Profil affiché : {{ nomProfilAffiche }}</template>
    </p>
    <p v-if="veille && position && veille.total > 0" class="muted" data-champ="synthese-veille">{{ position.synthese }}</p>
    <fieldset v-if="preferences" class="presentation" data-champ="presentation-veille" :disabled="choixEnCours">
      <legend>Présentation de votre veille</legend>
      <label>
        <input
          type="radio"
          name="presentation-veille"
          v-model="presentationCochee"
          value="DATE"
          @change="changerPresentation('DATE')"
        />
        Par date
      </label>
      <label>
        <input
          type="radio"
          name="presentation-veille"
          v-model="presentationCochee"
          value="PRIORITE"
          @change="changerPresentation('PRIORITE')"
        />
        Par priorité
      </label>
    </fieldset>
    <fieldset
      v-if="preferences && preferences.contenu !== undefined"
      class="presentation"
      data-champ="contenu-veille"
      :disabled="choixEnCours"
    >
      <legend>Contenu de votre veille</legend>
      <label>
        <input
          type="radio"
          name="contenu-veille"
          v-model="contenuCoche"
          value="FAITS"
          @change="changerContenu('FAITS')"
        />
        Faits seuls
      </label>
      <label>
        <input
          type="radio"
          name="contenu-veille"
          v-model="contenuCoche"
          value="FAITS_ET_RESUME"
          @change="changerContenu('FAITS_ET_RESUME')"
        />
        Faits et résumé produit par l’IA
      </label>
    </fieldset>
    <p v-if="miseEnPage.message" class="status status-down" role="status">{{ miseEnPage.message }}</p>
    <p v-if="chargement" class="muted" role="status">Chargement de votre veille…</p>
    <p v-if="erreur" class="status status-down" role="alert">
      {{ erreur }}
      <button type="button" class="secondary" @click="charger">Réessayer</button>
    </p>
    <output v-if="veille && veille.total === 0" class="vide">
      <template v-if="nomProfilAffiche">
        Aucun élément dans votre veille pour le profil « {{ nomProfilAffiche }} ». Il ne range encore aucun élément de vos
        espaces, et aucun abonnement personnel rattaché à ce profil n’en retient.
      </template>
      <template v-else>
        Aucun élément dans votre veille pour l’instant. Vos profils actifs ne rangent encore aucun élément de vos
        espaces, et aucun abonnement personnel n’en retient.
      </template>
    </output>
  </section>

  <MiseEnPage
    v-if="affichee && affichee.elements.length > 0"
    :identifiant="miseEnPage.identifiant"
    :veille="affichee"
    :niveau-titre="2"
  />

  <PaginationListe
    v-if="position"
    class="card"
    :page="position.page"
    :pages="position.pages"
    libelle="Pagination de ma veille"
    champ="position-veille"
    :position="position.libelle"
    annonce
    :chargement="changementDePage"
    @page="allerPage"
  />

</template>

<style scoped>
h1 { scroll-margin-top: 1rem; }
.entete p { margin: 0; }
.entete p + p { margin-top: 0.35rem; }
/* Le titre, réservé aux aides techniques, reçoit le focus après un changement de page : l'en-tête le montre. */
.entete:has(h1:focus-visible) { outline: 2px solid var(--focus); outline-offset: 2px; }
.presentation { display: flex; flex-wrap: wrap; gap: 0.25rem 1rem; margin: 0.5rem 0 0; padding: 0; border: 0; }
.presentation legend { padding: 0; margin-bottom: 0.25rem; }
.presentation label { display: inline-flex; align-items: center; gap: 0.35rem; }
.vide {
  display: block;
  padding: 0.75rem 1rem;
  border: 1px dashed var(--border);
  border-radius: 8px;
}
</style>
