<script setup lang="ts">
// « Actualités » (PRF-23) : les éléments qui informent sur ce que la personne suit, à côté de « Ma veille » qui
// restitue ce qui peut demander une action (PRF-21). Vue de la couche contenu : elle lit l'API page par page et
// affiche ce que le serveur renvoie (visibilité, dédoublonnage, thème et tri sont les siens) ; seule la dernière
// lecture lancée est retenue. Titres, extraits et liens viennent des sources : texte échappé, liens `http` et `https`
// seulement. Elles sont celles du profil affiché (PRF-22) et se relisent quand il change. Le filtre en tête propose
// « Tous » et les thèmes non vides avec leur nombre, relus avec chaque page ; le thème choisi est celui de la requête
// `?theme=`. Les actualités se rangent en maçonnerie (AFF-08). Le thème « Cinéma et séries » range les éléments des
// entités suivies en trois sections, avec les mentions de TMDB et de JustWatch (PRF-16) ; le thème « Musique » les range
// en deux sections, Actualités et Parutions, avec la mention de MusicBrainz (ENT-18) ; le thème « Emploi » range les
// baromètres suivis en une section, « Marché du travail », avec la mention de France Travail (EMP-06). Dans toute autre
// liste, la mention complète et le logo de TMDB paraissent dès qu'un élément lu vient de TMDB (ENT-10).
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  estSansTheme,
  THEME_SANS,
  lireActualites,
  lireThemesActualites,
  TAILLE_PAGE_ACTUALITES,
  THEME_CINEMA,
  THEME_EMPLOI,
  THEME_MUSIQUE,
  type PageActualites,
  type ThemeActualitesLu,
} from '../api/actualites'
import { ApiError } from '../api/client'
import PaginationListe from '../contenu/PaginationListe.vue'
import { nombrePages } from '../api/pagination'
import { suiteDeLectures } from '../contenu/lectures'
import { etatProfilAffiche, lireProfils, profilDemande } from '../contenu/profil-affiche'
import { utiliserMaconnerie } from '../mises-en-page/maconnerie'
import {
  ATTRIBUTIONS_CINEMA,
  ATTRIBUTIONS_MUSIQUE,
  porteDonneesTmdb,
  SECTIONS_CINEMA,
  SECTIONS_EMPLOI,
  SECTIONS_MUSIQUE,
} from '../contenu/actualite-affichee'
import ElementActualite from '../contenu/ElementActualite.vue'
import LogoTmdb from '../contenu/LogoTmdb.vue'
import { MENTION_SOURCE_EMPLOI } from '../contenu/marche'
import { cleTheme } from '../contenu/sources-web'

const route = useRoute()
const lue = ref<PageActualites | null>(null)
const chargement = ref(false)
const erreur = ref('')
const pageDemandee = ref(0)
/** Vrai avec le contenu « faits et résumé » (IAG-06) : les actualités sans résumé l'annoncent. */
const resumeAttendu = ref(false)
const titre = ref<HTMLHeadingElement | null>(null)
/** Thèmes non vides du filtre ; une lecture échouée laisse ceux déjà lus (« Tous » reste proposé). */
const themes = ref<readonly ThemeActualitesLu[]>([])
const listeActualites = ref<HTMLElement | null>(null)
utiliserMaconnerie(listeActualites)
let lectureCourante: AbortController | null = null
/** Profil de la dernière lecture lancée. */
let profilLu: string | undefined
/** Vrai tant qu'une lecture attend le profil affiché : elle prendra celui qui arrive, sans être relancée. */
let attendProfil = true
const ouvrirLectureThemes = suiteDeLectures()
const lectureThemes = new AbortController()

