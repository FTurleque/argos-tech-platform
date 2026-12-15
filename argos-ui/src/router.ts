import { createRouter, createWebHashHistory, type RouteComponent, type RouteRecordRaw } from 'vue-router'
import { chargerVue } from './contenu/chargement-vues'
import AbonnementsView from './views/AbonnementsView.vue'
import ActualitesView from './views/ActualitesView.vue'
import AlertesView from './views/AlertesView.vue'
import CompteNonCreeView from './views/CompteNonCreeView.vue'
import ConnexionView from './views/ConnexionView.vue'
import GererActualiteView from './views/GererActualiteView.vue'
import GererVeilleView from './views/GererVeilleView.vue'
import InventaireView from './views/InventaireView.vue'
import ProfilView from './views/ProfilView.vue'
import SignalView from './views/SignalView.vue'
import SourcesWebView from './views/SourcesWebView.vue'
import VeilleView from './views/VeilleView.vue'

// Vues rares (exploitation, espaces, recherche, aide, réglages) : chargées à la demande, hors du paquet initial (arc42 §8.10).
const AffichageView = () => import('./views/AffichageView.vue')
const AProposView = () => import('./views/AProposView.vue')
const EspacesView = () => import('./views/EspacesView.vue')
const EspaceView = () => import('./views/EspaceView.vue')
const GuideView = () => import('./views/GuideView.vue')
const IntegriteImpactsView = () => import('./views/IntegriteImpactsView.vue')
const RadarView = () => import('./views/RadarView.vue')
const RechercheView = () => import('./views/RechercheView.vue')
const ReglagesPosteView = () => import('./views/ReglagesPosteView.vue')
const SourcesOfficiellesView = () => import('./views/SourcesOfficiellesView.vue')

declare module 'vue-router' {
  interface RouteMeta {
    /** Vue accessible sans session (ACC-07) ; toute autre vue exige une session. */
    public?: boolean
  }
}

/** Vue chargée à la demande : fonction d'importation de son fichier, résolue à sa première ouverture. */
type VueDifferee = () => Promise<RouteComponent | { default: RouteComponent }>

/**
 * Une vue, ou la fonction qui la charge, et ses adresses indexées par nom de route : une vue de liste a aussi l'adresse
 * d'un élément.
 */
type VueAdressee = readonly [vue: RouteComponent | VueDifferee, adresses: Readonly<Record<string, string>>]

/** Vues accessibles sans session (ACC-07) : « ARGOS en bref », guide, connexion et refus d'un compte non créé. */
const VUES_PUBLIQUES: readonly VueAdressee[] = [
  [AProposView, { 'a-propos': '/a-propos' }],
  [GuideView, { guide: '/a-propos/guide' }],
  [ConnexionView, { connexion: '/connexion' }],
  [CompteNonCreeView, { 'compte-non-cree': '/compte-non-cree' }],
]

/** Vues qui exigent une session. */
const VUES_PROTEGEES: readonly VueAdressee[] = [
  [AbonnementsView, { abonnements: '/abonnements' }],
  [ActualitesView, { actualites: '/actualites' }],
  [AffichageView, { affichage: '/affichage' }],
  [AlertesView, { alertes: '/alertes', alerte: '/alertes/:id' }],
  [EspacesView, { espaces: '/espaces' }],
  [EspaceView, { espace: '/espaces/:id' }],
  [GererActualiteView, { 'gerer-actualite': '/abonner/actualite' }],
  [GererVeilleView, { 'gerer-veille': '/abonner/veille' }],
  [IntegriteImpactsView, { 'integrite-impacts': '/exploitation/integrite' }],
  [InventaireView, { inventaire: '/inventaire', 'inventaire-projet': '/inventaire/:id' }],
  [ReglagesPosteView, { poste: '/poste' }],
  [RechercheView, { recherche: '/recherche', 'vue-recherche': '/recherche/vues/:id' }],
  [VeilleView, { veille: '/veille' }],
  [SignalView, { signal: '/signaux/:id' }],
  [SourcesOfficiellesView, { 'sources-officielles': '/exploitation/sources' }],
  [SourcesWebView, { sources: '/sources' }],
  [RadarView, { 'radar-espace': '/espaces/:id/radar' }],
  [ProfilView, { profil: '/profil', opportunite: '/profils/artiste/opportunites/:id' }],
]

/** Adresses qui mènent à une autre vue : elles restent valables pour qui les a mémorisées (ACC-07, PRF-19). */
const REDIRECTIONS: readonly RouteRecordRaw[] = [
  // L'application s'ouvre sur « Ma veille » ; sans session, la garde mène à la connexion.
  { path: '/', redirect: '/veille' },
  { path: '/veille/profils', redirect: '/profil' },
  { path: '/profils/artiste', redirect: '/profil' },
  // `#/decouvrir` mène au catalogue des sujets, « Gérer ma veille » (AFF-10-S5).
  { path: '/decouvrir', redirect: '/abonner/veille' },
]

/**
 * Fonction d'importation, reconnue comme vue-router le fait : une fonction sans les marques d'un composant (`props`,
 * `displayName`, options d'un composant monofichier).
 */
function estDifferee(vue: RouteComponent | VueDifferee): vue is VueDifferee {
  return typeof vue === 'function' && !('props' in vue) && !('displayName' in vue) && !('__vccOpts' in vue)
}

/**
 * Une route par adresse de chaque vue ; les vues publiques portent `meta.public`. Le chargement d'une vue différée est
 * suivi par `contenu/chargement-vues.ts`, qui affiche son échec.
 */
function routes(vues: readonly VueAdressee[], publique: boolean): RouteRecordRaw[] {
  return vues.flatMap(([vue, adresses]) => {
    const component = estDifferee(vue) ? chargerVue(vue) : vue
    return Object.entries(adresses).map(([name, path]): RouteRecordRaw =>
      (publique ? { path, name, component, meta: { public: true } } : { path, name, component }))
  })
}

/** Routes de l'IHM : vues publiques puis protégées (reprises par les tests de composants avec un historique en mémoire). */
export const ROUTES_IHM: readonly RouteRecordRaw[] = [
  ...routes(VUES_PUBLIQUES, true),
  ...routes(VUES_PROTEGEES, false),
  ...REDIRECTIONS,
]

// Historique par « hash » : fonctionne aussi bien servi par un serveur web que chargé par le desktop.
// La garde des vues est posée par installerSession (session/session.ts).
export const router = createRouter({
  history: createWebHashHistory(),
  routes: [...ROUTES_IHM],
})
