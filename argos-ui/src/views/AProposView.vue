<script setup lang="ts">
// « ARGOS en bref » (APR-01), première page du menu « À propos », lisible sans session : un encadré donne l'état de la
// connexion au serveur et les versions installées, puis vient la présentation d'ARGOS ; le guide est une page à part
// (`GuideView.vue`). Elle ne demande à l'API que l'identité publique du serveur ; la version du client desktop vient du
// poste.
import { onMounted, ref } from 'vue'
import { ApiError, apiBaseUrl, fetchSystemInfo, type SystemInfo } from '../api/client'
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
    <h1 id="titre-a-propos">ARGOS en bref</h1>

    <section class="encadre" aria-labelledby="titre-etat" data-encadre-etat>
      <h2 id="titre-etat">État et versions</h2>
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

    <section aria-labelledby="titre-argos" data-presentation>
      <h2 id="titre-argos">ARGOS</h2>
      <p><strong>Observer. Corréler. Comprendre. Anticiper.</strong></p>
      <p>
        ARGOS est une plateforme de veille technologique et projet : elle rassemble les vulnérabilités, les nouvelles
        versions, la documentation et la veille réglementaire, et les relie à vos projets.
      </p>
      <p>
        Elle s’adresse aux équipes de développement et d’exploitation, à leurs responsables et à toute personne qui suit
        un sujet : « Ma veille » réunit ce qui peut demander une action, « Actualités » ce qui informe, « Inventaire » ce
        qu’utilisent vos projets, et « S’abonner » règle ce que vous suivez.
      </p>
      <p>Le <RouterLink to="/a-propos/guide">guide utilisateur</RouterLink> décrit chaque page, pas à pas.</p>
      <p class="muted">Licence : PolyForm Internal Use License 1.0.0 (usage interne, sans redistribution).</p>
    </section>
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
.encadre {
  margin: 0.75rem 0 1.25rem;
  padding: 0.75rem 1rem;
  border: 1px solid var(--border);
  border-left: 4px solid var(--navy);
  border-radius: 8px;
  background: var(--etat-fond);
}
.encadre h2 { margin-top: 0; }
code { overflow-wrap: anywhere; }
</style>
