// Couche contenu de la recherche d'entités de la page « Gérer l’actualité » (ENT-02, ENT-03, ENT-10, ENT-11) : requête de la
// recherche, modèle de vignette, options de suivi, messages d'échec et mentions de source. Module pur, sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { TAILLE_PAGE_ENTITES, TEXTE_MIN_ENTITES, requeteEntites, texteRecherchable } from '../src/api/entites-criteres.ts'
import {
  MENTION_MUSICBRAINZ,
  MENTION_TMDB_JUSTWATCH,
  MENTIONS_SOURCE,
  TYPES_ENTITE,
  demandeSuivi,
  echecEntiteDePeremption,
  libelleEvenement,
  libelleFonction,
  libelleFormat,
  libelleType,
  mentionListeLocaleIncomplete,
  mentionRechercheExterne,
  messageEchecEntite,
  optionsInitiales,
  SuiviPerdu,
  territoiresProposes,
  vignetteEntite,
} from '../src/contenu/entites.ts'

const SIGOURNEY = {
  id: 'tmdb-personne:10205',
  type: 'PERSONNE',
  nom: 'Sigourney Weaver',
  indice: 'interprétation — Alien',
  etatSuivi: 'NON_SUIVI',
  externeIndisponible: false,
  localesIncompletes: false,
}
const DISPONIBLES = {
  evenements: ['ACTUALITES', 'BANDES_ANNONCES', 'SORTIES'],
  territoireParDefaut: 'FR',
  fonctions: ['INTERPRETATION', 'REALISATION', 'SCENARIO', 'COMPOSITION', 'DOUBLAGE'],
}

test('ENT-02 : la requête porte le texte rogné, le type s’il est choisi, la page et la taille', () => {
  assert.equal(requeteEntites({ texte: '  Alien ', type: '', page: 0 }), `/api/v1/entites?q=Alien&page=0&size=${TAILLE_PAGE_ENTITES}`)
  assert.equal(
    requeteEntites({ texte: 'Star Wars', type: 'UNIVERS', page: 2 }),
    `/api/v1/entites?q=Star+Wars&type=UNIVERS&page=2&size=${TAILLE_PAGE_ENTITES}`,
  )
})

test('ENT-02 : une recherche compte au moins deux caractères une fois le texte rogné', () => {
  assert.equal(TEXTE_MIN_ENTITES, 2)
  assert.equal(texteRecherchable(' a '), false)
  assert.equal(texteRecherchable(''), false)
  assert.equal(texteRecherchable(' ab '), true)
})

test('ENT-02-S3 : la vignette porte le type et l’indice de désambiguïsation, sans nombre de personnes pour une personne', () => {
  assert.deepEqual(vignetteEntite(SIGOURNEY), {
    identifiant: 'tmdb-personne:10205',
    libelle: 'Sigourney Weaver',
    type: 'Personne',
    icone: 'film',
    indice: 'interprétation — Alien',
    etat: { code: 'NON_SUIVI', libelle: 'Non suivi' },
    suiveurs: null,
  })
})

test('ENT-11-S2 : le nombre de comptes d’un univers n’est écrit que s’il est restitué par le serveur', () => {
  const univers = { ...SIGOURNEY, id: 'univers:star-wars', type: 'UNIVERS', nom: 'Star Wars', comptes: 12 }
  assert.equal(vignetteEntite(univers).suiveurs, '12 personnes suivent')
  assert.equal(vignetteEntite({ ...univers, comptes: undefined }).suiveurs, null)
})

test('ENT-02 : chaque type du serveur a un libellé français, un type inconnu garde son nom', () => {
  assert.deepEqual(
    TYPES_ENTITE.map((type) => libelleType(type)),
    ['Personne', 'Film', 'Collection', 'Série', 'Société', 'Plateforme', 'Univers', 'Média', 'Artiste', 'Label'],
  )
  assert.equal(libelleType('NOUVEAU'), 'NOUVEAU')
})

test('ENT-03 : libellés des types d’événements et des fonctions', () => {
  assert.equal(libelleEvenement('BANDES_ANNONCES'), 'Bandes-annonces')
  assert.equal(libelleEvenement('SORTIES'), 'Sorties')
  assert.equal(libelleEvenement('INCONNU'), 'INCONNU')
  assert.equal(libelleFonction('REALISATION'), 'Réalisation')
  assert.equal(libelleFonction('INCONNUE'), 'INCONNUE')
})

