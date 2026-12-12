// Banc d'essai de la barre du haut (voir banc/barre.html) : le cadre réel de l'application (App.vue et sa
// feuille de style) avec une session factice et des vues vides, aucune requête au serveur. `profils=deux` ouvre la session
// d'un compte à deux profils actifs, dont les lectures sont simulées : la barre porte alors la liste « Profil » (PRF-22).
import { createApp, h as creerNoeud } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../src/App.vue'
import '../src/assets/main.css'
import '../src/assets/theme.css'
import { ROUTES_IHM } from '../src/router'
import { etatSession } from '../src/session/session'
import { installerTheme } from '../src/theme'

const session = new URLSearchParams(window.location.search).get('session')
const ouverte = session === 'ouverte'
const expiree = session === 'expiree'
if (expiree) etatSession.etat = 'EXPIREE'
if (ouverte) {
  etatSession.etat = 'CONNECTE'
  // Administrateur de la plateforme : la barre porte alors toutes ses entrées de portail web.
  etatSession.compte = {
    id: 'banc',
    nomAffiche: 'Compte d’exemple',
    email: null,
    adminPlateforme: true,
    creeLe: '2026-01-01T00:00:00Z',
  }
}

/** Réponses aux lectures de la liste des profils ; toute autre requête échoue. */
const PROFILS = [
  { identifiant: 'developpeur', libelle: 'Développeur' },
  { identifiant: 'expert-metier', libelle: 'Expert métier' },
]
function simulerProfils(): void {
  const preferences = { profilsActifs: PROFILS.map((profil) => profil.identifiant), profilAffiche: 'developpeur' }
  window.fetch = (adresse) => {
    const chemin = new Request(adresse).url
    if (chemin.endsWith('/api/v1/preferences')) return Promise.resolve(Response.json(preferences))
    if (chemin.endsWith('/api/v1/catalogue/profils')) return Promise.resolve(Response.json(PROFILS))
    return Promise.reject(new TypeError(`Requête inattendue du banc : ${chemin}`))
  }
}
if (ouverte && new URLSearchParams(window.location.search).get('profils') === 'deux') {
  simulerProfils()
  etatSession.compteVerifie = true
}

const VueVide = { render: () => creerNoeud('p') }
const router = createRouter({
  history: createMemoryHistory(),
  // `meta` dit quelles vues sont publiques : le cadre en dépend à l'expiration de la session.
  routes: ROUTES_IHM.map((route) => ({ path: route.path, name: route.name, meta: route.meta, component: VueVide })),
})

// La route affichée est celle d'un lien de la barre : l'état « page courante » est audité aussi.
// Session expirée : la barre dit l'état sur une vue qui reste affichée, « À propos ».
// `page=/abonnements` affiche la barre sur une autre page, pour auditer le repère de page courante d'un sous-menu.
const adresses: Record<string, string> = { ouverte: '/veille', expiree: '/a-propos' }
const pageDemandee = new URLSearchParams(window.location.search).get('page')
await router.push(pageDemandee?.startsWith('/') ? pageDemandee : (adresses[session ?? ''] ?? '/connexion'))
// Thème « Système » suivi comme par l'application (AFF-12) : sans compte vérifié, celui du poste.
installerTheme()
createApp(App).use(router).mount('#app')
