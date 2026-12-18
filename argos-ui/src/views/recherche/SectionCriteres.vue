<script setup lang="ts">
// Section des critères de l'écran de recherche (RCH-01 à RCH-04) : titre, formulaire `role="search"`, projets visés et
// profils de la vue rappelée. Le formulaire est celui de l'écran (`v-model`) ; la soumission lui revient.
import { computed, ref } from 'vue'
import {
  GRAVITES,
  PERIODES,
  TYPES_CONTENU,
  estUuid,
  formulaireVide,
  libellePeriode,
  projetsConnus,
  type FormulaireRecherche,
  type ProjetVise,
} from '../../api/recherche-criteres'

const props = defineProps<{
  /** Projets cités par les résultats de l'écran, proposés avec ceux déjà choisis. */
  projets: ProjetVise[]
  chargement: boolean
  /** Nom de la vue rappelée, `null` pour une recherche libre. */
  nomVueRappelee: string | null
  annonce: string
}>()

defineEmits<{ soumettre: [] }>()

const formulaire = defineModel<FormulaireRecherche>({ required: true })
const projetSaisi = ref('')
const erreurProjet = ref('')
const optionsProjets = computed(() =>
  projetsConnus(props.projets, formulaire.value.projets.map((projetId) => ({ projetId, projet: null }))),
)

function reinitialiser(): void {
  formulaire.value = formulaireVide()
  projetSaisi.value = ''
  erreurProjet.value = ''
}

function ajouterProjet(): void {
  const id = projetSaisi.value.trim()
  if (!estUuid(id)) {
    erreurProjet.value = 'Identifiant de projet attendu : un UUID de 36 caractères.'
    return
  }
  erreurProjet.value = ''
  if (!formulaire.value.projets.includes(id)) formulaire.value.projets.push(id)
  projetSaisi.value = ''
}

function retirerProfil(profil: string): void {
  formulaire.value.profils = formulaire.value.profils.filter((actif) => actif !== profil)
}
</script>

<template>
  <section class="card recherche" aria-labelledby="titre-recherche">
    <h1 id="titre-recherche">Recherche</h1>
    <p v-if="nomVueRappelee" class="muted">
      Vue rappelée : <strong>{{ nomVueRappelee }}</strong> — ses mots et ses filtres sont appliqués sous vos droits actuels.
    </p>

    <form class="formulaire" role="search" aria-label="Rechercher dans la veille" @submit.prevent="$emit('soumettre')">
      <div class="champ">
        <label for="recherche-texte">Mots recherchés</label>
        <input
          id="recherche-texte"
          v-model="formulaire.texte"
          type="search"
          maxlength="500"
          autocomplete="off"
          aria-describedby="aide-texte"
        />
        <p id="aide-texte" class="muted">Mots, « "expression exacte" », <code>or</code>, <code>-exclusion</code>.</p>
      </div>

      <div class="filtres">
        <div class="champ">
          <label for="recherche-periode">Période</label>
          <select id="recherche-periode" v-model="formulaire.horizonJours">
            <option v-for="periode in PERIODES" :key="String(periode.jours)" :value="periode.jours">{{ periode.libelle }}</option>
            <option
              v-if="formulaire.horizonJours !== null && !PERIODES.some((periode) => periode.jours === formulaire.horizonJours)"
              :value="formulaire.horizonJours"
            >
              {{ libellePeriode(formulaire.horizonJours) }}
            </option>
          </select>
        </div>

        <div class="champ">
          <label for="recherche-gravite">Gravité minimale</label>
          <select id="recherche-gravite" v-model="formulaire.gravite">
            <option value="">Toutes</option>
            <option v-for="gravite in GRAVITES" :key="gravite.code" :value="gravite.code">{{ gravite.libelle }}</option>
          </select>
        </div>

        <div class="champ">
          <label for="recherche-technologies">Technologies</label>
          <input
            id="recherche-technologies"
            v-model="formulaire.technologies"
            type="text"
            autocomplete="off"
            aria-describedby="aide-technologies"
          />
          <p id="aide-technologies" class="muted">Séparées par des virgules (Oracle, java, npm…).</p>
        </div>
      </div>

      <fieldset class="groupe">
        <legend>Type de contenu</legend>
        <label v-for="typeContenu in TYPES_CONTENU" :key="typeContenu.code" class="case">
          <input v-model="formulaire.types" type="checkbox" :value="typeContenu.code" />
          {{ typeContenu.libelle }}
        </label>
      </fieldset>

      <fieldset class="groupe">
        <legend>Projets</legend>
        <p v-if="optionsProjets.length === 0" class="muted">
          Les projets cités par les résultats s'ajoutent ici ; vous pouvez aussi saisir l'identifiant d'un projet.
        </p>
        <label v-for="projet in optionsProjets" :key="projet.projetId" class="case">
          <input v-model="formulaire.projets" type="checkbox" :value="projet.projetId" />
          {{ projet.projet ?? projet.projetId }}
        </label>
        <div class="ajout-projet">
          <label for="recherche-projet-id">Identifiant de projet</label>
          <input
            id="recherche-projet-id"
            v-model="projetSaisi"
            type="text"
            autocomplete="off"
            :aria-invalid="erreurProjet !== ''"
            :aria-describedby="erreurProjet ? 'erreur-projet' : undefined"
            @keydown.enter.prevent="ajouterProjet"
          />
          <button type="button" class="secondary" @click="ajouterProjet">Ajouter le projet</button>
          <p v-if="erreurProjet" id="erreur-projet" class="erreur" role="alert">{{ erreurProjet }}</p>
        </div>
      </fieldset>

      <div v-if="formulaire.profils.length > 0" class="groupe">
        <p class="muted">Profils de veille de la vue :</p>
        <ul class="profils">
          <li v-for="profil in formulaire.profils" :key="profil">
            {{ profil }}
            <button type="button" class="secondary" :aria-label="`Retirer le profil ${profil}`" @click="retirerProfil(profil)">
              Retirer
            </button>
          </li>
        </ul>
      </div>

      <div class="actions">
        <button type="submit" :disabled="chargement">Rechercher</button>
        <button type="button" class="secondary" @click="reinitialiser">Effacer les filtres</button>
      </div>
    </form>

    <p class="sr-only" role="status" aria-live="polite">{{ annonce }}</p>
  </section>
</template>

<style scoped>
.formulaire { display: grid; gap: 0.75rem; }
.champ { display: grid; gap: 0.25rem; }
.champ p { margin: 0; }
.filtres { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 0.75rem; }
.groupe { border: 1px solid var(--border); border-radius: 8px; padding: 0.5rem 0.75rem; margin: 0; }
.case { display: inline-flex; align-items: center; gap: 0.35rem; margin-right: 1rem; }
.ajout-projet { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-top: 0.5rem; }
.profils { list-style: none; padding: 0; margin: 0; display: grid; gap: 0.35rem; }
input[type='search'], input[type='text'], select {
  font: inherit; padding: 0.35rem 0.5rem; border: 1px solid var(--border); border-radius: 6px;
}
input:focus-visible, select:focus-visible { outline: 2px solid var(--navy); outline-offset: 2px; }
.erreur { color: var(--ko); margin: 0; }
button:disabled { opacity: 0.6; cursor: default; }
</style>
