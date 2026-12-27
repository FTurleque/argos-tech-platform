// Couche contenu de la page « Gérer ma veille » (SUJ-02, SUJ-05, SUJ-06) : modèle de vignette, libellés d'état et de bouton,
// requête du catalogue, messages d'échec du suivi. Module pur, sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { TAILLE_PAGE_SUJETS, TAILLE_SUJETS_RECHERCHE, requeteSujets } from '../src/api/sujets-criteres.ts'
import {
  CATEGORIE_PAR_DEFAUT,
  ONGLETS_SUJETS,
  echecDeCatalogue,
  libelleBouton,
  messageEchecSuivi,
  vignetteSujet,
} from '../src/contenu/sujets.ts'

const PYTHON = {
  id: 'python',
  libelle: 'Python',
  description: 'Versions de CPython et changements annoncés pour les mises à niveau.',
  categorie: 'developpement',
  icone: 'langage',
  etatSuivi: 'SUIVI',
  elements30j: 12,
  comptes: 41,
}

test('SUJ-02-S5 : la vignette porte l’icône, le libellé, la description et les deux indicateurs du sujet', () => {
  assert.deepEqual(vignetteSujet(PYTHON), {
    identifiant: 'python',
    libelle: 'Python',
    description: 'Versions de CPython et changements annoncés pour les mises à niveau.',
    icone: 'langage',
    etat: { code: 'SUIVI', libelle: 'Suivi' },
    precision: null,
    activite: '12 éléments sur 30 jours',
    suiveurs: '41 personnes suivent',
  })
})

test('SUJ-06-S2 : sans nombre de comptes dans la réponse, la vignette n’affiche aucun nombre de personnes', () => {
  const { comptes, ...sansComptes } = PYTHON
  assert.equal(comptes, 41)
  assert.equal(vignetteSujet(sansComptes).suiveurs, null)
})

test('SUJ-06-S3 : au seuil exact, la vignette affiche « 5 personnes suivent »', () => {
  assert.equal(vignetteSujet({ ...PYTHON, comptes: 5 }).suiveurs, '5 personnes suivent')
})

test('l’activité se dit au singulier et à zéro', () => {
  assert.equal(vignetteSujet({ ...PYTHON, elements30j: 1 }).activite, '1 élément sur 30 jours')
  assert.equal(vignetteSujet({ ...PYTHON, elements30j: 0 }).activite, 'Aucun élément sur 30 jours')
})

test('SUJ-06-S5 : avant le premier recalcul, la vignette n’a aucune valeur et dit que l’activité n’est pas encore calculée', () => {
  const { elements30j, comptes, ...sansIndicateur } = PYTHON
  assert.deepEqual([elements30j, comptes], [12, 41])
  const vignette = vignetteSujet(sansIndicateur)
  assert.equal(vignette.activite, 'Activité sur 30 jours : pas encore calculée')
  assert.equal(vignette.suiveurs, null)
})

test('SUJ-05 : un sujet inclus par l’équipe est dit « Inclus » et précise que l’équipe le suit', () => {
  const vignette = vignetteSujet({ ...PYTHON, etatSuivi: 'INCLUS' })
  assert.deepEqual(vignette.etat, { code: 'INCLUS', libelle: 'Inclus' })
  assert.equal(vignette.precision, 'Votre équipe suit ce sujet.')
})

test('un sujet non suivi est dit « Non suivi », sans précision', () => {
  const vignette = vignetteSujet({ ...PYTHON, etatSuivi: 'NON_SUIVI' })
  assert.deepEqual(vignette.etat, { code: 'NON_SUIVI', libelle: 'Non suivi' })
  assert.equal(vignette.precision, null)
})

