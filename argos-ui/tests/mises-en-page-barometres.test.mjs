// Vignettes des baromètres dans les quatre mises en page (EMP-03, EMP-07 ; AFF-02, AFF-05) : mêmes faits dans chaque mise en
// page, bouton de suivi fourni par la couche contenu (une mise en page ne porte aucune commande), aucune image ni adresse.
// Le HTML est produit par vue/server-renderer (tests/support/rendu-ssr.mjs).
import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { ouvrirRendu } from './support/rendu-ssr.mjs'

const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']
const NOMS = { classique: 'Classique', journal: 'Journal', fantaisie: 'Fantaisie', gazette: 'Gazette' }
const BAROMETRES = [
  {
    identifiant: 'M1805:DEP-69', codeRome: 'M1805', codeTerritoire: 'DEP-69', libelle: 'Études et développement informatique',
    nom: 'Études et développement informatique, Rhône', territoire: 'Territoire : Rhône',
    appellation: 'Appellation : Développeur Java', icone: 'base-de-donnees',
    etat: { code: 'NON_SUIVI', libelle: 'Non suivi' }, suiveurs: null, precision: null,
  },
  {
    identifiant: 'M1805:FR', codeRome: 'M1805', codeTerritoire: 'FR', libelle: 'Études et développement informatique',
    nom: 'Études et développement informatique, France', territoire: 'Territoire : France', appellation: null,
    icone: 'base-de-donnees', etat: { code: 'SUIVI', libelle: 'Suivi' }, suiveurs: '12 personnes suivent', precision: null,
  },
  {
    identifiant: 'M1805:REG-84', codeRome: 'M1805', codeTerritoire: 'REG-84', libelle: 'Études et développement informatique',
    nom: 'Études et développement informatique, Auvergne-Rhône-Alpes', territoire: 'Territoire : Auvergne-Rhône-Alpes',
    appellation: null, icone: 'base-de-donnees', etat: { code: 'SUSPENDU', libelle: 'Suivi suspendu' }, suiveurs: null,
    precision: 'Suivi suspendu : ce baromètre ne donne aucun élément dans « Actualités » tant que vous ne reprenez pas son suivi.',
  },
]

let rendu
const html = {}

before(async () => {
  rendu = await ouvrirRendu()
  for (const id of IDENTIFIANTS) html[id] = await rendu.rendreBarometres(id, BAROMETRES)
})
after(async () => {
  await rendu?.fermer()
})

const texte = (fragment) =>
  fragment
    .replace(/<!--[\s\S]*?-->/g, '')
    .replace(/<[^>]+>/g, '')
    .replace(/&#39;/g, "'")
    .replace(/&quot;/g, '"')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&')
    .replace(/\s+/g, ' ')
    .trim()

/** Fragments `<article … data-barometre …>…</article>` (les articles ne s'imbriquent pas). */
function articles(page) {
  return [...page.matchAll(/<article\b[^>]*\bdata-barometre="[^"]*"[^>]*>[\s\S]*?<\/article>/g)].map((correspondance) => correspondance[0])
}

/** Faits d'une vignette : identifiant, champs `data-champ`, nom de l'icône et bouton de suivi. */
function faits(article) {
  const champs = [...article.matchAll(/data-champ="([\w-]+)"[^>]*>([\s\S]*?)<\/(?:h[1-6]|p|span)>/g)].map(
    (correspondance) => `${correspondance[1]}=${texte(correspondance[2])}`,
  )
  const icone = /data-icone="([\w-]+)"/.exec(article)?.[1]
  return [
    /data-barometre="([^"]*)"/.exec(article)[1],
    `icone=${icone}`,
    ...champs,
    `action=${article.includes('data-action-suivi')}`,
  ]
}

test('EMP-03 : chaque mise en page restitue tous les baromètres, une fois chacun, dans l’ordre reçu', () => {
  for (const id of IDENTIFIANTS) {
    const identifiants = articles(html[id]).map((article) => /data-barometre="([^"]*)"/.exec(article)[1])
    assert.deepEqual(identifiants, ['M1805:DEP-69', 'M1805:FR', 'M1805:REG-84'], id)
  }
})

test('EMP-03 : mêmes faits dans les quatre mises en page, avec le métier, le territoire, l’appellation trouvée et la phrase d’un suivi suspendu', () => {
  const reference = articles(html.classique).map(faits)
  assert.deepEqual(reference[0], [
    'M1805:DEP-69', 'icone=base-de-donnees', 'libelle=Études et développement informatique', 'territoire=Territoire : Rhône',
    'appellation=Appellation : Développeur Java', 'action=true',
  ])
  assert.deepEqual(reference[1], [
    'M1805:FR', 'icone=base-de-donnees', 'libelle=Études et développement informatique', 'territoire=Territoire : France',
    'suiveurs=12 personnes suivent', 'action=true',
  ])
  assert.deepEqual(reference[2], [
    'M1805:REG-84', 'icone=base-de-donnees', 'libelle=Études et développement informatique',
    'territoire=Territoire : Auvergne-Rhône-Alpes',
    'precision=Suivi suspendu : ce baromètre ne donne aucun élément dans « Actualités » tant que vous ne reprenez pas son suivi.',
    'action=true',
  ])
  for (const id of IDENTIFIANTS.slice(1)) assert.deepEqual(articles(html[id]).map(faits), reference, `${id} diffère de classique`)
})

