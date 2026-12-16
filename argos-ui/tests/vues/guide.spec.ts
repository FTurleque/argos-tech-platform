// « Guide utilisateur » (APR-02-S3, APR-02-S4) : sommaire en tête qui mène à chaque rubrique, retour au sommaire depuis
// chaque rubrique, rubrique « S'abonner » qui décrit la répartition entre « Ma veille » et « Actualités ». Page publique.
import { describe, expect, test } from 'vitest'
import { attendre, monter, simulerApi, texte } from './support'

/** Sections du guide que le sommaire cite, dans leur ordre d'affichage. */
const SECTIONS = ['[data-rubrique-guide]', '[data-repartition]', '[data-chargement]']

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
    const titres = wrapper.findAll(SECTIONS.map((section) => `${section} h2`).join(', ')).map((titre) => titre.attributes('id'))
    expect(cibles).toEqual(titres)
    for (const section of wrapper.findAll(SECTIONS.join(', '))) {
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

describe('GuideView, rubrique d’une page qui ne se charge pas', () => {
  test('AUD-PER-46 : le guide dit quoi faire quand une page ne se charge pas, et qu’il faudra se reconnecter', async () => {
    simulerApi({})
    const { wrapper } = await monter('/a-propos/guide')

    expect(texte(wrapper, '[data-chargement] h2')).toBe('Quand une page ne se charge pas')
    const rubrique = texte(wrapper, '[data-chargement]')
    expect(rubrique).toContain(
      '« Cette page n’a pas pu se charger : ARGOS a peut-être été mis à jour. Après rechargement, vous devrez vous reconnecter. »',
    )
    // Après le rechargement, une page protégée passe par l'écran « Connexion » avant de s'ouvrir.
    expect(texte(wrapper, '[data-chargement] [data-etapes]')).toContain('l’écran « Connexion » s’affiche')
    expect(rubrique).toContain('vous devrez vous reconnecter')
    expect(rubrique).toContain('« Recharger »')
    expect(wrapper.findAll('[data-chargement] [data-etapes] li').length).toBeGreaterThan(0)
    // La rubrique suit les pages de la navigation.
    const page = wrapper.html()
    expect(page.indexOf('data-chargement')).toBeGreaterThan(page.indexOf('id="guide-integrite"'))
  })
})
