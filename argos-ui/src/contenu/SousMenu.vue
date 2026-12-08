<script setup lang="ts">
// Sous-menu de la navigation principale (AFF-10) : un bouton qui annonce son état (`aria-expanded`) et montre ou
// masque une liste de liens. Les entrées mènent à des pages : le rôle ARIA `menu` n'est pas employé (design D2).
// Ouverture au clic ou au clavier ; fermeture par Échap (le focus revient au bouton), par le choix d'une entrée (le
// focus revient au bouton), par un clic ailleurs et quand le focus sort du sous-menu. Un seul sous-menu reste ouvert : le clic qui ouvre l'un est un
// clic ailleurs pour les autres. Le bouton porte `aria-current="true"` quand la page affichée est une des siennes ; le
// lien de la page porte `aria-current="page"`.
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { estCourant, groupeCourant, type GroupeNavigation } from './navigation'

const props = defineProps<{ groupe: GroupeNavigation }>()

const route = useRoute()
const ouvert = ref(false)
const racine = ref<HTMLElement | null>(null)
const bouton = ref<HTMLButtonElement | null>(null)

const identifiantListe = `liste-sous-menu-${props.groupe.id}`

function position() {
  return { path: route.path, query: route.query }
}

function ferme(): void {
  ouvert.value = false
}

/** Choix d'une entrée : la liste disparaît avec le lien qui porte le focus, qui revient donc au bouton. */
function choisit(navigate: (clic: MouseEvent) => unknown, clic: MouseEvent): void {
  navigate(clic)
  bouton.value?.focus()
  ferme()
}

/** Clic en dehors du sous-menu : il se ferme. */
function cliqueAilleurs(clic: MouseEvent): void {
  if (ouvert.value && !racine.value?.contains(clic.target as Node | null)) ferme()
}

/** Échap referme et rend le focus au bouton, d'où qu'il vienne du sous-menu. */
function toucheEnfoncee(touche: KeyboardEvent): void {
  if (touche.key !== 'Escape' || !ouvert.value) return
  ferme()
  bouton.value?.focus()
}

/** Le focus quitte le sous-menu (Tab après le dernier lien, Maj+Tab avant le bouton) : il se ferme. */
function focusSorti(focus: FocusEvent): void {
  const destination = focus.relatedTarget as Node | null
  if (ouvert.value && !racine.value?.contains(destination)) ferme()
}

onMounted(() => document.addEventListener('click', cliqueAilleurs))
onBeforeUnmount(() => document.removeEventListener('click', cliqueAilleurs))
</script>

<template>
  <div ref="racine" class="sous-menu" @keydown="toucheEnfoncee" @focusout="focusSorti">
    <button
      ref="bouton"
      type="button"
      class="sous-menu-bouton"
      :data-sous-menu="groupe.id"
      :aria-expanded="ouvert ? 'true' : 'false'"
      :aria-controls="identifiantListe"
      :aria-current="groupeCourant(groupe, position()) ? 'true' : undefined"
      :aria-label="groupe.icone ? groupe.libelle : undefined"
      @click="ouvert = !ouvert"
    >
      <svg
        v-if="groupe.icone"
        class="sous-menu-icone"
        viewBox="0 0 24 24"
        width="20"
        height="20"
        aria-hidden="true"
        focusable="false"
      >
        <path
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          d="M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Zm7.4-3a7.4 7.4 0 0 0-.1-1.2l2-1.6-2-3.4-2.4 1a7.6 7.6 0 0 0-2-1.2L14.5 3h-4l-.4 2.6a7.6 7.6 0 0 0-2 1.2l-2.4-1-2 3.4 2 1.6a7.4 7.4 0 0 0 0 2.4l-2 1.6 2 3.4 2.4-1a7.6 7.6 0 0 0 2 1.2l.4 2.6h4l.4-2.6a7.6 7.6 0 0 0 2-1.2l2.4 1 2-3.4-2-1.6c.1-.4.1-.8.1-1.2Z"
        />
      </svg>
      <template v-else>
        {{ groupe.libelle }}<span class="sous-menu-fleche" aria-hidden="true"> ▾</span>
      </template>
    </button>
    <ul v-if="ouvert" :id="identifiantListe" class="sous-menu-liste" :data-liste-sous-menu="groupe.id">
      <li v-for="lien in groupe.liens" :key="lien.adresse + lien.libelle">
        <RouterLink v-slot="{ href, navigate }" :to="lien.adresse" custom>
          <a
            :href="href"
            :aria-current="estCourant(lien, position()) ? 'page' : undefined"
            @click="choisit(navigate, $event)"
          >
            {{ lien.libelle }}<template v-if="lien.compteur !== null"> ({{ lien.compteur }})</template>
          </a>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>