test('EMP-07-S1 : aucun nombre de personnes n’est écrit quand le serveur n’en restitue pas, ni 0 ni « moins de 5 »', () => {
  for (const id of IDENTIFIANTS) {
    const [sansNombre] = articles(html[id])
    assert.doesNotMatch(sansNombre, /data-champ="suiveurs"/, id)
    assert.doesNotMatch(texte(sansNombre), /\d+ personnes? suivent?|moins de|\b0\b/, id)
  }
})

test('une mise en page ne porte aucune commande : le bouton de suivi est celui de la couche contenu', () => {
  for (const id of IDENTIFIANTS) {
    const boutons = [...html[id].matchAll(/<button\b[^>]*>/g)].map((correspondance) => correspondance[0])
    assert.equal(boutons.length, BAROMETRES.length, id)
    assert.ok(boutons.every((bouton) => /data-action-suivi/.test(bouton)), `${id} : ${boutons.join(' ')}`)
    assert.doesNotMatch(html[id], /<(input|select|textarea|form)\b/, id)
  }
})

test('EMP-05 : aucune image ni adresse dans les vignettes, les icônes sont décoratives et dessinées sur place', () => {
  for (const id of IDENTIFIANTS) {
    const dessins = [...html[id].matchAll(/<svg\b[^>]*>/g)].map((correspondance) => correspondance[0])
    assert.equal(dessins.length, BAROMETRES.length, id)
    for (const svg of dessins) {
      assert.match(svg, /aria-hidden="true"/, `${id} : ${svg}`)
      assert.match(svg, /focusable="false"/, `${id} : ${svg}`)
    }
    assert.doesNotMatch(html[id], /<img\b|<image\b|<use\b|\bsrc=|\bhref=|url\(|https?:\/\//, id)
  }
})

test('RGAA 9.1 : titres des vignettes au niveau demandé, sans autre titre', async () => {
  for (const id of IDENTIFIANTS) {
    for (const niveau of [2, 3, 4]) {
      const page = await rendu.rendreBarometres(id, BAROMETRES, niveau)
      const niveaux = [...page.matchAll(/<h([1-6])\b/g)].map((correspondance) => Number(correspondance[1]))
      assert.deepEqual(niveaux, BAROMETRES.map(() => niveau), `${id} niveau ${niveau}`)
    }
  }
})

test('RGAA 9.1 : la liste sans puce garde sa sémantique dans Safari par un marqueur de largeur nulle', () => {
  for (const id of IDENTIFIANTS) {
    const source = readFileSync(new URL(`../src/mises-en-page/${id}/ListeBarometres${NOMS[id]}.vue`, import.meta.url), 'utf8')
    assert.match(source, /list-style-type:\s*"\\200B"/, `${id} : marqueur de largeur nulle`)
    assert.doesNotMatch(source, /list-style:\s*none/, `${id} : list-style: none retire la sémantique de liste dans Safari`)
  }
})

test('RGAA 9.2, 9.3 : liste de vignettes, chaque article nommé par son métier et son territoire, identifiants uniques', () => {
  for (const id of IDENTIFIANTS) {
    const page = html[id]
    assert.match(page, /^<ul\b(?![^>]*role=)/, `${id} : la racine est une liste native, sans rôle redondant`)
    assert.match(page, /^<ul\b[^>]*data-liste-barometres="/, id)
    assert.equal(page.match(/<li\b[^>]*>(?:<!--\[-->)?<article\b/g)?.length, BAROMETRES.length, id)
    const nommes = new Set([...page.matchAll(/<(?:h[1-6]|span)\b[^>]*\bid="([^"]+)"/g)].map((correspondance) => correspondance[1]))
    for (const article of articles(page)) {
      const noms = /aria-labelledby="([^"]+)"/.exec(article)?.[1].split(' ') ?? []
      assert.equal(noms.length, 2, `${id} : le métier et le territoire nomment l’article`)
      assert.ok(noms.every((nom) => nommes.has(nom)), `${id} : article sans nom accessible`)
    }
    const identifiants = [...page.matchAll(/\bid="([^"]+)"/g)].map((correspondance) => correspondance[1])
    assert.equal(new Set(identifiants).size, identifiants.length, `${id} : identifiants en double`)
    assert.doesNotMatch(page, /tabindex="[1-9]/, id)
  }
})

test('un texte du référentiel est échappé, jamais interprété', async () => {
  const hostile = [{ ...BAROMETRES[0], libelle: '<script>alert(1)</script>', appellation: '<b>gras</b>' }]
  for (const id of IDENTIFIANTS) {
    const page = await rendu.rendreBarometres(id, hostile)
    assert.doesNotMatch(page, /<script>|<b>gras/, id)
    assert.match(page, /&lt;script&gt;alert\(1\)&lt;\/script&gt;/, id)
  }
})

test('liste vide : aucune vignette, aucune erreur', async () => {
  for (const id of IDENTIFIANTS) assert.equal(articles(await rendu.rendreBarometres(id, [])).length, 0, id)
})

test('sélecteur central : la mise en page demandée, ou « classique » pour un identifiant inconnu', async () => {
  for (const id of IDENTIFIANTS) {
    assert.match(await rendu.rendreSelecteurBarometres(id, BAROMETRES), new RegExp(`data-liste-barometres="${id}"`), id)
  }
  for (const inconnu of ['inconnue', '', 'constructor', '__proto__']) {
    assert.match(await rendu.rendreSelecteurBarometres(inconnu, BAROMETRES), /data-liste-barometres="classique"/, inconnu)
  }
})