const theme = computed(() => (typeof route.query.theme === 'string' && route.query.theme !== '' ? route.query.theme : null))
const titrePage = computed(() => {
  if (theme.value === null) return 'Actualités'
  return `Actualités : ${estSansTheme(theme.value) ? THEME_SANS : theme.value}`
})
/** Thème d'entités : ses sections, sa mention de source et l'invitation d'une section vide ; `null` pour un thème de sources web. */
interface ThemeEntites {
  readonly sections: readonly { code: string; titre: string }[]
  readonly mention: string
  readonly champMention: string
  /** Vrai quand la mention est celle de TMDB, que son logo accompagne (ENT-10). */
  readonly logoTmdb: boolean
  /** Phrase d'invitation, coupée autour du lien vers « Gérer l'actualité » : le lien clôt la phrase ou s'y trouve. */
  readonly invitation: { readonly avant: string; readonly apres: string }
}
const THEMES_ENTITES: Readonly<Record<string, ThemeEntites>> = {
  [THEME_CINEMA]: {
    sections: SECTIONS_CINEMA,
    mention: ATTRIBUTIONS_CINEMA,
    champMention: 'attributions-cinema',
    logoTmdb: true,
    invitation: { avant: 'Suivez des films, des séries ou des personnes pour en recevoir. ', apres: '' },
  },
  [THEME_MUSIQUE]: {
    sections: SECTIONS_MUSIQUE,
    mention: ATTRIBUTIONS_MUSIQUE,
    champMention: 'attributions-musique',
    logoTmdb: false,
    invitation: { avant: 'Suivez des artistes ou des labels pour en recevoir. ', apres: '' },
  },
  [THEME_EMPLOI]: {
    sections: SECTIONS_EMPLOI,
    mention: MENTION_SOURCE_EMPLOI,
    champMention: 'attributions-emploi',
    logoTmdb: false,
    invitation: { avant: 'Suivez un métier dans ', apres: ', famille « Suivre le marché ».' },
  },
}
const themeEntites = computed(() =>
  theme.value !== null && Object.hasOwn(THEMES_ENTITES, theme.value) ? THEMES_ENTITES[theme.value] : null,
)
/**
 * Vrai si l'entrée du filtre est celle que le serveur lit pour le thème demandé : un thème d'entités se compare
 * exactement, « Sans thème » par sa forme canonique, un thème de sources sans égard à la casse (PRF-13).
 */
function estEntreeChoisie(entree: string): boolean {
  if (theme.value === null) return false
  if (theme.value === entree) return true
  if (themeEntites.value !== null || Object.hasOwn(THEMES_ENTITES, entree)) return false
  if (estSansTheme(theme.value)) return estSansTheme(entree)
  return cleTheme(entree) === cleTheme(theme.value)
}
/** Hors du thème « Cinéma et séries », qui la porte déjà : mention et logo de TMDB dès qu'un élément lu en vient (ENT-10). */
const mentionTmdb = computed(() => themeEntites.value?.logoTmdb !== true && porteDonneesTmdb(lue.value?.items ?? []))
const pages = computed(() => nombrePages(lue.value?.total ?? 0, lue.value?.size ?? TAILLE_PAGE_ACTUALITES))
const synthese = computed(() => {
  const total = lue.value?.total ?? 0
  return `${total.toLocaleString('fr-FR')} ${total > 1 ? 'actualités' : 'actualité'}`
})

function message(echec: unknown): string {
  return echec instanceof ApiError ? echec.message : 'Erreur inattendue.'
}

/** Lit la page demandée ; une page vide au-delà de la dernière (liste réduite entre deux lectures) est remplacée par la dernière. */
async function lirePage(numero: number, signal: AbortSignal): Promise<PageActualites> {
  await preferencesLues
  attendProfil = false
  profilLu = profilDemande()
  const demandee = await lireActualites(numero, theme.value, signal, profilLu)
  if (demandee.items.length === 0 && demandee.page > 0 && demandee.total > 0) {
    return lireActualites(nombrePages(demandee.total, demandee.size) - 1, theme.value, signal, profilLu)
  }
  return demandee
}

/** Relit les thèmes du filtre et leurs nombres ; un refus ou une panne du serveur laisse les thèmes déjà lus. */
async function lireThemes(): Promise<void> {
  const estLaDerniere = ouvrirLectureThemes()
  try {
    const lus = await lireThemesActualites(lectureThemes.signal, profilDemande())
    if (estLaDerniere()) themes.value = lus
  } catch (error_) {
    if (lectureThemes.signal.aborted) return
    if (!(error_ instanceof ApiError)) throw error_
  }
}

