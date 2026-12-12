// Palette de la mise en page « journal » (maquettes « La une du jour » et « L'article d'alerte »).
// Toute couleur de la mise en page est un jeton de cette palette ; chaque couple texte/fond employé
// est déclaré dans PAIRES et contrôlé, sur la variante claire comme sur la variante sombre, par
// tests/contrastes.test.mjs (AFF-05, AFF-12-S3).
import { couleursSelonTheme, type PaireCouleurs, type VariantesPalette } from '../contraste.ts'

const CLAIRE = {
  table: '#e9e2d3',
  papier: '#f4efe4',
  encart: '#ebe4d4',
  encre: '#1a1a1a',
  encreDouce: '#2e2a26',
  gris: '#4a4540',
  discret: '#6b645b',
  rouge: '#a3201b',
  filet: '#c9bfa9',
  focus: '#a3201b',
  focusBouton: '#b1605d',
  ombre: '#3c280a2e',
} as const

const SOMBRE: Readonly<Record<keyof typeof CLAIRE, string>> = {
  table: '#17150f',
  papier: '#221f19',
  encart: '#2d2921',
  encre: '#f1ece2',
  encreDouce: '#ddd6ca',
  gris: '#c4bcb1',
  discret: '#aea69b',
  rouge: '#ff8f85',
  filet: '#4d463a',
  focus: '#ff8f85',
  focusBouton: '#aa6662',
  ombre: '#00000066',
}

/** Variantes de la palette, une par thème d'affichage (AFF-12). */
export const VARIANTES: VariantesPalette<keyof typeof CLAIRE> = { claire: CLAIRE, sombre: SOMBRE }

/** Jetons posés en variables CSS sur la racine de la mise en page : chacun suit le thème appliqué. */
export const COULEURS = couleursSelonTheme(VARIANTES)

/** Fonds qui ne portent aucun texte : cadre autour de la feuille (contrôlé dans le navigateur par e2e/accessibilite/). */
export const FONDS_SANS_TEXTE: readonly (keyof typeof CLAIRE)[] = ['table']

export const PAIRES: readonly PaireCouleurs[] = [
  { premierPlan: 'encre', fond: 'papier', usage: 'texte', role: 'titres, texte courant' },
  { premierPlan: 'encreDouce', fond: 'papier', usage: 'texte', role: 'chapô, résumés' },
  { premierPlan: 'gris', fond: 'papier', usage: 'texte', role: 'ligne d’édition, devise, surtitres' },
  { premierPlan: 'discret', fond: 'papier', usage: 'texte', role: 'mentions obligatoires (petit corps)' },
  { premierPlan: 'rouge', fond: 'papier', usage: 'texte', role: 'surtitre de gravité, lien vers la source' },
  { premierPlan: 'encre', fond: 'encart', usage: 'texte', role: 'encart « Rubriques »' },
  { premierPlan: 'gris', fond: 'encart', usage: 'texte', role: 'nombre d’éléments par rubrique' },
  { premierPlan: 'rouge', fond: 'encart', usage: 'texte', role: 'bandeau « données d’exemple »' },
  { premierPlan: 'papier', fond: 'encre', usage: 'texte', role: 'bouton « Suivre » des vignettes de sujets' },
  { premierPlan: 'focus', fond: 'papier', usage: 'composant', role: 'contour de focus' },
  { premierPlan: 'focusBouton', fond: 'encre', usage: 'composant', role: 'contour de focus du bouton « Suivre »' },
  { premierPlan: 'focusBouton', fond: 'papier', usage: 'composant', role: 'contour de focus du bouton « Suivi » et de la vignette' },
]
