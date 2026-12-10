// Rendu côté serveur des mises en page pour les tests `node --test` (sans navigateur ni réseau).
//
// Vite compile les composants Vue en mode SSR (serveur en mode intergiciel : aucun port ouvert, ni
// HMR ni surveillance des fichiers) ; `vue/server-renderer` produit le HTML de chaque mise en page
// pour un même jeu de données.
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createServer } from 'vite'
import { createSSRApp, h as creerNoeud } from 'vue'
import { renderToString } from 'vue/server-renderer'

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..')

/**
 * Ouvre un compilateur Vite et renvoie de quoi rendre les mises en page ; `fermer()` le libère.
 */
export async function ouvrirRendu() {
  const vite = await createServer({
    root: RACINE,
    configFile: join(RACINE, 'vite.config.ts'),
    logLevel: 'error',
    appType: 'custom',
    server: { middlewareMode: true, hmr: false, ws: false, watch: null },
  })
  const { MISES_EN_PAGE, LISTES_SUJETS, LISTES_ENTITES, LISTES_BAROMETRES } = await vite.ssrLoadModule('/src/mises-en-page/registre.ts')
  const { VEILLE_APERCU } = await vite.ssrLoadModule('/src/contenu/apercu.ts')
  const { default: MiseEnPage } = await vite.ssrLoadModule('/src/mises-en-page/MiseEnPage.vue')
  const { default: ListeSujets } = await vite.ssrLoadModule('/src/mises-en-page/ListeSujets.vue')
  const { default: ListeEntites } = await vite.ssrLoadModule('/src/mises-en-page/ListeEntites.vue')
  const { default: ListeBarometres } = await vite.ssrLoadModule('/src/mises-en-page/ListeBarometres.vue')

  /** Créneau `action` de la couche contenu : un bouton pour chaque sujet qui n'est pas inclus par l'équipe. */
  const creneauAction = {
    action: ({ sujet }) =>
      sujet.etat.code === 'INCLUS'
        ? []
        : creerNoeud('button', { type: 'button', 'data-action-suivi': '' }, `Suivre ${sujet.libelle}`),
  }

  /** Créneaux de la couche contenu pour une entité : un bouton de suivi et un bouton d'ouverture des options. */
  const creneauxEntite = {
    action: ({ entite }) => [
      creerNoeud('button', { type: 'button', 'data-action-suivi': '' }, `Suivre ${entite.libelle}`),
      creerNoeud('button', { type: 'button', 'data-action-options': '' }, `Options ${entite.libelle}`),
    ],
    options: ({ entite }) => creerNoeud('div', { 'data-panneau-options': entite.identifiant }, 'Panneau'),
  }

  /** Créneau `action` de la couche contenu pour un baromètre : un bouton de suivi. */
  const creneauBarometre = {
    action: ({ barometre }) => creerNoeud('button', { type: 'button', 'data-action-suivi': '' }, `Suivre ${barometre.nom}`),
  }

  return {
    misesEnPage: MISES_EN_PAGE,
    veilleApercu: VEILLE_APERCU,
    /** HTML d'une mise en page du registre. */
    rendre(identifiant, veille = VEILLE_APERCU, niveauTitre = 2) {
      const composant = MISES_EN_PAGE[identifiant]
      return renderToString(createSSRApp({ render: () => creerNoeud(composant, { veille, niveauTitre }) }))
    },
    /** HTML du sélecteur central pour un identifiant quelconque. */
    rendreSelecteur(identifiant, veille = VEILLE_APERCU) {
      return renderToString(createSSRApp({ render: () => creerNoeud(MiseEnPage, { identifiant, veille, niveauTitre: 2 }) }))
    },
    /** HTML de la liste de vignettes de sujets d'une mise en page du registre. */
    rendreSujets(identifiant, sujets, niveauTitre = 2) {
      const composant = LISTES_SUJETS[identifiant]
      return renderToString(createSSRApp({ render: () => creerNoeud(composant, { sujets, niveauTitre }, creneauAction) }))
    },
    /** HTML du sélecteur central des vignettes de sujets pour un identifiant quelconque. */
    rendreSelecteurSujets(identifiant, sujets) {
      return renderToString(createSSRApp({ render: () => creerNoeud(ListeSujets, { identifiant, sujets }, creneauAction) }))
    },
    /** HTML de la liste de vignettes d'entités d'une mise en page du registre. */
    rendreEntites(identifiant, entites, niveauTitre = 3) {
      const composant = LISTES_ENTITES[identifiant]
      return renderToString(createSSRApp({ render: () => creerNoeud(composant, { entites, niveauTitre }, creneauxEntite) }))
    },
    /** HTML du sélecteur central des vignettes d'entités pour un identifiant quelconque. */
    rendreSelecteurEntites(identifiant, entites) {
      return renderToString(createSSRApp({ render: () => creerNoeud(ListeEntites, { identifiant, entites }, creneauxEntite) }))
    },
    /** HTML de la liste de vignettes de baromètres d'une mise en page du registre. */
    rendreBarometres(identifiant, barometres, niveauTitre = 3) {
      const composant = LISTES_BAROMETRES[identifiant]
      return renderToString(createSSRApp({ render: () => creerNoeud(composant, { barometres, niveauTitre }, creneauBarometre) }))
    },
    /** HTML du sélecteur central des vignettes de baromètres pour un identifiant quelconque. */
    rendreSelecteurBarometres(identifiant, barometres) {
      return renderToString(
        createSSRApp({ render: () => creerNoeud(ListeBarometres, { identifiant, barometres }, creneauBarometre) }),
      )
    },
    /** HTML d'un composant Vue de `src/` (chemin depuis la racine de argos-ui, par exemple `/src/contenu/X.vue`). */
    async rendreComposant(chemin, props = {}) {
      const { default: composant } = await vite.ssrLoadModule(chemin)
      return renderToString(createSSRApp({ render: () => creerNoeud(composant, props) }))
    },
    fermer: () => vite.close(),
  }
}
