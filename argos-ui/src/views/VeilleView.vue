<script setup lang="ts">
// « Ma veille » (PRF-02, décision Q-3, AFF-01, AFF-02) : veille de l'utilisateur restituée par le serveur
// comme l'union sans doublon de ses profils actifs et de ses abonnements PERSONAL, sous ses droits, affichée
// dans la mise en page de sa préférence. Vue de la couche contenu : elle lit l'API, transpose la réponse vers
// le modèle commun (`contenu/veille-affichee.ts`, conversion de forme seulement) et la transmet au sélecteur
// central des mises en page. Elle ne filtre, ne dédoublonne ni ne retire aucun élément ni aucune mention
// (arc42 §5.1). La veille est lue page par page (PRF-09) : la vue affiche le total, la position et les boutons
// de page ; la mise en page reçoit les éléments de la page affichée ; seule la dernière lecture lancée est
// retenue. Elle liste aussi les abonnements de l'utilisateur avec leur état (actif ou suspendu) et propose de
// suspendre, réactiver ou supprimer un abonnement personnel (ABO-07, ABO-08) ; le serveur décide des droits et
// renvoie l'état.
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ApiError } from '../api/client'
import {
  lireAbonnements,
  lireCatalogueProfils,
  lirePreferences,
  lireVeille,
  reactiverAbonnement,
  supprimerAbonnement,
  suspendreAbonnement,
  type Abonnement,
  type PreferencesEffectives,
  type ProfilCatalogue,
  type VeilleProfils,
} from '../api/veille'
import {
  actionsAbonnement,
  confirmationSuppression,
  libelleAction,
  libelleEtat,
  messageErreurAbonnement,
  nomAbonnement,
  remplacerAbonnement,
  retirerAbonnement,
  type ActionAbonnement,
} from '../contenu/abonnements'
import { STATUT_INTROUVABLE } from '../api/statuts-http'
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
  veille.value ? veilleAffichee(veille.value, catalogue.value, abonnements.value, composeeLe.value) : null,
)
const position = computed(() => (veille.value ? positionVeille(veille.value) : null))
const premierePage = computed(() => !position.value || position.value.page <= 0)
const dernierePage = computed(() => !position.value || position.value.page >= position.value.pages - 1)
const changementDePage = ref(false)
const profilsActifs = computed(() =>
  (veille.value?.profilsActifs ?? []).map((profil) => libelleProfil(profil, catalogue.value)).join(', '),
)

let chargementCourant: AbortController | null = null
let lectureCourante: AbortController | null = null

/** Annule le chargement complet et la lecture de page en cours : seule la lecture suivante sera retenue. */
function annulerLectures(): void {
  chargementCourant?.abort()
  lectureCourante?.abort()
}

async function charger(): Promise<void> {
  annulerLectures()
  const controleur = new AbortController()
  chargementCourant = controleur
  chargement.value = true
  erreur.value = ''
  // Le catalogue et les abonnements ne servent qu'à nommer profils et origines, la préférence qu'à choisir la
  // mise en page : leur échec n'empêche pas d'afficher la veille (identifiants lisibles, mise en page
  // « classique » par défaut, AFF-04).
  const [resultatVeille, resultatCatalogue, resultatAbonnements, resultatPreferences] = await Promise.allSettled([
    lireVeille(0, controleur.signal),
    lireCatalogueProfils(controleur.signal),
    lireAbonnements(controleur.signal),
    lirePreferences(controleur.signal),
  ])
  if (controleur.signal.aborted) return
  chargement.value = false
  catalogue.value = resultatCatalogue.status === 'fulfilled' ? resultatCatalogue.value : []
  abonnements.value = resultatAbonnements.status === 'fulfilled' ? resultatAbonnements.value : []
  preferences.value = resultatPreferences.status === 'fulfilled' ? resultatPreferences.value : null
  if (resultatVeille.status === 'fulfilled') {
    veille.value = resultatVeille.value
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
    let lue = await lireVeille(numero, controleur.signal)
    if (lue.items.length === 0 && lue.page > 0 && lue.total > 0) {
      lue = await lireVeille(positionVeille(lue).pages - 1, controleur.signal)
    }
    if (controleur.signal.aborted) return false
    veille.value = lue
    composeeLe.value = new Date().toISOString()
    erreur.value = ''
  } catch (echec) {
    if (controleur.signal.aborted) return false
    erreur.value =
      echec instanceof ApiError ? messageErreurVeille('veille', echec.status, echec.message) : 'Erreur inattendue.'
  }
  return true
}