/** Adresse du filtre d'un thème, `null` pour « Tous ». */
function adresseFiltre(choisi: string | null): { path: string; query: Record<string, string> } {
  return { path: '/actualites', query: choisi === null ? {} : { theme: choisi } }
}

/** Rend faux quand la lecture est abandonnée au profit d'une plus récente. */
async function charger(numero: number): Promise<boolean> {
  lectureCourante?.abort()
  const controleur = new AbortController()
  lectureCourante = controleur
  pageDemandee.value = numero
  chargement.value = true
  erreur.value = ''
  try {
    const page = await lirePage(numero, controleur.signal)
    if (controleur.signal.aborted) return false
    lue.value = page
  } catch (error_) {
    if (controleur.signal.aborted) return false
    lue.value = null
    erreur.value = message(error_)
  }
  chargement.value = false
  return true
}

/** Change de page : le focus revient au titre de la vue, au-dessus de la page lue. */
async function allerPage(numero: number): Promise<void> {
  if (!(await charger(numero))) return
  await nextTick()
  titre.value?.focus({ preventScroll: true })
  titre.value?.scrollIntoView({ block: 'start' })
}

// Les préférences disent le profil affiché et le contenu choisi. Leur lecture échouée laisse l'union des profils actifs et
// les faits seuls (IAG-06-S4) ; la première page ne l'attend pas quand la barre connaît déjà le profil.
const lecturePreferences = new AbortController()
async function appliquerPreferences(): Promise<void> {
  try {
    const preferences = await lireProfils(lecturePreferences.signal)
    resumeAttendu.value = preferences.contenu === 'FAITS_ET_RESUME'
  } catch {
    resumeAttendu.value = false
  }
}
const profilConnu = etatProfilAffiche.affiche !== null
const preferencesAppliquees = appliquerPreferences()
const preferencesLues = profilConnu ? Promise.resolve() : preferencesAppliquees

// Un autre thème relit la première page, sans garder la liste de l'ancien ; le filtre relit ses nombres avec la page.
watch(
  theme,
  async () => {
    lue.value = null
    if (await charger(0)) void lireThemes()
  },
  { immediate: true },
)
// Un autre profil affiché aussi, sans garder les thèmes de l'ancien ; le focus reste sur la liste de la barre.
watch(
  () => etatProfilAffiche.affiche,
  async (affiche) => {
    if (attendProfil || affiche === null || affiche === profilLu) return
    lue.value = null
    themes.value = []
    if (await charger(0)) void lireThemes()
  },
)
/**
 * Relit les préférences avant la page en échec : le profil demandé a pu être désactivé par un autre client du compte. Un
 * autre profil repart de sa première page, avec ses thèmes.
 */
async function reessayer(): Promise<void> {
  attendProfil = true
  await appliquerPreferences()
  const autreProfil = profilDemande() !== profilLu
  if (autreProfil) themes.value = []
  await allerPage(autreProfil ? 0 : pageDemandee.value)
  if (autreProfil) void lireThemes()
}
onUnmounted(() => {
  lectureCourante?.abort()
  lectureThemes.abort()
  lecturePreferences.abort()
})

/** Éléments de la page lue qui appartiennent à une section du thème d'entités. */
function dansSection(code: string): PageActualites['items'] {
  return (lue.value?.items ?? []).filter((actualite) => actualite.section === code)
}
</script>

