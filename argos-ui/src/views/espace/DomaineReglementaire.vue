<script setup lang="ts">
// Un domaine réglementaire (REG-12) : ses règles et ses experts, repliés sous son nom. L'administrateur ajoute et retire une
// règle, désigne les experts, renomme et supprime le domaine. Le serveur remplace en bloc les règles et les experts : ils sont
// relus juste avant, pour ne pas effacer ceux qu'un autre administrateur vient d'ajouter.
import { computed, nextTick, ref, watch } from 'vue'
import type { MembreEspace } from '../../api/espaces'
import {
  enregistrerDomaine,
  fetchDomaines,
  remplacerExperts,
  remplacerRegles,
  TYPES_REGLE,
  type DomaineMetier,
  type RegleDomaine,
  type TypeRegle,
} from '../../api/reglementaire'
import { messageEchec } from '../../contenu/alimentation'
import ConfirmationAction from '../../contenu/ConfirmationAction.vue'
import { droitsChanges, nomMembre } from '../../contenu/espaces'
import { comptesADesigner, expertsPossibles, libelleExpert, libelleRegle, libelleTypeRegle } from '../../contenu/reglementaire'
import { suivreDemontage } from '../../contenu/suivi-demontage'
import { redonnerFocusSiPerdu } from '../../focus'

const props = defineProps<{
  espaceId: string
  administrateur: boolean
  domaine: DomaineMetier
  membres: readonly MembreEspace[] | null
  relire: () => Promise<boolean>
  relireEspace: () => Promise<void>
  supprimer: () => Promise<void>
  /** Affiche un refus dans la liste, quand la relecture en a retiré ce domaine. */
  signaler: (message: string) => Promise<void>
}>()

const type = ref<TypeRegle>('MOT_CLE')
const valeur = ref('')
const nom = ref(props.domaine.libelle)
const choisis = ref<string[]>([])
const erreur = ref('')
const annonce = ref('')
const enCours = ref(false)
const resume = ref<HTMLElement | null>(null)
const estDemontee = suivreDemontage()

const possibles = computed(() => (props.membres ? expertsPossibles(props.membres) : []))
const comptesDesignes = computed(() => props.domaine.experts.map((expert) => expert.compteId).join(' '))

watch(comptesDesignes, (comptes) => (choisis.value = comptes ? comptes.split(' ') : []), { immediate: true })
watch(
  () => props.domaine.libelle,
  (libelle) => (nom.value = libelle),
)

function memeRegle(premiere: RegleDomaine, seconde: RegleDomaine): boolean {
  return premiere.type === seconde.type && premiere.valeur === seconde.valeur
}

/** Mène une écriture, puis relit les domaines ; un refus s'affiche et garde la saisie. */
async function ecrire(action: () => Promise<unknown>, reussite: string): Promise<boolean> {
  if (enCours.value) return false
  enCours.value = true
  erreur.value = ''
  annonce.value = ''
  let reussie = false
  try {
    await action()
    reussie = true
    annonce.value = reussite
  } catch (error_) {
    erreur.value = messageEchec(error_)
    if (droitsChanges(error_)) await props.relireEspace()
  }
  await props.relire()
  enCours.value = false
  await nextTick()
  if (!reussie && estDemontee()) await props.signaler(erreur.value)
  return reussie
}

/** Domaine enregistré, relu ; celui de la page s'il n'existe plus : le serveur refusera l'écriture. */
async function domaineActuel(): Promise<DomaineMetier> {
  const domaines = await fetchDomaines(props.espaceId)
  return domaines.find((domaine) => domaine.code === props.domaine.code) ?? props.domaine
}

async function ajouterRegle(): Promise<void> {
  const ajoutee: RegleDomaine = { type: type.value, valeur: valeur.value.trim() }
  const ajout = async () => remplacerRegles(props.espaceId, props.domaine.code, [...(await domaineActuel()).regles, ajoutee])
  if (await ecrire(ajout, `Règle ajoutée : ${libelleRegle(ajoutee)}.`)) valeur.value = ''
}

async function retirerRegle(retiree: RegleDomaine): Promise<void> {
  const retrait = async () => {
    const restantes = (await domaineActuel()).regles.filter((regle) => !memeRegle(regle, retiree))
    return remplacerRegles(props.espaceId, props.domaine.code, restantes)
  }
  if (await ecrire(retrait, `Règle retirée : ${libelleRegle(retiree)}.`)) await redonnerFocusSiPerdu(resume)
}

