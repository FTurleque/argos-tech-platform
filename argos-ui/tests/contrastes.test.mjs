// Contrastes et feuilles de style des mises en page (AFF-05, RGAA 4.1.2 critères 3.2, 3.3 et 13.8 ;
// WCAG 1.4.3, 1.4.11, 2.3.3). Logique pure (src/mises-en-page/contraste.ts) et lecture des sources.
//
// Chaque couleur d'une mise en page est un jeton de sa palette (palette.ts) ; chaque couple texte/fond
// employé y est déclaré et doit atteindre 4,5:1 (texte) ou 3:1 (grand texte, composant, focus), dans la variante
// claire comme dans la variante sombre de la palette (AFF-12-S3).
// Le contraste réellement rendu est en plus mesuré dans un navigateur par e2e/accessibilite/.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import {
  SEUILS,
  arrondiInferieur,
  NOMS_VARIANTES,
  composantes,
  controlerPalette,
  controlerVariantes,
  couleursSelonTheme,
  luminance,
  rapportContraste,
  variablesCss,
} from '../src/mises-en-page/contraste.ts'
import * as classique from '../src/mises-en-page/classique/palette.ts'
import * as journal from '../src/mises-en-page/journal/palette.ts'
import * as fantaisie from '../src/mises-en-page/fantaisie/palette.ts'
import * as gazette from '../src/mises-en-page/gazette/palette.ts'

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const PALETTES = { classique, journal, fantaisie, gazette }
const COMPOSANTS = {
  classique: 'classique/MiseEnPageClassique.vue',
  journal: 'journal/MiseEnPageJournal.vue',
  fantaisie: 'fantaisie/MiseEnPageFantaisie.vue',
  gazette: 'gazette/MiseEnPageGazette.vue',
}
const style = (id) => {
  const source = readFileSync(join(RACINE, 'src', 'mises-en-page', COMPOSANTS[id]), 'utf8')
  return /<style scoped>([\s\S]*?)<\/style>/.exec(source)[1]
}

test('formule WCAG : bornes et valeurs de référence', () => {
  assert.equal(rapportContraste('#000000', '#ffffff'), 21)
  assert.equal(rapportContraste('#fff', '#fff'), 1)
  assert.equal(rapportContraste('#ffffff', '#000'), rapportContraste('#000', '#ffffff'))
  assert.equal(luminance('#ffffff'), 1)
  assert.equal(arrondiInferieur(rapportContraste('#777777', '#ffffff')), 4.47)
  assert.equal(arrondiInferieur(rapportContraste('#767676', '#ffffff')), 4.54)
  assert.deepEqual(composantes('#1D4f8F'), [29, 79, 143])
  assert.throws(() => composantes('rgb(0,0,0)'), /non reconnue/)
  assert.deepEqual(SEUILS, { texte: 4.5, 'grand-texte': 3, composant: 3 })
})

test('AFF-05-S1 : un couple sous le seuil est signalé, un jeton inconnu est refusé', () => {
  // Couple de la maquette « fantaisie » : sarcelle #1e6f6a sur rose #f7d9d2 (4,47:1).
  const [resultat] = controlerPalette({ a: '#1e6f6a', b: '#f7d9d2' }, [
    { premierPlan: 'a', fond: 'b', usage: 'texte', role: 'essai' },
  ])
  assert.equal(resultat.conforme, false)
  assert.equal(resultat.rapport.toFixed(2), '4.47')
  assert.throws(
    () => controlerPalette({ a: '#000' }, [{ premierPlan: 'a', fond: 'absent', usage: 'texte', role: 'essai' }]),
    /Jeton de couleur inconnu/,
  )
  assert.deepEqual(variablesCss({ encre: '#000' }), { '--encre': '#000' })
})

/** Couples d'une palette sous le seuil, dans chacune de ses variantes, sous une forme lisible. */
const ecartsVariantes = (palette) => controlerVariantes(palette.VARIANTES, palette.PAIRES)
  .flatMap(({ variante, resultats }) => resultats.filter((resultat) => !resultat.conforme)
    .map((resultat) => `${variante} : ${resultat.paire.premierPlan} sur ${resultat.paire.fond} (${resultat.paire.role}) : `
      + `${arrondiInferieur(resultat.rapport)}:1 < ${resultat.seuil}:1`))

