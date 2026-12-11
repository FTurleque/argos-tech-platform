// Couche contenu de « Suivre le marché » dans la page « Gérer l’actualité » (EMP-03, EMP-07) : requêtes de la recherche de métiers
// et de la lecture des baromètres, modèle de vignette, groupes de territoires, messages d'échec et mention de source.
// Module pur, sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  TAILLE_LECTURE_BAROMETRES,
  TAILLE_PAGE_METIERS,
  TEXTE_MAX_METIERS,
  TEXTE_MIN_METIERS,
  requeteBarometres,
  requeteMetiers,
  texteRecherchable,
} from '../src/api/marche-criteres.ts'
import {
  MENTION_SOURCE_EMPLOI,
  PRECISION_SUIVI_SUSPENDU,
  groupesTerritoires,
  identifiantBarometre,
  messageEchecMarche,
  vignetteBarometre,
  vignetteMetier,
} from '../src/contenu/marche.ts'

const RHONE = { code: 'DEP-69', libelle: 'Rhône', type: 'DEPARTEMENT', region: '84' }
const FRANCE = { code: 'FR', libelle: 'France', type: 'FRANCE' }
const METIER = { codeRome: 'M1805', intitule: 'Études et développement informatique', appellation: 'Développeur Java' }
const BAROMETRE = {
  codeRome: 'M1805',
  intitule: 'Études et développement informatique',
  territoire: 'DEP-69',
  territoireLibelle: 'Rhône',
}

test('EMP-02, EMP-03 : la recherche de métiers porte le texte rogné et encodé, la page et la taille', () => {
  assert.equal(
    requeteMetiers({ texte: '  développeur Java ', page: 0 }),
    `/api/v1/emploi/metiers?q=d%C3%A9veloppeur+Java&page=0&size=${TAILLE_PAGE_METIERS}`,
  )
  assert.equal(
    requeteMetiers({ texte: 'infirmier', page: 3 }),
    `/api/v1/emploi/metiers?q=infirmier&page=3&size=${TAILLE_PAGE_METIERS}`,
  )
})

test('EMP-02 : un texte cherché compte de 2 à 100 caractères une fois rogné, comme le serveur', () => {
  assert.equal(TEXTE_MIN_METIERS, 2)
  assert.equal(TEXTE_MAX_METIERS, 100)
  assert.equal(texteRecherchable(' a '), false)
  assert.equal(texteRecherchable(''), false)
  assert.equal(texteRecherchable(' ab '), true)
  assert.equal(texteRecherchable('a'.repeat(100)), true)
  assert.equal(texteRecherchable('a'.repeat(101)), false)
})

test('EMP-03 : les baromètres suivis se lisent par pages de la taille la plus large du serveur', () => {
  assert.equal(TAILLE_LECTURE_BAROMETRES, 200)
  assert.equal(requeteBarometres(0), '/api/v1/emploi/barometres?page=0&size=200')
  assert.equal(requeteBarometres(2), '/api/v1/emploi/barometres?page=2&size=200')
})

test('EMP-03 : l’identifiant d’un baromètre est le code ROME, deux-points, le territoire', () => {
  assert.equal(identifiantBarometre('M1805', 'DEP-69'), 'M1805:DEP-69')
  assert.equal(identifiantBarometre('M1805', 'FR'), 'M1805:FR')
})

test('EMP-03 : la vignette d’un baromètre suivi porte le métier, le territoire, l’état et son identifiant', () => {
  assert.deepEqual(vignetteBarometre(BAROMETRE), {
    identifiant: 'M1805:DEP-69',
    codeRome: 'M1805',
    codeTerritoire: 'DEP-69',
    libelle: 'Études et développement informatique',
    nom: 'Études et développement informatique, Rhône',
    territoire: 'Territoire : Rhône',
    appellation: null,
    icone: 'base-de-donnees',
    etat: { code: 'SUIVI', libelle: 'Suivi' },
    suiveurs: null,
    precision: null,
  })
  assert.equal(vignetteBarometre({ ...BAROMETRE, etat: 'ACTIF' }).etat.code, 'SUIVI')
})

test('EMP-03-S6 : un suivi suspendu le dit, avec sa phrase, sur la vignette suivie et sur celle du métier trouvé', () => {
  const suspendu = { ...BAROMETRE, etat: 'SUSPENDU' }
  assert.deepEqual(vignetteBarometre(suspendu).etat, { code: 'SUSPENDU', libelle: 'Suivi suspendu' })
  assert.equal(vignetteBarometre(suspendu).precision, PRECISION_SUIVI_SUSPENDU)
  assert.match(PRECISION_SUIVI_SUSPENDU, /^Suivi suspendu : .*« Actualités »/)
  const trouve = vignetteMetier(METIER, RHONE, new Map([['M1805:DEP-69', suspendu]]))
  assert.equal(trouve.etat.code, 'SUSPENDU')
  assert.equal(trouve.precision, PRECISION_SUIVI_SUSPENDU)
  assert.equal(vignetteMetier(METIER, FRANCE, new Map([['M1805:DEP-69', suspendu]])).precision, null)
})

