// Vignettes des entités dans les quatre mises en page (ENT-02-S3, ENT-03, ENT-10-S2, ENT-11 ; AFF-02, AFF-05) : mêmes
// faits dans chaque mise en page, boutons et panneau d'options fournis par la couche contenu (une mise en page ne porte
// aucune commande), aucune image ni adresse. Le HTML est produit par vue/server-renderer (tests/support/rendu-ssr.mjs).
import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { ouvrirRendu } from './support/rendu-ssr.mjs'

const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']
const NOMS = { classique: 'Classique', journal: 'Journal', fantaisie: 'Fantaisie', gazette: 'Gazette' }
const ENTITES = [
  {
    identifiant: 'tmdb-personne:10205', libelle: 'Sigourney Weaver', type: 'Personne', icone: 'film',
    indice: 'interprétation — Alien', etat: { code: 'NON_SUIVI', libelle: 'Non suivi' }, suiveurs: null,
  },
  {
    identifiant: 'univers:star-wars', libelle: 'Star Wars', type: 'Univers', icone: 'film',
    indice: 'Univers tenu par l’exploitant', etat: { code: 'SUIVI', libelle: 'Suivi' }, suiveurs: '12 personnes suivent',
  },
]

let rendu
const html = {}

before(async () => {
  rendu = await ouvrirRendu()
  for (const id of IDENTIFIANTS) html[id] = await rendu.rendreEntites(id, ENTITES)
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

/** Fragments `<article … data-entite …>…</article>` (les articles ne s'imbriquent pas). */
function articles(page) {
  return [...page.matchAll(/<article\b[^>]*\bdata-entite="[^"]*"[^>]*>[\s\S]*?<\/article>/g)].map((correspondance) => correspondance[0])
}

/** Faits d'une vignette : identifiant, champs `data-champ`, nom de l'icône, boutons et panneau. */
function faits(article) {
  const champs = [...article.matchAll(/data-champ="([\w-]+)"[^>]*>([\s\S]*?)<\/(?:h[1-6]|p|span)>/g)].map(
    (correspondance) => `${correspondance[1]}=${texte(correspondance[2])}`,
  )
  const icone = /data-icone="([\w-]+)"/.exec(article)?.[1]
  return [
    /data-entite="([^"]*)"/.exec(article)[1],
    `icone=${icone}`,
    ...champs,
    `action=${article.includes('data-action-suivi')}`,
    `options=${article.includes('data-action-options')}`,
    `panneau=${article.includes('data-panneau-options')}`,
  ]
}

test('ENT-02 : chaque mise en page restitue toutes les entités, une fois chacune, dans l’ordre reçu', () => {
  for (const id of IDENTIFIANTS) {
    assert.deepEqual(articles(html[id]).map((article) => /data-entite="([^"]*)"/.exec(article)[1]), ['tmdb-personne:10205', 'univers:star-wars'], id)
  }
})

test('ENT-02-S3 : mêmes faits dans les quatre mises en page, avec le type et l’indice de désambiguïsation', () => {
  const reference = articles(html.classique).map(faits)
  assert.deepEqual(reference[0], [
    'tmdb-personne:10205', 'icone=film', 'libelle=Sigourney Weaver', 'type=Personne', 'indice=interprétation — Alien',
    'action=true', 'options=true', 'panneau=true',
  ])
  assert.deepEqual(reference[1], [
    'univers:star-wars', 'icone=film', 'libelle=Star Wars', 'type=Univers', 'indice=Univers tenu par l’exploitant',
    'suiveurs=12 personnes suivent', 'action=true', 'options=true', 'panneau=true',
  ])
  for (const id of IDENTIFIANTS.slice(1)) assert.deepEqual(articles(html[id]).map(faits), reference, `${id} diffère de classique`)
})

test('ENT-11 : aucun nombre de personnes n’est écrit pour une personne, que le serveur n’en restitue pas', () => {
  for (const id of IDENTIFIANTS) {
    const [personne] = articles(html[id])
    assert.doesNotMatch(personne, /data-champ="suiveurs"/, id)
    assert.doesNotMatch(texte(personne), /\d+ personnes? suivent?/, id)
  }
})

test('une mise en page ne porte aucune commande : boutons et panneau sont ceux de la couche contenu', () => {
  for (const id of IDENTIFIANTS) {
    const boutons = [...html[id].matchAll(/<button\b[^>]*>/g)].map((correspondance) => correspondance[0])
    assert.equal(boutons.length, ENTITES.length * 2, id)
    assert.ok(boutons.every((bouton) => /data-action-(suivi|options)/.test(bouton)), `${id} : ${boutons.join(' ')}`)
    assert.doesNotMatch(html[id], /<(input|select|textarea|form)\b/, id)
  }
})

test('ENT-10-S2 : aucune image ni adresse dans les vignettes, les icônes sont décoratives et dessinées sur place', () => {
  for (const id of IDENTIFIANTS) {
    const dessins = [...html[id].matchAll(/<svg\b[^>]*>/g)].map((correspondance) => correspondance[0])
    assert.equal(dessins.length, ENTITES.length, id)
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
      const page = await rendu.rendreEntites(id, ENTITES, niveau)
      const niveaux = [...page.matchAll(/<h([1-6])\b/g)].map((correspondance) => Number(correspondance[1]))
      assert.deepEqual(niveaux, [niveau, niveau], `${id} niveau ${niveau}`)
    }
  }
})