test('AFF-12-S3 : un couple sous le seuil dans la seule variante sombre est signalé', () => {
  const palette = {
    VARIANTES: { claire: { texte: '#1a1a1a', fond: '#ffffff' }, sombre: { texte: '#5a5a5a', fond: '#222222' } },
    PAIRES: [{ premierPlan: 'texte', fond: 'fond', usage: 'texte', role: 'essai' }],
  }
  assert.deepEqual(ecartsVariantes(palette), ['sombre : texte sur fond (essai) : 2.3:1 < 4.5:1'])
})

test('AFF-12 : chaque jeton suit le thème appliqué, et les deux variantes ont les mêmes jetons', () => {
  assert.deepEqual(NOMS_VARIANTES, ['claire', 'sombre'])
  assert.deepEqual(couleursSelonTheme({ claire: { encre: '#000' }, sombre: { encre: '#fff' } }), { encre: 'light-dark(#000, #fff)' })
  assert.throws(() => couleursSelonTheme({ claire: { encre: '#000' }, sombre: { papier: '#fff' } }), /jetons différents/)
})

for (const [id, palette] of Object.entries(PALETTES)) {
  test(`${id} : chaque couple déclaré atteint le seuil AA, en clair comme en sombre`, () => {
    assert.deepEqual(ecartsVariantes(palette), [])
  })

  test(`${id} : les variables CSS de la palette suivent le thème appliqué`, () => {
    for (const [nom, valeur] of Object.entries(palette.COULEURS)) {
      assert.equal(valeur, `light-dark(${palette.VARIANTES.claire[nom]}, ${palette.VARIANTES.sombre[nom]})`)
    }
  })

  test(`${id} : toute couleur de la feuille de style est un jeton de la palette`, () => {
    const css = style(id)
    const sansCommentaires = css.replace(/\/\*[\s\S]*?\*\//g, '')
    assert.doesNotMatch(sansCommentaires, /#[0-9a-f]{3,8}\b/i, 'couleur hexadécimale en dur')
    assert.doesNotMatch(sansCommentaires, /\b(rgba?|hsla?|hwb|lab|lch|oklab|oklch|color)\(/i, 'couleur fonctionnelle en dur')
    const COULEUR_NOMMEE = /:[^;{}]*?(?<![\w-])(white|black|red|blue|green|gray|grey|yellow|orange|purple|pink|brown)(?![\w-])/i
    assert.doesNotMatch(sansCommentaires, COULEUR_NOMMEE, 'couleur nommée en dur')
    const jetons = new Set(Object.keys(palette.COULEURS))
    const inconnus = [...sansCommentaires.matchAll(/var\(--([\w-]+)\)/g)].map((correspondance) => correspondance[1])
      .filter((nom) => !jetons.has(nom))
    assert.deepEqual(inconnus, [], 'variable absente de la palette')
    for (const valeur of NOMS_VARIANTES.flatMap((variante) => Object.values(palette.VARIANTES[variante]))) {
      assert.match(valeur, /^#([0-9a-f]{3}|[0-9a-f]{6}|[0-9a-f]{8})$/i)
    }
  })

  test(`${id} : chaque jeton de premier plan ou de fond employé en texte figure dans un couple contrôlé`, () => {
    const css = style(id)
    const couverts = new Set([...palette.PAIRES.flatMap((paire) => [paire.premierPlan, paire.fond]), ...(palette.FONDS_SANS_TEXTE ?? [])])
    const employes = [...css.matchAll(/(?:^|[\s;{])(?:color|background(?:-color)?)\s*:\s*var\(--([\w-]+)\)/gm)]
      .map((correspondance) => correspondance[1])
    assert.deepEqual([...new Set(employes)].filter((jeton) => !couverts.has(jeton)), [])
  })

  test(`${id} : animations et transitions seulement sans préférence de mouvement réduit (RGAA 13.8)`, () => {
    const css = style(id).replace(/\/\*[\s\S]*?\*\//g, '')
    const horsBloc = css.replace(/@media\s*\(prefers-reduced-motion:\s*no-preference\)\s*\{(?:[^{}]*\{[^{}]*\})*[^{}]*\}/g, '')
    assert.doesNotMatch(horsBloc, /\b(transition|animation)\s*:/)
    assert.doesNotMatch(css, /@keyframes|scroll-behavior\s*:\s*smooth/)
  })

  test(`${id} : contour de focus visible sur les liens`, () => {
    assert.match(style(id), /:deep\(a:focus-visible\)\s*\{[^}]*outline:\s*3px solid var\(--focus\)/)
    assert.ok(palette.PAIRES.some((paire) => paire.premierPlan === 'focus' && paire.usage === 'composant'))
  })
}

// Vignettes des sujets (SUJ-02, SUJ-07 ; AFF-05), des entités (ENT-02, ENT-03) et des baromètres (EMP-03) : mêmes contrôles
// que les mises en page, sur la feuille de style de la liste de vignettes de chaque mise en page (`ListeSujets<Nom>.vue`,
// `ListeEntites<Nom>.vue`, `ListeBarometres<Nom>.vue`),
// y compris le bouton de suivi qu'elle habille.
const LISTES_SUJETS = {
  classique: 'classique/ListeSujetsClassique.vue',
  journal: 'journal/ListeSujetsJournal.vue',
  fantaisie: 'fantaisie/ListeSujetsFantaisie.vue',
  gazette: 'gazette/ListeSujetsGazette.vue',
}
const LISTES_ENTITES = {
  classique: 'classique/ListeEntitesClassique.vue',
  journal: 'journal/ListeEntitesJournal.vue',
  fantaisie: 'fantaisie/ListeEntitesFantaisie.vue',
  gazette: 'gazette/ListeEntitesGazette.vue',
}
const LISTES_BAROMETRES = {
  classique: 'classique/ListeBarometresClassique.vue',
  journal: 'journal/ListeBarometresJournal.vue',
  fantaisie: 'fantaisie/ListeBarometresFantaisie.vue',
  gazette: 'gazette/ListeBarometresGazette.vue',
}
const FAMILLES_LISTES = { sujets: LISTES_SUJETS, entites: LISTES_ENTITES, barometres: LISTES_BAROMETRES }
const styleListe = (famille, id) => {
  const source = readFileSync(join(RACINE, 'src', 'mises-en-page', FAMILLES_LISTES[famille][id]), 'utf8')
  return /<style scoped>([\s\S]*?)<\/style>/.exec(source)[1].replace(/\/\*[\s\S]*?\*\//g, '')
}

const FAMILLES = Object.keys(FAMILLES_LISTES)

/** Blocs `sélecteur { déclarations }` d'une feuille de style sans imbrication. */
const blocs = (css) => [...css.matchAll(/([^{}]+)\{([^{}]*)\}/g)].map((correspondance) => ({
  selecteur: correspondance[1].trim(),
  declarations: correspondance[2],
}))
const jeton = (declarations, propriete) =>
  new RegExp(String.raw`(?:^|[\s;])${propriete}\s*:\s*var\(--([\w-]+)\)`).exec(declarations)?.[1]

for (const [famille, [id, palette]] of FAMILLES.flatMap((nom) => Object.entries(PALETTES).map((entree) => [nom, entree]))) {
  test(`${id} : vignettes de ${famille}, toute couleur est un jeton de la palette`, () => {
    const css = styleListe(famille, id)
    assert.doesNotMatch(css, /#[0-9a-f]{3,8}\b/i, 'couleur hexadécimale en dur')
    assert.doesNotMatch(css, /\b(rgba?|hsla?|hwb|lab|lch|oklab|oklch|color)\(/i, 'couleur fonctionnelle en dur')
    const jetons = new Set(Object.keys(palette.COULEURS))
    const inconnus = [...css.matchAll(/var\(--([\w-]+)\)/g)].map((correspondance) => correspondance[1]).filter((nom) => !jetons.has(nom))
    assert.deepEqual(inconnus, [], 'variable absente de la palette')
  })

  test(`${id} : vignettes de ${famille}, chaque couple texte et fond d'un même bloc est déclaré et conforme`, () => {
    const declares = new Set(
      palette.PAIRES.filter((paire) => paire.usage === 'texte').map((paire) => `${paire.premierPlan} sur ${paire.fond}`),
    )
    const couples = blocs(styleListe(famille, id))
      .map((bloc) => [jeton(bloc.declarations, 'color'), jeton(bloc.declarations, 'background')])
      .filter(([texteJeton, fondJeton]) => texteJeton && fondJeton)
    assert.ok(couples.length >= 3, 'couples du bouton et de l’étiquette introuvables')
    const nonDeclares = couples.map(([texteJeton, fondJeton]) => `${texteJeton} sur ${fondJeton}`).filter((couple) => !declares.has(couple))
    assert.deepEqual(nonDeclares, [])
    assert.deepEqual(ecartsVariantes(palette), [])
  })

  test(`${id} : vignettes de ${famille}, chaque jeton employé en texte ou en fond figure dans un couple contrôlé`, () => {
    const couverts = new Set([...palette.PAIRES.flatMap((paire) => [paire.premierPlan, paire.fond]), ...(palette.FONDS_SANS_TEXTE ?? [])])
    const employes = [...styleListe(famille, id).matchAll(/(?:^|[\s;{])(?:color|background(?:-color)?)\s*:\s*var\(--([\w-]+)\)/gm)]
      .map((correspondance) => correspondance[1])
    assert.deepEqual([...new Set(employes)].filter((nom) => !couverts.has(nom)), [])
  })

  test(`${id} : vignettes de ${famille}, animations et transitions seulement sans préférence de mouvement réduit (RGAA 13.8)`, () => {
    const css = styleListe(famille, id)
    assert.doesNotMatch(css, /\b(transition|animation)\s*:|@keyframes|scroll-behavior\s*:\s*smooth/)
  })

  test(`${id} : vignettes de ${famille}, contour de focus visible sur le bouton de suivi, et ses deux états ont un fond`, () => {
    const css = styleListe(famille, id)
    assert.match(css, /:deep\(\.bouton-suivi:focus-visible\)\s*\{[^}]*outline:\s*3px solid var\(--focusBouton\)/)
    assert.match(css, /:deep\(\.bouton-suivi\)\s*\{[^}]*background:\s*var\(--[\w-]+\)/)
    assert.match(css, /:deep\(\.bouton-suivi\[data-etat='SUIVI'\]\)\s*\{[^}]*background:\s*var\(--[\w-]+\)/)
    assert.ok(palette.PAIRES.some((paire) => paire.premierPlan === 'focusBouton' && paire.usage === 'composant'))
  })
}

// Contour de focus du bouton de suivi (WCAG 1.4.11, RGAA 10.7). Le bouton plein (« Suivre ») est entouré de la
// vignette, et l'audit navigateur (e2e/support/mesures.ts) mesure le contour sur le fond du bouton lui-même : un seul
// jeton doit donc atteindre 3:1 sur le fond des deux états du bouton et sur celui de chaque vignette.
for (const [famille, [id, palette]] of FAMILLES.flatMap((nom) => Object.entries(PALETTES).map((entree) => [nom, entree]))) {
  test(`${id} : ${famille}, contour de focus du bouton de suivi, 3:1 sur le fond du bouton et sur celui de la vignette`, () => {
    const regles = blocs(styleListe(famille, id))
    const contour = regles.find((regle) => regle.selecteur.endsWith('.bouton-suivi:focus-visible)'))
    const jetonContour = /outline:\s*3px solid var\(--([\w-]+)\)/.exec(contour?.declarations ?? '')?.[1]
    assert.ok(jetonContour, 'contour de focus du bouton introuvable')
    const fonds = [...new Set(regles
      .filter((regle) => /\.bouton-suivi(?![\w-])|\.vignette(?![\w-])/.test(regle.selecteur))
      .map((regle) => jeton(regle.declarations, 'background'))
      .filter(Boolean))]
    assert.ok(fonds.length >= 2, 'fonds du bouton et de la vignette introuvables')
    const declares = new Set(palette.PAIRES.filter((paire) => paire.usage === 'composant')
      .map((paire) => `${paire.premierPlan} sur ${paire.fond}`))
    const ecarts = NOMS_VARIANTES.flatMap((variante) => fonds.map((fond) => ({
      variante,
      fond,
      rapport: rapportContraste(palette.VARIANTES[variante][jetonContour], palette.VARIANTES[variante][fond]),
    })))
      .filter(({ fond, rapport }) => rapport < SEUILS.composant || !declares.has(`${jetonContour} sur ${fond}`))
      .map(({ variante, fond, rapport }) => `${variante} : ${jetonContour} sur ${fond} : ${arrondiInferieur(rapport)}:1`)
    assert.deepEqual(ecarts, [])
  })
}

// Panneau d'options d'une entité (ENT-03) : les champs que la couche contenu y place (cases, liste de territoires) portent
// le même contour de focus que le bouton, de contraste 3:1 sur le fond de la vignette (WCAG 1.4.11, RGAA 10.7).
for (const [id, palette] of Object.entries(PALETTES)) {
  test(`${id} : panneau d'options des entités, contour de focus des cases et de la liste de territoires`, () => {
    const regles = blocs(styleListe('entites', id))
    const contour = regles.find((regle) => /\.panneau-options.*input:focus-visible/.test(regle.selecteur) && /select:focus-visible/.test(regle.selecteur))
    assert.ok(contour, 'contour de focus des champs du panneau introuvable')
    assert.match(contour.declarations, /outline:\s*3px solid var\(--focusBouton\)/)
    assert.ok(palette.PAIRES.some((paire) => paire.premierPlan === 'focusBouton' && paire.usage === 'composant'))
  })
}