<template>
  <section class="card" aria-labelledby="titre-actualites">
    <h1 id="titre-actualites" ref="titre" tabindex="-1">{{ titrePage }}</h1>
    <p v-if="lue && lue.total > 0" class="muted" data-champ="synthese-actualites">{{ synthese }}</p>
    <nav class="filtre-themes" aria-label="Thèmes des actualités" data-filtre-themes>
      <ul>
        <li>
          <RouterLink :to="adresseFiltre(null)" :aria-current="theme === null ? 'page' : undefined" data-theme-filtre="">Tous</RouterLink>
        </li>
        <li v-for="entree in themes.filter((candidat) => candidat.total > 0)" :key="entree.theme">
          <RouterLink
            :to="adresseFiltre(entree.theme)"
            :aria-current="estEntreeChoisie(entree.theme) ? 'page' : undefined"
            :data-theme-filtre="entree.theme"
          >
            {{ entree.theme }} ({{ entree.total.toLocaleString('fr-FR') }})
          </RouterLink>
        </li>
      </ul>
    </nav>
    <output v-if="chargement" class="muted" data-champ="chargement">Chargement des actualités…</output>
    <p v-if="erreur" class="status status-down" role="alert">
      {{ erreur }}
      <button type="button" class="secondary" @click="reessayer">Réessayer</button>
    </p>
    <output v-if="lue && !chargement && lue.total === 0 && themeEntites === null" class="vide" data-champ="vide">
      <template v-if="theme === null">
        Aucune actualité <template v-if="etatProfilAffiche.actifs.length > 1">du profil affiché </template>pour l’instant. Choisissez des sujets à suivre pour en recevoir.
        <RouterLink to="/abonner/actualite">Gérer l’actualité</RouterLink>
      </template>
      <template v-else-if="estSansTheme(theme)">
        Aucune actualité des sources sans thème pour l’instant.
        <RouterLink to="/actualites">Toutes les actualités</RouterLink>
      </template>
      <template v-else>
        Aucune actualité dans le thème « {{ theme }} ».
        <RouterLink to="/actualites">Toutes les actualités</RouterLink>
      </template>
    </output>
    <p v-if="themeEntites" class="muted" :data-champ="themeEntites.champMention"><LogoTmdb v-if="themeEntites.logoTmdb" /> {{ themeEntites.mention }}</p>
    <p v-if="mentionTmdb" class="muted" data-champ="attributions-tmdb"><LogoTmdb /> {{ ATTRIBUTIONS_CINEMA }}</p>
  </section>
  <template v-if="themeEntites && lue && !chargement">
    <section v-for="section in themeEntites.sections" :key="section.code" class="card" :data-section="section.code" :aria-labelledby="`titre-${section.code}`">
      <h2 :id="`titre-${section.code}`">{{ section.titre }}</h2>
      <ul v-if="dansSection(section.code).length > 0" class="liste-actualites" :aria-label="section.titre">
        <ElementActualite v-for="actualite in dansSection(section.code)" :key="actualite.id" :actualite="actualite" niveau-titre="h3" :resume-attendu="resumeAttendu" />
      </ul>
      <p v-else class="vide" data-champ="section-vide">
        Aucun élément pour l’instant. {{ themeEntites.invitation.avant
        }}<RouterLink to="/abonner/actualite">Gérer l’actualité</RouterLink>{{ themeEntites.invitation.apres }}
      </p>
    </section>
  </template>
  <ul v-else-if="lue && lue.items.length > 0" ref="listeActualites" class="liste-actualites" aria-label="Actualités">
    <ElementActualite v-for="actualite in lue.items" :key="actualite.id" :actualite="actualite" niveau-titre="h2" :resume-attendu="resumeAttendu" />
  </ul>
  <PaginationListe
    v-if="lue"
    :page="lue.page"
    :pages="pages"
    libelle="Pagination des actualités"
    champ="position-actualites"
    :chargement="chargement"
    @page="allerPage"
  />
</template>

<style scoped>
.filtre-themes ul {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem 0.5rem;
  list-style: none;
  margin: 0.5rem 0;
  padding: 0;
}
.filtre-themes a {
  display: inline-block;
  padding: 0.2rem 0.7rem;
  border: 1px solid var(--teal);
  border-radius: 999px;
  color: var(--teal);
  text-decoration: none;
  overflow-wrap: anywhere;
}
.filtre-themes a[aria-current='page'] {
  background: var(--accent-fond);
  color: var(--sur-accent);
}
</style>
