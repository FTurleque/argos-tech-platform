<script setup lang="ts">
// Écran de connexion (changement connecter-ihm-oidc : ACC-07, ACC-08-S3, ACC-10).
// Aucun mot de passe n'est saisi dans Argos : la connexion se fait chez le fournisseur d'identité.
import { computed, nextTick, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { focaliserVueOuverte } from '../focus'
import { isDesktop } from '../platform'
import { naviguerSansErreur } from '../contenu/chargement-vues'
import { cheminInterne } from '../session/oidc'
import { etatSession, focaliserTitreAnnonce, seConnecter } from '../session/session'

const route = useRoute()
const router = useRouter()
const retour = computed(() => cheminInterne(route.query.retour))
const enCours = computed(() => etatSession.etat === 'CONNEXION_EN_COURS')
const titre = ref<HTMLElement | null>(null)

// La fin de session retire la vue ou la commande qui avait le focus : le titre le reçoit, ce qui annonce l'écran et,
// session expirée, l'état que sa description désigne (RGAA).
focaliserTitreAnnonce('connexion', titre)

async function connecter(): Promise<void> {
  const vue = await seConnecter(retour.value)
  if (vue === null) return
  if (!(await naviguerSansErreur(router.replace(vue)))) return
  await nextTick()
  // La vue ouverte remplace le bouton qui avait le focus.
  focaliserVueOuverte()
}
</script>

<template>
  <section class="card">
    <h1
      ref="titre"
      tabindex="-1"
      :aria-describedby="etatSession.etat === 'EXPIREE' ? 'session-expiree motif-session-expiree' : undefined"
    >
      Connexion
    </h1>

    <!-- La description du titre désigne le texte, pas le bloc : le nom d'un `output` vient de ses étiquettes. -->
    <output v-if="etatSession.etat === 'EXPIREE'" class="status status-down">
      <strong id="session-expiree">Session expirée</strong>
      <span id="motif-session-expiree">{{ etatSession.message }}</span>
    </output>
    <p v-else-if="etatSession.etat === 'REFUSEE' || etatSession.etat === 'ERREUR'" class="status status-down" role="alert">
      <strong>Connexion impossible</strong>
      <span>{{ etatSession.message }}</span>
    </p>
    <p v-else-if="etatSession.etat === 'CONNECTE'" class="status status-up" role="status">
      Vous êtes connecté<template v-if="etatSession.compte?.nomAffiche"> en tant que {{ etatSession.compte.nomAffiche }}</template>.
    </p>

    <p class="muted">
      Cette vue exige une session. La connexion se fait auprès du fournisseur d'identité d'ARGOS :
      aucun mot de passe n'est saisi dans l'application.
    </p>
    <p v-if="enCours && isDesktop" class="muted" role="status">
      Poursuivez la connexion dans votre navigateur, puis revenez à ARGOS.
    </p>
    <p v-else-if="enCours" class="muted" role="status">Redirection vers le fournisseur d'identité…</p>

    <div class="actions">
      <button v-if="etatSession.etat !== 'CONNECTE'" type="button" @click="connecter">
        {{ enCours ? 'Relancer la connexion' : 'Se connecter' }}
      </button>
      <RouterLink v-else :to="retour">Continuer</RouterLink>
    </div>
  </section>
</template>
