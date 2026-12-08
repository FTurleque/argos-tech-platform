// Vignettes des sujets dans les quatre mises en page (SUJ-02-S3, SUJ-05, SUJ-07 ; AFF-02, AFF-05) : mêmes faits dans
// chaque mise en page, bouton fourni par la couche contenu (une mise en page ne porte aucune commande), icônes
// décoratives dessinées sur place. Le HTML est produit par vue/server-renderer (tests/support/rendu-ssr.mjs).
import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { ouvrirRendu } from './support/rendu-ssr.mjs'

const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']
const ETAT_SUIVI = { code: 'SUIVI', libelle: 'Suivi' }
const SUJETS = [
  {
    identifiant: 'python', libelle: 'Python', description: 'Versions de CPython.', icone: 'langage', etat: ETAT_SUIVI,
    precision: null, activite: '12 éléments sur 30 jours', suiveurs: '41 personnes suivent',
  },
  {
    identifiant: 'docker', libelle: 'Docker', description: 'Moteur de conteneurs.', icone: 'outil',
    etat: { code: 'INCLUS', libelle: 'Inclus' }, precision: 'Votre équipe suit ce sujet.',
    activite: '7 éléments sur 30 jours', suiveurs: null,
  },
  {
    identifiant: 'kotlin', libelle: 'Kotlin', description: 'Langage pour la JVM.', icone: 'base-de-donnees',
    etat: { code: 'NON_SUIVI', libelle: 'Non suivi' }, precision: null,
    activite: 'Aucun élément sur 30 jours', suiveurs: null,
  },
]

let rendu
const html = {}