test('ENT-03-S4 : sans suivi, les options proposées sont celles par défaut : tout coché, territoire par défaut du serveur', () => {
  assert.deepEqual(optionsInitiales(DISPONIBLES, undefined), {
    evenements: ['ACTUALITES', 'BANDES_ANNONCES', 'SORTIES'],
    territoire: 'FR',
    fonctions: ['INTERPRETATION', 'REALISATION', 'SCENARIO', 'COMPOSITION', 'DOUBLAGE'],
    formats: [],
  })
})

test('ENT-03 : pour une entité suivie, les options proposées sont celles que l’utilisateur a choisies', () => {
  const choisies = { evenements: ['SORTIES'], territoire: 'BE', fonctions: ['REALISATION'] }
  assert.deepEqual(optionsInitiales(DISPONIBLES, choisies), { ...choisies, formats: [] })
})

const DISPONIBLES_ARTISTE = {
  evenements: ['ACTUALITES', 'PARUTIONS', 'REEDITIONS', 'PARTICIPATIONS'],
  territoireParDefaut: 'FR',
  fonctions: [],
  formats: ['VINYLE', 'CD', 'CASSETTE', 'NUMERIQUE'],
  evenementsParDefaut: ['ACTUALITES', 'PARUTIONS'],
}

test('ENT-14, ENT-15 : sans suivi, un artiste coche actualités et parutions, ni rééditions ni formats ni participations', () => {
  assert.deepEqual(optionsInitiales(DISPONIBLES_ARTISTE, undefined), {
    evenements: ['ACTUALITES', 'PARUTIONS'],
    territoire: 'FR',
    fonctions: [],
    formats: [],
  })
})

test('ENT-14 : pour un artiste suivi, les formats choisis sont ceux proposés ; un serveur antérieur n’en envoie aucun', () => {
  const choisies = { evenements: ['PARUTIONS', 'REEDITIONS'], territoire: 'BE', formats: ['VINYLE'] }
  assert.deepEqual(optionsInitiales(DISPONIBLES_ARTISTE, choisies), { ...choisies, fonctions: [] })
})

test('ENT-14 : la demande de suivi d’un artiste envoie les formats cochés, celle d’un film n’en envoie pas', () => {
  const selection = { evenements: ['PARUTIONS'], territoire: 'FR', fonctions: [], formats: ['VINYLE', 'CD'] }
  assert.deepEqual(demandeSuivi(selection, DISPONIBLES_ARTISTE), {
    evenements: ['PARUTIONS'],
    territoire: 'FR',
    formats: ['VINYLE', 'CD'],
  })
  assert.deepEqual(demandeSuivi({ ...selection, formats: [] }, { ...DISPONIBLES, fonctions: [] }), {
    evenements: ['PARUTIONS'],
    territoire: 'FR',
  })
})

test('ENT-14, ENT-15 : libellés des événements et des formats de la musique, icône musicale d’un artiste et d’un label', () => {
  assert.equal(libelleEvenement('PARUTIONS'), 'Nouvelles parutions')
  assert.equal(libelleEvenement('REEDITIONS'), 'Rééditions')
  assert.equal(libelleEvenement('PARTICIPATIONS'), 'Participations et crédits')
  assert.deepEqual(['VINYLE', 'CD', 'CASSETTE', 'NUMERIQUE', 'INCONNU'].map(libelleFormat), [
    'Vinyle',
    'CD',
    'Cassette',
    'Numérique',
    'INCONNU',
  ])
  const artiste = { ...SIGOURNEY, id: 'mb-artiste:11111111-1111-4111-8111-111111111111', type: 'ARTISTE', nom: 'Nirvana' }
  assert.equal(vignetteEntite(artiste).icone, 'musique')
  assert.equal(vignetteEntite(artiste).type, 'Artiste')
  assert.equal(vignetteEntite({ ...artiste, type: 'LABEL' }).icone, 'musique')
  assert.equal(vignetteEntite(SIGOURNEY).icone, 'film')
})

test('ENT-12 : la mention de MusicBrainz est du texte, sans adresse ni image, et s’ajoute à celle de TMDB', () => {
  assert.match(MENTION_MUSICBRAINZ, /MusicBrainz/)
  assert.match(MENTION_MUSICBRAINZ, /CC0/)
  assert.doesNotMatch(MENTION_MUSICBRAINZ, /https?:|<|\.png|\.svg/)
  assert.ok(MENTIONS_SOURCE.includes(MENTION_TMDB_JUSTWATCH))
  assert.ok(MENTIONS_SOURCE.includes(MENTION_MUSICBRAINZ))
})

