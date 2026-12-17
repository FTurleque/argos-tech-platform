<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { focaliserVueOuverte, redonnerFocusSiPerdu } from './focus'
import { isDesktop, surOuvertureAlerte } from './platform'
import { etatChargementVues, rechargerA } from './contenu/chargement-vues'
import ChoixProfilAffiche from './contenu/ChoixProfilAffiche.vue'
import { compterInvitationsRecues, etatInvitations, oublierInvitations } from './contenu/invitations-recues'
import { construireNavigation } from './contenu/navigation'
import BoutonTheme from './contenu/BoutonTheme.vue'
import SousMenu from './contenu/SousMenu.vue'
import { arreterSuiviPoste, demarrerSuiviPoste, etatPoste, oublierCoupure } from './contenu/suivi-poste'
import { etatSession, expirationSurPlace, oublierRefus, sessionOuverte, sessionQuittee, seDeconnecter } from './session/session'

const router = useRouter()
const route = useRoute()
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
let desabonner: () => void = () => {}
const barre = ref<HTMLElement | null>(null)
let observateurBarre: ResizeObserver | null = null

/**
 * Hauteur de la barre fixe, réservée en haut de la fenêtre au défilement (`scroll-padding-top` de main.css) : une ancre
 * ou l'élément qui reçoit le focus ne passe pas dessous (AFF-11-S3). Elle change quand la barre passe à la ligne.
 */
function mesurerBarre(): void {
  if (barre.value) document.documentElement.style.setProperty('--hauteur-barre', `${barre.value.getBoundingClientRect().height}px`)
}

onMounted(() => {
  mesurerBarre()
  if (typeof ResizeObserver !== 'undefined' && barre.value) {
    observateurBarre = new ResizeObserver(mesurerBarre)
    observateurBarre.observe(barre.value)
  }
  // Clic sur une notification d'alerte : la fenêtre affiche cette alerte (NOT-02).
  desabonner = surOuvertureAlerte((id) => {
    if (!UUID.test(id)) return
    // Session quittée : l'alerte est celle du compte déconnecté, la connexion ne la retient pas (ACC-08-S4). Un écran
    // de connexion affiché garde l'adresse que la personne a ouverte (ACC-07-S1).
    if (sessionQuittee() && route.name === 'connexion') return
    void router.push(sessionQuittee() ? { name: 'connexion' } : `/alertes/${id}`)
  })
})
onUnmounted(() => {
  desabonner()
  observateurBarre?.disconnect()
})

// Les alertes du poste ne sont lues qu'avec une session ouverte (ACC-09), une fois son compte vérifié : leur mémoire
// locale est propre à ce compte (NOT-03). Elles s'arrêtent à la fin de la session.
watch(
  [() => sessionOuverte() && etatSession.compteVerifie, () => etatSession.compte?.id],
  ([suivre, compteId]) => {
    arreterSuiviPoste()
    if (suivre) demarrerSuiviPoste(compteId)
  },
  { immediate: true },
)

// Les invitations reçues se comptent une fois par session ouverte (AFF-10-S2) ; la page « Espaces » tient le nombre à jour.
watch(
  [() => sessionOuverte() && etatSession.compteVerifie, () => etatSession.compte?.id],
  ([compter]) => {
    if (compter) void compterInvitationsRecues()
    else oublierInvitations()
  },
  { immediate: true },
)

/** Entrées de la navigation, selon le client et le rôle (AFF-10). */
const navigation = computed(() =>
  construireNavigation({
    desktop: isDesktop,
    adminPlateforme: etatSession.compte?.adminPlateforme === true,
    alertesOuvertes: etatPoste.ouvertes,
    invitationsRecues: etatInvitations.nombre,
  }),
)

/**
 * Message de chargement d'une vue : la vue, ou le lien qui l'ouvrait, disparaît avec le focus qu'elle portait ; le message
 * le reçoit, ce qui l'annonce (RGAA).
 */
const messageChargement = ref<HTMLElement | null>(null)
watch(
  () => etatChargementVues.echecs,
  () => redonnerFocusSiPerdu(messageChargement),
)

const zoneSession = ref<HTMLElement | null>(null)
const expirationADire = computed(() => expirationSurPlace(route))

// Session expirée sur une vue qui reste : le cadre retire ce qui appartenait à la session (« Se déconnecter »,
// « Intégrité », bandeaux). Le focus qu'un de ces éléments portait passe au lien « Se connecter » (RGAA) ; il est lu
// avant la mise à jour qui le retire. Seul le passage à l'état expiré compte, pas une navigation qui le suit.
watch(
  () => etatSession.etat,
  async () => {
    if (!expirationADire.value) return
    const focalise = document.activeElement
    await nextTick()
    if (focalise?.isConnected === false) zoneSession.value?.querySelector('a')?.focus()
  },
)

/**
 * Bandeau du suivi des alertes du poste ; un seul est affiché à la fois. Son nom vient de son propre texte
 * (`aria-labelledby`) : un `output` n'est pas nommé par son contenu, et le focus qu'il reçoit doit dire son message.
 */
const bandeauPoste = ref<HTMLElement | null>(null)

// Le focus que portait un bandeau du poste, ou son lien, passe au bandeau qui le remplace, sinon au titre de la vue
// (RGAA). La fin de la session retire aussi ces bandeaux : le focus suit alors la règle de cette fin.
watch(
  [() => etatPoste.connexion, () => etatPoste.recuesPendantCoupure],
  async () => {
    const focalise = document.activeElement
    if (!bandeauPoste.value?.contains(focalise)) return
    await nextTick()
    if (focalise?.isConnected !== false || !sessionOuverte()) return
    if (bandeauPoste.value) bandeauPoste.value.focus()
    else focaliserVueOuverte()
  },
)

