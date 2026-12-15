// Tests de l'arrêt du serveur de campagne (e2e/performance/mesurer-p95.mjs) : une campagne qui relance le serveur
// attend la fin de l'ancien processus avant d'en démarrer un nouveau. Usage : node --test "e2e/performance/*.test.mjs".
import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { test } from 'node:test'
import { arreterEtAttendre } from './mesurer-p95.mjs'

const DUREE_DU_PROCESSUS_MS = 60_000

test('arreterEtAttendre rend la main une fois le processus terminé', async () => {
  const processus = spawn(process.execPath, ['-e', `setTimeout(() => {}, ${DUREE_DU_PROCESSUS_MS})`],
    { stdio: 'ignore', detached: process.platform !== 'win32' })
  await new Promise((resoudre) => processus.once('spawn', resoudre))
  await arreterEtAttendre(processus)
  assert.ok(processus.exitCode !== null || processus.signalCode !== null, 'le processus est encore en marche')
})

test('arreterEtAttendre accepte un processus absent ou déjà terminé', async () => {
  await assert.doesNotReject(arreterEtAttendre(null))
  await assert.doesNotReject(arreterEtAttendre(undefined))
  const termine = spawn(process.execPath, ['-e', ''], { stdio: 'ignore' })
  await new Promise((resoudre) => termine.once('exit', resoudre))
  await assert.doesNotReject(arreterEtAttendre(termine))
  assert.equal(termine.exitCode, 0)
})
