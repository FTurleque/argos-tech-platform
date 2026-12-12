// Mention et logo de TMDB dans « Actualités » (ENT-10) : le thème « Cinéma et séries » les porte en tête, toute autre
// liste les montre dès qu'un élément lu vient de TMDB ou d'une disponibilité JustWatch relayée par TMDB ; quatre mises
// en page. Le logo est dessiné sur place, sans image ni adresse (ENT-10-S2).
import { describe, expect, test } from 'vitest'
import { actualite, CHEMIN, page } from './actualites-factices'
import { monter, simulerApi, texte, verifierLogoTmdb } from './support'

const PREFERENCES = '/api/v1/preferences'
const THEME_CULTURE = 'Cinéma et séries'

/** Préférences lisibles, avec cette mise en page. */
function preferences(miseEnPage: string) {
  return {
    corps: {
      miseEnPage, miseEnPageChoisie: null, miseEnPageIndisponible: false, message: null,
      profilsActifs: ['developpeur'], profilsParDefaut: true, profilsIndisponibles: [], contenu: 'FAITS',
    },
  }
}

/** Sortie d'une entité suivie, attribuée à TMDB sauf attribution donnée. */
function elementCulture(rang: number, section: 'SORTIES', extra: Record<string, unknown> = {}) {
  return actualite(rang, {
    type: 'SORTIE',
    titre: 'Alien',
    lien: null,
    section,
    motifs: [{ type: 'ENTITE', id: 'tmdb-film:348', libelle: 'Alien : « Alien »' }],
    attribution: 'TMDB',
    sources: [{ sourceId: null, libelle: 'TMDB', portee: 'TMDB', lien: null }],
    ...extra,
  })
}

describe('ActualitesView, logo de TMDB dans les quatre mises en page (ENT-10)', () => {
  test.each(['classique', 'journal', 'fantaisie', 'gazette'])(
    'ENT-10 : la mise en page « %s » montre le logo de TMDB avec la mention du thème « Cinéma et séries »',
    async (identifiant) => {
      simulerApi({
        [`GET ${CHEMIN}`]: page([elementCulture(1, 'SORTIES')]),
        [`GET ${PREFERENCES}`]: preferences(identifiant),
      })
      const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

      verifierLogoTmdb(wrapper, 'attributions-cinema')
      expect(texte(wrapper, '[data-champ="attributions-cinema"]')).toContain('ni approuvé ni certifié par TMDB')
    },
  )
})

describe('ActualitesView, mention et logo de TMDB hors du thème « Cinéma et séries » (ENT-10)', () => {
  test.each(['classique', 'journal', 'fantaisie', 'gazette'])(
    'ENT-10 : « Toutes les actualités » dans la mise en page « %s » montre la mention complète et le logo de TMDB',
    async (identifiant) => {
      simulerApi({
        [`GET ${CHEMIN}`]: page([actualite(1), elementCulture(2, 'SORTIES')]),
        [`GET ${PREFERENCES}`]: preferences(identifiant),
      })
      const { wrapper } = await monter('/actualites')

      verifierLogoTmdb(wrapper, 'attributions-tmdb')
      expect(texte(wrapper, '[data-champ="attributions-tmdb"]')).toContain('ni approuvé ni certifié par TMDB')
      expect(texte(wrapper, '[data-champ="attributions-tmdb"]')).toContain('JustWatch')
    },
  )

  test('ENT-10 : une disponibilité attribuée à JustWatch, donnée relayée par TMDB, porte aussi la mention et le logo', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementCulture(1, 'SORTIES', { attribution: 'JustWatch' })]) })
    const { wrapper } = await monter('/actualites')

    verifierLogoTmdb(wrapper, 'attributions-tmdb')
  })

  test('ENT-10 : sans donnée de TMDB dans la page, ni mention ni logo de TMDB', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1), elementCulture(2, 'SORTIES', { attribution: 'MusicBrainz' })]) })
    const { wrapper } = await monter('/actualites')

    expect(wrapper.find('[data-champ="attributions-tmdb"]').exists()).toBe(false)
    expect(wrapper.find('svg[data-logo="tmdb"]').exists()).toBe(false)
  })

  test('ENT-10 : le thème « Cinéma et séries » garde une seule mention de TMDB', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementCulture(1, 'SORTIES')]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

    expect(wrapper.findAll('svg[data-logo="tmdb"]')).toHaveLength(1)
    expect(wrapper.find('[data-champ="attributions-tmdb"]').exists()).toBe(false)
  })
})
