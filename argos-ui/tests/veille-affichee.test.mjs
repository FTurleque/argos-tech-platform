// Transposition de `GET /api/v1/me/veille` vers le modèle des mises en page (AFF-02, PRF-02, décision Q-3,
// ARCH-0023) : conversion de forme seulement, chaque élément reçu affiché une fois, dans l'ordre reçu, avec
// toutes ses mentions (validation, garde-fous, « produit par l'IA », paternité de la source, origine).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import {
  elementAffiche,
  gravite,
  nature,
  positionVeille,
  rubriquesDuSommaire,
  veilleAffichee,
} from '../src/contenu/veille-affichee.ts'
import { libelleFiltre } from '../src/contenu/veille-profils.ts'

const ABO = '7f6e5d4c-3b2a-4190-8f7e-6d5c4b3a2910'
const SECURITE = { profil: 'developpeur', identifiant: 'securite', libelle: 'Sécurité' }
const REGLEMENTATION = { profil: 'expert-metier', identifiant: 'reglementation', libelle: 'Réglementation' }
const CATALOGUE = [
  {
    identifiant: 'developpeur', libelle: 'Développeur', description: '', version: '1.0.0', gardeFous: [],
    rubriques: [{ identifiant: 'securite', libelle: 'Sécurité' }, { identifiant: 'versions', libelle: 'Nouvelles versions' }],
  },
  {
    identifiant: 'expert-metier', libelle: 'Expert métier', description: '', version: '1.0.0', gardeFous: [],
    rubriques: [{ identifiant: 'reglementation', libelle: 'Réglementation' }],
  },
]
const ABONNEMENTS = [
  {
    id: ABO, scope: 'PERSONAL', ownerWorkspaceId: null, ownerUserId: 'u', state: 'ACTIVE', channel: 'IN_APP',
    frequency: 'DAILY', mandatory: false, createdAt: '2026-11-17T00:00:00Z', filters: [{ type: 'TECHNOLOGY', value: 'rust' }],
  },
]

function avis(id, extra = {}) {
  return {
    type: 'AVIS_SECURITE', id, source: 'OSV', identifiant: `GHSA-${id}`, titre: `Avis ${id}`, resume: null,
    gravite: 'HIGH', date: '2026-11-10T00:00:00Z', dateEffet: null, lien: null, profils: ['developpeur'],
    rubriques: [SECURITE], gardeFous: [], mentionValidation: null,
    projets: [{ projetId: 'p1', projet: 'Projet 1', niveau: 'EXACT' }], abonnements: [], mentionIa: null, mentionSource: null,
    ...extra,
  }
}

const FICHE = {
  type: 'FICHE_REGLEMENTAIRE', id: 'f1', source: 'JORF', identifiant: 'JORFTEXT000001', titre: 'Décret relatif à la paie',
  resume: 'Résumé de la fiche.', gravite: null, date: '2026-11-02T00:00:00Z', dateEffet: '2027-01-01',
  lien: 'https://www.legifrance.gouv.fr/jorf/id/JORFTEXT000001', profils: ['expert-metier'], rubriques: [REGLEMENTATION],
  gardeFous: ['Les fiches informent ; elles ne constituent pas un avis juridique.'],
  mentionValidation: "validée par l'expert métier", projets: [], abonnements: [],
  mentionIa: "produit par l'IA", mentionSource: 'Source : DILA, Licence Ouverte 2.0.',
}

const VEILLE = {
  profilsActifs: ['developpeur', 'expert-metier'],
  page: 0,
  size: 50,
  total: 3,
  items: [
    avis('a', { abonnements: [ABO] }),
    avis('seul-abonnement', { profils: [], rubriques: [], projets: [], abonnements: [ABO], gravite: 'UNKNOWN' }),
    FICHE,
  ],
}

test('une valeur reçue qui porte le nom d’une propriété d’objet reste un libellé', () => {
  for (const valeur of ['constructor', 'toString', '__proto__']) {
    assert.deepEqual(nature(valeur), { code: 'actualite', libelle: valeur })
    assert.equal(libelleFiltre({ type: valeur, value: 'x' }), `${valeur.toLowerCase()} : x`)
  }
})

