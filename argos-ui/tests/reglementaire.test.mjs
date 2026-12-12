// Libellés, saisies et corrections des écrans « Réglementaire » (REG-12, REG-13), sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'

import {
  accepteDemande,
  codeDomaine,
  comptesADesigner,
  correctionDeSaisie,
  estExpert,
  etapesSuivantes,
  expertsPossibles,
  libelleDateEffet,
  libelleDemande,
  libelleDomaineRattache,
  libelleEvenement,
  libelleExpert,
  libelleRegle,
  precisionEvenement,
  reporterSaisie,
  saisieDeFiche,
} from '../src/contenu/reglementaire.ts'

const FICHE = {
  resume: 'Résumé.',
  dateEffet: '2027-01-01',
  domaines: [{ code: 'paie', libelle: 'Paie', origine: 'REGLE', confiance: null, motif: null }],
}
const BEA = { compteId: 'bea', nomAffiche: 'Béa Durand', role: 'CONTRIBUTEUR', depuis: '2026-01-01T00:00:00Z' }
const CARL = { ...BEA, compteId: 'carl', nomAffiche: 'Carl', role: 'LECTEUR' }

test('le code d’un domaine vient de son nom, sans accent, et respecte la forme attendue par le serveur', () => {
  assert.equal(codeDomaine('Congés payés & RTT'), 'conges-payes-rtt')
  assert.equal(codeDomaine('  Paie  '), 'paie')
  assert.equal(codeDomaine('— !'), '')
  const long = codeDomaine(`${'a'.repeat(63)} suite`)
  assert.match(long, /^[a-z0-9][a-z0-9-]{0,63}$/)
  assert.ok(!long.endsWith('-'))
})

test('REG-12-S2 : contributeurs et administrateurs sont proposés comme experts, pas les lecteurs', () => {
  assert.deepEqual(expertsPossibles([BEA, CARL, { ...BEA, compteId: 'alice', role: 'ADMINISTRATEUR' }]).map(({ compteId }) => compteId), [
    'bea',
    'alice',
  ])
})

test('un expert désigné porte son nom ; devenu lecteur ou parti, sa désignation est dite sans effet', () => {
  assert.equal(libelleExpert({ compteId: 'bea', email: 'bea@example.org' }, [BEA]), 'Béa Durand')
  assert.equal(libelleExpert({ compteId: 'carl', email: null }, [CARL]), 'Carl (sans effet : n’est plus contributeur)')
  assert.equal(libelleExpert({ compteId: 'parti', email: 'parti@example.org' }, [BEA]), 'parti@example.org (sans effet : n’est plus contributeur)')
  assert.equal(libelleExpert({ compteId: 'bea', email: null }, null), 'Compte inconnu')
})

test('une personne est experte si un domaine la désigne', () => {
  const domaines = [{ code: 'paie', libelle: 'Paie', regles: [], experts: [{ compteId: 'bea', email: null }] }]
  assert.equal(estExpert(domaines, 'bea'), true)
  assert.equal(estExpert(domaines, 'carl'), false)
  assert.equal(estExpert(domaines, undefined), false)
})

test('une règle, un rattachement et un événement se lisent en clair', () => {
  assert.equal(libelleRegle({ type: 'MOT_CLE', valeur: 'bulletin de paie' }), 'Mot-clé du titre : bulletin de paie')
  assert.equal(libelleDomaineRattache(FICHE.domaines[0]), 'Paie (règle du domaine)')
  assert.equal(
    libelleDomaineRattache({ ...FICHE.domaines[0], origine: 'IA', confiance: 80 }),
    'Paie (proposé par l’IA, confiance 80 %)',
  )
  assert.equal(libelleEvenement({ action: 'PREPARATION' }), 'Fiche préparée')
  assert.equal(precisionEvenement({ action: 'REJET', detail: '{"motif": "Hors sujet"}' }), 'Hors sujet')
  assert.equal(
    precisionEvenement({ action: 'TRANSITION', detail: '{"etatSuivi": {"avant": "EN_ANALYSE", "apres": "SANS_IMPACT"}}' }),
    'sans impact',
  )
  for (const detail of [null, 'illisible', '{}', '"texte"']) assert.equal(precisionEvenement({ action: 'REJET', detail }), '')
})

