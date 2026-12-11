// « Guide utilisateur » (APR-02-S3, APR-02-S4) : sommaire en tête qui mène à chaque rubrique, retour au sommaire depuis
// chaque rubrique, rubrique « S'abonner » qui décrit la répartition entre « Ma veille » et « Actualités ». Page publique.
import { describe, expect, test } from 'vitest'
import { attendre, monter, simulerApi, texte } from './support'

/** Rubrique désignée par l'adresse d'un lien du guide (`…/a-propos/guide?rubrique=<id>`). */
function rubriqueVisee(adresse: string | undefined): string | null {
  return new URLSearchParams(adresse?.slice(adresse.indexOf('?') + 1)).get('rubrique')
}

describe('GuideView', () => {
  test('APR-02-S4 : le sommaire mène à chaque rubrique, et chaque rubrique ramène au sommaire', async () => {
    simulerApi({})
    const { wrapper, router } = await monter('/a-propos/guide')

    expect(texte(wrapper, 'h1')).toBe('Guide utilisateur')
    const cibles = wrapper.findAll('[data-sommaire-guide] a').map((lien) => rubriqueVisee(lien.attributes('href')))
    const titres = wrapper.findAll('[data-rubrique-guide] h2, [data-repartition] h2').map((titre) => titre.attributes('id'))
    expect(cibles).toEqual(titres)
    for (const section of wrapper.findAll('[data-rubrique-guide], [data-repartition]')) {
      expect(section.findAll('a').at(-1)?.text()).toBe('Retour au sommaire')
    }

    // Un lien du sommaire donne le focus à sa rubrique sans changer l'adresse de la page.
    const lienSources = wrapper.get('[data-sommaire-guide] a[href$="?rubrique=guide-sources"]')
    await lienSources.trigger('click')
    await attendre()
    expect(document.activeElement?.id).toBe('guide-sources')
    expect(document.activeElement?.getAttribute('tabindex')).toBe('-1')
    expect(router.currentRoute.value.fullPath).toBe('/a-propos/guide')
  })

  test('l’adresse d’un lien du sommaire, ouverte telle quelle (nouvel onglet), mène à la page du guide et à sa rubrique', async () => {
    simulerApi({})
    const { wrapper } = await monter('/a-propos/guide?rubrique=guide-sources')
    await attendre()

    expect(texte(wrapper, 'h1')).toBe('Guide utilisateur')
    expect(document.activeElement?.id).toBe('guide-sources')
    expect(rubriqueVisee(wrapper.get('[data-repartition] a').attributes('href'))).toBe('guide-sommaire')
  })

  test('APR-02-S3 : la rubrique « S’abonner » dit ce qui va dans « Ma veille », dans « Actualités », et jamais dans les deux', async () => {
    simulerApi({})
    const { wrapper } = await monter('/a-propos/guide')

    const repartition = texte(wrapper, '[data-repartition]')
    expect(repartition).toContain('« Ma veille » reçoit ce qui peut demander une action')
    expect(repartition).toContain('« Actualités » reçoit ce qui informe')
    expect(repartition).toContain('jamais dans les deux')
    expect(repartition).toContain('« Gérer ma veille » règle « Ma veille »')
    expect(repartition).toContain('« Gérer l’actualité » règle « Actualités »')
    // La rubrique précède les pages du menu « S'abonner ».
    const page = wrapper.html()
    expect(page.indexOf('data-repartition')).toBeLessThan(page.indexOf('id="guide-recherche"'))
  })
})