/** Désigne les personnes cochées et retire les personnes décochées. */
async function designer(): Promise<void> {
  const designation = async () => {
    const { experts: actuels } = await domaineActuel()
    const comptes = comptesADesigner(possibles.value, { affiches: props.domaine.experts, actuels }, choisis.value)
    return remplacerExperts(props.espaceId, props.domaine.code, comptes)
  }
  await ecrire(designation, 'Experts enregistrés.')
}

async function renommer(): Promise<void> {
  const libelle = nom.value.trim()
  await ecrire(() => enregistrerDomaine(props.espaceId, props.domaine.code, libelle), 'Nom enregistré.')
}
</script>

<template>
  <details class="domaine">
    <summary ref="resume">
      <strong>{{ domaine.libelle }}</strong>
      <span class="muted"> · règles : {{ domaine.regles.length }} · experts : {{ domaine.experts.length }}</span>
    </summary>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="domaine">{{ erreur }}</p>
    <output class="muted" aria-live="polite" data-annonce-domaine>{{ annonce }}</output>

    <h3>Règles</h3>
    <p v-if="domaine.regles.length === 0" class="muted">Aucune règle : seule l’IA, si elle est active, peut proposer un texte pour ce domaine.</p>
    <ul v-else class="lignes" data-liste="regles">
      <li v-for="regle in domaine.regles" :key="`${regle.type} ${regle.valeur}`" class="ligne">
        <span class="nom">{{ libelleRegle(regle) }}</span>
        <button
          v-if="administrateur"
          type="button"
          class="secondary"
          :aria-disabled="enCours ? 'true' : undefined"
          @click="retirerRegle(regle)"
        >
          Retirer<span class="sr-only"> la règle {{ libelleRegle(regle) }}</span>
        </button>
      </li>
    </ul>
    <form v-if="administrateur" novalidate class="saisie" data-formulaire="regle" @submit.prevent="ajouterRegle">
      <label :for="`regle-type-${domaine.code}`">Type de règle</label>
      <select :id="`regle-type-${domaine.code}`" v-model="type">
        <option v-for="propose in TYPES_REGLE" :key="propose" :value="propose">{{ libelleTypeRegle(propose) }}</option>
      </select>
      <label :for="`regle-valeur-${domaine.code}`">Valeur</label>
      <input :id="`regle-valeur-${domaine.code}`" v-model="valeur" type="text" maxlength="200" autocomplete="off" required />
      <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Ajouter la règle</button>
    </form>

    <h3>Experts</h3>
    <p v-if="domaine.experts.length === 0" class="muted">Aucun expert : aucune fiche ne peut être validée.</p>
    <ul v-else data-liste="experts">
      <li v-for="expert in domaine.experts" :key="expert.compteId">{{ libelleExpert(expert, membres) }}</li>
    </ul>
    <template v-if="administrateur">
      <form v-if="possibles.length > 0" novalidate data-formulaire="experts" @submit.prevent="designer">
        <fieldset>
          <legend>Désigner les experts de « {{ domaine.libelle }} »</legend>
          <label v-for="membre in possibles" :key="membre.compteId" class="choix">
            <input v-model="choisis" type="checkbox" :value="membre.compteId" /> {{ nomMembre(membre) }}
          </label>
        </fieldset>
        <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Enregistrer les experts</button>
      </form>

      <h3>Nom et suppression</h3>
      <form novalidate class="saisie" data-formulaire="nom-domaine" @submit.prevent="renommer">
        <label :for="`domaine-nom-${domaine.code}`">Nom</label>
        <input :id="`domaine-nom-${domaine.code}`" v-model="nom" type="text" maxlength="200" autocomplete="off" required />
        <button type="submit" :aria-disabled="enCours ? 'true' : undefined">
          Renommer<span class="sr-only"> le domaine {{ domaine.libelle }}</span>
        </button>
      </form>
      <ConfirmationAction
        libelle="Supprimer le domaine"
        :precision="domaine.libelle"
        :question="`Supprimer « ${domaine.libelle} » ? Ses règles, ses experts et ses rattachements aux fiches disparaissent.`"
        confirmer="Confirmer la suppression"
        :agir="supprimer"
      />
    </template>
  </details>
</template>

<style scoped src="./listes.css"></style>
<style scoped>
.domaine { flex: 1 1 100%; min-width: 0; }
summary { cursor: pointer; overflow-wrap: anywhere; }
h3 { margin: 1rem 0 0.35rem; font-size: 1rem; }
fieldset { border: 1px solid var(--border); border-radius: 8px; margin: 0 0 0.5rem; min-width: 0; }
.choix { display: block; padding: 0.25rem 0; overflow-wrap: anywhere; }
</style>
