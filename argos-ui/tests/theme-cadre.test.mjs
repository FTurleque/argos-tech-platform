// Couleurs du cadre dans les deux thèmes d'affichage (AFF-12-S3 ; AFF-05, RGAA 3.2 et 3.3, WCAG 1.4.3 et 1.4.11) :
// les variables de src/assets/theme.css sont les mêmes en clair et en sombre, et chaque couple employé par le cadre
// atteint son seuil dans chacun des thèmes. Le rendu est en plus mesuré dans un navigateur par e2e/accessibilite/.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { arrondiInferieur, controlerVariantes } from '../src/mises-en-page/contraste.ts'

const FEUILLE = readFileSync(new URL('../src/assets/theme.css', import.meta.url), 'utf8').replace(/\/\*[\s\S]*?\*\//g, '')

/** Variables déclarées dans le bloc du sélecteur donné. */
function variables(selecteur) {
  const echappe = selecteur.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const bloc = new RegExp(`(?:^|\\})\\s*${echappe}\\s*\\{([^}]*)\\}`).exec(FEUILLE)?.[1]
  assert.ok(bloc, `bloc ${selecteur} introuvable`)
  const declarations = [...bloc.matchAll(/--([\w-]+)\s*:\s*([^;]+);/g)]
  return Object.fromEntries(declarations.map(([, nom, valeur]) => [nom, valeur.trim()]))
}

const VARIANTES = { claire: variables(':root'), sombre: variables(":root[data-theme='sombre']") }

/** Couples du cadre : texte sur fond (4,5:1), composant ou contour de focus sur fond (3:1). */
const PAIRES = [
  { premierPlan: 'text', fond: 'bg', usage: 'texte', role: 'texte de la page' },
  { premierPlan: 'text', fond: 'card', usage: 'texte', role: 'texte des cartes' },
  { premierPlan: 'muted', fond: 'card', usage: 'texte', role: 'mentions discrètes des cartes' },
  { premierPlan: 'muted', fond: 'bg', usage: 'texte', role: 'mentions discrètes de la page' },
  { premierPlan: 'navy', fond: 'card', usage: 'texte', role: 'titres des cartes, en-têtes de tableau' },
  { premierPlan: 'navy', fond: 'bg', usage: 'texte', role: 'intertitres du guide' },
  { premierPlan: 'teal', fond: 'card', usage: 'texte', role: 'bouton secondaire' },
  { premierPlan: 'teal', fond: 'bg', usage: 'texte', role: 'bouton secondaire hors carte' },
  { premierPlan: 'sur-accent', fond: 'accent-fond', usage: 'texte', role: 'bouton principal' },
  { premierPlan: 'sur-barre', fond: 'barre', usage: 'texte', role: 'barre de navigation et ses sous-menus' },
  { premierPlan: 'text', fond: 'teal-soft', usage: 'texte', role: 'profil choisi' },
  { premierPlan: 'text', fond: 'code-fond', usage: 'texte', role: 'code en ligne' },
  { premierPlan: 'text', fond: 'etat-fond', usage: 'texte', role: 'état d’un service' },
  { premierPlan: 'ok', fond: 'etat-fond', usage: 'texte', role: 'service disponible' },
  { premierPlan: 'ko', fond: 'etat-fond', usage: 'texte', role: 'service indisponible' },
  { premierPlan: 'ko', fond: 'card', usage: 'texte', role: 'erreur de saisie' },
  { premierPlan: 'focus', fond: 'card', usage: 'composant', role: 'contour de focus dans une carte' },
  { premierPlan: 'focus', fond: 'bg', usage: 'composant', role: 'contour de focus sur la page' },
  { premierPlan: 'focus', fond: 'accent-fond', usage: 'composant', role: 'contour de focus du bouton principal' },
  { premierPlan: 'sur-barre', fond: 'barre', usage: 'composant', role: 'contour de focus dans la barre' },
  { premierPlan: 'navy', fond: 'card', usage: 'composant', role: 'contour de focus des champs de recherche et des profils' },
  { premierPlan: 'muted', fond: 'card', usage: 'composant', role: 'bord des cases de profil' },
  { premierPlan: 'teal', fond: 'card', usage: 'composant', role: 'bord des boutons sur une carte' },
  { premierPlan: 'teal', fond: 'bg', usage: 'composant', role: 'bord des boutons sur la page' },
]

test('AFF-12 : le thème sombre redéfinit chaque variable du cadre, et elle seule', () => {
  assert.deepEqual(Object.keys(VARIANTES.sombre).sort(), Object.keys(VARIANTES.claire).sort())
  assert.match(FEUILLE, /:root\s*\{[^}]*color-scheme:\s*light;/)
  assert.match(FEUILLE, /:root\[data-theme='sombre'\]\s*\{[^}]*color-scheme:\s*dark;/)
})

test('AFF-12-S3 : chaque couple du cadre atteint son seuil en clair comme en sombre', () => {
  const ecarts = controlerVariantes(VARIANTES, PAIRES).flatMap(({ variante, resultats }) => resultats
    .filter((resultat) => !resultat.conforme)
    .map((resultat) => `${variante} : ${resultat.paire.premierPlan} sur ${resultat.paire.fond} (${resultat.paire.role}) : `
      + `${arrondiInferieur(resultat.rapport)}:1 < ${resultat.seuil}:1`))
  assert.deepEqual(ecarts, [])
})