test('chaque élément reçu donne un élément affiché, dans l’ordre reçu, sans retrait ni ajout', () => {
  const veille = veilleAffichee(VEILLE, CATALOGUE, ABONNEMENTS, '2026-11-17T08:00:00Z')
  assert.equal(veille.exemple, false, 'une veille réelle n’est jamais annoncée comme exemple')
  assert.equal(veille.composeeLe, '2026-11-17T08:00:00Z')
  assert.deepEqual(veille.elements.map((element) => element.identifiant), [
    'AVIS_SECURITE:a', 'AVIS_SECURITE:seul-abonnement', 'FICHE_REGLEMENTAIRE:f1',
  ])
  assert.equal(new Set(veille.elements.map((element) => element.identifiant)).size, veille.elements.length)
})

test('les mentions de la fiche sont toutes transmises : IA, licence de la source, validation, garde-fous', () => {
  const element = elementAffiche(FICHE, CATALOGUE, ABONNEMENTS)
  assert.equal(element.resume, 'Résumé de la fiche.')
  assert.equal(element.mentions.resumeProduitParIA, true)
  assert.equal(element.mentions.attribution, 'Source : DILA, Licence Ouverte 2.0.')
  assert.equal(element.mentions.validation, "validée par l'expert métier")
  assert.deepEqual(element.mentions.gardeFous, FICHE.gardeFous)
  assert.deepEqual(element.mentions.source, { nom: 'JORF', url: FICHE.lien })
  assert.equal(element.mentions.publieLe, FICHE.date)
  assert.deepEqual(element.mentions.origines, ['Profil Expert métier'])
  assert.deepEqual(element.type, { code: 'fiche-reglementaire', libelle: 'Fiche réglementaire' })
  assert.deepEqual(element.rubriques, [REGLEMENTATION])
})

test('mention IA : seulement si le serveur la donne et qu’un résumé est affiché', () => {
  assert.equal(elementAffiche({ ...FICHE, mentionIa: null }).mentions.resumeProduitParIA, false)
  assert.equal(elementAffiche({ ...FICHE, resume: '  ' }).mentions.resumeProduitParIA, false)
  assert.equal(elementAffiche({ ...FICHE, resume: '  ' }).resume, null)
  // Réponse d'un serveur antérieur, sans les champs : aucune mention inventée.
  const ancien = { ...FICHE }
  delete ancien.mentionIa
  delete ancien.mentionSource
  assert.equal(elementAffiche(ancien).mentions.resumeProduitParIA, false)
  assert.equal(elementAffiche(ancien).mentions.attribution, null)
})

test('IAG-06 : « faits et résumé » annonce le résumé attendu d’un avis sans résumé, jamais avec les faits seuls', () => {
  const sansResume = avis('sans-resume', { faits: { extrait: 'Une faille de lecture.', paquets: [], autresPaquets: 0, action: null } })
  assert.equal(elementAffiche(sansResume, CATALOGUE, ABONNEMENTS, 'FAITS_ET_RESUME').resumeAttendu, true)
  assert.equal('resumeAttendu' in elementAffiche(sansResume, CATALOGUE, ABONNEMENTS, 'FAITS'), false)
  assert.equal('resumeAttendu' in elementAffiche(sansResume), false)
  const avecResume = avis('avec-resume', { resume: 'Une faille de lecture.', mentionIa: 'produit par l’IA' })
  const affiche = elementAffiche(avecResume, CATALOGUE, ABONNEMENTS, 'FAITS_ET_RESUME')
  assert.equal('resumeAttendu' in affiche, false)
  assert.equal(affiche.resume, 'Une faille de lecture.')
  assert.equal(affiche.mentions.resumeProduitParIA, true)
  // Un avis sans extrait n'est jamais résumé par le serveur : la page ne l'annonce pas.
  const sansExtrait = avis('sans-extrait', { faits: { extrait: '  ', paquets: [], autresPaquets: 0, action: null } })
  assert.equal('resumeAttendu' in elementAffiche(sansExtrait, CATALOGUE, ABONNEMENTS, 'FAITS_ET_RESUME'), false)
  assert.equal('resumeAttendu' in elementAffiche(avis('sans-faits'), CATALOGUE, ABONNEMENTS, 'FAITS_ET_RESUME'), false)
  // Une fiche réglementaire garde son résumé d'expert ou son absence : le serveur ne produit pas de résumé pour elle.
  assert.equal('resumeAttendu' in elementAffiche({ ...FICHE, resume: null }, CATALOGUE, ABONNEMENTS, 'FAITS_ET_RESUME'), false)
  const recue = { profilsActifs: ['securite'], items: [sansResume], page: 0, size: 50, total: 1 }
  const veille = veilleAffichee(recue, CATALOGUE, ABONNEMENTS, null, 'FAITS_ET_RESUME')
  assert.equal(veille.elements[0].resumeAttendu, true)
})

