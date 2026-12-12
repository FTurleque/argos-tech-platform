<script setup lang="ts">
// Calendrier des entrées en vigueur d'un espace (REG-13-S5) : fiches validées et datées des douze mois à venir, par pages,
// dans l'ordre rendu par le serveur.
import { computed, onMounted, ref } from 'vue'
import { fetchCalendrier, type PageCalendrier } from '../../api/reglementaire'
import { nombrePages } from '../../api/pagination'
import { lectureDeVue } from '../../contenu/lecture-vue'
import PaginationListe from '../../contenu/PaginationListe.vue'
import { libelleDateEffet } from '../../contenu/reglementaire'

const props = defineProps<{ espaceId: string }>()

const liste = ref<PageCalendrier | null>(null)
const pageDemandee = ref(0)
const titre = ref<HTMLElement | null>(null)
const pages = computed(() => (liste.value ? nombrePages(liste.value.total, liste.value.size) : 0))

const { erreur, enCours, charger, reessayer } = lectureDeVue(
  () => fetchCalendrier(props.espaceId, pageDemandee.value),
  (lue) => (liste.value = lue),
)

async function allerPage(page: number): Promise<void> {
  pageDemandee.value = page
  await charger()
}

onMounted(charger)
</script>

<template>
  <section class="card" aria-labelledby="titre-calendrier">
    <h2 id="titre-calendrier" ref="titre" tabindex="-1">Calendrier des entrées en vigueur</h2>
    <p class="muted">Fiches validées dont la date d’effet est connue, pour les douze mois à venir.</p>
    <p v-if="erreur" class="status status-down" role="alert" data-erreur="calendrier">
      {{ erreur }}
      <button type="button" class="secondary" @click="reessayer(titre)">Réessayer</button>
    </p>
    <output v-else-if="!liste" class="muted">Chargement du calendrier…</output>
    <template v-if="liste">
      <p v-if="liste.total === 0" class="muted" data-calendrier-vide>Aucune entrée en vigueur prévue.</p>
      <ol v-else class="lignes" data-liste="calendrier">
        <li v-for="fiche in liste.items" :key="fiche.id" class="ligne">
          <strong data-champ="date">{{ libelleDateEffet(fiche) }}</strong>
          <RouterLink
            class="nom"
            :to="{ path: `/espaces/${espaceId}`, query: { partie: 'reglementaire', fiche: fiche.id } }"
          >
            {{ fiche.texte.titre }}
          </RouterLink>
        </li>
      </ol>
      <PaginationListe
        :page="liste.page"
        :pages="pages"
        libelle="Pages du calendrier"
        champ="page-calendrier"
        :chargement="enCours"
        annonce
        @page="allerPage"
      />
    </template>
  </section>
</template>

<style scoped src="./listes.css"></style>
