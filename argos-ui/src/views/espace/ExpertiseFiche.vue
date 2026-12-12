<script setup lang="ts">
// Commandes de l'expert sur une fiche (REG-13). En attente : corriger, valider, rejeter avec un motif. Validée : avancer le
// suivi et associer une demande d'évolution. Une décision est définitive : elle se confirme, et une correction non
// enregistrée retient la validation. Après un refus, la fiche est relue si elle a pu changer ; les champs saisis sont gardés.
import { computed, nextTick, ref, watch } from 'vue'
import {
  associerDemande,
  avancerFiche,
  corrigerFiche,
  rejeterFiche,
  validerFiche,
  type DomaineMetier,
  type EtatSuivi,
  type FicheAnalyse,
} from '../../api/reglementaire'
import { STATUT_CONFLIT } from '../../api/statuts-http'
import { messageEchec } from '../../contenu/alimentation'
import ConfirmationAction from '../../contenu/ConfirmationAction.vue'
import { droitsChanges } from '../../contenu/espaces'
import {
  accepteDemande,
  correctionDeSaisie,
  etapesSuivantes,
  libelleSuivi,
  reporterSaisie,
  saisieDeFiche,
} from '../../contenu/reglementaire'
import { suivreDemontage } from '../../contenu/suivi-demontage'
import { dateLisible } from '../../contenu/veille-profils'

const props = defineProps<{
  fiche: FicheAnalyse
  domaines: readonly DomaineMetier[] | null
  erreurDomaines: string
  reessayerDomaines: (cible: HTMLElement | null) => Promise<void>
  /** Montre la fiche rendue par le serveur. */
  remplacer: (modifiee: FicheAnalyse) => Promise<void>
  relireFiche: () => Promise<void>
  relireEspace: () => Promise<void>
  /** Affiche un refus à la place de ces commandes, quand la fiche relue les retire. */
  signaler: (message: string) => void
}>()

const saisie = ref(saisieDeFiche(props.fiche))
const motif = ref('')
const adresse = ref(props.fiche.demande?.adresse ?? '')
const erreur = ref('')
const annonce = ref('')
const enCours = ref(false)
const titre = ref<HTMLElement | null>(null)
const champDate = ref<HTMLInputElement | null>(null)
const estDemontee = suivreDemontage()

const enAttente = computed(() => props.fiche.etatValidation === 'EN_ATTENTE_VALIDATION')
const etapes = computed(() => (props.fiche.etatValidation === 'VALIDEE' ? etapesSuivantes(props.fiche.etatSuivi) : []))
const demandeAdmise = computed(() => props.fiche.etatValidation === 'VALIDEE' && accepteDemande(props.fiche.etatSuivi))

// La saisie suit la fiche relue, sauf dans les champs que la personne a modifiés.
watch(
  () => props.fiche,
  (nouvelle, ancienne) => {
    saisie.value = reporterSaisie(ancienne, nouvelle, saisie.value)
    if (adresse.value === (ancienne.demande?.adresse ?? '')) adresse.value = nouvelle.demande?.adresse ?? ''
  },
)

/** Mène une action de l'expert et montre la fiche rendue ; vrai si le serveur l'a acceptée. */
async function agir(action: () => Promise<FicheAnalyse>, reussite: string): Promise<boolean> {
  if (enCours.value) return false
  enCours.value = true
  erreur.value = ''
  annonce.value = ''
  try {
    const modifiee = await action()
    if (estDemontee()) return false
    annonce.value = reussite
    await props.remplacer(modifiee)
    return true
  } catch (error_) {
    if (estDemontee()) return false
    erreur.value = messageEchec(error_)
    await relireSiChangee(error_)
    await nextTick()
    if (estDemontee()) props.signaler(erreur.value)
    return false
  } finally {
    enCours.value = false
  }
}

async function relireSiChangee(echec: unknown): Promise<void> {
  if (droitsChanges(echec)) await Promise.all([props.relireEspace(), props.relireFiche()])
  else if ((echec as { status?: number } | null)?.status === STATUT_CONFLIT) await props.relireFiche()
}

/** Dit qu'une date est commencée sans être complète : le champ la rend vide, ce qui vaudrait « à confirmer ». */
function dateIncomplete(): boolean {
  if (!champDate.value?.validity.badInput) return false
  annonce.value = ''
  erreur.value = 'Complétez la date d’entrée en vigueur, ou videz-la si elle reste à confirmer.'
  champDate.value.focus()
  return true
}

async function corriger(): Promise<void> {
  if (dateIncomplete()) return
  const correction = correctionDeSaisie(props.fiche, saisie.value)
  if (!correction) {
    erreur.value = ''
    annonce.value = 'Aucune modification à enregistrer.'
    return
  }
  const envoyee = JSON.stringify(saisie.value)
  const corrigee = await agir(() => corrigerFiche(props.fiche.id, correction), 'Correction enregistrée.')
  if (corrigee && JSON.stringify(saisie.value) === envoyee) saisie.value = saisieDeFiche(props.fiche)
}

async function valider(): Promise<void> {
  if (dateIncomplete()) return
  if (correctionDeSaisie(props.fiche, saisie.value)) {
    annonce.value = ''
    erreur.value = 'Enregistrez d’abord votre correction : la validation porte sur la fiche enregistrée.'
    return
  }
  await agir(() => validerFiche(props.fiche.id), 'Fiche validée : les membres de l’espace la voient.')
}

