// Choix de la mise en page (AFF-01, AFF-03, AFF-04) et du thème (AFF-12-S1).
import { afterEach, describe, expect, test } from 'vitest'
import { appliquerTheme } from '../../src/theme'
import { appelsVers, attendre, erreurApi, monter, simulerApi } from './support'

const PREFERENCES = {
  miseEnPage: 'classique',
  miseEnPageChoisie: null,
  miseEnPageIndisponible: false,
  message: null,
  profilsActifs: ['securite'],
  profilsParDefaut: true,
  profilsIndisponibles: [],
}
const CATALOGUE = [
  { identifiant: 'classique', libelle: 'Classique', description: 'Sobre', parDefaut: true },
  { identifiant: 'journal', libelle: 'Journal', description: 'Colonnes', parDefaut: false },
]

const MISES_EN_PAGE = '[aria-label="Mises en page disponibles"] [role="radio"]'
const SECTION_THEME = 'section[aria-labelledby="titre-theme"]'
const THEMES = '[aria-labelledby="titre-theme"][role="radiogroup"] [role="radio"]'

afterEach(() => appliquerTheme('SYSTEME', false))

describe('AffichageView : mise en page', () => {
  test('liste les mises en page et enregistre le choix', async () => {
    const appels = simulerApi({
      'GET /api/v1/preferences': { corps: PREFERENCES },
      'GET /api/v1/catalogue/mises-en-page': { corps: CATALOGUE },
      'PUT /api/v1/preferences/mise-en-page': { corps: { ...PREFERENCES, miseEnPage: 'journal', miseEnPageChoisie: 'journal' } },
    })
    const { wrapper } = await monter('/affichage')
    const choix = wrapper.findAll(MISES_EN_PAGE)
    expect(choix.map((bouton) => bouton.text())).toEqual(['Classique', 'Journal'])
    await choix[1].trigger('click')
    await attendre()
    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/mise-en-page')).toHaveLength(1)
    expect(wrapper.findAll(MISES_EN_PAGE)[1].attributes('aria-checked')).toBe('true')
  })

  test('affiche le refus du serveur', async () => {
    simulerApi({
      'GET /api/v1/preferences': erreurApi(500, 'Préférences illisibles.'),
      'GET /api/v1/catalogue/mises-en-page': { corps: CATALOGUE },
    })
    const { wrapper } = await monter('/affichage')
    expect(wrapper.get('[role="alert"]').text()).toBe('Préférences illisibles.')
  })
})

describe('AffichageView : thème', () => {
  test('AFF-12-S1 : le thème se choisit aussi dans « Mise en page », enregistré et appliqué sans rechargement', async () => {
    const appels = simulerApi({
      'GET /api/v1/preferences': { corps: PREFERENCES },
      'GET /api/v1/catalogue/mises-en-page': { corps: CATALOGUE },
      'PUT /api/v1/preferences/theme': { corps: { ...PREFERENCES, theme: 'SOMBRE', themeChoisi: 'SOMBRE' } },
    })
    const { wrapper } = await monter('/affichage')
    const themes = wrapper.findAll(THEMES)
    expect(themes.map((bouton) => [bouton.text(), bouton.attributes('aria-checked')])).toEqual([
      ['Système', 'true'],
      ['Clair', 'false'],
      ['Sombre', 'false'],
    ])
    await themes[2].trigger('click')
    await attendre()
    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/theme').map((appel) => appel.corps)).toEqual([{ theme: 'SOMBRE' }])
    expect(document.documentElement.dataset.theme).toBe('sombre')
    expect(wrapper.findAll(THEMES)[2].attributes('aria-checked')).toBe('true')
  })

  test('AFF-12-S5 : un refus du thème s’affiche et laisse le choix courant', async () => {
    simulerApi({
      'GET /api/v1/preferences': { corps: PREFERENCES },
      'GET /api/v1/catalogue/mises-en-page': { corps: CATALOGUE },
      'PUT /api/v1/preferences/theme': erreurApi(400, 'Le thème doit valoir SYSTEME, CLAIR ou SOMBRE.', 'DONNEE_INVALIDE'),
    })
    const { wrapper } = await monter('/affichage')
    await wrapper.findAll(THEMES)[1].trigger('click')
    await attendre()
    const refus = wrapper.get(`${SECTION_THEME} [role="alert"]`)
    expect(refus.text()).toBe('Le thème doit valoir SYSTEME, CLAIR ou SOMBRE.')
    expect(wrapper.findAll(THEMES)[0].attributes('aria-checked')).toBe('true')
    // Le refus du thème ne bloque pas le choix de la mise en page.
    for (const bouton of wrapper.findAll(MISES_EN_PAGE)) expect(bouton.attributes('disabled')).toBeUndefined()
  })
})
