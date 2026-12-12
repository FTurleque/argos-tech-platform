<script setup lang="ts">
// Bouton de thème de la barre (AFF-12-S1, AFF-12-S4), à gauche de l'icône de paramétrage. Son nom accessible dit le
// thème appliqué et le choix du compte ; il annonce son état (`aria-expanded`) et montre les trois choix, chacun
// `aria-pressed` selon le choix courant. Ouverture au clic ou au clavier ; fermeture par Échap et par un choix (le
// focus revient au bouton), par un clic ailleurs et quand le focus sort du composant. Le choix s'enregistre sur le
// compte et s'applique sans rechargement ; un refus garde le thème courant et s'affiche sous les choix. Pendant l'envoi,
// les choix restent focalisables (`aria-disabled`, et non `disabled` qui ferait perdre le focus) et ne répondent pas.
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ApiError } from '../api/client'
import { CHOIX_THEMES, LIBELLES_THEMES, choisirEtAppliquerTheme, etatTheme, type ChoixTheme } from '../theme'

const ouvert = ref(false)
const enCours = ref(false)
const erreur = ref('')
const racine = ref<HTMLElement | null>(null)
const bouton = ref<HTMLButtonElement | null>(null)

const identifiantChoix = 'choix-theme'

/** « Thème appliqué : Sombre » ; en mode « Système », le choix suit entre parenthèses. */
const nomAccessible = computed(() => {
  const applique = etatTheme.applique === 'sombre' ? LIBELLES_THEMES.SOMBRE : LIBELLES_THEMES.CLAIR
  const suiteSysteme = etatTheme.choix === 'SYSTEME' ? ` (${LIBELLES_THEMES.SYSTEME})` : ''
  return `Thème appliqué : ${applique}${suiteSysteme}`
})

function ferme(): void {
  ouvert.value = false
  erreur.value = ''
}

async function choisit(choix: ChoixTheme): Promise<void> {
  if (enCours.value) return
  enCours.value = true
  erreur.value = ''
  try {
    await choisirEtAppliquerTheme(choix)
    bouton.value?.focus()
    ferme()
  } catch (echec) {
    erreur.value = echec instanceof ApiError ? echec.message : 'Le thème n’a pas pu être enregistré.'
  } finally {
    enCours.value = false
  }
}

function cliqueAilleurs(clic: MouseEvent): void {
  if (ouvert.value && !racine.value?.contains(clic.target as Node | null)) ferme()
}

function toucheEnfoncee(touche: KeyboardEvent): void {
  if (touche.key !== 'Escape' || !ouvert.value) return
  ferme()
  bouton.value?.focus()
}

function focusSorti(focus: FocusEvent): void {
  if (ouvert.value && !enCours.value && !racine.value?.contains(focus.relatedTarget as Node | null)) ferme()
}

onMounted(() => document.addEventListener('click', cliqueAilleurs))
onBeforeUnmount(() => document.removeEventListener('click', cliqueAilleurs))
</script>

<template>
  <div ref="racine" class="choix-theme" @keydown="toucheEnfoncee" @focusout="focusSorti">
    <button
      ref="bouton"
      type="button"
      class="bouton-theme"
      :aria-label="nomAccessible"
      :aria-expanded="ouvert ? 'true' : 'false'"
      :aria-controls="ouvert ? identifiantChoix : undefined"
      @click="ouvert = !ouvert"
    >
      <svg class="sous-menu-icone" viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" focusable="false">
        <circle cx="12" cy="12" r="8.5" fill="none" stroke="currentColor" stroke-width="2" />
        <path d="M12 3.5a8.5 8.5 0 0 1 0 17Z" fill="currentColor" />
      </svg>
    </button>
    <div v-if="ouvert" :id="identifiantChoix" class="choix-theme-liste">
      <ul>
        <li v-for="choix in CHOIX_THEMES" :key="choix">
          <button
            type="button"
            :aria-pressed="etatTheme.choix === choix ? 'true' : 'false'"
            :aria-disabled="enCours ? 'true' : undefined"
            @click="choisit(choix)"
          >
            {{ LIBELLES_THEMES[choix] }}
          </button>
        </li>
      </ul>
      <p v-if="erreur" role="alert">{{ erreur }}</p>
    </div>
  </div>
</template>