/** Relit la page affichée de « Ma veille ». */
async function rechargerVeille(): Promise<void> {
  await lirePage(veille.value?.page ?? 0)
}

const titreVeille = ref<HTMLHeadingElement | null>(null)

/** Place l'affichage et le focus sur le titre de « Ma veille », au-dessus de la page lue et de l'alerte d'échec. */
function revenirEnTete(): void {
  titreVeille.value?.focus({ preventScroll: true })
  titreVeille.value?.scrollIntoView({ block: 'start' })
}

/** Passe à une autre page ; sans effet hors des bornes ou pendant un chargement. */
async function allerPage(numero: number, bloque: boolean): Promise<void> {
  if (bloque || changementDePage.value) return
  changementDePage.value = true
  try {
    if (await lirePage(numero)) revenirEnTete()
  } finally {
    changementDePage.value = false
  }
}

// Gestion des abonnements (ABO-07, ABO-08) : l'état affiché est celui renvoyé par le serveur, qui décide
// seul des droits. La suppression, définitive, est confirmée dans la page avant l'appel.
const actionEnCours = ref<string | null>(null)
const suppressionDemandee = ref<string | null>(null)
const erreurAbonnement = ref('')
const annonceAbonnement = ref('')

async function agir(abonnement: Abonnement, action: ActionAbonnement): Promise<void> {
  if (action === 'SUPPRIMER' && suppressionDemandee.value !== abonnement.id) {
    suppressionDemandee.value = abonnement.id
    return
  }
  actionEnCours.value = abonnement.id
  erreurAbonnement.value = ''
  annonceAbonnement.value = ''
  try {
    if (action === 'SUPPRIMER') {
      await supprimerAbonnement(abonnement.id)
      abonnements.value = retirerAbonnement(abonnements.value, abonnement.id)
      annonceAbonnement.value = `${nomAbonnement(abonnement)} : supprimé.`
    } else {
      const modifie =
        action === 'SUSPENDRE' ? await suspendreAbonnement(abonnement.id) : await reactiverAbonnement(abonnement.id)
      abonnements.value = remplacerAbonnement(abonnements.value, modifie)
      annonceAbonnement.value = `${nomAbonnement(modifie)} : ${libelleEtat(modifie.state).toLowerCase()}.`
    }
    // Les éléments de « Ma veille » dépendent des abonnements actifs (P-4) : ils sont relus après l'action.
    await rechargerVeille()
  } catch (echec) {
    const statut = echec instanceof ApiError ? echec.status : undefined
    erreurAbonnement.value =
      echec instanceof ApiError ? messageErreurAbonnement(statut, echec.message) : 'Erreur inattendue.'
    if (statut === STATUT_INTROUVABLE) await charger()
  } finally {
    actionEnCours.value = null
    suppressionDemandee.value = null
  }
}

function annulerSuppression(): void {
  suppressionDemandee.value = null
}

onMounted(charger)
onUnmounted(annulerLectures)
</script>

