<script setup lang="ts">
import { onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isDesktop, surOuvertureAlerte } from './platform'
import { arreterSuiviPoste, demarrerSuiviPoste, etatPoste, oublierCoupure } from './contenu/suivi-poste'
import { etatSession, oublierRefus, sessionOuverte, sessionQuittee, seDeconnecter } from './session/session'

const router = useRouter()
const route = useRoute()
/** Écrans qui présentent une mise en page de veille : ils occupent la largeur de la fenêtre. */
const VUES_PLEINE_LARGEUR: ReadonlySet<unknown> = new Set(['veille', 'affichage'])
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
let desabonner: () => void = () => {}

onMounted(() => {
  // Clic sur une notification d'alerte : la fenêtre affiche cette alerte (NOT-02).
  desabonner = surOuvertureAlerte((id) => {
    if (!UUID.test(id)) return
    // Session quittée : l'alerte est celle du compte déconnecté, la connexion ne la retient pas (ACC-08-S4).
    void router.push(sessionQuittee() ? { name: 'connexion' } : `/alertes/${id}`)
  })
})
onUnmounted(() => desabonner())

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
</script>

<template>
  <div class="shell">
    <header class="topbar">
      <div class="brand">
        <span class="brand-name">ARGOS</span>
      </div>
      <nav class="nav" aria-label="Navigation principale">
        <RouterLink to="/veille">Ma veille</RouterLink>
        <RouterLink to="/abonnements">Abonnements</RouterLink>
        <RouterLink to="/recherche">Recherche</RouterLink>
        <RouterLink to="/inventaire">Inventaire</RouterLink>
        <RouterLink to="/profil">Profil</RouterLink>
        <RouterLink to="/affichage">Mise en page</RouterLink>
        <RouterLink v-if="isDesktop" to="/alertes">
          Alertes<template v-if="etatPoste.ouvertes > 0"> ({{ etatPoste.ouvertes }})</template>
        </RouterLink>
        <RouterLink v-if="isDesktop" to="/poste">Poste</RouterLink>
        <RouterLink v-if="etatSession.compte?.adminPlateforme" to="/exploitation/integrite">Intégrité</RouterLink>
        <RouterLink to="/a-propos">À propos</RouterLink>
      </nav>
      <div class="session">
        <template v-if="etatSession.etat === 'CONNECTE'">
          <span v-if="etatSession.compte?.nomAffiche" class="muted">{{ etatSession.compte.nomAffiche }}</span>
          <button type="button" class="secondary" @click="seDeconnecter">Se déconnecter</button>
        </template>
        <RouterLink v-else to="/connexion">Se connecter</RouterLink>
      </div>
      <span class="badge">{{ isDesktop ? 'Application desktop' : 'Portail web' }}</span>
    </header>
    <main class="content" :class="{ 'pleine-largeur': VUES_PLEINE_LARGEUR.has(route.name) }">
      <p v-if="etatSession.refus" class="status status-down" role="alert">
        {{ etatSession.refus }}
        <button type="button" class="secondary" @click="oublierRefus">Fermer</button>
      </p>
      <p v-if="isDesktop && etatPoste.connexion === 'HORS_LIGNE'" class="status status-down" role="status">
        Hors ligne : serveur ARGOS injoignable. Les alertes émises pendant la coupure seront présentées au retour de la connexion.
      </p>
      <p v-else-if="isDesktop && etatPoste.connexion === 'NON_AUTORISE'" class="status status-down" role="status">
        Connexion requise pour recevoir les alertes du poste.
      </p>
      <p v-else-if="isDesktop && etatPoste.recuesPendantCoupure > 0" class="status status-up" role="status">
        Connexion rétablie : {{ etatPoste.recuesPendantCoupure }}
        {{ etatPoste.recuesPendantCoupure === 1 ? 'alerte émise' : 'alertes émises' }} pendant la coupure.
        <RouterLink to="/alertes" @click="oublierCoupure()">Voir les alertes</RouterLink>
      </p>
      <RouterView />
    </main>
  </div>
</template>