test('élément retenu par un abonnement personnel seul : sans rubrique, origine nommée par ses critères', () => {
  const element = elementAffiche(VEILLE.items[1], CATALOGUE, ABONNEMENTS)
  assert.deepEqual(element.rubriques, [])
  assert.deepEqual(element.mentions.origines, ['Abonnement personnel (technologie : rust)'])
  assert.deepEqual(element.projets, [])
  assert.deepEqual(element.gravite, { code: 'non-classee', libelle: 'unknown' }, 'gravité hors échelle : libellé de la source gardé')
})

test('élément d’un profil et d’un abonnement : origines profil puis abonnement, projets et niveaux', () => {
  const element = elementAffiche(VEILLE.items[0], CATALOGUE, ABONNEMENTS)
  assert.deepEqual(element.mentions.origines, ['Profil Développeur', 'Abonnement personnel (technologie : rust)'])
  assert.deepEqual(element.projets, [{ nom: 'Projet 1', niveau: { code: 'EXACT', libelle: 'correspondance exacte' } }])
  assert.deepEqual(element.gravite, { code: 'elevee', libelle: 'élevée' })
  assert.deepEqual(element.type, { code: 'avis-securite', libelle: 'Avis de sécurité' })
  assert.equal(element.mentions.source.nom, 'OSV')
  assert.equal(element.mentions.source.url, null)
  assert.equal(element.titre, 'Avis a')
  assert.equal(element.action, null)
})

test('chaque niveau d’impact du contrat a son libellé', () => {
  const contrat = JSON.parse(readFileSync(new URL('../src/api/openapi.json', import.meta.url), 'utf8'))
  const projets = contrat.components.schemas.Level.enum.map((niveau) => ({ projetId: niveau, projet: niveau, niveau }))
  const element = elementAffiche(avis('x', { projets }))
  assert.deepEqual(element.projets.map((projet) => projet.niveau.libelle),
    ['correspondance exacte', 'correspondance probable', 'à vérifier'])
})

test('repli de forme : titre absent, projet sans nom, niveau inconnu, type inconnu', () => {
  const element = elementAffiche(avis('x', { titre: null, projets: [{ projetId: 'p9', projet: null, niveau: 'NOUVEAU' }] }))
  assert.equal(element.titre, 'GHSA-x')
  assert.deepEqual(element.projets, [{ nom: 'p9', niveau: { code: 'NOUVEAU', libelle: 'nouveau' } }])
  assert.deepEqual(nature('AUTRE'), { code: 'actualite', libelle: 'AUTRE' })
  assert.equal(gravite(null), null)
  assert.deepEqual(gravite('critical'), { code: 'critique', libelle: 'critique' })
})

test('AFF-02 : un vecteur CVSS est nommé, jamais affiché brut à la place d’une gravité', () => {
  for (const vecteur of ['CVSS_V3:CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H', 'CVSS_V4:CVSS:4.0/AV:N/AC:L/AT:P/PR:N']) {
    assert.deepEqual(gravite(vecteur), { code: 'non-classee', libelle: 'non graduée (vecteur CVSS seul)' })
  }
})