<template>
  <section class="card" aria-labelledby="titre-veille">
    <h1 id="titre-veille" ref="titreVeille" tabindex="-1">Ma veille</h1>
    <p class="muted">
      Les éléments de vos profils actifs et de vos abonnements personnels, chacun une seule fois, dans la limite
      de vos droits.
      <RouterLink to="/veille/profils">Choisir mes profils</RouterLink> ·
      <RouterLink to="/affichage">Changer de mise en page</RouterLink>
    </p>
    <p v-if="veille" class="muted">Profils actifs : {{ profilsActifs }}</p>
    <p v-if="veille && position && veille.total > 0" class="muted" data-champ="synthese-veille">{{ position.synthese }}</p>
    <p v-if="miseEnPage.message" class="status status-down" role="status">{{ miseEnPage.message }}</p>
    <p v-if="chargement" class="muted" role="status">Chargement de votre veille…</p>
    <p v-if="erreur" class="status status-down" role="alert">
      {{ erreur }}
      <button type="button" class="secondary" @click="charger">Réessayer</button>
    </p>
    <output v-if="veille && veille.total === 0" class="vide">
      Aucun élément dans votre veille pour l’instant. Vos profils actifs ne rangent encore aucun élément de vos
      espaces, et aucun abonnement personnel n’en retient.
    </output>
  </section>

  <MiseEnPage
    v-if="affichee && affichee.elements.length > 0"
    :identifiant="miseEnPage.identifiant"
    :veille="affichee"
    :niveau-titre="2"
  />

  <nav v-if="position && position.pages > 1" class="card pagination" aria-label="Pagination de ma veille">
    <button
      type="button"
      class="secondary"
      :aria-disabled="premierePage || changementDePage ? 'true' : undefined"
      @click="allerPage(position.page - 1, premierePage)"
    >
      Page précédente
    </button>
    <output data-champ="position-veille" aria-live="polite">{{ position.libelle }}</output>
    <button
      type="button"
      class="secondary"
      :aria-disabled="dernierePage || changementDePage ? 'true' : undefined"
      @click="allerPage(position.page + 1, dernierePage)"
    >
      Page suivante
    </button>
  </nav>

  <section v-if="abonnements.length > 0" class="card" aria-labelledby="titre-abonnements">
    <h2 id="titre-abonnements">Mes abonnements</h2>
    <p class="muted">
      Un abonnement suspendu garde ses critères et ne produit plus aucune notification ; la suppression est
      définitive.
    </p>
    <p v-if="erreurAbonnement" class="status status-down" role="alert">{{ erreurAbonnement }}</p>
    <p class="muted" role="status" aria-live="polite">{{ annonceAbonnement }}</p>
    <ul class="abonnements">
      <li v-for="abonnement in abonnements" :key="abonnement.id" class="abonnement">
        <span class="nom">{{ nomAbonnement(abonnement) }}</span>
        <span class="etat" :class="{ suspendu: abonnement.state === 'SUSPENDED' }">
          {{ libelleEtat(abonnement.state) }}
        </span>
        <span v-if="suppressionDemandee === abonnement.id" class="confirmation" role="group" aria-label="Confirmer la suppression">
          <span>{{ confirmationSuppression(abonnement) }}</span>
          <button type="button" :disabled="actionEnCours !== null" @click="agir(abonnement, 'SUPPRIMER')">
            Confirmer la suppression
          </button>
          <button type="button" class="secondary" @click="annulerSuppression">Annuler</button>
        </span>
        <span v-else class="actions">
          <button
            v-for="action in actionsAbonnement(abonnement)"
            :key="action"
            type="button"
            :class="{ secondary: action === 'SUPPRIMER' }"
            :disabled="actionEnCours !== null"
            @click="agir(abonnement, action)"
          >
            {{ libelleAction(action) }}
          </button>
        </span>
      </li>
    </ul>
  </section>
</template>

<style scoped>
h1 { scroll-margin-top: 1rem; }
.pagination { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; }
.pagination button[aria-disabled='true'] { opacity: 0.55; cursor: not-allowed; }
.vide {
  display: block;
  padding: 0.75rem 1rem;
  border: 1px dashed var(--border);
  border-radius: 8px;
}
.abonnements {
  list-style: none;
  padding: 0;
  margin: 0;
}
.abonnement {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem 1rem;
  align-items: center;
  padding: 0.5rem 0;
  border-top: 1px solid var(--border);
}
.nom {
  flex: 1 1 16rem;
  overflow-wrap: anywhere;
}
.etat {
  font-weight: 600;
}
.etat.suspendu {
  font-style: italic;
}
.actions,
.confirmation {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
}
</style>