/** « Fermer » disparaît avec le bandeau de refus : le titre de la vue reçoit le focus (RGAA). */
async function fermerRefus(): Promise<void> {
  oublierRefus()
  await nextTick()
  focaliserVueOuverte()
}

/**
 * « Voir les alertes » ouvre sa vue et disparaît avec son bandeau : le titre de la vue ouverte reçoit le focus (RGAA).
 * Un clic que le routeur laisse au navigateur (Ctrl, Maj, Méta) n'ouvre rien : le bandeau et le focus restent.
 */
async function voirLesAlertes(naviguer: (clic: MouseEvent) => Promise<unknown>, clic: MouseEvent): Promise<void> {
  await naviguer(clic)
  if (!clic.defaultPrevented) return
  await nextTick()
  focaliserVueOuverte()
  oublierCoupure()
}
</script>

<template>
  <div class="shell">
    <header ref="barre" class="topbar">
      <div class="brand">
        <span class="brand-name">ARGOS</span>
        <!-- Propre au compte vérifié (PRF-22) : un autre compte repart de ses propres profils. -->
        <ChoixProfilAffiche v-if="sessionOuverte() && etatSession.compteVerifie" :key="etatSession.compte?.id" />
      </div>
      <nav class="nav" aria-label="Navigation principale">
        <template v-for="entree in navigation.principales" :key="entree.libelle">
          <SousMenu v-if="entree.liens" :groupe="entree" />
          <RouterLink v-else :to="entree.adresse">
            {{ entree.libelle }}<template v-if="entree.compteur !== null"> ({{ entree.compteur }})</template>
          </RouterLink>
        </template>
      </nav>
      <div class="zone-droite">
        <!-- Bouton de thème, à gauche de l'icône de paramétrage (AFF-12) : le thème est une préférence du compte. -->
        <BoutonTheme v-if="etatSession.etat === 'CONNECTE'" />
        <!-- Icône de paramétrage, à gauche du nom (AFF-10) : une navigation à part, qui garde sa place à droite. -->
        <nav class="nav nav-parametres" aria-label="Paramètres">
          <SousMenu :groupe="navigation.parametres" />
        </nav>
        <div ref="zoneSession" class="session">
          <!-- Toujours en place : les aides techniques annoncent ce qui change dans la zone. -->
          <output><strong v-if="expirationADire" id="session-expiree-entete">Session expirée</strong></output>
          <template v-if="etatSession.etat === 'CONNECTE'">
            <span v-if="etatSession.compte?.nomAffiche" class="muted">{{ etatSession.compte.nomAffiche }}</span>
            <button type="button" class="secondary" @click="seDeconnecter">Se déconnecter</button>
          </template>
          <RouterLink v-else to="/connexion" :aria-describedby="expirationADire ? 'session-expiree-entete' : undefined">
            Se connecter
          </RouterLink>
        </div>
      </div>
      <span class="badge">{{ isDesktop ? 'Application desktop' : 'Portail web' }}</span>
    </header>
    <main class="content">
      <p v-if="etatSession.refus" class="status status-down" role="alert">
        {{ etatSession.refus }}
        <button type="button" class="secondary" @click="fermerRefus">Fermer</button>
      </p>
      <output
        v-if="isDesktop && etatPoste.connexion === 'HORS_LIGNE'"
        id="bandeau-poste"
        ref="bandeauPoste"
        class="status status-down"
        tabindex="-1"
        aria-labelledby="bandeau-poste"
      >
        Hors ligne : serveur ARGOS injoignable. Les alertes émises pendant la coupure seront présentées au retour de la connexion.
      </output>
      <output
        v-else-if="isDesktop && etatPoste.connexion === 'NON_AUTORISE'"
        id="bandeau-poste"
        ref="bandeauPoste"
        class="status status-down"
        tabindex="-1"
        aria-labelledby="bandeau-poste"
      >
        Connexion requise pour recevoir les alertes du poste.
      </output>
      <output
        v-else-if="isDesktop && etatPoste.recuesPendantCoupure > 0"
        id="bandeau-poste"
        ref="bandeauPoste"
        class="status status-up"
        tabindex="-1"
        aria-labelledby="bandeau-poste"
      >
        Connexion rétablie : {{ etatPoste.recuesPendantCoupure }}
        {{ etatPoste.recuesPendantCoupure === 1 ? 'alerte émise' : 'alertes émises' }} pendant la coupure.
        <RouterLink v-slot="{ href, navigate, isExactActive }" to="/alertes" custom>
          <a :href="href" :aria-current="isExactActive ? 'page' : undefined" @click="voirLesAlertes(navigate, $event)">Voir les alertes</a>
        </RouterLink>
      </output>
      <!-- Vue chargée à la demande dont le fichier ne se charge pas : la page ne se recharge qu'au clic (ADR-0033). -->
      <p
        v-if="etatChargementVues.adresseEnEchec !== null"
        :key="etatChargementVues.echecs"
        ref="messageChargement"
        class="status status-down"
        role="alert"
        tabindex="-1"
      >
        Cette page n’a pas pu se charger : ARGOS a peut-être été mis à jour. Après rechargement, vous devrez vous reconnecter.
        <button type="button" class="secondary" @click="rechargerA(router, etatChargementVues.adresseEnEchec)">Recharger</button>
      </p>
      <RouterView v-else />
    </main>
  </div>
</template>
