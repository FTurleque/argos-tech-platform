// Palette de la mise en page « gazette » (maquette « La une de la gazette »).
// Toute couleur de la mise en page est un jeton de cette palette ; chaque couple texte/fond employé
// est déclaré dans PAIRES et contrôlé, sur la variante claire comme sur la variante sombre, par
// tests/contrastes.test.mjs (AFF-05, AFF-12-S3).
import { couleursSelonTheme, type PaireCouleurs, type VariantesPalette } from '../contraste.ts'

const CLAIRE = {
  table: '#3b3226',
  papier: '#e9dcbf',
  papierClair: '#f3ead6',
  encre: '#1d1a14',
  rouge: '#8e1b12',
  discret: '#4f4636',
  focus: '#8e1b12',
  focusBouton: '#ea1506',
  ombre: '#00000080',
} as const

const SOMBRE: Readonly<Record<keyof typeof CLAIRE, string>> = {
  table: '#15120d',
  papier: '#2a241a',
  papierClair: '#342d21',
  encre: '#efe6d2',
  rouge: '#ff978a',
  discret: '#cdbfa3',
  focus: '#ff978a',
  focusBouton: '#bd6456',
  ombre: '#00000099',
}

/** Variantes de la palette, une par thème d'affichage (AFF-12). */
export const VARIANTES: VariantesPalette<keyof typeof CLAIRE> = { claire: CLAIRE, sombre: SOMBRE }

/** Jetons posés en variables CSS sur la racine de la mise en page : chacun suit le thème appliqué. */
export const COULEURS = couleursSelonTheme(VARIANTES)

/** Fonds qui ne portent aucun texte : cadre autour de la feuille (contrôlé dans le navigateur par e2e/accessibilite/). */
export const FONDS_SANS_TEXTE: readonly (keyof typeof CLAIRE)[] = ['table']

export const PAIRES: readonly PaireCouleurs[] = [
  { premierPlan: 'encre', fond: 'papier', usage: 'texte', role: 'texte courant, titres' },
  { premierPlan: 'encre', fond: 'papierClair', usage: 'texte', role: 'encadré « Dans ce numéro », signalement' },
  { premierPlan: 'papier', fond: 'encre', usage: 'texte', role: 'étiquette « données d’exemple »' },
  { premierPlan: 'rouge', fond: 'papier', usage: 'texte', role: 'gravité, liens vers la source' },
  { premierPlan: 'rouge', fond: 'papierClair', usage: 'texte', role: 'remède dans le signalement' },
  { premierPlan: 'discret', fond: 'papier', usage: 'texte', role: 'mentions obligatoires (petit corps)' },
  { premierPlan: 'discret', fond: 'papierClair', usage: 'texte', role: 'mentions dans le signalement' },
  { premierPlan: 'focus', fond: 'papier', usage: 'composant', role: 'contour de focus' },
  { premierPlan: 'focus', fond: 'papierClair', usage: 'composant', role: 'contour de focus dans le signalement' },
  { premierPlan: 'focusBouton', fond: 'encre', usage: 'composant', role: 'contour de focus du bouton « Suivre »' },
  { premierPlan: 'focusBouton', fond: 'papierClair', usage: 'composant', role: 'contour de focus du bouton « Suivi » et de la vignette' },
]