async function rejeter(): Promise<void> {
  await agir(() => rejeterFiche(props.fiche.id, motif.value.trim()), 'Fiche rejetée : elle ne sera pas diffusée.')
}

async function avancer(etat: EtatSuivi): Promise<void> {
  await agir(() => avancerFiche(props.fiche.id, etat), `Suivi : ${libelleSuivi(etat)}.`)
}

async function associer(): Promise<void> {
  await agir(() => associerDemande(props.fiche.id, adresse.value.trim()), 'Demande d’évolution associée.')
}
</script>

<template>
  <section class="expertise" aria-labelledby="titre-expertise" data-expertise>
    <h3 id="titre-expertise" ref="titre" tabindex="-1">Expertise</h3>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="expertise">{{ erreur }}</p>
    <output class="muted" aria-live="polite" data-annonce-expertise>{{ annonce }}</output>

    <template v-if="enAttente">
      <form novalidate class="correction" data-formulaire="correction" @submit.prevent="corriger">
        <label for="correction-resume">Résumé</label>
        <textarea id="correction-resume" v-model="saisie.resume" rows="5" maxlength="2000"></textarea>
        <label for="correction-date">Date d’entrée en vigueur</label>
        <input id="correction-date" ref="champDate" v-model="saisie.dateEffet" type="date" aria-describedby="aide-date" />
        <p id="aide-date" class="muted">Laissez la date vide si elle reste à confirmer.</p>
        <button v-if="fiche.dateEffetIa" type="button" class="secondary" data-date-ia @click="saisie.dateEffet = fiche.dateEffetIa">
          Reprendre la date proposée par l’IA : {{ dateLisible(fiche.dateEffetIa) }}
        </button>
        <p v-if="erreurDomaines" class="status status-down" role="alert" data-erreur="domaines-fiche">
          {{ erreurDomaines }}
          <button type="button" class="secondary" @click="reessayerDomaines(titre)">Réessayer</button>
        </p>
        <fieldset v-if="domaines && domaines.length > 0">
          <legend>Domaines</legend>
          <label v-for="domaine in domaines" :key="domaine.code" class="choix">
            <input v-model="saisie.domaines" type="checkbox" :value="domaine.code" /> {{ domaine.libelle }}
          </label>
        </fieldset>
        <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Enregistrer la correction</button>
      </form>
      <div class="decision" data-decision="validation">
        <ConfirmationAction
          libelle="Valider la fiche"
          question="Valider cette fiche ? Tous les membres de l’espace la verront, et elle ne se corrigera plus."
          confirmer="Confirmer la validation"
          :agir="valider"
        />
      </div>
      <div class="decision saisie" data-decision="rejet">
        <label for="rejet-motif">Motif du rejet</label>
        <input
          id="rejet-motif"
          v-model="motif"
          type="text"
          maxlength="500"
          autocomplete="off"
          aria-describedby="aide-rejet"
          required
        />
        <ConfirmationAction
          libelle="Rejeter la fiche"
          question="Rejeter cette fiche ? Elle ne sera jamais diffusée ; une correction non enregistrée est perdue."
          confirmer="Confirmer le rejet"
          :agir="rejeter"
        />
        <p id="aide-rejet" class="muted aide">Un rejet est définitif : la fiche ne sera jamais diffusée.</p>
      </div>
    </template>

    <div v-for="etape in etapes" :key="etape" class="decision" :data-etape="etape">
      <ConfirmationAction
        :libelle="`Passer à « ${libelleSuivi(etape)} »`"
        :question="`Passer le texte à « ${libelleSuivi(etape)} » ? Le suivi ne revient pas en arrière.`"
        confirmer="Confirmer"
        :agir="() => avancer(etape)"
      />
    </div>
    <form v-if="demandeAdmise" novalidate class="decision saisie" data-formulaire="demande" @submit.prevent="associer">
      <label for="demande-adresse">Ticket ou demande de fusion GitHub ou GitLab</label>
      <input id="demande-adresse" v-model="adresse" type="url" autocomplete="off" aria-describedby="aide-demande" required />
      <button type="submit" :aria-disabled="enCours ? 'true' : undefined">Associer la demande</button>
      <p id="aide-demande" class="muted aide">Le passage à « spécifié » exige une demande d’évolution.</p>
    </form>
  </section>
</template>

<style scoped src="./listes.css"></style>
<style scoped>
.expertise { margin-top: 1rem; padding-top: 0.5rem; border-top: 1px solid var(--border); }
h3 { margin: 0.5rem 0 0.35rem; font-size: 1rem; }
.correction { display: grid; gap: 0.35rem; justify-items: start; }
.correction textarea { width: 100%; box-sizing: border-box; font: inherit; }
.correction p { margin: 0; }
.decision { margin-top: 0.75rem; }
fieldset { border: 1px solid var(--border); border-radius: 8px; margin: 0 0 0.5rem; min-width: 0; }
.choix { display: block; padding: 0.25rem 0; overflow-wrap: anywhere; }
.aide { flex: 1 0 100%; margin: 0; }
</style>