test('ENT-03 : une entité qui n’est pas une personne n’a aucune fonction à cocher ni à envoyer', () => {
  const film = { ...DISPONIBLES, fonctions: [] }
  assert.deepEqual(optionsInitiales(film, undefined).fonctions, [])
  assert.deepEqual(demandeSuivi({ evenements: ['SORTIES'], territoire: 'FR', fonctions: [] }, film), {
    evenements: ['SORTIES'],
    territoire: 'FR',
  })
})

test('ENT-03 : la demande de suivi envoie les options choisies, les fonctions pour une personne', () => {
  const selection = { evenements: ['ACTUALITES'], territoire: 'CH', fonctions: ['SCENARIO'] }
  assert.deepEqual(demandeSuivi(selection, DISPONIBLES), selection)
})

test('ENT-03 : le territoire par défaut figure toujours parmi les territoires proposés, ainsi que celui déjà choisi', () => {
  const propositions = territoiresProposes('FR').map((territoire) => territoire.code)
  assert.equal(propositions[0], 'FR')
  assert.equal(new Set(propositions).size, propositions.length)
  assert.ok(!territoiresProposes('FR').some((territoire) => territoire.libelle === territoire.code))
  assert.ok(territoiresProposes('JP').map((territoire) => territoire.code).includes('JP'))
})

test('ENT-02-S2 : la mention de recherche externe indisponible n’apparaît que si le serveur la signale', () => {
  assert.equal(mentionRechercheExterne([SIGOURNEY]), null)
  assert.equal(mentionRechercheExterne([]), null)
  assert.equal(
    mentionRechercheExterne([{ ...SIGOURNEY, externeIndisponible: true }]),
    'Recherche externe indisponible : seules les fiches locales sont proposées.',
  )
})

test('ENT-21-S5 : le message de liste locale incomplète n’apparaît que si le serveur la signale', () => {
  assert.equal(mentionListeLocaleIncomplete([SIGOURNEY]), null)
  assert.equal(mentionListeLocaleIncomplete([]), null)
  assert.equal(
    mentionListeLocaleIncomplete([SIGOURNEY, { ...SIGOURNEY, localesIncompletes: true }]),
    'Plus de 200 fiches locales correspondent : précisez votre recherche.',
  )
})

test('ENT-10-S2 : la mention de TMDB et de JustWatch est du texte, sans adresse ni image', () => {
  assert.match(MENTION_TMDB_JUSTWATCH, /TMDB/)
  assert.match(MENTION_TMDB_JUSTWATCH, /JustWatch/)
  assert.doesNotMatch(MENTION_TMDB_JUSTWATCH, /https?:|<|\.png|\.svg/)
})

test('ENT-03-S3 : un refus du serveur est dit avec son message, une entité disparue et la limite de débit ont leur phrase', () => {
  assert.equal(
    messageEchecEntite({ message: 'Type d’événement inconnu : TOURNEES', status: 400, code: 'DONNEE_INVALIDE' }, 'Alien'),
    'Type d’événement inconnu : TOURNEES',
  )
  assert.equal(messageEchecEntite({ message: 'Not Found', status: 404 }, 'Alien'), '« Alien » n’est plus disponible.')
  assert.equal(
    messageEchecEntite({ message: 'Trop', status: 429 }, 'Alien'),
    'Trop de demandes en peu de temps : réessayez dans un instant.',
  )
  assert.equal(messageEchecEntite(new Error('réseau'), 'Alien'), 'réseau')
  assert.equal(messageEchecEntite('x', 'Alien'), 'Erreur inattendue.')
})

test('un suivi supprimé sans pouvoir être rétabli est dit avec les deux causes', () => {
  const message = messageEchecEntite(
    new SuiviPerdu({ message: 'Territoire inconnu', status: 400 }, { message: 'Trop', status: 429 }),
    'Alien',
  )
  assert.match(message, /Le suivi de « Alien » a été supprimé/)
  assert.match(message, /Territoire inconnu/)
  assert.match(message, /Trop de demandes en peu de temps/)
  assert.match(message, /Suivez-le de nouveau/)
})

test('un échec 404 désigne une liste périmée, un autre refus non', () => {
  assert.equal(echecEntiteDePeremption({ message: 'm', status: 404 }), true)
  assert.equal(echecEntiteDePeremption({ message: 'm', status: 400 }), false)
  assert.equal(echecEntiteDePeremption(null), false)
})