test('SUJ-02-S5, SUJ-05 : « Suivre », « Suivi » (« Ne plus suivre » au survol et au clavier), aucun bouton pour « Inclus »', () => {
  assert.equal(libelleBouton('NON_SUIVI', false), 'Suivre')
  assert.equal(libelleBouton('NON_SUIVI', true), 'Suivre')
  assert.equal(libelleBouton('SUIVI', false), 'Suivi')
  assert.equal(libelleBouton('SUIVI', true), 'Ne plus suivre')
  assert.equal(libelleBouton('INCLUS', false), null)
  assert.equal(libelleBouton('INCLUS', true), null)
  assert.equal(libelleBouton('SUSPENDU', false), 'Reprendre le suivi')
  assert.equal(libelleBouton('SUSPENDU', true), 'Reprendre le suivi')
})

test('seule la catégorie Développement a des fiches : un onglet, ouvert par défaut', () => {
  assert.deepEqual(ONGLETS_SUJETS, [{ categorie: 'developpement', libelle: 'Développement' }])
  assert.equal(CATEGORIE_PAR_DEFAUT, 'developpement')
})

test('SUJ-02-S1, S2, S4 : la requête du catalogue porte la catégorie, le texte, le filtre « Suivis » et la page', () => {
  assert.equal(TAILLE_PAGE_SUJETS, 12)
  assert.equal(
    requeteSujets({ categorie: 'developpement', texte: '', suivis: false, page: 0 }),
    '/api/v1/sujets?categorie=developpement&page=0&size=12',
  )
  assert.equal(
    requeteSujets({ categorie: 'developpement', texte: '  jvm ', suivis: true, page: 2 }),
    '/api/v1/sujets?categorie=developpement&q=jvm&suivis=true&page=2&size=12',
  )
  assert.equal(
    requeteSujets({ categorie: 'developpement', texte: 'c++ & rust', suivis: false, page: 0 }),
    '/api/v1/sujets?categorie=developpement&q=c%2B%2B+%26+rust&page=0&size=12',
  )
})

test('un échec de suivi dit ce qui s’est passé : sujet inclus, sujet retiré, autre refus', () => {
  assert.equal(
    messageEchecSuivi({ status: 409, code: 'SUJET_INCLUS', message: 'Sujet inclus' }, 'Python'),
    '« Python » est inclus par votre équipe : il n’y a rien à suivre.',
  )
  assert.equal(
    messageEchecSuivi({ status: 404, code: undefined, message: 'Sujet inconnu' }, 'Python'),
    '« Python » n’existe plus dans le catalogue.',
  )
  assert.equal(messageEchecSuivi({ status: 500, code: undefined, message: 'Base indisponible.' }, 'Python'), 'Base indisponible.')
  assert.equal(messageEchecSuivi(new Error('Serveur ARGOS injoignable'), 'Python'), 'Serveur ARGOS injoignable')
  assert.equal(messageEchecSuivi('autre chose', 'Python'), 'Erreur inattendue.')
})

test('seuls un sujet retiré ou inclus rendent la page périmée : un refus du serveur ne la fait pas relire', () => {
  assert.equal(echecDeCatalogue({ status: 409, message: 'x' }), true)
  assert.equal(echecDeCatalogue({ status: 404, message: 'x' }), true)
  assert.equal(echecDeCatalogue({ status: 503, message: 'x' }), false)
  assert.equal(echecDeCatalogue(new Error('Serveur ARGOS injoignable')), false)
  assert.equal(echecDeCatalogue(undefined), false)
})

test('la question des noms de catégories à venir est citée sous son numéro, Q-15 de suivre-des-sujets', () => {
  const contenu = readFileSync(new URL('../src/contenu/sujets.ts', import.meta.url), 'utf8')
  assert.match(contenu, /question Q-15 de `suivre-des-sujets` : noms des catégories à venir/)
  assert.doesNotMatch(contenu, /Q-11/)
})

test('RCH-08 : la recherche lit une page réduite du catalogue', () => {
  assert.equal(
    requeteSujets({ categorie: 'developpement', texte: 'java', suivis: false, page: 0, taille: TAILLE_SUJETS_RECHERCHE }),
    `/api/v1/sujets?categorie=developpement&q=java&page=0&size=${TAILLE_SUJETS_RECHERCHE}`,
  )
})
