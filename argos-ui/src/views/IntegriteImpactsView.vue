<script setup lang="ts">
// Écran d'exploitation « Intégrité des impacts » (COR-15) : adresse `/#/exploitation/integrite`. Le serveur exécute le
// contrôle et reste seul juge du droit : un compte qui n'est pas administrateur plateforme voit son refus, sans
// aucun chiffre. Le contrôle parcourt tous les impacts : il s'exécute à l'ouverture et sur demande, jamais en boucle.
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { fetchIntegrite, type RapportIntegrite } from '../api/integrite'
import { messageEchec } from '../contenu/alimentation'

type Anomalie = Exclude<keyof RapportIntegrite, 'impacts' | 'intact'>

const LIBELLES_ANOMALIE: Readonly<Record<Anomalie, string>> = {
  withoutSignal: 'Impacts sans avis',
  withoutProject: 'Impacts sans projet',
  withoutComponent: 'Impacts ouverts ou confirmés sans composant',
  withoutMethod: 'Impacts sans méthode de détection',
  withoutProvenance: 'Impacts sans provenance',
}

const rapport = ref<RapportIntegrite | undefined>(undefined)
const erreur = ref('')
const enCours = ref(false)
const annulation = new AbortController()

const anomalies = computed(() => {
  const rapportLu = rapport.value
  if (!rapportLu) return []
  return (Object.keys(LIBELLES_ANOMALIE) as Anomalie[]).map((code) => ({
    code,
    libelle: LIBELLES_ANOMALIE[code],
    nombre: rapportLu[code],
  }))
})
const verdict = computed(() => {
  if (!rapport.value) return enCours.value ? 'Contrôle en cours…' : ''
  const controles = rapport.value.impacts === 1 ? '1 impact contrôlé' : `${rapport.value.impacts} impacts contrôlés`
  return `${controles} : ${rapport.value.intact ? 'aucune anomalie.' : 'anomalies détectées.'}`
})

async function controler(): Promise<void> {
  if (enCours.value) return
  enCours.value = true
  erreur.value = ''
  try {
    rapport.value = await fetchIntegrite(annulation.signal)
  } catch (error_) {
    if (!annulation.signal.aborted) {
      rapport.value = undefined
      erreur.value = messageEchec(error_)
    }
  } finally {
    enCours.value = false
  }
}

onMounted(controler)
onBeforeUnmount(() => annulation.abort())
</script>

<template>
  <section class="card" aria-labelledby="titre-integrite" :aria-busy="enCours ? 'true' : undefined">
    <h1 id="titre-integrite">Intégrité des impacts</h1>
    <p class="muted">Chaque impact doit avoir un avis, un projet, un composant tant qu’il est actif, une méthode et une provenance.</p>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="integrite">{{ erreur }}</p>
    <output
      :class="{ status: verdict, 'status-up': rapport?.intact, 'status-down': rapport && !rapport.intact }"
      data-champ="verdict"
    >
      {{ verdict }}
    </output>
    <table v-if="rapport" data-tableau="integrite">
      <caption class="sr-only">Nombre d’impacts par anomalie</caption>
      <thead>
        <tr>
          <th scope="col">Anomalie</th>
          <th scope="col">Impacts</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="anomalie in anomalies" :key="anomalie.code" :data-anomalie="anomalie.code">
          <th scope="row">{{ anomalie.libelle }}</th>
          <td>{{ anomalie.nombre }}</td>
        </tr>
      </tbody>
    </table>
    <button type="button" :aria-disabled="enCours ? 'true' : undefined" data-action="controler" @click="controler">
      Relancer le contrôle
    </button>
  </section>
</template>

<style scoped>
[data-tableau='integrite'] { width: 100%; border-collapse: collapse; font-size: 0.9rem; margin-bottom: 0.75rem; }
[data-tableau='integrite'] th, [data-tableau='integrite'] td {
  text-align: left; padding: 0.3rem 0.5rem; border-bottom: 1px solid var(--border); overflow-wrap: anywhere;
}
</style>
