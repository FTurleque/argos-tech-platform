// Entrées de la navigation principale (AFF-10-S1, AFF-10-S2, AFF-10-S4, AFF-10-S6, PRF-23) : liste construite selon le
// client et le rôle, repère de la page courante. Module pur, sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { construireNavigation, estCourant, groupeCourant } from '../src/contenu/navigation.ts'

const PORTAIL = { desktop: false, adminPlateforme: false, alertesOuvertes: 0, invitationsRecues: 0 }

/** Libellés de premier niveau, suivis de ceux du sous-menu entre crochets. */
function resume(entrees) {
  return entrees.map((entree) => {
    if (!entree.liens) return entree.libelle
    const libellesDuSousMenu = entree.liens.map((lien) => lien.libelle).join(' | ')
    return `${entree.libelle} [${libellesDuSousMenu}]`
  })
}

const ABONNER = 'S’abonner [Recherche | Gérer l’actualité | Gérer ma veille | Mes abonnements | Sources]'
const A_PROPOS = 'À propos [ARGOS en bref | Guide utilisateur]'

test('AFF-10-S1 : le portail web montre cinq entrées, sans Alertes, puis l’icône de paramétrage sans Poste ni Intégrité', () => {
  const navigation = construireNavigation(PORTAIL)
  assert.deepEqual(resume(navigation.principales), ['Ma veille', 'Actualités', ABONNER, 'Inventaire', A_PROPOS])
  assert.deepEqual(resume([navigation.parametres]), ['Paramètres [Profils | Mise en page | Espaces]'])
})

test('AFF-10-S2 : un administrateur plateforme sur le desktop trouve Alertes au premier niveau, Poste et Intégrité dans les paramètres', () => {
  const navigation = construireNavigation({ ...PORTAIL, desktop: true, adminPlateforme: true, alertesOuvertes: 3 })
  assert.deepEqual(resume(navigation.principales), ['Ma veille', 'Actualités', ABONNER, 'Inventaire', 'Alertes', A_PROPOS])
  assert.deepEqual(resume([navigation.parametres]), ['Paramètres [Profils | Mise en page | Espaces | Poste | Sources officielles | Intégrité]'])
})

test('Alertes montre son nombre seulement quand il est positif, et son libellé reste celui du guide', () => {
  const alertes = (ouvertes) =>
    construireNavigation({ ...PORTAIL, desktop: true, alertesOuvertes: ouvertes }).principales.find((entree) => entree.adresse === '/alertes')
  assert.equal(alertes(0).libelle, 'Alertes')
  assert.equal(alertes(0).compteur, null)
  assert.equal(alertes(4).compteur, 4)
})

test('AFF-10-S2 : « Espaces » porte le nombre d’invitations reçues quand il y en a', () => {
  const espaces = (recues) =>
    construireNavigation({ ...PORTAIL, invitationsRecues: recues }).parametres.liens.find((lien) => lien.adresse === '/espaces')
  assert.equal(espaces(0).compteur, null)
  assert.equal(espaces(2).compteur, 2)
})

test('la page d’un espace repère l’icône de paramétrage', () => {
  const { parametres } = construireNavigation(PORTAIL)
  assert.equal(groupeCourant(parametres, { path: '/espaces/un-espace', query: { partie: 'radar' } }), true)
})

test('un administrateur plateforme du portail web a Intégrité sans Poste', () => {
  const { parametres } = construireNavigation({ ...PORTAIL, adminPlateforme: true })
  assert.deepEqual(parametres.liens.map((lien) => lien.libelle), ['Profils', 'Mise en page', 'Espaces', 'Sources officielles', 'Intégrité'])
})

test('l’icône de paramétrage porte un nom accessible et pas de texte visible', () => {
  const { parametres } = construireNavigation(PORTAIL)
  assert.equal(parametres.icone, true)
  assert.equal(parametres.libelle, 'Paramètres')
})

test('PRF-23 : « Actualités » est un lien simple, repéré quel que soit le thème filtré', () => {
  const actualites = construireNavigation(PORTAIL).principales.find((entree) => entree.libelle === 'Actualités')
  assert.equal(actualites.liens, undefined)
  assert.equal(actualites.adresse, '/actualites')
  assert.equal(estCourant(actualites, { path: '/actualites', query: {} }), true)
  assert.equal(estCourant(actualites, { path: '/actualites', query: { theme: 'Java' } }), true)
})

test('les adresses de « S’abonner » et d’« À propos » sont celles de la conception (DC-1)', () => {
  const { principales } = construireNavigation(PORTAIL)
  const adresses = principales.filter((entree) => entree.liens).flatMap((entree) => entree.liens.map((lien) => lien.adresse))
  assert.deepEqual(adresses, ['/recherche', '/abonner/actualite', '/abonner/veille', '/abonnements', '/sources', '/a-propos', '/a-propos/guide'])
})

test('AFF-10-S4 : la page courante est repérée dans son lien et dans l’entrée de premier niveau qui la contient', () => {
  const { principales } = construireNavigation(PORTAIL)
  const route = { path: '/abonnements', query: {} }
  const abonner = principales.find((entree) => entree.id === 'abonner')
  assert.equal(groupeCourant(abonner, route), true)
  assert.deepEqual(abonner.liens.filter((lien) => estCourant(lien, route)).map((lien) => lien.libelle), ['Mes abonnements'])
  assert.equal(groupeCourant(principales.find((entree) => entree.id === 'a-propos'), route), false)
})

test('le guide est repéré seul : « ARGOS en bref » ne porte pas le repère de sa page enfant', () => {
  const aPropos = construireNavigation(PORTAIL).principales.find((entree) => entree.id === 'a-propos')
  const route = { path: '/a-propos/guide', query: {} }
  assert.equal(groupeCourant(aPropos, route), true)
  assert.deepEqual(aPropos.liens.filter((lien) => estCourant(lien, route)).map((lien) => lien.libelle), ['Guide utilisateur'])
})

test('une page enfant garde repérée l’entrée qui la contient, mais pas le lien exact', () => {
  const abonner = construireNavigation(PORTAIL).principales.find((entree) => entree.id === 'abonner')
  const route = { path: '/recherche/vues/abc', query: {} }
  assert.equal(groupeCourant(abonner, route), true)
  assert.equal(abonner.liens.some((lien) => estCourant(lien, route)), false)
})

test('les paramètres sont repérés sur leurs pages', () => {
  const { parametres } = construireNavigation(PORTAIL)
  assert.equal(groupeCourant(parametres, { path: '/affichage', query: {} }), true)
  assert.equal(groupeCourant(parametres, { path: '/veille', query: {} }), false)
})