test('EMP-07-S1 : le nombre de personnes n’est écrit que si le serveur le restitue, jamais 0 ni « moins de 5 »', () => {
  assert.equal(vignetteBarometre({ ...BAROMETRE, comptes: 5 }).suiveurs, '5 personnes suivent')
  assert.equal(vignetteBarometre({ ...BAROMETRE, comptes: 12 }).suiveurs, '12 personnes suivent')
  const sansNombre = vignetteBarometre(BAROMETRE)
  assert.equal(sansNombre.suiveurs, null)
  assert.doesNotMatch(JSON.stringify(sansNombre), /personnes?|moins de|\b0\b/)
})

test('EMP-03 : un métier trouvé devient la vignette du baromètre du territoire choisi, non suivie par défaut', () => {
  assert.deepEqual(vignetteMetier(METIER, RHONE, new Map()), {
    identifiant: 'M1805:DEP-69',
    codeRome: 'M1805',
    codeTerritoire: 'DEP-69',
    libelle: 'Études et développement informatique',
    nom: 'Études et développement informatique, Rhône',
    territoire: 'Territoire : Rhône',
    appellation: 'Appellation : Développeur Java',
    icone: 'base-de-donnees',
    etat: { code: 'NON_SUIVI', libelle: 'Non suivi' },
    suiveurs: null,
    precision: null,
  })
})

test('EMP-03 : le même métier pour un autre territoire est un autre baromètre, suivi ou non selon la liste de l’utilisateur', () => {
  const suivis = new Map([['M1805:DEP-69', { ...BAROMETRE, comptes: 7 }]])
  const rhone = vignetteMetier(METIER, RHONE, suivis)
  assert.equal(rhone.etat.code, 'SUIVI')
  assert.equal(rhone.suiveurs, '7 personnes suivent')
  const france = vignetteMetier(METIER, FRANCE, suivis)
  assert.equal(france.identifiant, 'M1805:FR')
  assert.equal(france.etat.code, 'NON_SUIVI')
  assert.equal(france.suiveurs, null)
  assert.equal(france.territoire, 'Territoire : France')
})

test('EMP-02 : l’appellation n’est écrite que si la recherche l’a trouvée par elle', () => {
  assert.equal(vignetteMetier({ ...METIER, appellation: null }, RHONE, new Map()).appellation, null)
  assert.equal(vignetteMetier({ codeRome: 'M1805', intitule: 'Études' }, RHONE, new Map()).appellation, null)
  assert.equal(vignetteMetier({ ...METIER, appellation: '' }, RHONE, new Map()).appellation, null)
})

test('EMP-03-S3 : les territoires se groupent par niveau, la France d’abord, sans groupe vide, dans l’ordre reçu', () => {
  const alsace = { code: 'REG-44', libelle: 'Grand Est', type: 'REGION' }
  const ain = { code: 'DEP-01', libelle: 'Ain', type: 'DEPARTEMENT', region: '84' }
  assert.deepEqual(groupesTerritoires([FRANCE, alsace, ain, RHONE]), [
    { libelle: 'France', territoires: [FRANCE] },
    { libelle: 'Régions', territoires: [alsace] },
    { libelle: 'Départements', territoires: [ain, RHONE] },
  ])
  assert.deepEqual(groupesTerritoires([ain]), [{ libelle: 'Départements', territoires: [ain] }])
  assert.deepEqual(groupesTerritoires([]), [])
  const inconnu = { code: 'X', libelle: 'Inconnu', type: 'NOUVEAU' }
  assert.deepEqual(groupesTerritoires([inconnu]), [{ libelle: 'Autres territoires', territoires: [inconnu] }])
})

test('EMP-03-S2 : un refus du serveur est dit avec son message, la limite de débit a sa phrase', () => {
  assert.equal(
    messageEchecMarche({ message: 'Seuls les territoires de France sont disponibles.', status: 400, code: 'DONNEE_INVALIDE' }),
    'Seuls les territoires de France sont disponibles.',
  )
  assert.equal(
    messageEchecMarche({ message: 'Trop', status: 429 }),
    'Trop de demandes en peu de temps : réessayez dans un instant.',
  )
  assert.equal(messageEchecMarche({ message: 'Le serveur a répondu 500', status: 500 }), 'Le serveur a répondu 500')
  assert.equal(messageEchecMarche(new Error('réseau')), 'réseau')
  assert.equal(messageEchecMarche('x'), 'Erreur inattendue.')
  assert.equal(messageEchecMarche(null), 'Erreur inattendue.')
})

test('EMP-05 : la mention de source est du texte, sans adresse ni image', () => {
  assert.match(MENTION_SOURCE_EMPLOI, /^Source : France Travail/)
  assert.doesNotMatch(MENTION_SOURCE_EMPLOI, /https?:|<|\.png|\.svg/)
})
