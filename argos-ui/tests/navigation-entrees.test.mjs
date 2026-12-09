// Entrées de la navigation principale (AFF-10-S1, AFF-10-S2, AFF-10-S4, PRF-20-S1, PRF-20-S3) : liste construite selon
// le client et le rôle, repère de la page courante. Module pur, sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { construireNavigation, estCourant, groupeCourant } from '../src/contenu/navigation.ts'

const PORTAIL = { desktop: false, adminPlateforme: false, alertesOuvertes: 0, themesActualites: [] }

/** Libellés de premier niveau, suivis de ceux du sous-menu entre crochets. */
function resume(entrees) {
  return entrees.map((entree) => {
    if (!entree.liens) return entree.libelle
    const libellesDuSousMenu = entree.liens.map((lien) => lien.libelle).join(' | ')
    return `${entree.libelle} [${libellesDuSousMenu}]`
  })
}

test('AFF-10-S1 : le portail web montre cinq entrées, sans Alertes, Poste ni Intégrité', () => {
  assert.deepEqual(resume(construireNavigation(PORTAIL)), [
    'Ma veille',
    'Actualités [Toutes les actualités | Gérer mes sujets]',
    'Suivre [Découvrir | Abonnements | Sources | Recherche]',
    'Inventaire',
    'Paramètres [Profil | Mise en page | À propos]',
  ])
})

test('AFF-10-S2 : un administrateur plateforme sur le desktop trouve Poste et Intégrité sous les paramètres', () => {
  const entrees = construireNavigation({ ...PORTAIL, desktop: true, adminPlateforme: true, alertesOuvertes: 3 })
  assert.deepEqual(resume(entrees), [
    'Ma veille',
    'Actualités [Toutes les actualités | Gérer mes sujets]',
    'Suivre [Découvrir | Abonnements | Sources | Recherche]',
    'Inventaire',
    'Alertes',
    'Paramètres [Profil | Mise en page | Poste | Intégrité | À propos]',
  ])
})

test('Alertes montre son nombre seulement quand il est positif, et son libellé reste celui du guide', () => {
  const alertes = (ouvertes) =>
    construireNavigation({ ...PORTAIL, desktop: true, alertesOuvertes: ouvertes }).find((entree) => entree.adresse === '/alertes')
  assert.equal(alertes(0).libelle, 'Alertes')
  assert.equal(alertes(0).compteur, null)
  assert.equal(alertes(4).compteur, 4)
})

test('un administrateur plateforme du portail web a Intégrité sans Poste', () => {
  const parametres = construireNavigation({ ...PORTAIL, adminPlateforme: true }).at(-1)
  assert.deepEqual(parametres.liens.map((lien) => lien.libelle), ['Profil', 'Mise en page', 'Intégrité', 'À propos'])
})

test('l’icône de paramètres porte un nom accessible et pas de texte visible', () => {
  const parametres = construireNavigation(PORTAIL).at(-1)
  assert.equal(parametres.icone, true)
  assert.equal(parametres.libelle, 'Paramètres')
})

test('PRF-20-S1 : le sous-menu Actualités liste les thèmes avec leur nombre, entre « Toutes » et « Gérer mes sujets »', () => {
  const entrees = construireNavigation({ ...PORTAIL, themesActualites: [{ theme: 'IA', total: 4 }, { theme: 'Java', total: 12 }] })
  const actualites = entrees.find((entree) => entree.libelle === 'Actualités')
  assert.deepEqual(
    actualites.liens.map((lien) => [lien.libelle, lien.adresse, lien.compteur]),
    [
      ['Toutes les actualités', '/actualites', null],
      ['IA', '/actualites?theme=IA', 4],
      ['Java', '/actualites?theme=Java', 12],
      ['Gérer mes sujets', '/decouvrir', null],
    ],
  )
})

test('l’adresse d’un thème échappe son nom', () => {
  const entrees = construireNavigation({ ...PORTAIL, themesActualites: [{ theme: 'C++ & Rust', total: 1 }] })
  const lien = entrees.find((entree) => entree.libelle === 'Actualités').liens[1]
  assert.equal(lien.adresse, '/actualites?theme=C%2B%2B%20%26%20Rust')
})

test('un thème sans élément n’est jamais proposé (PRF-20)', () => {
  const entrees = construireNavigation({ ...PORTAIL, themesActualites: [{ theme: 'Cinéma', total: 0 }, { theme: 'Java', total: 2 }] })
  const libelles = entrees.find((entree) => entree.libelle === 'Actualités').liens.map((lien) => lien.libelle)
  assert.deepEqual(libelles, ['Toutes les actualités', 'Java', 'Gérer mes sujets'])
})

test('AFF-10-S4 : la page courante est repérée dans son lien et dans l’entrée de premier niveau qui la contient', () => {
  const entrees = construireNavigation(PORTAIL)
  const route = { path: '/abonnements', query: {} }
  const suivre = entrees.find((entree) => entree.libelle === 'Suivre')
  assert.equal(groupeCourant(suivre, route), true)
  assert.equal(estCourant(suivre.liens[0], route), false)
  assert.equal(estCourant(suivre.liens[1], route), true)
  assert.equal(estCourant(suivre.liens[2], route), false)
  assert.equal(groupeCourant(entrees.find((entree) => entree.libelle === 'Actualités'), route), false)
})

test('« Gérer mes sujets » mène à « Découvrir » sans jamais porter le repère : « Suivre » seul le porte', () => {
  const entrees = construireNavigation(PORTAIL)
  const route = { path: '/decouvrir', query: {} }
  const reperes = entrees.flatMap((entree) => entree.liens ?? []).filter((lien) => estCourant(lien, route))
  assert.deepEqual(reperes.map((lien) => lien.libelle), ['Découvrir'])
  const groupes = entrees.filter((entree) => entree.liens)
  assert.equal(groupes.filter((entree) => groupeCourant(entree, route)).map((entree) => entree.libelle).join(), 'Suivre')
})

test('une page enfant garde repérée l’entrée qui la contient, mais pas le lien exact', () => {
  const entrees = construireNavigation(PORTAIL)
  const route = { path: '/recherche/vues/abc', query: {} }
  const suivre = entrees.find((entree) => entree.libelle === 'Suivre')
  assert.equal(groupeCourant(suivre, route), true)
  assert.equal(suivre.liens.some((lien) => estCourant(lien, route)), false)
})

test('la page Actualités distingue « Toutes » d’un thème par la requête', () => {
  const entrees = construireNavigation({ ...PORTAIL, themesActualites: [{ theme: 'Java', total: 2 }] })
  const liens = entrees.find((entree) => entree.libelle === 'Actualités').liens
  const toutes = liens[0]
  const java = liens[1]
  assert.equal(estCourant(toutes, { path: '/actualites', query: {} }), true)
  assert.equal(estCourant(java, { path: '/actualites', query: {} }), false)
  assert.equal(estCourant(toutes, { path: '/actualites', query: { theme: 'Java' } }), false)
  assert.equal(estCourant(java, { path: '/actualites', query: { theme: 'Java' } }), true)
  const groupeActualites = entrees.find((entree) => entree.libelle === 'Actualités')
  assert.equal(groupeCourant(groupeActualites, { path: '/actualites', query: { theme: 'Java' } }), true)
})
