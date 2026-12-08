// Rendu des quatre mises en page sur un même jeu de données (AFF-02) et contrôles d'accessibilité
// scriptés sur le HTML produit (AFF-05, RGAA 4.1.2 : thèmes 1 images, 6 liens, 8 éléments
// obligatoires, 9 structuration). Le HTML est produit par vue/server-renderer (tests/support/rendu-ssr.mjs),
// sans navigateur ni réseau. Les contrôles qui exigent un navigateur (contraste rendu, ordre de
// tabulation, largeur d'un téléphone, mouvement réduit) sont dans e2e/accessibilite/.
import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { veilleAffichee } from '../src/contenu/veille-affichee.ts'
import { ouvrirRendu } from './support/rendu-ssr.mjs'

const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']
let rendu
const html = {}

before(async () => {
  rendu = await ouvrirRendu()
  for (const id of IDENTIFIANTS) html[id] = await rendu.rendre(id)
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

/** Fragments `<article … data-element …>…</article>` (les articles ne s'imbriquent pas). */
function articles(page) {
  return [...page.matchAll(/<article\b[^>]*\bdata-element\b[^>]*>[\s\S]*?<\/article>/g)].map((correspondance) => correspondance[0])
}

/** Faits restitués par un article, lus par leurs marqueurs `data-champ` et `data-mention`. */
function faits(article) {
  const champs = {}
  for (const correspondance of article.matchAll(/data-(champ|mention)="([\w-]+)"[^>]*>([\s\S]*?)<\/(span|li|p|dd|h[1-6])>/g)) {
    const cle = `${correspondance[1]}:${correspondance[2]}`
    ;(champs[cle] ??= []).push(texte(correspondance[3]))
  }
  champs.liens = [...article.matchAll(/href="([^"]*)"/g)].map((correspondance) => correspondance[1])
  return champs
}

/** Champs de la rubrique « À savoir » attendus pour les faits de la source d'un élément (PRF-11). */
function faitsDeSourceAttendus(source) {
  if (!source) return {}
  const attendus = {}
  if (source.extrait) attendus['champ:extrait'] = [source.extrait]
  if (source.paquets.length) {
    attendus['champ:paquet'] = source.paquets.map((paquet) => paquet.nom)
    attendus['champ:versions'] = source.paquets.map((paquet) => paquet.versions)
    attendus['champ:correctif'] = source.paquets.map((paquet) => paquet.correctif)
  }
  if (source.precision) attendus['champ:precision'] = [source.precision]
  return attendus
}

/** Libellé attendu de la source : un lien http(s) annonce qu'il ouvre une nouvelle fenêtre. */
function sourceAttendue(source) {
  return source.nom + (/^https?:\/\//i.test(source.url ?? '') ? ' (nouvelle fenêtre)' : '')
}

/** Champs attendus seulement quand l'élément les porte : rubriques, gravité, résumé et action. */
function champsFacultatifsAttendus(element) {
  const attendus = {}
  if (element.rubriques.length) attendus['champ:rubrique'] = element.rubriques.map((rubrique) => rubrique.libelle)
  if (element.gravite) attendus['champ:gravite'] = [element.gravite.libelle]
  if (element.resume) attendus['champ:resume'] = [element.resume]
  if (element.action) attendus['champ:action'] = [element.action]
  return attendus
}

/** Champs attendus pour les projets concernés, ou la mention qu'aucun n'est visible. */
function champsDeProjetsAttendus(projets) {
  const attendus = {}
  if (projets.length) attendus['champ:projet'] = projets.map((projet) => projet.nom)
  else attendus['champ:sans-projet'] = ['aucun projet visible']
  const niveaux = projets.filter((projet) => projet.niveau).map((projet) => projet.niveau.libelle)
  if (niveaux.length) attendus['champ:niveau'] = niveaux
  return attendus
}

/** Mentions attendues en plus de la source, chacune seulement quand l'élément la porte. */
function mentionsFacultativesAttendues(mentions) {
  const attendues = {}
  if (mentions.niveauConfiance) attendues['mention:confiance'] = [mentions.niveauConfiance.libelle]
  if (mentions.resumeProduitParIA) attendues['mention:ia'] = ["produit par l'IA, à vérifier à la source"]
  if (mentions.validation) attendues['mention:validation'] = [mentions.validation]
  if (mentions.origines.length) attendues['mention:origine'] = [mentions.origines.join(' · ')]
  if (mentions.sujets.length) attendues['mention:sujets'] = [mentions.sujets.join(' · ')]
  if (mentions.attribution) attendues['mention:attribution'] = [mentions.attribution]
  if (mentions.gardeFous.length) attendues['mention:garde-fou'] = [...mentions.gardeFous]
  return attendues
}

/** Faits attendus d'un élément du modèle, indépendants de toute mise en page. */
function faitsAttendus(element) {
  return {
    'champ:type': [element.type.libelle],
    'champ:titre': [element.titre],
    'mention:source': [sourceAttendue(element.mentions.source)],
    ...champsFacultatifsAttendus(element),
    ...faitsDeSourceAttendus(element.faits),
    ...champsDeProjetsAttendus(element.projets),
    ...mentionsFacultativesAttendues(element.mentions),
  }
}

/** Chaque article de la mise en page « classique » porte les faits attendus de l'élément de même rang. */
function verifierFaitsAttendus(elements, reference) {
  elements.forEach((element, position) => {
    for (const [cle, valeurs] of Object.entries(faitsAttendus(element))) {
      assert.deepEqual(reference[position][cle], valeurs, `classique, élément ${element.identifiant}, ${cle}`)
    }
  })
}

test('AFF-02 : chaque mise en page restitue tous les éléments, une fois chacun, dans l’ordre reçu', () => {
  const titres = rendu.veilleApercu.elements.map((element) => element.titre)
  for (const id of IDENTIFIANTS) {
    const lus = articles(html[id]).map((article) => faits(article)['champ:titre']?.[0])
    assert.deepEqual(lus, titres, id)
  }
})

test('AFF-02 : mêmes faits, mêmes liens et mêmes mentions dans les quatre mises en page', () => {
  const reference = articles(html.classique).map(faits)
  verifierFaitsAttendus(rendu.veilleApercu.elements, reference)
  for (const id of IDENTIFIANTS.slice(1)) {
    assert.deepEqual(articles(html[id]).map(faits), reference, `${id} diffère de classique`)
  }
})

/** Fiche de `/me/veille` au contenu hostile : balises dans le titre et l'extrait, lien `javascript:`. */
const FICHE_RECUE = {
  type: 'FICHE_REGLEMENTAIRE', id: 'f1', source: 'JORF', identifiant: 'JORFTEXT000001', titre: 'Décret <b>relatif</b> à la paie',
  resume: 'Résumé de la fiche.', gravite: null, date: '2026-11-02T00:00:00Z', dateEffet: '2027-01-01',
  lien: 'javascript:alert(1)', profils: ['expert-metier'],
  rubriques: [{ profil: 'expert-metier', identifiant: 'reglementation', libelle: 'Réglementation' }],
  gardeFous: ['Les fiches informent ; elles ne constituent pas un avis juridique.'],
  mentionValidation: "validée par l'expert métier", projets: [], abonnements: [],
  mentionIa: "produit par l'IA", mentionSource: 'Source : DILA, Licence Ouverte 2.0.',
  faits: { extrait: 'Notice : <b>le décret</b> fixe le taux.', paquets: [], autresPaquets: 0, action: null },
}

/** Avis de `/me/veille` retenu par un abonnement, sur deux projets de même nom. */
const AVIS_RECU = {
  type: 'AVIS_SECURITE', id: 'a1', source: 'OSV', identifiant: 'GHSA-1', titre: 'Avis retenu par un abonnement',
  resume: null, gravite: 'CRITICAL', date: '2026-11-10T00:00:00Z', dateEffet: null, lien: 'https://osv.dev/GHSA-1',
  profils: [], rubriques: [], gardeFous: [], mentionValidation: null,
  projets: [{ projetId: 'p1', projet: 'Paie', niveau: 'EXACT' }, { projetId: 'p2', projet: 'Paie', niveau: 'PROBABLE' }],
  abonnements: ['abo'], mentionIa: null, mentionSource: null,
  faits: {
    extrait: 'Une faille dans la bibliothèque.', autresPaquets: 2, action: 'Mettre org.exemple:lib à la version 2.0.0.',
    paquets: [{
      paquet: 'org.exemple:lib', ecosysteme: 'Maven',
      plages: { montrees: [{ depuis: null, avant: '2.0.0', jusqua: null }], autres: 0 },
      versions: { montrees: [], autres: 0 }, corrigees: { montrees: ['2.0.0'], autres: 0 },
      sansCorrectif: { montrees: [], autres: 0 },
    }],
  },
}

/** Contenu externe d'une page : échappé, présenté comme une citation, et sans lien non http. */
function verifierContenuExterne(page, id) {
  assert.doesNotMatch(page, /data-exemple/, id)
  assert.doesNotMatch(page, /<b>relatif/, `${id} : titre externe échappé`)
  assert.doesNotMatch(page, /<b>le décret/, `${id} : extrait externe échappé (PRF-11-S4)`)
  assert.match(texte(page), /Extrait de la source :/, `${id} : l’extrait est présenté comme une citation`)
  for (const article of articles(page)) {
    assert.match(texte(/<div[^>]*data-a-savoir[\s\S]*/.exec(article)?.[0] ?? ''), /^À savoir/, `${id} : rubrique « À savoir »`)
  }
  assert.doesNotMatch(page, /href="javascript:/, `${id} : lien non http refusé`)
}

/** Échéance de produit retenue par deux sujets suivis (PRF-15, SUJ-10, SUJ-11), détail et motifs du serveur. */
const ECHEANCE_RECUE = {
  type: 'ECHEANCE_PRODUIT', id: 'e1', source: 'endoflife.date', identifiant: 'eclipse-temurin', titre: 'eclipse-temurin 17',
  resume: 'Fin des mises à jour publiques.', gravite: null, date: '2027-09-30T00:00:00Z', dateEffet: '2027-09-30', lien: null,
  profils: ['developpeur'], rubriques: [{ profil: 'developpeur', identifiant: 'fins-de-support', libelle: 'Fins de support' }],
  gardeFous: [], mentionValidation: null, projets: [], abonnements: ['abo'],
  motifs: [{ type: 'SUJET', id: 'openjdk', libelle: 'OpenJDK' }, { type: 'SUJET', id: 'java', libelle: 'Java' }],
  echeance: { produit: 'eclipse-temurin', version: '17', nature: 'FIN_DE_SUPPORT' },
}

test('PRF-15, SUJ-10 : une échéance de produit nomme sa nature, son produit, sa date et ses sujets dans les quatre mises en page', async () => {
  const veille = veilleAffichee({ profilsActifs: ['developpeur'], items: [ECHEANCE_RECUE], page: 0, size: 50, total: 1 })
  const pages = {}
  for (const id of IDENTIFIANTS) pages[id] = await rendu.rendre(id, veille)
  const reference = articles(pages.classique).map(faits)
  verifierFaitsAttendus(veille.elements, reference)
  assert.deepEqual(reference[0]['champ:type'], ['Fin de support'])
  assert.deepEqual(reference[0]['champ:titre'], ['eclipse-temurin 17'])
  assert.deepEqual(reference[0]['mention:source'], ['endoflife.date'])
  assert.deepEqual(reference[0]['mention:date'], ['30 septembre 2027'])
  assert.deepEqual(reference[0]['mention:sujets'], ['OpenJDK · Java'])
  for (const id of IDENTIFIANTS) {
    assert.deepEqual(articles(pages[id]).map(faits), reference, `${id} diffère de classique`)
    assert.doesNotMatch(texte(pages[id]), /ECHEANCE_PRODUIT/, `${id} : le type brut n’est pas affiché`)
  }
})

test('AFF-02 : la veille réelle de /me/veille, transposée, garde ses faits et ses mentions dans les quatre mises en page', async () => {
  const items = [FICHE_RECUE, AVIS_RECU]
  const veille = veilleAffichee({ profilsActifs: ['expert-metier'], items, page: 0, size: 50, total: 2 })
  const pages = {}
  for (const id of IDENTIFIANTS) pages[id] = await rendu.rendre(id, veille)
  const reference = articles(pages.classique).map(faits)
  verifierFaitsAttendus(veille.elements, reference)
  assert.deepEqual(reference[0]['mention:attribution'], ['Source : DILA, Licence Ouverte 2.0.'])
  assert.deepEqual(reference[0]['mention:ia'], ["produit par l'IA, à vérifier à la source"])
  assert.deepEqual(reference[1]['mention:origine'], ['Abonnement personnel'])
  assert.deepEqual(reference[1]['champ:projet'], ['Paie', 'Paie'], 'deux projets de même nom restent affichés')
  assert.deepEqual(reference[1]['champ:correctif'], ['Version corrigée : 2.0.0'])
  assert.deepEqual(reference[1]['champ:action'], ['Mettre org.exemple:lib à la version 2.0.0.'])
  for (const id of IDENTIFIANTS) {
    assert.deepEqual(articles(pages[id]).map(faits), reference, `${id} diffère de classique`)
    verifierContenuExterne(pages[id], id)
  }
})

/** Entrées du sommaire d'une page : libellé de la rubrique et nombre annoncé. */
function entreesDuSommaire(page) {
  return [...page.matchAll(/<li\b[^>]*\bdata-rubrique\b[^>]*>([\s\S]*?)<\/li>/g)].map((correspondance) => {
    const [, libelle, nombre] = /^([^(\d]*)\(?(\d+ éléments?)\)?$/.exec(texte(correspondance[1]))
    return [libelle.trim(), nombre]
  })
}

test('PRF-10, AFF-02 : le sommaire compte toute la veille, les éléments affichés étant ceux de la page', async () => {
  const sommaire = [
    { profil: 'developpeur', identifiant: 'securite', libelle: 'Sécurité', nombre: 42 },
    { profil: 'developpeur', identifiant: 'versions', libelle: 'Versions', nombre: 0 },
  ]
  const veille = veilleAffichee({ profilsActifs: ['developpeur'], items: [AVIS_RECU], page: 0, size: 1, total: 42, sommaire })
  const pages = {}
  for (const id of IDENTIFIANTS) pages[id] = await rendu.rendre(id, veille)
  for (const id of IDENTIFIANTS) {
    assert.deepEqual(entreesDuSommaire(pages[id]), [['Sécurité', '42 éléments'], ['Versions', '0 élément']], id)
  }
  assert.match(texte(pages.classique), /1 élément affiché, de vos profils actifs/)
})

test('AFF-02 : la mention « résumé produit par l’IA » figure sur chaque résumé IA, et seulement sur eux', () => {
  const attendu = rendu.veilleApercu.elements.filter((element) => element.mentions.resumeProduitParIA).length
  assert.ok(attendu > 0)
  for (const id of IDENTIFIANTS) {
    assert.equal(html[id].match(/data-mention="ia"/g)?.length ?? 0, attendu, id)
  }
})

test('le jeu d’exemple est annoncé comme tel dans chaque mise en page, et un jeu réel ne l’est pas', async () => {
  const reelle = { ...rendu.veilleApercu, exemple: false }
  for (const id of IDENTIFIANTS) {
    assert.match(html[id], /data-exemple[^>]*>Données d’exemple/, id)
    assert.doesNotMatch(await rendu.rendre(id, reelle), /data-exemple/, id)
  }
})

test('liens : seules les sources http(s) sont cliquables, en nouvelle fenêtre annoncée, avec rel="noopener noreferrer"', async () => {
  const hostile = {
    ...rendu.veilleApercu,
    elements: [
      {
        ...rendu.veilleApercu.elements[0],
        titre: '<script>alert(1)</script>',
        mentions: { ...rendu.veilleApercu.elements[0].mentions, source: { nom: 'piège', url: 'javascript:alert(1)' } },
      },
    ],
  }
  for (const id of IDENTIFIANTS) {
    const page = html[id]
    for (const lien of page.matchAll(/<a\b[^>]*>/g)) {
      assert.match(lien[0], /href="https?:\/\//, `${id} : ${lien[0]}`)
      assert.match(lien[0], /rel="noopener noreferrer"/, `${id} : ${lien[0]}`)
    }
    const piege = await rendu.rendre(id, hostile)
    assert.doesNotMatch(piege, /javascript:/, id)
    assert.doesNotMatch(piege, /<script>/, id)
    assert.match(piege, /&lt;script&gt;alert\(1\)&lt;\/script&gt;/, id)
  }
})

test('RGAA 6.1, 6.2 : chaque lien a un intitulé non vide', () => {
  for (const id of IDENTIFIANTS) {
    for (const correspondance of html[id].matchAll(/<a\b[^>]*>([\s\S]*?)<\/a>/g)) {
      assert.ok(texte(correspondance[1]).length > 0, `${id} : lien sans intitulé`)
    }
    assert.doesNotMatch(html[id], /<button\b/, `${id} : une mise en page ne porte aucune commande`)
  }
})

test('RGAA 9.1 : hiérarchie de titres sans saut, à partir du niveau demandé', async () => {
  for (const id of IDENTIFIANTS) {
    for (const niveau of [1, 2, 3]) {
      const page = niveau === 2 ? html[id] : await rendu.rendre(id, rendu.veilleApercu, niveau)
      const niveaux = [...page.matchAll(/<h([1-6])\b/g)].map((correspondance) => Number(correspondance[1]))
      assert.equal(niveaux[0], niveau, `${id} : premier titre`)
      assert.ok(niveaux.every((niveauTitre) => niveauTitre >= niveau), `${id} : titre au-dessus du niveau demandé`)
      niveaux.forEach((niveauTitre, position) => {
        if (position > 0) {
          assert.ok(niveauTitre <= niveaux[position - 1] + 1, `${id} : saut de h${niveaux[position - 1]} à h${niveauTitre}`)
        }
      })
      const titresElements = articles(page).map((article) => Number(/<h([1-6])\b/.exec(article)[1]))
      assert.ok(titresElements.every((niveauTitre) => niveauTitre === niveau + 1), `${id} : titres des éléments au niveau ${niveau + 1}`)
    }
  }
})

/** La racine et chaque article sont nommés par un titre de la page, et aucun identifiant n'est répété. */
function verifierNomsAccessibles(page, id) {
  const idsDeTitres = new Set([...page.matchAll(/<h[1-6]\b[^>]*\bid="([^"]+)"/g)].map((correspondance) => correspondance[1]))
  const racine = /^<section\b[^>]*aria-labelledby="([^"]+)"/.exec(page)
  assert.ok(racine && idsDeTitres.has(racine[1]), `${id} : la racine est une région nommée par un titre`)
  for (const article of articles(page)) {
    const nom = /aria-labelledby="([^"]+)"/.exec(article)
    assert.ok(nom && idsDeTitres.has(nom[1]), `${id} : article sans nom accessible`)
  }
  const identifiants = [...page.matchAll(/\bid="([^"]+)"/g)].map((correspondance) => correspondance[1])
  assert.equal(new Set(identifiants).size, identifiants.length, `${id} : identifiants en double`)
}

/** Les éléments sont les items d'une liste ; aucune balise de liste n'a d'autre enfant que `<li>`. */
function verifierListes(page, id) {
  assert.equal(page.match(/<li\b[^>]*>(?:<!--\[-->)?<article\b/g)?.length, rendu.veilleApercu.elements.length, id)
  for (const liste of page.matchAll(/<(ul|ol)\b[^>]*>((?:<!--[\s\S]*?-->)*)<(\w+)/g)) {
    assert.equal(liste[3], 'li', `${id} : <${liste[1]}> contient <${liste[3]}>`)
  }
  assert.ok(page.match(/role="list"/g).length >= 2, `${id} : listes sans puce restituées comme listes`)
}

test('RGAA 9.2, 9.3 : région nommée par le titre principal, articles nommés par leur titre, listes structurées', () => {
  for (const id of IDENTIFIANTS) {
    verifierNomsAccessibles(html[id], id)
    verifierListes(html[id], id)
  }
})

test('RGAA 1.1, 1.2 : images et dessins décoratifs ignorés des technologies d’assistance', () => {
  for (const id of IDENTIFIANTS) {
    for (const svg of html[id].matchAll(/<svg\b[^>]*>/g)) {
      const decoratif = /aria-hidden="true"/.test(svg[0])
      const informatif = /role="img"/.test(svg[0]) && /aria-label="[^"]+"/.test(svg[0])
      assert.ok(decoratif || informatif, `${id} : ${svg[0]}`)
      if (decoratif) assert.match(svg[0], /focusable="false"/, `${id} : ${svg[0]}`)
    }
    for (const img of html[id].matchAll(/<img\b[^>]*>/g)) {
      assert.match(img[0], /\balt="/, `${id} : ${img[0]}`)
    }
    assert.doesNotMatch(html[id], /tabindex="[1-9]/, `${id} : ordre de tabulation forcé`)
  }
})

test('veille vide : aucune erreur, aucun élément, sommaire à zéro', async () => {
  const vide = { exemple: false, composeeLe: null, rubriques: [], elements: [] }
  for (const id of IDENTIFIANTS) {
    const page = await rendu.rendre(id, vide)
    assert.equal(articles(page).length, 0, id)
    assert.match(page, /date non communiquée/, id)
  }
})

test('sélecteur central : la mise en page demandée, ou « classique » pour un identifiant inconnu', async () => {
  for (const id of IDENTIFIANTS) {
    assert.match(await rendu.rendreSelecteur(id), new RegExp(`data-mise-en-page="${id}"`), id)
  }
  for (const inconnu of ['inconnue', '', 'constructor', '__proto__']) {
    assert.match(await rendu.rendreSelecteur(inconnu), /data-mise-en-page="classique"/, inconnu)
  }
})
