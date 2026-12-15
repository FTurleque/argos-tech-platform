// Échec de chargement d'une vue chargée à la demande dont la navigation a été dépassée par une plus récente (AUD-PER-46,
// changement charger-vues-ihm-a-la-demande) : l'échec tardif ne remplace pas la vue ouverte entre-temps. Le fichier
// d'« ARGOS en bref » est retenu, puis introuvable.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { afterEach, beforeEach, expect, test, vi as simulation, type MockInstance } from 'vitest'
import { createWebHashHistory } from 'vue-router'
import { etatChargementVues, suivreChargementVues } from '../../src/contenu/chargement-vues'
import { monterApplication, repartirDeconnecte } from './application'
import { attendre } from './support'

const chargement = simulation.hoisted(() => ({ demande: Promise.withResolvers<void>(), retenue: Promise.withResolvers<void>() }))

simulation.mock('../../src/views/AProposView.vue', async () => {
  chargement.demande.resolve()
  await chargement.retenue.promise
  throw new TypeError('Failed to fetch dynamically imported module: assets/AProposView-introuvable.js')
})

let journal: MockInstance<typeof console.error>
let arreterSuivi: () => void = () => {}

beforeEach(async () => {
  await repartirDeconnecte()
  journal = simulation.spyOn(console, 'error').mockImplementation(() => {})
})

afterEach(() => {
  arreterSuivi()
  etatChargementVues.adresseEnEchec = null
  journal.mockRestore()
  window.history.replaceState(null, '', window.location.pathname)
})

test('l’échec tardif d’une navigation dépassée ne remplace pas la vue ouverte depuis', async () => {
  const { wrapper, router } = await monterApplication('/connexion', createWebHashHistory())
  arreterSuivi = suivreChargementVues(router)

  const depassee = router.push('/a-propos').catch(() => undefined)
  // Le fichier de la vue est demandé : la navigation a passé ses gardes et attend son chargement.
  await chargement.demande.promise
  await router.push('/compte-non-cree')
  chargement.retenue.resolve()
  await depassee
  await attendre()

  expect(etatChargementVues.adresseEnEchec).toBeNull()
  expect(wrapper.find('main [role="alert"]').exists()).toBe(false)
  expect(router.currentRoute.value.fullPath).toBe('/compte-non-cree')
  expect(wrapper.find('main h1').exists()).toBe(true)
})