before(async () => {
  rendu = await ouvrirRendu()
  for (const id of IDENTIFIANTS) html[id] = await rendu.rendreSujets(id, SUJETS)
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

/** Fragments `<article … data-sujet …>…</article>` (les articles ne s'imbriquent pas). */
function articles(page) {
  return [...page.matchAll(/<article\b[^>]*\bdata-sujet="[^"]*"[^>]*>[\s\S]*?<\/article>/g)].map((correspondance) => correspondance[0])
}

/** Faits d'une vignette : identifiant, champs `data-champ` et nom de l'icône. */
function faits(article) {
  const champs = [...article.matchAll(/data-champ="([\w-]+)"[^>]*>([\s\S]*?)<\/(?:h[1-6]|p|span)>/g)].map(
    (correspondance) => `${correspondance[1]}=${texte(correspondance[2])}`,
  )
  const icone = /data-icone="([\w-]+)"/.exec(article)?.[1]
  return [/data-sujet="([^"]*)"/.exec(article)[1], `icone=${icone}`, ...champs, `action=${article.includes('data-action-suivi')}`]
}

test('SUJ-02-S3 : chaque mise en page restitue tous les sujets, une fois chacun, dans l’ordre reçu', () => {
  for (const id of IDENTIFIANTS) {
    assert.deepEqual(articles(html[id]).map((article) => /data-sujet="([^"]*)"/.exec(article)[1]), ['python', 'docker', 'kotlin'], id)
  }
})

test('SUJ-02-S3 : mêmes faits dans les quatre mises en page', () => {
  const reference = articles(html.classique).map(faits)
  assert.deepEqual(reference[0], [
    'python', 'icone=langage', 'libelle=Python', 'description=Versions de CPython.', 'activite=12 éléments sur 30 jours',
    'suiveurs=41 personnes suivent', 'action=true',
  ])
  for (const id of IDENTIFIANTS.slice(1)) assert.deepEqual(articles(html[id]).map(faits), reference, `${id} diffère de classique`)
})

test('SUJ-05 : « Inclus » et sa précision remplacent le bouton, qui est rendu pour les deux autres états', () => {
  for (const id of IDENTIFIANTS) {
    const [python, docker, kotlin] = articles(html[id])
    assert.match(texte(docker), /Inclus/, id)
    assert.match(texte(docker), /Votre équipe suit ce sujet\./, id)
    assert.doesNotMatch(docker, /data-action-suivi/, `${id} : bouton d’un sujet inclus`)
    assert.match(python, /data-action-suivi/, id)
    assert.match(kotlin, /data-action-suivi/, id)
    assert.doesNotMatch(python, /data-champ="inclus"/, id)
  }
})

test('une mise en page ne porte aucune commande : le bouton est celui de la couche contenu', () => {
  for (const id of IDENTIFIANTS) {
    const boutons = [...html[id].matchAll(/<button\b[^>]*>/g)].map((correspondance) => correspondance[0])
    assert.equal(boutons.length, 2, id)
    assert.ok(boutons.every((bouton) => bouton.includes('data-action-suivi')), `${id} : ${boutons.join(' ')}`)
  }
})

test('SUJ-07, RGAA 1.1 : icônes décoratives dessinées sur place, sans image, sans adresse et sans lien', () => {
  for (const id of IDENTIFIANTS) {
    const dessins = [...html[id].matchAll(/<svg\b[^>]*>/g)].map((correspondance) => correspondance[0])
    assert.equal(dessins.length, SUJETS.length, id)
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
      const page = await rendu.rendreSujets(id, SUJETS, niveau)
      const niveaux = [...page.matchAll(/<h([1-6])\b/g)].map((correspondance) => Number(correspondance[1]))
      assert.deepEqual(niveaux, [niveau, niveau, niveau], `${id} niveau ${niveau}`)
    }
  }
})

test('RGAA 9.1 : la liste sans puce garde sa sémantique dans Safari par un marqueur de largeur nulle', () => {
  const noms = { classique: 'Classique', journal: 'Journal', fantaisie: 'Fantaisie', gazette: 'Gazette' }
  for (const id of IDENTIFIANTS) {
    const source = readFileSync(new URL(`../src/mises-en-page/${id}/ListeSujets${noms[id]}.vue`, import.meta.url), 'utf8')
    assert.match(source, /list-style-type:\s*"\\200B"/, `${id} : marqueur de largeur nulle`)
    assert.doesNotMatch(source, /list-style:\s*none/, `${id} : list-style: none retire la sémantique de liste dans Safari`)
  }
})

test('RGAA 9.2, 9.3 : liste de vignettes, chaque article nommé par son titre, identifiants uniques', () => {
  for (const id of IDENTIFIANTS) {
    const page = html[id]
    assert.match(page, /^<ul\b(?![^>]*role=)/, `${id} : la racine est une liste native, sans rôle redondant`)
    assert.match(page, /^<ul\b[^>]*data-liste-sujets="/, id)
    assert.equal(page.match(/<li\b[^>]*>(?:<!--\[-->)?<article\b/g)?.length, SUJETS.length, id)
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

test('un texte du catalogue est échappé, jamais interprété', async () => {
  const hostile = [{ ...SUJETS[0], libelle: '<script>alert(1)</script>', description: '<b>gras</b>' }]
  for (const id of IDENTIFIANTS) {
    const page = await rendu.rendreSujets(id, hostile)
    assert.doesNotMatch(page, /<script>|<b>gras/, id)
    assert.match(page, /&lt;script&gt;alert\(1\)&lt;\/script&gt;/, id)
  }
})

test('liste vide : aucune vignette, aucune erreur', async () => {
  for (const id of IDENTIFIANTS) assert.equal(articles(await rendu.rendreSujets(id, [])).length, 0, id)
})

test('sélecteur central : la mise en page demandée, ou « classique » pour un identifiant inconnu', async () => {
  for (const id of IDENTIFIANTS) {
    assert.match(await rendu.rendreSelecteurSujets(id, SUJETS), new RegExp(`data-liste-sujets="${id}"`), id)
  }
  for (const inconnu of ['inconnue', '', 'constructor', '__proto__']) {
    assert.match(await rendu.rendreSelecteurSujets(inconnu, SUJETS), /data-liste-sujets="classique"/, inconnu)
  }
})
