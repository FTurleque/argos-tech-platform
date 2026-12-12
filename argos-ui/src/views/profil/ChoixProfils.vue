<script setup lang="ts">
// Choix des profils de veille actifs (PRF-01), première section de la page « Profil » : profils publiés au
// catalogue, préférences enregistrées sur le serveur. Chaque clic envoie l'ensemble complet des profils demandés ; le serveur décide seul de
// sa validité (profils publiés, au moins un profil actif) et l'IHM affiche son refus tel quel (arc42 §5.1).
// La mise en page se choisit dans la vue « Mise en page » (AffichageView). Les profils actifs lus sont signalés à
// la page, qui en déduit les sections à montrer (PRF-19), même sans catalogue ; `null` quand les préférences ne se
// lisent pas.
import { computed, onMounted, ref, watch } from 'vue'
import { ApiError } from '../../api/client'
import {
  choisirProfils,
  lireCatalogueProfils,
  type PreferencesEffectives,
  type ProfilCatalogue,
} from '../../api/veille'
import { lireProfils, retenirProfils } from '../../contenu/profil-affiche'
import { basculerProfil, libelleProfil, messageErreurVeille } from '../../contenu/veille-profils'

const emit = defineEmits<{ lus: [profilsActifs: readonly string[] | null] }>()

const catalogue = ref<ProfilCatalogue[]>([])
const preferences = ref<PreferencesEffectives | null>(null)
const erreur = ref('')
const annonce = ref('')
const enCours = ref(false)

const actifs = computed(() => preferences.value?.profilsActifs ?? [])
const indisponibles = computed(() => preferences.value?.profilsIndisponibles ?? [])

watch(preferences, (lues) => emit('lus', lues?.profilsActifs ?? null))

function message(operation: 'profils' | 'choix', echec: unknown): string {
  return echec instanceof ApiError ? messageErreurVeille(operation, echec.status, echec.message) : 'Erreur inattendue.'
}

async function charger(): Promise<void> {
  erreur.value = ''
  const lecturePreferences = lireProfils()
  void lecturePreferences.then(
    (lues) => emit('lus', lues.profilsActifs),
    () => emit('lus', null),
  )
  try {
    const [profils, prefs] = await Promise.all([lireCatalogueProfils(), lecturePreferences])
    catalogue.value = profils
    preferences.value = prefs
  } catch (error_) {
    erreur.value = message('profils', error_)
  }
}

// Pendant l'enregistrement, le bouton reste focalisable (`aria-disabled`, pas `disabled`) : le focus clavier
// ne retombe pas sur la page ; ce garde ignore les clics.
async function basculer(identifiant: string): Promise<void> {
  if (!preferences.value || enCours.value) return
  enCours.value = true
  erreur.value = ''
  annonce.value = ''
  try {
    const enregistrees = await choisirProfils(basculerProfil(actifs.value, identifiant))
    retenirProfils(enregistrees)
    preferences.value = enregistrees
    annonce.value = `Profils actifs enregistrés : ${actifs.value.map((profil) => libelleProfil(profil, catalogue.value)).join(', ')}.`
  } catch (error_) {
    erreur.value = message('choix', error_)
  } finally {
    enCours.value = false
  }
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-profils">
    <h1 id="titre-profils">Profil</h1>
    <h2>Vos profils de veille</h2>
    <p class="muted">
      Ils décident de ce qu’Argos surveille pour vous. Vous pouvez en cumuler plusieurs ; ils ne changent pas vos
      droits d’accès. Vos choix sont enregistrés sur le serveur : vous les retrouvez dans le portail web et dans
      l’application desktop.
    </p>
    <output v-if="!preferences && !erreur" class="muted">Chargement de vos profils…</output>
    <output v-if="preferences?.profilsParDefaut" class="muted">
      Aucun profil choisi : les profils par défaut de la plateforme s’appliquent.
    </output>
    <output v-if="indisponibles.length" class="status status-down">
      Profils retirés du catalogue, ignorés : {{ indisponibles.join(', ') }}.
    </output>
    <p v-if="erreur" class="status status-down" role="alert">{{ erreur }}</p>
    <p v-if="erreur && !preferences">
      <button type="button" class="secondary" @click="charger">Réessayer</button>
    </p>
    <output class="sr-only" aria-live="polite">{{ annonce }}</output>

    <ul v-if="preferences" class="profils">
      <li v-for="profil in catalogue" :key="profil.identifiant">
        <button
          type="button"
          class="profil"
          :class="{ actif: actifs.includes(profil.identifiant) }"
          :aria-pressed="actifs.includes(profil.identifiant)"
          :aria-disabled="enCours"
          @click="basculer(profil.identifiant)"
        >
          <span class="coche" aria-hidden="true">{{ actifs.includes(profil.identifiant) ? '✓' : '' }}</span>
          <span class="texte">
            <span class="nom">{{ profil.libelle }}</span>
            <span class="description">{{ profil.description }}</span>
            <span v-if="profil.rubriques.length" class="rubriques">
              Rubriques : {{ profil.rubriques.map((rubrique) => rubrique.libelle).join(', ') }}
            </span>
          </span>
        </button>
      </li>
    </ul>
    <p class="muted">
      <RouterLink to="/veille">Voir ma veille</RouterLink> ·
      <RouterLink to="/affichage">Choisir la mise en page</RouterLink>
    </p>
  </section>
</template>

<style scoped>
.profils {
  list-style: none;
  margin: 1rem 0;
  padding: 0;
  display: grid;
  gap: 0.75rem;
}
.profil {
  display: flex;
  align-items: flex-start;
  gap: 0.75rem;
  width: 100%;
  text-align: left;
  padding: 0.85rem 1rem;
  border: 2px solid var(--muted);
  border-radius: 8px;
  background: var(--card);
  color: var(--text);
  font: inherit;
  cursor: pointer;
}
.profil.actif {
  border-color: var(--teal);
  background: var(--teal-soft);
}
.profil[aria-disabled='true'] {
  cursor: progress;
}
.profil:focus-visible {
  outline: 3px solid var(--navy);
  outline-offset: 2px;
}
.coche {
  flex: none;
  width: 1.4rem;
  height: 1.4rem;
  border: 2px solid var(--teal);
  border-radius: 4px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--card);
  background: var(--card);
  font-weight: 700;
}
.profil.actif .coche {
  background: var(--teal);
}
.texte {
  display: grid;
  gap: 0.2rem;
}
.nom {
  font-weight: 600;
}
.description,
.rubriques {
  color: var(--muted);
  font-size: 0.9em;
}
</style>