test('RGAA 9.1 : la liste sans puce garde sa sémantique dans Safari par un marqueur de largeur nulle', () => {
  for (const id of IDENTIFIANTS) {
    const source = readFileSync(new URL(`../src/mises-en-page/${id}/ListeEntites${NOMS[id]}.vue`, import.meta.url), 'utf8')
    assert.match(source, /list-style-type:\s*"\\200B"/, `${id} : marqueur de largeur nulle`)
    assert.doesNotMatch(source, /list-style:\s*none/, `${id} : list-style: none retire la sémantique de liste dans Safari`)
  }
})

test('RGAA 9.2, 9.3 : liste de vignettes, chaque article nommé par son titre, identifiants uniques', () => {
  for (const id of IDENTIFIANTS) {
    const page = html[id]
    assert.match(page, /^<ul\b(?![^>]*role=)/, `${id} : la racine est une liste native, sans rôle redondant`)
    assert.match(page, /^<ul\b[^>]*data-liste-entites="/, id)
    assert.equal(page.match(/<li\b[^>]*>(?:<!--\[-->)?<article\b/g)?.length, ENTITES.length, id)
    const titres = new Set([...page.matchAll(/<h[1-6]\b[^>]*\bid="([^"]+)"/g)].map((correspondance) => correspondance[1]))
    for (const article of articles(page)) {
      const nom = /aria-labelledby="([^"]+)"/.exec(article)
      assert.ok(nom && titres.has(nom[1]), `${id} : article sans nom accessible`)
    }
    const identifiants = [...page.matchAll(/\bid="([^"]+)"/g)].map((correspondance) => correspondance[1])
    assert.equal(new Set(identifiants).size, identifiants.length, `${id} : identifiants en double`)
    assert.doesNotMatch(page, /tabindex="[1-9]/, id)
  }
})

test('un texte d’une source externe est échappé, jamais interprété', async () => {
  const hostile = [{ ...ENTITES[0], libelle: '<script>alert(1)</script>', indice: '<b>gras</b>' }]
  for (const id of IDENTIFIANTS) {
    const page = await rendu.rendreEntites(id, hostile)
    assert.doesNotMatch(page, /<script>|<b>gras/, id)
    assert.match(page, /&lt;script&gt;alert\(1\)&lt;\/script&gt;/, id)
  }
})

test('liste vide : aucune vignette, aucune erreur', async () => {
  for (const id of IDENTIFIANTS) assert.equal(articles(await rendu.rendreEntites(id, [])).length, 0, id)
})

test('sélecteur central : la mise en page demandée, ou « classique » pour un identifiant inconnu', async () => {
  for (const id of IDENTIFIANTS) {
    assert.match(await rendu.rendreSelecteurEntites(id, ENTITES), new RegExp(`data-liste-entites="${id}"`), id)
  }
  for (const inconnu of ['inconnue', '', 'constructor', '__proto__']) {
    assert.match(await rendu.rendreSelecteurEntites(inconnu, ENTITES), /data-liste-entites="classique"/, inconnu)
  }
})
