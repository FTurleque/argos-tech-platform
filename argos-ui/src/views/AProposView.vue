<script setup lang="ts">
// « À propos » (APR-01, APR-02), lisible sans session : état de la connexion au serveur, versions installées, guide
// d'utilisation et présentation d'ARGOS. Elle ne demande à l'API que l'identité publique du serveur ; la version du
// client desktop vient du poste.
import { onMounted, ref } from 'vue'
import { ApiError, apiBaseUrl, fetchSystemInfo, type SystemInfo } from '../api/client'
import { INTRODUCTION_GUIDE, LIBELLES_RESERVE, RUBRIQUES_GUIDE } from '../contenu/guide'
import { isDesktop, lireReglagesPoste, notify } from '../platform'

type Etat = 'chargement' | 'connecte' | 'hors-ligne'

const etat = ref<Etat>('chargement')
const serveur = ref<SystemInfo | null>(null)
const erreur = ref('')
const versionClient = ref('')
const resultatNotification = ref('')

async function verifier(): Promise<void> {
  etat.value = 'chargement'
  erreur.value = ''
  try {
    serveur.value = await fetchSystemInfo()
    etat.value = 'connecte'
  } catch (error_) {
    serveur.value = null
    erreur.value = error_ instanceof ApiError ? error_.message : 'Erreur inattendue'
    etat.value = 'hors-ligne'
  }
}

/** La version du client reste inconnue, et sa ligne absente, quand le poste ne la donne pas. */
async function lireVersionClient(): Promise<void> {
  try {
    versionClient.value = (await lireReglagesPoste())?.version ?? ''
  } catch {
    versionClient.value = ''
  }
}

async function testerNotification(): Promise<void> {
  const affichee = await notify('ARGOS — test', 'Les alertes critiques apparaîtront ainsi sur ce poste.')
  resultatNotification.value = affichee ? 'Notification envoyée.' : 'Notifications refusées ou indisponibles.'
}

onMounted(() => {
  void verifier()
  void lireVersionClient()
})
</script>

<template>
  <section class="card" aria-labelledby="titre-a-propos">
    <h1 id="titre-a-propos">À propos</h1>

    <h2>État et versions</h2>
    <p class="muted">{{ isDesktop ? 'Application desktop' : 'Portail web' }} · serveur visé : <code>{{ apiBaseUrl }}</code></p>

    <output data-etat>
      <span v-if="etat === 'chargement'" class="status">Connexion en cours…</span>
      <span v-else-if="etat === 'connecte'" class="status status-up">
        <strong>Connecté</strong>
      </span>
      <span v-else class="status status-down">
        <strong>Hors ligne</strong>
        <span>{{ erreur }}</span>
        <span class="muted">
          Vérifiez votre connexion réseau puis réessayez. Si le serveur reste injoignable, prévenez la personne qui
          l’administre.
        </span>
      </span>
    </output>

    <dl class="versions">
      <template v-if="serveur">
        <dt>Serveur {{ serveur.application }}</dt>
        <dd data-version-serveur>{{ serveur.version }}</dd>
        <dt>API</dt>
        <dd data-version-api>{{ serveur.apiVersion }}</dd>
      </template>
      <template v-if="versionClient">
        <dt>Client desktop installé</dt>
        <dd data-version-client>{{ versionClient }}</dd>
      </template>
    </dl>

    <div class="actions">
      <button type="button" data-action="reessayer" @click="verifier">Réessayer</button>
      <button type="button" class="secondary" data-action="notification" @click="testerNotification">
        Tester une notification
      </button>
    </div>
    <output class="muted" data-resultat-notification>{{ resultatNotification }}</output>
  </section>

  <section class="card guide" aria-labelledby="titre-guide" data-guide>
    <h2 id="titre-guide">Guide d’utilisation</h2>
    <p>{{ INTRODUCTION_GUIDE }}</p>
    <div v-for="rubrique in RUBRIQUES_GUIDE" :key="rubrique.adresse" data-rubrique-guide :data-adresse="rubrique.adresse">
      <h3>{{ rubrique.menu }}</h3>
      <p v-if="rubrique.sousMenu" class="muted" data-sous-menu-guide>Menu « {{ rubrique.sousMenu }} »</p>
      <p v-if="rubrique.reserve" class="muted" data-reserve>{{ LIBELLES_RESERVE[rubrique.reserve] }}</p>
      <p v-for="paragraphe in rubrique.paragraphes" :key="paragraphe">{{ paragraphe }}</p>
    </div>
  </section>

  <section class="card" aria-labelledby="titre-argos" data-presentation>
    <h2 id="titre-argos">ARGOS</h2>
    <p><strong>Observer. Corréler. Comprendre. Anticiper.</strong></p>
    <p>
      ARGOS est une plateforme de veille technologique et projet : elle rassemble les vulnérabilités, les nouvelles
      versions, la documentation et la veille réglementaire, et les relie à vos projets.
    </p>
    <p class="muted">Licence : PolyForm Internal Use License 1.0.0 (usage interne, sans redistribution).</p>
  </section>
</template>

<style scoped>
.versions {
  display: grid;
  grid-template-columns: max-content minmax(0, 1fr);
  gap: 0.25rem 1rem;
  margin: 0.75rem 0 0;
}
.versions dt { font-weight: 600; }
.versions dd { margin: 0; overflow-wrap: anywhere; }
.guide h3 { font-size: 1rem; margin: 1rem 0 0.25rem; color: var(--navy); }
.guide p { margin: 0.35rem 0; }
code { overflow-wrap: anywhere; }
</style>