test('sommaire : rubriques des profils actifs d’après le catalogue, puis celles des éléments, sans doublon', () => {
  assert.deepEqual(rubriquesDuSommaire(VEILLE, CATALOGUE).map((rubrique) => `${rubrique.profil}/${rubrique.identifiant}`), [
    'developpeur/securite', 'developpeur/versions', 'expert-metier/reglementation',
  ])
  // Sans catalogue : rubriques portées par les éléments, dans l'ordre de première apparition.
  assert.deepEqual(rubriquesDuSommaire(VEILLE).map((rubrique) => rubrique.identifiant), ['securite', 'reglementation'])
  assert.deepEqual(veilleAffichee({ profilsActifs: [], items: [], page: 0, size: 50, total: 0 }).elements, [])
})

test('sommaire du serveur : rubriques dans l’ordre reçu, avec leur nombre sur toute la veille', () => {
  const sommaireRecu = [{ ...SECURITE, nombre: 41 }, { ...REGLEMENTATION, nombre: 0 }]
  assert.deepEqual(rubriquesDuSommaire({ ...VEILLE, sommaire: sommaireRecu }, CATALOGUE), [
    ...sommaireRecu,
    { profil: 'developpeur', identifiant: 'versions', libelle: 'Nouvelles versions' },
  ])
})

test('PRF-22 : le sommaire d’un profil affiché ne montre aucune rubrique d’un autre profil actif', () => {
  const duProfil = { ...VEILLE, items: [], sommaire: [{ ...SECURITE, nombre: 1 }] }
  assert.deepEqual([...new Set(rubriquesDuSommaire(duProfil, CATALOGUE).map((rubrique) => rubrique.profil))], ['developpeur'])
  // Profil affiché sans rubrique (culture, emploi) : sommaire reçu vide, rien à montrer.
  assert.deepEqual(rubriquesDuSommaire({ ...VEILLE, items: [], sommaire: [] }, CATALOGUE), [])
})

