<script setup lang="ts">
// Section « Mes vues » de l'écran de recherche (RCH-01 à RCH-04) : vues enregistrées de la personne, enregistrement de la
// recherche saisie et suppression confirmée dans la page. L'ouverture d'une vue passe par l'adresse ; la section signale
// à l'écran la suppression d'une vue, dont il vide les résultats s'il les affiche.
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { enregistrerVue, listerVues, supprimerVue, type VueEnregistree } from '../../api/recherche'
import { criteresDuFormulaire, libellePeriode, type FormulaireRecherche } from '../../api/recherche-criteres'
import { suivreDemontage } from '../../contenu/suivi-demontage'
import { suivreSession } from '../../session/session'
import { texteErreur } from './erreurs'

const props = defineProps<{
  /** Formulaire dont l'enregistrement garde les mots et les filtres. */
  formulaire: FormulaireRecherche
  /** Identifiant de la vue ouverte par l'adresse, `null` pour une recherche libre. */
  idVue: string | null
}>()

const emit = defineEmits<{ supprimee: [id: string] }>()

const route = useRoute()
const router = useRouter()
const demontee = suivreDemontage()

/** `undefined` tant que les vues enregistrées ne sont pas lues. */
const vues = ref<VueEnregistree[] | undefined>(undefined)
const erreurVues = ref('')
const nomVue = ref('')
const erreurEnregistrement = ref('')
const annonceVues = ref('')
/** Vue dont la suppression attend une confirmation dans la page. */
const vueASupprimer = ref<VueEnregistree | null>(null)

async function chargerVues(): Promise<void> {
  erreurVues.value = ''
  try {
    vues.value = await listerVues()
  } catch (error_) {
    erreurVues.value = texteErreur('liste', error_)
  }
}

async function enregistrer(): Promise<void> {
  erreurEnregistrement.value = ''
  annonceVues.value = ''
  if (nomVue.value.trim() === '') {
    erreurEnregistrement.value = 'Donnez un nom à la vue.'
    return
  }
  const sessionClose = suivreSession()
  const adresse = route.fullPath
  try {
    const vue = await enregistrerVue(nomVue.value, criteresDuFormulaire(props.formulaire))
    if (demontee()) return
    nomVue.value = ''
    annonceVues.value = `Vue « ${vue.nom} » enregistrée.`
    await chargerVues()
    // Session close entre-temps : la personne qui se connectera n'est pas connue, la vue créée ne devient pas son adresse.
    // La personne passée à une autre adresse y reste.
    if (!sessionClose() && !demontee() && route.fullPath === adresse) await router.push(`/recherche/vues/${vue.id}`)
  } catch (error_) {
    erreurEnregistrement.value = texteErreur('enregistrement', error_)
  }
}

function demanderSuppression(vue: VueEnregistree): void {
  erreurVues.value = ''
  annonceVues.value = ''
  vueASupprimer.value = vue
}

async function confirmerSuppression(): Promise<void> {
  const vue = vueASupprimer.value
  vueASupprimer.value = null
  if (!vue) return
  try {
    await supprimerVue(vue.id)
    if (demontee()) return
    annonceVues.value = `Vue « ${vue.nom} » supprimée.`
    emit('supprimee', vue.id)
    await chargerVues()
    if (props.idVue === vue.id) await router.push('/recherche')
  } catch (error_) {
    erreurVues.value = texteErreur('suppression', error_)
  }
}

onMounted(chargerVues)
</script>

<template>
  <section class="card" aria-labelledby="titre-vues">
    <h2 id="titre-vues">Mes vues</h2>
    <form class="enregistrement" @submit.prevent="enregistrer">
      <label for="vue-nom">Nom de la vue</label>
      <input
        id="vue-nom"
        v-model="nomVue"
        type="text"
        maxlength="120"
        required
        autocomplete="off"
        :aria-invalid="erreurEnregistrement !== ''"
        :aria-describedby="erreurEnregistrement ? 'erreur-vue' : 'aide-vue'"
      />
      <button type="submit">Enregistrer la recherche</button>
      <p id="aide-vue" class="muted">Enregistre les mots et les filtres saisis ci-dessus.</p>
      <p v-if="erreurEnregistrement" id="erreur-vue" class="erreur" role="alert">{{ erreurEnregistrement }}</p>
    </form>
    <output class="sr-only" aria-live="polite">{{ annonceVues }}</output>
    <p v-if="erreurVues" class="status status-down" role="alert">{{ erreurVues }}</p>
    <output v-if="!vues && !erreurVues" class="muted">Chargement des vues…</output>
    <p v-else-if="vues?.length === 0" class="muted">Aucune vue enregistrée.</p>
    <ul v-else-if="vues" class="vues">
      <li v-for="vue in vues" :key="vue.id">
        <RouterLink :to="`/recherche/vues/${vue.id}`" :aria-current="vue.id === idVue ? 'page' : undefined">
          {{ vue.nom }}
        </RouterLink>
        <span class="muted"> · {{ libellePeriode(vue.criteres?.horizonJours) }}</span>
        <button type="button" class="secondary" :aria-label="`Supprimer la vue ${vue.nom}`" @click="demanderSuppression(vue)">
          Supprimer
        </button>
      </li>
    </ul>
    <div v-if="vueASupprimer" class="confirmation" role="alertdialog" aria-labelledby="confirmation-suppression">
      <p id="confirmation-suppression">Supprimer la vue « {{ vueASupprimer.nom }} » ? Cette action est définitive.</p>
      <button type="button" @click="confirmerSuppression">Supprimer définitivement</button>
      <button type="button" class="secondary" @click="vueASupprimer = null">Annuler</button>
    </div>
  </section>
</template>

<style scoped>
.vues { list-style: none; padding: 0; margin: 0; display: grid; gap: 0.35rem; }
input[type='text'] { font: inherit; padding: 0.35rem 0.5rem; border: 1px solid var(--border); border-radius: 6px; }
input:focus-visible, a:focus-visible { outline: 2px solid var(--navy); outline-offset: 2px; }
.enregistrement { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-bottom: 0.75rem; }
.enregistrement p { flex-basis: 100%; margin: 0; }
.erreur { color: var(--ko); margin: 0; }
.confirmation { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-top: 0.75rem; }
.confirmation p { flex-basis: 100%; margin: 0; }
</style>