test('REG-13-S4 : une date proposée par l’IA reste à confirmer ; une date retenue s’affiche seule', () => {
  const sansDate = { dateEffet: null, dateEffetLibelle: 'date à confirmer', dateEffetIa: null }
  assert.equal(libelleDateEffet(sansDate), 'date à confirmer')
  assert.equal(libelleDateEffet({ ...sansDate, dateEffetIa: '2027-01-01' }), 'à confirmer ; l’IA propose le 1 janvier 2027')
  assert.equal(libelleDateEffet({ ...sansDate, dateEffet: '2027-03-15', dateEffetIa: '2027-01-01' }), '15 mars 2027')
})

test('la correction ne porte que les champs modifiés', () => {
  const saisie = saisieDeFiche(FICHE)
  assert.equal(correctionDeSaisie(FICHE, saisie), null)
  assert.equal(correctionDeSaisie(FICHE, { ...saisie, resume: ' Résumé. ' }), null)
  assert.deepEqual(correctionDeSaisie(FICHE, { ...saisie, resume: 'Relu.' }), { resume: 'Relu.' })
  assert.deepEqual(correctionDeSaisie(FICHE, { ...saisie, dateEffet: '2027-02-01' }), { dateEffet: '2027-02-01' })
  assert.deepEqual(correctionDeSaisie(FICHE, { ...saisie, dateEffet: '' }), { dateEffetAConfirmer: true })
  assert.deepEqual(correctionDeSaisie(FICHE, { ...saisie, domaines: ['paie', 'conges'] }), { domaines: ['paie', 'conges'] })
  assert.deepEqual(saisieDeFiche({ resume: null, dateEffet: null, domaines: [] }), { resume: '', dateEffet: '', domaines: [] })
})

test('les étapes proposées suivent l’ordre du suivi ; une demande s’associe à partir de « impact produit »', () => {
  assert.deepEqual(etapesSuivantes('EN_ANALYSE'), ['SANS_IMPACT', 'IMPACT_PRODUIT'])
  assert.deepEqual(etapesSuivantes('IMPACT_PRODUIT'), ['SPECIFIE'])
  assert.deepEqual(etapesSuivantes('SPECIFIE'), ['LIVRE'])
  for (const etat of ['NOUVEAU', 'SANS_IMPACT', 'LIVRE']) assert.deepEqual(etapesSuivantes(etat), [])
  assert.equal(accepteDemande('EN_ANALYSE'), false)
  assert.equal(accepteDemande('IMPACT_PRODUIT'), true)
})

test('une saisie en cours garde ses champs modifiés et suit la fiche relue pour les autres', () => {
  const relue = { resume: 'Réécrit.', dateEffet: '2027-03-01', domaines: [{ ...FICHE.domaines[0], code: 'conges' }] }
  const intacte = saisieDeFiche(FICHE)
  assert.deepEqual(reporterSaisie(FICHE, relue, intacte), saisieDeFiche(relue))
  assert.deepEqual(reporterSaisie(FICHE, relue, { ...intacte, resume: 'Relu.' }), {
    resume: 'Relu.',
    dateEffet: '2027-03-01',
    domaines: ['conges'],
  })
  assert.deepEqual(reporterSaisie(FICHE, relue, { ...intacte, dateEffet: '', domaines: [] }), {
    resume: 'Réécrit.',
    dateEffet: '',
    domaines: [],
  })
})

test('les experts à désigner gardent les changements faits par d’autres', () => {
  const experts = (...comptes) => comptes.map((compteId) => ({ compteId, email: null }))
  const possibles = ['alice', 'bea', 'dora'].map((compteId) => ({ ...BEA, compteId }))
  // Affichés : alice ; ajoutée par une autre personne : dora ; choix : bea à la place d'alice.
  assert.deepEqual(comptesADesigner(possibles, { affiches: experts('alice'), actuels: experts('alice', 'dora') }, ['bea']), ['bea', 'dora'])
  // Retirée entre-temps par une autre personne, alice n'est pas redésignée.
  assert.deepEqual(comptesADesigner(possibles, { affiches: experts('alice'), actuels: [] }, ['alice', 'bea']), ['bea'])
  assert.deepEqual(comptesADesigner(possibles, { affiches: experts('parti'), actuels: experts('parti') }, ['parti']), [])
})

test('l’état d’une demande d’évolution se lit en français', () => {
  assert.deepEqual(['open', 'opened', 'merged', 'autre', null].map(libelleDemande), [
    'ouverte', 'ouverte', 'fusionnée', 'autre', 'état non vérifié',
  ])
})
