// Libellés et saisies des écrans « Espaces » (ACC-23, RAD-11). Module pur, sans navigateur.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  dateCourte,
  droitsChanges,
  joursDeSaisie,
  libelleEtatInvitation,
  libelleRappels,
  libelleRole,
  partieDemandee,
  partiesProposees,
} from '../src/contenu/espaces.ts'

const MAINTENANT = new Date('2026-12-12T12:00:00Z')

test('ACC-23-S3 : « Invitations » n’est proposée qu’à l’administrateur, et une adresse qui la demande mène à « Membres »', () => {
  assert.deepEqual(partiesProposees('ADMINISTRATEUR'), ['membres', 'invitations', 'radar', 'reglementaire'])
  for (const role of ['LECTEUR', 'CONTRIBUTEUR']) {
    assert.deepEqual(partiesProposees(role), ['membres', 'radar', 'reglementaire'])
    assert.equal(partieDemandee('invitations', role), 'membres')
  }
  assert.equal(partieDemandee('invitations', 'ADMINISTRATEUR'), 'invitations')
  assert.equal(partieDemandee(undefined, 'ADMINISTRATEUR'), 'membres')
  assert.equal(partieDemandee('inconnue', 'ADMINISTRATEUR'), 'membres')
})

test('une invitation en attente dont la date est passée est expirée ; les autres états gardent leur libellé', () => {
  const passee = '2026-12-12T11:59:59Z'
  assert.equal(libelleEtatInvitation({ etat: 'EN_ATTENTE', expireLe: passee }, MAINTENANT), 'Expirée')
  assert.equal(libelleEtatInvitation({ etat: 'EN_ATTENTE', expireLe: '2026-12-26T12:00:00Z' }, MAINTENANT), 'En attente')
  assert.equal(libelleEtatInvitation({ etat: 'ACCEPTEE', expireLe: passee }, MAINTENANT), 'Acceptée')
  assert.equal(libelleEtatInvitation({ etat: 'REVOQUEE', expireLe: passee }, MAINTENANT), 'Révoquée')
})

test('RAD-11 : les rappels s’affichent du plus lointain au jour même', () => {
  assert.equal(libelleRappels([0, 30, 7]), 'J-30, J-7, J0')
})

test('RAD-11 : la saisie des jours admet virgule, point-virgule et espace, et refuse ce qui n’est pas un entier', () => {
  assert.deepEqual(joursDeSaisie(' 60, 15;0 7 '), [60, 15, 0, 7])
  // Les bornes sont celles du serveur : 400 lui est envoyé, il le refuse.
  assert.deepEqual(joursDeSaisie('400'), [400])
  for (const saisie of ['', ' , ', '-3', '1.5', 'sept']) assert.equal(joursDeSaisie(saisie), null, saisie)
})

test('libellés des rôles et dates', () => {
  assert.equal(libelleRole('CONTRIBUTEUR'), 'Contributeur')
  assert.equal(dateCourte('2026-12-26T12:00:00Z'), '26/12/2026')
  assert.equal(dateCourte('illisible'), '')
})

test('un refus 403, 404 ou « départ à refaire » montre des droits changés ; un autre échec, non', () => {
  for (const refus of [{ status: 403 }, { status: 404 }, { status: 409, code: 'DEPART_A_REFAIRE' }]) {
    assert.equal(droitsChanges(refus), true, JSON.stringify(refus))
  }
  for (const echec of [{ status: 409, code: 'DERNIER_ADMINISTRATEUR' }, { status: 503 }, new TypeError('réseau'), null]) {
    assert.equal(droitsChanges(echec), false, String(echec))
  }
})