test('module pur : imports de types, sauf les libellés de la couche contenu et le nombre de pages partagé ; ni réseau ni Vue', () => {
  const source = readFileSync(new URL('../src/contenu/veille-affichee.ts', import.meta.url), 'utf8')
  const imports = [...source.matchAll(/^import[\s\S]*?from '([^']+)'/gm)]
  for (const [declaration, cible] of imports) {
    // Fonction pure sans dépendance (RP-1, api/pagination.ts) : l'unique règle du nombre de pages.
    if (cible === './veille-profils.ts' || cible === '../api/pagination.ts') continue
    assert.match(declaration, /^import type /, declaration)
  }
  assert.doesNotMatch(source, /\bfetch\s*\(|appelerApi|from 'vue'/)
  assert.doesNotMatch(source, /\.(filter|sort)\(/, 'aucun élément filtré ni trié')
})

test('PRF-09 : position de la page de la veille, d’après la page, la taille et le total du serveur', () => {
  assert.deepEqual(positionVeille({ ...VEILLE, page: 1, size: 50, total: 60 }), {
    page: 1,
    pages: 2,
    synthese: '60 éléments dans votre veille',
    libelle: 'Page 2 sur 2',
  })
  assert.deepEqual(positionVeille({ ...VEILLE, items: [], page: 0, size: 50, total: 0 }), {
    page: 0,
    pages: 1,
    synthese: '0 élément dans votre veille',
    libelle: 'Page 1 sur 1',
  })
  assert.equal(positionVeille({ ...VEILLE, page: 0, size: 50, total: 1 }).synthese, '1 élément dans votre veille')
})

test('PRF-10 : total exact au-delà de 200 éléments, sans plafond du nombre de pages', () => {
  assert.deepEqual(positionVeille({ ...VEILLE, page: 4, size: 50, total: 437 }), {
    page: 4,
    pages: 9,
    synthese: '437 éléments dans votre veille',
    libelle: 'Page 5 sur 9',
  })
})

const listeBornee = (...montrees) => ({ montrees, autres: 0 })

const PAQUET = {
  paquet: 'org.exemple:veille', ecosysteme: 'Maven', plages: listeBornee({ depuis: null, avant: '1.3.0', jusqua: null }),
  versions: listeBornee(), corrigees: listeBornee('1.3.0'), sansCorrectif: listeBornee(),
}

test('PRF-11-S1 : extrait, paquet, versions touchées, version corrigée et action de la source', () => {
  const faits = {
    extrait: 'Une faille dans la bibliothèque.', paquets: [PAQUET], autresPaquets: 0,
    action: 'Mettre org.exemple:veille à la version 1.3.0.',
  }

  const element = elementAffiche(avis('a', { faits }))

  assert.deepEqual(element.faits, {
    extrait: 'Une faille dans la bibliothèque.',
    paquets: [{ nom: 'org.exemple:veille (Maven)', versions: 'avant 1.3.0', correctif: 'Version corrigée : 1.3.0' }],
    precision: null,
  })
  assert.equal(element.action, 'Mettre org.exemple:veille à la version 1.3.0.')
})

test('PRF-11-S2 : sans version corrigée, l’élément le dit et ne propose aucune action', () => {
  const paquets = [
    {
      ...PAQUET, ecosysteme: null, corrigees: listeBornee(),
      plages: listeBornee(
        { depuis: '2.0.0', avant: null, jusqua: null }, { depuis: '1.0', avant: null, jusqua: '1.5' },
        { depuis: null, avant: null, jusqua: '0.9' }, { depuis: null, avant: null, jusqua: null },
      ),
    },
    { ...PAQUET, plages: listeBornee(), versions: { montrees: ['1.0', '1.1'], autres: 2 }, corrigees: listeBornee() },
    { ...PAQUET, plages: listeBornee({ depuis: '3.0.0', avant: '3.4.0', jusqua: null }), corrigees: listeBornee('3.4.0', '2.9.1') },
    { ...PAQUET, plages: listeBornee(), versions: listeBornee(), corrigees: listeBornee() },
  ]

  const element = elementAffiche(avis('a', { faits: { extrait: null, paquets, autresPaquets: 6, action: null } }))

  assert.deepEqual(element.faits.paquets.map((paquet) => [paquet.versions, paquet.correctif]), [
    ['à partir de 2.0.0 ; de 1.0 à 1.5 (incluse) ; jusqu’à 0.9 (incluse) ; toutes les versions',
      'Aucune version corrigée connue de la source'],
    ['1.0, 1.1 et 2 autres', 'Aucune version corrigée connue de la source'],
    ['de 3.0.0 à 3.4.0 (exclue)', 'Versions corrigées : 3.4.0, 2.9.1'],
    ['non précisées par la source', 'Aucune version corrigée connue de la source'],
  ])
  assert.equal(element.faits.paquets[0].nom, 'org.exemple:veille')
  assert.equal(element.faits.precision, 'et 6 autres paquets touchés')
  assert.equal(element.action, null)
})

test('PRF-11-S8 : une branche sans version corrigée est dite à côté de la version corrigée', () => {
  const ouverte = { depuis: '2.0', avant: null, jusqua: null }
  const paquets = [
    {
      ...PAQUET, plages: listeBornee({ depuis: null, avant: '1.5', jusqua: null }, ouverte),
      corrigees: listeBornee('1.5'), sansCorrectif: listeBornee(ouverte),
    },
    { ...PAQUET, versions: listeBornee('2.0.0') },
  ]

  const element = elementAffiche(avis('a', { faits: { extrait: null, paquets, autresPaquets: 0, action: null } }))

  assert.deepEqual(element.faits.paquets.map((paquet) => [paquet.versions, paquet.correctif]), [
    ['avant 1.5 ; à partir de 2.0', 'Version corrigée : 1.5. Aucune version corrigée connue de la source pour : à partir de 2.0'],
    ['avant 1.3.0 ; 2.0.0', 'Version corrigée : 1.3.0. Aucune version corrigée connue de la source pour : 2.0.0'],
  ])
})

test('PRF-11-S9 : les listes bornées annoncent ce qu’elles ne montrent pas', () => {
  const ouverte = { depuis: '9.0', avant: null, jusqua: null }
  const paquets = [
    {
      ...PAQUET, plages: { montrees: [ouverte], autres: 2 }, corrigees: { montrees: ['8.1'], autres: 1 },
      sansCorrectif: { montrees: [ouverte], autres: 1 },
    },
    { ...PAQUET, plages: listeBornee(), versions: { montrees: ['1.9'], autres: 1 }, corrigees: listeBornee() },
  ]

  const element = elementAffiche(avis('a', { faits: { extrait: null, paquets, autresPaquets: 0, action: null } }))

  assert.deepEqual(element.faits.paquets.map((paquet) => [paquet.versions, paquet.correctif]), [
    ['à partir de 9.0 et 2 autres',
      'Versions corrigées : 8.1 et 1 autre. Aucune version corrigée connue de la source pour : à partir de 9.0 et 1 autre'],
    ['1.9 et 1 autre', 'Aucune version corrigée connue de la source'],
  ])
})

test('PRF-11 : rien n’est affirmé que la source ou le serveur ne donne', () => {
  const vide = { extrait: null, paquets: [], autresPaquets: 0, action: null }
  const unSeul = { ...vide, paquets: [PAQUET], autresPaquets: 1 }

  assert.equal(elementAffiche(avis('ancien-serveur')).faits, null)
  assert.equal(elementAffiche({ ...FICHE, faits: vide }).faits, null)
  assert.equal(elementAffiche(avis('un-seul', { faits: unSeul })).faits.precision, 'et 1 autre paquet touché')
  assert.deepEqual(elementAffiche(avis('sans-paquet', { faits: vide })).faits, {
    extrait: null, paquets: [], precision: 'Aucun paquet touché identifié : voir la source.',
  })
})

const MOTIF_QUARKUS = { type: 'SUJET', id: 'quarkus', libelle: 'Quarkus' }
const MOTIF_POSTGRESQL = { type: 'SUJET', id: 'postgresql', libelle: 'PostgreSQL' }

test('SUJ-10-S1 : un élément retenu par deux sujets porte les deux sujets, une seule fois', () => {
  const retenu = avis('deux-sujets', { profils: [], rubriques: [], abonnements: [ABO], motifs: [MOTIF_QUARKUS, MOTIF_POSTGRESQL] })
  const veille = veilleAffichee({ profilsActifs: ['developpeur'], items: [retenu], page: 0, size: 50, total: 1 }, CATALOGUE, ABONNEMENTS)
  assert.equal(veille.elements.length, 1)
  assert.deepEqual(veille.elements[0].mentions.sujets, ['Quarkus', 'PostgreSQL'])
})

test('SUJ-10 : l’origine nomme toujours les abonnements personnels, les sujets viennent en plus', () => {
  const motifAbonnement = { type: 'ABONNEMENT', id: ABO, libelle: 'TECHNOLOGY=rust' }
  const retenu = avis('motifs', { abonnements: [ABO], motifs: [MOTIF_QUARKUS, motifAbonnement] })
  const element = elementAffiche(retenu, CATALOGUE, ABONNEMENTS)
  assert.deepEqual(element.mentions.origines, ['Profil Développeur', 'Abonnement personnel (technologie : rust)'])
  assert.deepEqual(element.mentions.sujets, ['Quarkus'], 'le motif d’abonnement n’est pas répété parmi les sujets')
})

test('SUJ-10 : sans motif ou avec un serveur antérieur, aucun sujet n’est affiché', () => {
  assert.deepEqual(elementAffiche(avis('profil-seul', { motifs: [] })).mentions.sujets, [])
  const ancien = avis('ancien', { abonnements: [ABO] })
  assert.equal('motifs' in ancien, false)
  assert.deepEqual(elementAffiche(ancien, CATALOGUE, ABONNEMENTS).mentions.sujets, [])
})

test('SUJ-10 : un sujet sans libellé garde son identifiant, un type de motif inconnu n’est pas pris pour un sujet', () => {
  const motifSansLibelle = { type: 'SUJET', id: 'rust', libelle: '  ' }
  const motifDeTypeInconnu = { type: 'NOUVEAU', id: 'x', libelle: 'Autre' }
  const retenu = avis('motifs-bizarres', { motifs: [motifSansLibelle, motifDeTypeInconnu] })
  assert.deepEqual(elementAffiche(retenu).mentions.sujets, ['rust'])
})

/** Échéance d'un produit d'un sujet suivi, telle que `GET /api/v1/me/veille` la restitue (PRF-15). */
function echeance(nature, extra = {}) {
  return {
    type: 'ECHEANCE_PRODUIT', id: `e-${nature}`, source: 'endoflife.date', identifiant: 'python', titre: 'python 3.12',
    resume: 'Fin de la maintenance de sécurité.', gravite: null, date: '2027-10-31T00:00:00Z', dateEffet: '2027-10-31', lien: null,
    profils: ['developpeur'], rubriques: [{ profil: 'developpeur', identifiant: 'fins-de-support', libelle: 'Fins de support' }],
    gardeFous: [], mentionValidation: null, projets: [], abonnements: [ABO],
    motifs: [{ type: 'SUJET', id: 'python', libelle: 'Python' }],
    echeance: { produit: 'python', version: '3.12', nature },
    ...extra,
  }
}

test('PRF-15 : une échéance de produit nomme sa nature, son produit, sa version, sa date et sa source', () => {
  const natures = [
    ['FIN_DE_SUPPORT', { code: 'fin-de-support', libelle: 'Fin de support' }],
    ['SORTIE', { code: 'nouvelle-version', libelle: 'Sortie' }],
    ['CORRECTIF', { code: 'nouvelle-version', libelle: 'Correctif' }],
  ]
  for (const [valeur, attendue] of natures) {
    const element = elementAffiche(echeance(valeur), CATALOGUE, ABONNEMENTS)
    assert.deepEqual(element.type, attendue, valeur)
    assert.notEqual(element.type.libelle, 'ECHEANCE_PRODUIT')
    assert.equal(element.titre, 'python 3.12')
    assert.equal(element.mentions.source.nom, 'endoflife.date')
    assert.equal(element.mentions.publieLe, '2027-10-31T00:00:00Z')
    assert.equal(element.resume, 'Fin de la maintenance de sécurité.')
    assert.deepEqual(element.mentions.sujets, ['Python'])
  }
})

test('SUJ-11-S1 : chaque échéance nomme son produit, même quand le titre reçu ne le porte pas', () => {
  const echeanceTemurin = { produit: 'eclipse-temurin', version: '17', nature: 'FIN_DE_SUPPORT' }
  const temurin = elementAffiche(echeance('FIN_DE_SUPPORT', { titre: null, echeance: echeanceTemurin }))
  assert.equal(temurin.titre, 'eclipse-temurin 17')
  const echeanceOracle = { produit: 'openjdk-builds-from-oracle', version: '17', nature: 'FIN_DE_SUPPORT' }
  const oracle = elementAffiche(echeance('FIN_DE_SUPPORT', { titre: '17', echeance: echeanceOracle }))
  assert.equal(oracle.titre, 'openjdk-builds-from-oracle 17')
})

test('PRF-15 : une nature inconnue ou une échéance sans détail ne laisse jamais le type brut', () => {
  const inconnue = elementAffiche(echeance('NOUVELLE_NATURE'))
  assert.deepEqual(inconnue.type, { code: 'echeance', libelle: 'Échéance de produit' })
  const sansDetail = elementAffiche(echeance('SORTIE', { echeance: null }))
  assert.deepEqual(sansDetail.type, { code: 'echeance', libelle: 'Échéance de produit' })
  assert.equal(sansDetail.titre, 'python 3.12', 'le titre reçu est repris sans détail')
  assert.deepEqual(nature('ECHEANCE_PRODUIT'), { code: 'echeance', libelle: 'Échéance de produit' })
  const sansVersion = elementAffiche(echeance('SORTIE', { titre: null, echeance: { produit: 'node-js', version: '', nature: 'SORTIE' } }))
  assert.equal(sansVersion.titre, 'node-js')
})
