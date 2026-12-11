// Page « Actualités » (PRF-21, PRF-23) : actualités des sources web, filtrées par thème dans la page, paginées, avec leur
// source, leur date et leur lien ; états de chargement, d'erreur et vide. Les textes des sources sont rendus comme texte.
import { describe, expect, test, vi as simulation } from 'vitest'
import { appelsVers, attendre, cliquer, erreurApi, monter, simulerApi, texte, textes, verifierLogoTmdb } from './support'

const CHEMIN = '/api/v1/me/actualites'

function actualite(rang: number, extra: Record<string, unknown> = {}) {
  return {
    id: `00000000-0000-0000-0000-${String(rang).padStart(12, '0')}`,
    type: 'ARTICLE',
    titre: `Article ${rang}`,
    lien: `https://exemple.test/article-${rang}`,
    publieLe: '2026-11-20T10:00:00Z',
    recuLe: '2026-11-20T11:00:00Z',
    contenu: { texte: `Extrait ${rang}`, nature: 'CITATION_EXTERNE', fiable: false },
    faits: { extrait: `Extrait ${rang}`, paquets: [], autresPaquets: 0, action: null },
    sources: [{ sourceId: 'source-1', libelle: 'Blog Java', portee: 'PERSONNELLE', lien: `https://exemple.test/article-${rang}` }],
    ...extra,
  }
}

function page(items: unknown[], total = items.length, numero = 0) {
  return { corps: { items, page: numero, size: 20, total } }
}

describe('ActualitesView : contenu', () => {
  test('PRF-20 : liste les actualités avec source, date, lien et extrait, sous un titre de niveau 1', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1), actualite(2)]) })
    const { wrapper } = await monter('/actualites')

    expect(texte(wrapper, 'h1')).toBe('Actualités')
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 1', 'Article 2'])
    const premiere = wrapper.get('[data-actualite]')
    expect(premiere.get('[data-champ="source"]').text()).toContain('Blog Java')
    expect(premiere.get('time').attributes('datetime')).toBe('2026-11-20T10:00:00Z')
    expect(premiere.get('[data-champ="extrait"]').text()).toBe('Extrait 1')
    const lien = premiere.get('a[href="https://exemple.test/article-1"]')
    expect(lien.attributes('rel')).toBe('noopener noreferrer')
    expect(lien.attributes('target')).toBe('_blank')
    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(`${CHEMIN}?page=0&size=20`)
    expect(texte(wrapper, '[data-champ="synthese-actualites"]')).toBe('2 actualités')
  })

  test('une actualité citée par deux sources les nomme toutes', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([actualite(1, { sources: [
        { sourceId: 'a', libelle: 'Blog Java', portee: 'PERSONNELLE', lien: null },
        { sourceId: 'b', libelle: 'Flux IA', portee: 'ESPACE', lien: null },
      ] })]),
    })
    const { wrapper } = await monter('/actualites')
    expect(texte(wrapper, '[data-champ="source"]')).toBe('Sources : Blog Java, Flux IA')
  })

  test('un texte de source reste du texte : aucune balise n’est interprétée et un lien javascript n’est pas cliquable', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([actualite(1, {
        titre: '<img src=x onerror=alert(1)>',
        lien: 'javascript:alert(1)',
        contenu: { texte: '<b>gras</b>', nature: 'CITATION_EXTERNE', fiable: false },
        faits: { extrait: '<b>gras</b>', paquets: [], autresPaquets: 0, action: null },
      })]),
    })
    const { wrapper } = await monter('/actualites')
    const element = wrapper.get('[data-actualite]')
    expect(element.get('h2').text()).toBe('<img src=x onerror=alert(1)>')
    expect(element.find('img').exists()).toBe(false)
    expect(element.get('[data-champ="extrait"]').text()).toBe('<b>gras</b>')
    expect(element.find('b').exists()).toBe(false)
    expect(element.find('a[href^="javascript"]').exists()).toBe(false)
    expect(element.find('a').exists()).toBe(false)
  })
})

describe('ActualitesView : faits « À savoir » et nature de l’actualité (PRF-11, AFF-06)', () => {
  test('PRF-11 : les faits d’une actualité sont la rubrique « À savoir », extrait en texte', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]) })
    const { wrapper } = await monter('/actualites')
    const faits = wrapper.get('[data-actualite] [data-a-savoir]')
    expect(faits.get('.a-savoir-titre').text()).toBe('À savoir')
    expect(faits.get('[data-champ="extrait"]').text()).toBe('Extrait 1')
    expect(faits.find('[data-champ="precision"]').exists()).toBe(false)
  })

  test('PRF-11-S3 : une source qui ne donne que le titre le dit, sans extrait fabriqué', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([actualite(1, {
        contenu: { texte: '', nature: 'CITATION_EXTERNE', fiable: false },
        faits: { extrait: null, paquets: [], autresPaquets: 0, action: null },
      })]),
    })
    const { wrapper } = await monter('/actualites')
    const element = wrapper.get('[data-actualite]')
    expect(element.get('[data-champ="precision"]').text()).toBe('La source ne donne que le titre.')
    expect(element.find('[data-champ="extrait"]').exists()).toBe(false)
  })

  test('PRF-11 : un serveur sans faits garde l’extrait du contenu cité', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1, { faits: undefined })]) })
    const { wrapper } = await monter('/actualites')
    expect(wrapper.get('[data-actualite] [data-champ="extrait"]').text()).toBe('Extrait 1')
  })

  test('PRF-11 : des faits nuls, un extrait de blancs ou un contenu absent donnent « La source ne donne que le titre »', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([
        actualite(1, { faits: null, contenu: null }),
        actualite(2, { faits: { extrait: '   ', paquets: [], autresPaquets: 0, action: null } }),
        actualite(3, { faits: null }),
      ]),
    })
    const { wrapper } = await monter('/actualites')
    const elements = wrapper.findAll('[data-actualite]')
    expect(elements[0].get('[data-champ="precision"]').text()).toBe('La source ne donne que le titre.')
    expect(elements[1].get('[data-champ="precision"]').text()).toBe('La source ne donne que le titre.')
    expect(elements[2].get('[data-champ="extrait"]').text()).toBe('Extrait 3')
  })

  test(
    'AFF-06-S1 : l’actualité porte l’intertitre de sa nature, sans décor d’avis de recherche, de signalement ni d’alerte',
    async () => {
      simulerApi({
        [`GET ${CHEMIN}`]: page([actualite(1), actualite(2, { type: 'CHANGEMENT_PAGE' }), actualite(3, { type: 'AUTRE' })]),
      })
      const { wrapper } = await monter('/actualites')
      expect(textes(wrapper, '[data-actualite] [data-champ="nature"]')).toEqual(['Article', 'Page modifiée', 'Actualité'])
      expect(wrapper.text()).not.toMatch(/Avis de recherche|Signalement|Alerte/)
    },
  )
})

describe('ActualitesView : thèmes', () => {
  test('PRF-20-S2 : la page d’un thème demande ce thème et le dit dans son titre', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]) })
    const { wrapper } = await monter('/actualites?theme=Java')
    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(`${CHEMIN}?page=0&size=20&theme=Java`)
    expect(texte(wrapper, 'h1')).toBe('Actualités : Java')
  })

  test('changer de thème relit la page du nouveau thème et revient à la première page', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)], 45) })
    const { wrapper, router } = await monter('/actualites?theme=Java')
    await cliquer(wrapper, '[data-page="suivante"]')
    await router.push('/actualites?theme=IA')
    await attendre()
    expect(appelsVers(appels, 'GET', CHEMIN).map((appel) => appel.chemin)).toEqual([
      `${CHEMIN}?page=0&size=20&theme=Java`,
      `${CHEMIN}?page=1&size=20&theme=Java`,
      `${CHEMIN}?page=0&size=20&theme=IA`,
    ])
    expect(texte(wrapper, 'h1')).toBe('Actualités : IA')
  })

})

describe('ActualitesView : pagination et pages vides', () => {
  test('PRF-20 : la pagination lit la page demandée et garde le total', async () => {
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('page=1') ? page([actualite(21)], 45, 1) : page([actualite(1)], 45)),
    })
    const { wrapper } = await monter('/actualites')
    expect(texte(wrapper, '[data-champ="synthese-actualites"]')).toBe('45 actualités')
    expect(texte(wrapper, '[data-champ="position-actualites"]')).toBe('Page 1 sur 3')
    await cliquer(wrapper, '[data-page="suivante"]')
    expect(appelsVers(appels, 'GET', CHEMIN)[1].chemin).toBe(`${CHEMIN}?page=1&size=20`)
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 21'])
    expect(texte(wrapper, '[data-champ="position-actualites"]')).toBe('Page 2 sur 3')
  })

  test('une page devenue vide au-delà de la dernière est remplacée par la dernière page', async () => {
    const pageVideAuDelaDeLaDerniere = { corps: { items: [], page: 1, size: 20, total: 20 } }
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('page=1') ? pageVideAuDelaDeLaDerniere : page([actualite(1)], 45)),
    })
    const { wrapper } = await monter('/actualites')
    await cliquer(wrapper, '[data-page="suivante"]')
    // Page 1 vide alors que 20 actualités subsistent : la dernière page est la page 0.
    expect(appelsVers(appels, 'GET', CHEMIN).map((appel) => appel.chemin.split('?')[1])).toEqual([
      'page=0&size=20',
      'page=1&size=20',
      'page=0&size=20',
    ])
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 1'])
  })

  test('PRF-23-S3 : rien à lire invite à choisir des sujets et propose « Gérer l’actualité »', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter('/actualites')
    const vide = wrapper.get('[data-champ="vide"]')
    expect(vide.text()).toContain('Aucune actualité pour l’instant')
    expect(vide.get('a').text()).toBe('Gérer l’actualité')
    expect(vide.get('a').attributes('href')).toBe('/abonner/actualite')
    expect(wrapper.find('[data-actualite]').exists()).toBe(false)
  })

  test('PRF-13-S2 : un thème sans élément le dit et ramène à toutes les actualités', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter('/actualites?theme=Cin%C3%A9ma')
    const vide = wrapper.get('[data-champ="vide"]')
    expect(vide.text()).toContain('Aucune actualité dans le thème « Cinéma »')
    expect(vide.get('a').text()).toBe('Toutes les actualités')
    expect(vide.get('a').attributes('href')).toBe('/actualites')
  })

})

describe('ActualitesView : entrée « Sans thème » (PRF-13-S5)', () => {
  test('PRF-13-S5 : « Sans thème » demande les actualités des sources sans thème au serveur', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]) })
    const { wrapper } = await monter('/actualites?theme=Sans%20th%C3%A8me')
    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(`${CHEMIN}?page=0&size=20&theme=Sans+th%C3%A8me`)
    expect(texte(wrapper, 'h1')).toBe('Actualités : Sans thème')
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 1'])
  })

  test('PRF-13-S5 : « Sans thème » vide le dit, sous son nom réservé, sans le présenter comme un thème', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter('/actualites?theme=%E2%80%8B%20sans%20TH%C3%88ME')
    const vide = wrapper.get('[data-champ="vide"]')
    expect(texte(wrapper, 'h1')).toBe('Actualités : Sans thème')
    expect(vide.text()).toContain('Aucune actualité des sources sans thème pour l’instant.')
    expect(vide.text()).not.toContain('dans le thème')
    expect(vide.get('a').attributes('href')).toBe('/actualites')
  })

  test.each(['Sans  thème', 'Sans the\u0300me', 'Sans\u200b thème', 'Sans\u00a0thème'])(
    'PRF-13-S5 : « %s », qui se confond avec « Sans thème » comme pour le serveur, en prend le nom réservé',
    async (forme) => {
      simulerApi({ [`GET ${CHEMIN}`]: page([]) })
      const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(forme)}`)
      expect(texte(wrapper, 'h1')).toBe('Actualités : Sans thème')
      expect(wrapper.get('[data-champ="vide"]').text()).toContain('Aucune actualité des sources sans thème pour l’instant.')
    },
  )
})

describe('ActualitesView : états et focus', () => {
  test('chargement annoncé tant que le serveur n’a pas répondu', async () => {
    simulation.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const { wrapper } = await monter('/actualites')
    expect(texte(wrapper, '[data-champ="chargement"]')).toBe('Chargement des actualités…')
    expect(wrapper.find('[data-champ="vide"]').exists()).toBe(false)
  })

  test('échec de la lecture : message du serveur et « Réessayer » qui relit', async () => {
    let echec = true
    const appels = simulerApi({ [`GET ${CHEMIN}`]: () => (echec ? erreurApi(503, 'Base indisponible.') : page([actualite(1)])) })
    const { wrapper } = await monter('/actualites')
    expect(texte(wrapper, '[role="alert"]')).toContain('Base indisponible.')
    expect(wrapper.find('[data-champ="vide"]').exists()).toBe(false)
    echec = false
    await wrapper.get('[role="alert"] button').trigger('click')
    await attendre()
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(2)
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 1'])
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  test('un échec en page 2 puis « Réessayer » relit la page 2 et rend le focus à la vue', async () => {
    let echec = false
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: (appel) => {
        if (!appel.chemin.includes('page=1')) return page([actualite(1)], 45, 0)
        return echec ? erreurApi(503, 'Base indisponible.') : page([actualite(21)], 45, 1)
      },
    })
    const { wrapper } = await monter('/actualites')
    echec = true
    await cliquer(wrapper, '[data-page="suivante"]')
    expect(texte(wrapper, '[role="alert"]')).toContain('Base indisponible.')
    echec = false
    await wrapper.get('[role="alert"] button').trigger('click')
    await attendre()
    expect(appelsVers(appels, 'GET', CHEMIN).map((appel) => appel.chemin.split('?')[1])).toEqual([
      'page=0&size=20',
      'page=1&size=20',
      'page=1&size=20',
    ])
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 21'])
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })

  test('changer de thème n’affiche pas la liste de l’ancien thème pendant la lecture du nouveau', async () => {
    let liberer: (reponse: Response) => void = () => {}
    const { wrapper, router } = await (async () => {
      simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]) })
      return monter('/actualites?theme=Java')
    })()
    simulation.stubGlobal('fetch', () => new Promise<Response>((resolve) => { liberer = resolve }))
    await router.push('/actualites?theme=IA')
    await attendre()
    expect(texte(wrapper, 'h1')).toBe('Actualités : IA')
    expect(wrapper.find('[data-actualite]').exists()).toBe(false)
    expect(wrapper.find('[data-champ="synthese-actualites"]').exists()).toBe(false)
    liberer(new Response(JSON.stringify({ items: [], page: 0, size: 20, total: 0 }), { status: 200 }))
  })

  test('le titre porte tabindex=-1 : il reçoit le focus à l’ouverture de la vue et au changement de page', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)], 45) })
    const { wrapper } = await monter('/actualites')
    expect(wrapper.get('h1').attributes('tabindex')).toBe('-1')
    await cliquer(wrapper, '[data-page="suivante"]')
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })
})

const THEME_CULTURE = 'Cinéma et séries'
const CHEMIN_CULTURE = `${CHEMIN}?page=0&size=20&${new URLSearchParams({ theme: THEME_CULTURE })}`

function elementCulture(rang: number, section: 'ACTUALITES' | 'SORTIES', extra: Record<string, unknown> = {}) {
  const sortie = section === 'SORTIES'
  return actualite(rang, {
    type: sortie ? 'SORTIE' : 'ARTICLE',
    titre: sortie ? 'Alien' : 'Alien : le retour',
    lien: sortie ? null : 'https://exemple.test/alien',
    section,
    motifs: [{ type: 'ENTITE', id: 'tmdb-film:348', libelle: 'Alien : « Alien », « Mad Movies »' }],
    attribution: sortie ? 'TMDB' : undefined,
    rapportePar: sortie ? undefined : 'Mad Movies',
    sources: [{ sourceId: null, libelle: sortie ? 'TMDB' : 'Mad Movies', portee: sortie ? 'TMDB' : 'MEDIA', lien: null }],
    ...extra,
  })
}

describe('ActualitesView : thème « Cinéma et séries » (PRF-16)', () => {
  test('PRF-16-S4 : trois sections, les articles dans « Actualités » et les sorties dans « Sorties »', async () => {
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: page([elementCulture(1, 'ACTUALITES'), elementCulture(2, 'SORTIES')]),
    })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(CHEMIN_CULTURE)
    expect(texte(wrapper, 'h1')).toBe(`Actualités : ${THEME_CULTURE}`)
    expect(textes(wrapper, 'section[data-section] > h2')).toEqual(['Actualités', 'Sorties', 'Disponibilités'])
    expect(textes(wrapper, '[data-section="ACTUALITES"] [data-actualite] h3')).toEqual(['Alien : le retour'])
    expect(textes(wrapper, '[data-section="SORTIES"] [data-actualite] h3')).toEqual(['Alien'])
    expect(wrapper.findAll('[data-section="DISPONIBILITES"] [data-actualite]')).toHaveLength(0)
  })

  test('PRF-16-S3 : chaque élément porte sa source, ses motifs, le média qui le rapporte et l’attribution de TMDB', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementCulture(1, 'ACTUALITES'), elementCulture(2, 'SORTIES')]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

    const article = wrapper.get('[data-section="ACTUALITES"] [data-actualite]')
    expect(article.get('[data-champ="source"]').text()).toContain('Mad Movies')
    expect(article.get('[data-champ="motifs"]').text()).toBe('Suivi pour : Alien : « Alien », « Mad Movies »')
    expect(article.get('[data-champ="rapporte-par"]').text()).toBe('Rapporté par : Mad Movies')
    expect(article.find('[data-champ="attribution"]').exists()).toBe(false)
    const sortie = wrapper.get('[data-section="SORTIES"] [data-actualite]')
    expect(sortie.get('[data-champ="attribution"]').text()).toBe('Données : TMDB')
    expect(sortie.find('a').exists()).toBe(false)
  })

  test('ENT-10 : les mentions de TMDB et de JustWatch sont du texte, sans image ni lien externe', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementCulture(1, 'SORTIES')]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

    expect(texte(wrapper, '[data-champ="attributions-cinema"]')).toContain('TMDB')
    expect(texte(wrapper, '[data-champ="attributions-cinema"]')).toContain('JustWatch')
    expect(wrapper.find('img').exists()).toBe(false)
  })

})

describe('ActualitesView : thème « Cinéma et séries », sections vides et autres thèmes (PRF-16)', () => {
  test('PRF-16-S2 : sans entité suivie, les trois sections sont vides et proposent d’ouvrir « Gérer l’actualité »', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

    expect(textes(wrapper, 'section[data-section] > h2')).toEqual(['Actualités', 'Sorties', 'Disponibilités'])
    expect(wrapper.findAll('[data-champ="section-vide"]')).toHaveLength(3)
    expect(wrapper.get('[data-champ="section-vide"] a').attributes('href')).toBe('/abonner/actualite')
    expect(wrapper.find('[data-champ="vide"]').exists()).toBe(false)
  })

  test('les autres thèmes gardent la liste simple, sans section', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]) })
    const { wrapper } = await monter('/actualites?theme=Java')

    expect(wrapper.find('section[data-section]').exists()).toBe(false)
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 1'])
  })
})

const THEME_MUSIQUE = 'Musique'
const TEXTE_PARUTION = 'Nouvel album — Nirvana : sortie le 17 avril 2026, annoncée. Données : MusicBrainz.'
const CHEMIN_MUSIQUE = `${CHEMIN}?page=0&size=20&${new URLSearchParams({ theme: THEME_MUSIQUE })}`

function elementMusique(rang: number, section: 'ACTUALITES' | 'PARUTIONS') {
  const parution = section === 'PARUTIONS'
  return actualite(rang, {
    type: parution ? 'PARUTION' : 'ARTICLE',
    titre: parution ? 'Nouvel Album Factice' : 'Nirvana : le retour',
    lien: parution ? null : 'https://exemple.test/nirvana',
    section,
    motifs: [{ type: 'ENTITE', id: 'mb-artiste:11111111-1111-4111-8111-111111111111', libelle: 'Nirvana' }],
    attribution: parution ? 'MusicBrainz' : undefined,
    rapportePar: parution ? undefined : 'Rock Magazine',
    contenu: {
      texte: parution ? TEXTE_PARUTION : 'Un extrait cité',
      nature: 'texte',
      fiable: false,
    },
    faits: { extrait: parution ? TEXTE_PARUTION : 'Un extrait cité', paquets: [], autresPaquets: 0, action: null },
    sources: [
      {
        sourceId: null,
        libelle: parution ? 'MusicBrainz' : 'Rock Magazine',
        portee: parution ? 'MUSICBRAINZ' : 'MEDIA',
        lien: null,
      },
    ],
  })
}

describe('ActualitesView : thème « Musique » (ENT-18)', () => {
  test('ENT-18-S1 : deux sections, les articles dans « Actualités » et les parutions dans « Parutions »', async () => {
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: page([elementMusique(1, 'ACTUALITES'), elementMusique(2, 'PARUTIONS')]),
    })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_MUSIQUE)}`)

    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(CHEMIN_MUSIQUE)
    expect(texte(wrapper, 'h1')).toBe(`Actualités : ${THEME_MUSIQUE}`)
    expect(textes(wrapper, 'section[data-section] > h2')).toEqual(['Actualités', 'Parutions'])
    expect(textes(wrapper, '[data-section="ACTUALITES"] [data-actualite] h3')).toEqual(['Nirvana : le retour'])
    expect(textes(wrapper, '[data-section="PARUTIONS"] [data-actualite] h3')).toEqual(['Nouvel Album Factice'])
  })

  test('ENT-18 : la parution porte sa nature, la mention de MusicBrainz et ses motifs, sans lien ni image', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementMusique(1, 'ACTUALITES'), elementMusique(2, 'PARUTIONS')]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_MUSIQUE)}`)

    const parution = wrapper.get('[data-section="PARUTIONS"] [data-actualite]')
    expect(parution.get('[data-champ="nature"]').text()).toBe('Parution')
    expect(parution.get('[data-champ="attribution"]').text()).toBe('Données : MusicBrainz')
    expect(parution.get('[data-champ="motifs"]').text()).toBe('Suivi pour : Nirvana')
    expect(parution.text()).toContain('Nouvel album — Nirvana : sortie le 17 avril 2026')
    expect(parution.find('a').exists()).toBe(false)
    expect(wrapper.find('img').exists()).toBe(false)
    const article = wrapper.get('[data-section="ACTUALITES"] [data-actualite]')
    expect(article.get('[data-champ="rapporte-par"]').text()).toBe('Rapporté par : Rock Magazine')
  })

  test('ENT-18 : la mention de MusicBrainz est du texte, celle du cinéma n’est pas affichée', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementMusique(1, 'PARUTIONS')]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_MUSIQUE)}`)

    expect(texte(wrapper, '[data-champ="attributions-musique"]')).toContain('MusicBrainz')
    expect(texte(wrapper, '[data-champ="attributions-musique"]')).toContain('CC0')
    expect(wrapper.find('[data-champ="attributions-cinema"]').exists()).toBe(false)
  })

  test('ENT-18 : sans élément, les deux sections sont vides et proposent d’ouvrir « Gérer l’actualité »', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter(`/actualites?theme=${encodeURIComponent(THEME_MUSIQUE)}`)

    expect(textes(wrapper, 'section[data-section] > h2')).toEqual(['Actualités', 'Parutions'])
    expect(wrapper.findAll('[data-champ="section-vide"]')).toHaveLength(2)
    expect(wrapper.get('[data-champ="section-vide"]').text()).toContain('artistes ou des labels')
    expect(wrapper.get('[data-champ="section-vide"] a').attributes('href')).toBe('/abonner/actualite')
  })
})

const THEME_EMPLOI = 'Emploi'
const CHEMIN_EMPLOI = `${CHEMIN}?page=0&size=20&${new URLSearchParams({ theme: THEME_EMPLOI })}`

function normaliser(valeur: string): string {
  return valeur.replace(/[  ]/g, ' ').replace(/\s+/g, ' ').trim()
}

function valeurMarche(periode: string, extra: Record<string, unknown> = {}) {
  return { periode, debut: '2026-01-01', fin: '2026-03-31', publieLe: '2026-04-15', ...extra }
}

function salaire(periode: string, nombre: number) {
  return valeurMarche(periode, { nombre, unite: 'EUR_MOIS', uniteLibelle: 'euros par mois' })
}

/** Sept indicateurs d'un baromètre : nombres, texte, salaires avec leur unité, avec et sans période précédente. */
function indicateursMarche() {
  return [
    { indicateur: 'OFFRES', libelle: 'Offres d’emploi', derniere: valeurMarche('T1 2026', { nombre: 12345 }),
      precedente: valeurMarche('T4 2025', { nombre: 11800 }) },
    { indicateur: 'DEMANDEURS', libelle: 'Demandeurs d’emploi', derniere: valeurMarche('T1 2026', { nombre: 987654 }) },
    { indicateur: 'TENSION', libelle: 'Tension du marché', derniere: valeurMarche('2026', { texte: 'Forte' }),
      precedente: valeurMarche('2025', { texte: 'Moyenne' }) },
    { indicateur: 'SALAIRE_DEBUTANT', libelle: 'Salaire débutant', derniere: salaire('2025', 1850.5) },
    { indicateur: 'SALAIRE_MEDIAN', libelle: 'Salaire médian', derniere: salaire('2025', 2400), precedente: salaire('2024', 2300) },
    { indicateur: 'SALAIRE_EXPERIMENTE', libelle: 'Salaire expérimenté', derniere: salaire('2025', 3100) },
    { indicateur: 'EMBAUCHES', libelle: 'Projets de recrutement', derniere: valeurMarche('2026', { nombre: 0 }) },
  ]
}

function elementBarometre(rang: number, marche: Record<string, unknown>, extra: Record<string, unknown> = {}) {
  return actualite(rang, {
    type: 'BAROMETRE',
    titre: 'Études et développement informatique : France',
    lien: null,
    section: 'MARCHE',
    attribution: 'France Travail',
    contenu: { texte: 'Offres d’emploi : 12345\nDemandeurs d’emploi : 987654', nature: 'texte', fiable: false },
    faits: null,
    motifs: [{ type: 'BAROMETRE', id: 'M1805:FR', libelle: 'Baromètre : Études et développement informatique' }],
    sources: [{ sourceId: null, libelle: 'France Travail', portee: 'FRANCE_TRAVAIL', lien: null }],
    marche: {
      codeRome: 'M1805', intitule: 'Études et développement informatique', territoire: 'FR', territoireLibelle: 'France',
      aucuneDonnee: false, indicateurs: indicateursMarche(), ...marche,
    },
    ...extra,
  })
}

const adresseEmploi = `/actualites?theme=${encodeURIComponent(THEME_EMPLOI)}`

describe('ActualitesView : thème « Emploi », lignes d’indicateurs du baromètre (EMP-06)', () => {
  test('un baromètre à sept indicateurs donne sept lignes distinctes, sans extrait tronqué ni « Extrait de la source »', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([elementBarometre(1, {})]) })
    const { wrapper } = await monter(adresseEmploi)

    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(CHEMIN_EMPLOI)
    const element = wrapper.get('[data-actualite]')
    expect(element.find('[data-a-savoir]').exists()).toBe(false)
    expect(element.text()).not.toContain('Extrait de la source')
    const lignes = element.findAll('ul[data-champ="marche"] > li[data-indicateur]')
    expect(lignes).toHaveLength(7)
    expect(lignes.map((ligne) => ligne.attributes('data-indicateur'))).toEqual([
      'OFFRES', 'DEMANDEURS', 'TENSION', 'SALAIRE_DEBUTANT', 'SALAIRE_MEDIAN', 'SALAIRE_EXPERIMENTE', 'EMBAUCHES',
    ])
    expect(new Set(lignes.map((ligne) => ligne.text())).size).toBe(7)
    expect(textes(wrapper, '[data-indicateur] [data-champ="libelle"]')).toEqual([
      'Offres d’emploi', 'Demandeurs d’emploi', 'Tension du marché', 'Salaire débutant', 'Salaire médian',
      'Salaire expérimenté', 'Projets de recrutement',
    ])
  })

  test(
    'chaque ligne porte la dernière valeur en notation française, l’unité entre parenthèses, la période et la précédente',
    async () => {
      simulerApi({ [`GET ${CHEMIN}`]: page([elementBarometre(1, {})]) })
      const { wrapper } = await monter(adresseEmploi)

      const ligne = (code: string) => wrapper.get(`[data-indicateur="${code}"]`)
      const champ = (code: string, nom: string) => normaliser(ligne(code).get(`[data-champ="${nom}"]`).text())
      expect(champ('OFFRES', 'valeur')).toBe('12 345')
      expect(champ('OFFRES', 'periode')).toBe('T1 2026')
      expect(champ('OFFRES', 'precedente')).toBe('période précédente : T4 2025 : 11 800')
      expect(champ('DEMANDEURS', 'valeur')).toBe('987 654')
      expect(ligne('DEMANDEURS').find('[data-champ="precedente"]').exists()).toBe(false)
      expect(champ('TENSION', 'valeur')).toBe('Forte')
      expect(champ('TENSION', 'precedente')).toBe('période précédente : 2025 : Moyenne')
      expect(champ('SALAIRE_DEBUTANT', 'valeur')).toBe('1 850,5 (euros par mois)')
      expect(champ('SALAIRE_MEDIAN', 'precedente')).toBe('période précédente : 2024 : 2 300 (euros par mois)')
      expect(champ('EMBAUCHES', 'valeur')).toBe('0')
      expect(normaliser(ligne('SALAIRE_MEDIAN').text())).toBe(
        'Salaire médian : 2 400 (euros par mois), période 2025 ; période précédente : 2024 : 2 300 (euros par mois)',
      )
    },
  )
})

describe('ActualitesView : thème « Emploi », mentions, absence de donnée et texte hostile (EMP-06)', () => {
  test(
    'l’élément porte la nature « Baromètre », la mention « Source : France Travail » en texte et aucun motif répété',
    async () => {
      simulerApi({ [`GET ${CHEMIN}`]: page([elementBarometre(1, {})]) })
      const { wrapper } = await monter(adresseEmploi)

      const element = wrapper.get('[data-actualite]')
      expect(element.get('[data-champ="nature"]').text()).toBe('Baromètre')
      expect(element.get('h3').text()).toBe('Études et développement informatique : France')
      expect(element.get('[data-champ="marche-source"]').text()).toBe('Source : France Travail')
      expect(element.find('[data-champ="motifs"]').exists()).toBe(false)
      expect(element.text()).not.toContain('Suivi pour')
      expect(element.find('img, a').exists()).toBe(false)
    },
  )

  test('sans donnée publiée, l’élément le dit sans « Extrait de la source » ni ligne d’indicateur', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementBarometre(1, { aucuneDonnee: true, indicateurs: [] })]) })
    const { wrapper } = await monter(adresseEmploi)

    const element = wrapper.get('[data-actualite]')
    expect(element.get('[data-champ="marche-vide"]').text()).toBe('Aucune donnée publiée pour ce territoire.')
    expect(element.find('[data-indicateur]').exists()).toBe(false)
    expect(element.find('ul').exists()).toBe(false)
    expect(element.text()).not.toContain('Extrait de la source')
    expect(element.get('[data-champ="marche-source"]').text()).toBe('Source : France Travail')
  })

  test('un libellé, une valeur ou une période hostiles restent du texte : aucune balise, aucune image', async () => {
    const piege = '<img src=x onerror=alert(1)>'
    const indicateurs = [
      { indicateur: 'OFFRES', libelle: piege, derniere: valeurMarche('<b>T1</b>', { texte: '<script>alert(1)</script>' }),
        precedente: valeurMarche('<i>T4</i>', { texte: '<u>avant</u>' }) },
    ]
    simulerApi({ [`GET ${CHEMIN}`]: page([elementBarometre(1, { indicateurs }, { titre: piege })]) })
    const { wrapper } = await monter(adresseEmploi)

    const element = wrapper.get('[data-actualite]')
    expect(element.get('[data-champ="libelle"]').text()).toBe(piege)
    expect(element.get('[data-champ="valeur"]').text()).toBe('<script>alert(1)</script>')
    expect(element.get('[data-champ="periode"]').text()).toBe('<b>T1</b>')
    expect(element.get('[data-champ="precedente"]').text()).toContain('<i>T4</i>')
    expect(element.find('img, b, i, u, script').exists()).toBe(false)
    expect(wrapper.html()).not.toMatch(/<img/)
  })
})

describe('ActualitesView : thème « Emploi », élément sans marché et section « Marché du travail » (EMP-06)', () => {
  test('un élément sans composant « marche » garde ses motifs et sa rubrique « À savoir »', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([elementBarometre(1, {}, {
        marche: null,
        faits: { extrait: 'Extrait 1', paquets: [], autresPaquets: 0, action: null },
      })]),
    })
    const { wrapper } = await monter(adresseEmploi)

    const element = wrapper.get('[data-actualite]')
    expect(element.find('[data-champ="marche"]').exists()).toBe(false)
    expect(element.get('[data-a-savoir]').text()).toContain('Extrait de la source')
    expect(element.get('[data-champ="motifs"]').text()).toContain('Baromètre : Études et développement informatique')
  })

  test('la section « Marché du travail » range les baromètres sous la mention de France Travail', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([elementBarometre(1, {}), elementBarometre(2, {}, { titre: 'Soins infirmiers : Rhône' })]) })
    const { wrapper } = await monter(adresseEmploi)

    expect(texte(wrapper, 'h1')).toBe('Actualités : Emploi')
    expect(textes(wrapper, 'section[data-section] > h2')).toEqual(['Marché du travail'])
    expect(textes(wrapper, '[data-section="MARCHE"] [data-actualite] h3')).toEqual([
      'Études et développement informatique : France', 'Soins infirmiers : Rhône',
    ])
    expect(texte(wrapper, '[data-champ="attributions-emploi"]')).toContain('Source : France Travail')
    expect(wrapper.find('[data-champ="attributions-cinema"]').exists()).toBe(false)
    expect(wrapper.find('img').exists()).toBe(false)
  })

  test('sans baromètre suivi, la section dit de suivre un métier dans « Gérer l’actualité » et y mène', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter(adresseEmploi)

    expect(textes(wrapper, 'section[data-section] > h2')).toEqual(['Marché du travail'])
    const vide = wrapper.get('[data-champ="section-vide"]')
    expect(normaliser(vide.text())).toContain('Suivez un métier dans Gérer l’actualité, famille « Suivre le marché ».')
    expect(vide.get('a').text()).toBe('Gérer l’actualité')
    expect(vide.get('a').attributes('href')).toBe('/abonner/actualite')
    expect(wrapper.find('[data-champ="vide"]').exists()).toBe(false)
  })
})

const PREFERENCES = '/api/v1/preferences'

/** Préférences lisibles avec ce contenu de la veille (IAG-06). */
function preferences(contenu: 'FAITS' | 'FAITS_ET_RESUME') {
  return {
    corps: {
      miseEnPage: 'classique', miseEnPageChoisie: null, miseEnPageIndisponible: false, message: null,
      profilsActifs: ['developpeur'], profilsParDefaut: true, profilsIndisponibles: [], contenu,
    },
  }
}

/** Monte la page des actualités avec ces éléments et ce contenu demandé dans les préférences. */
function monterAvecContenu(elements: unknown[], contenu: 'FAITS' | 'FAITS_ET_RESUME', adresse = '/actualites') {
  simulerApi({ [`GET ${CHEMIN}`]: page(elements), [`GET ${PREFERENCES}`]: preferences(contenu) })
  return monter(adresse)
}

describe('ActualitesView : contenu « faits et résumé » (IAG-06-S1, IAG-06-S2)', () => {
  test(
    'IAG-06-S1 : le résumé paraît sous les faits, avec la mention « produit par l’IA » et les sources de l’actualité',
    async () => {
      const resume = { resume: 'Quarkus 3.40 corrige plusieurs défauts.', mentionIa: 'produit par l\'IA' }
      const { wrapper } = await monterAvecContenu([actualite(1, resume)], 'FAITS_ET_RESUME')

      const element = wrapper.get('[data-actualite]')
      expect(element.get('[data-champ="resume"]').text()).toBe('Quarkus 3.40 corrige plusieurs défauts.')
      expect(element.get('[data-champ="mention-ia"]').text()).toBe('produit par l\'IA, à vérifier à la source.')
      expect(element.get('[data-champ="source"]').text()).toContain('Blog Java')
      expect(element.find('[data-champ="resume-indisponible"]').exists()).toBe(false)
      const html = element.html()
      expect(html.indexOf('Extrait 1')).toBeLessThan(html.indexOf('Quarkus 3.40 corrige'))
    },
  )

  test('IAG-06-S2 : une actualité sans texte, que le serveur ne résume pas, n’annonce aucun résumé attendu', async () => {
    const sansTexte = { contenu: { texte: null, nature: 'CITATION_EXTERNE', fiable: false }, faits: null }
    const { wrapper } = await monterAvecContenu([actualite(1, sansTexte)], 'FAITS_ET_RESUME')

    expect(wrapper.get('[data-actualite]').find('[data-champ="resume-indisponible"]').exists()).toBe(false)
  })

  test('IAG-06-S2 : sans résumé produit, les faits restent et la page dit que le résumé n’est pas disponible', async () => {
    const { wrapper } = await monterAvecContenu([actualite(1)], 'FAITS_ET_RESUME')

    const element = wrapper.get('[data-actualite]')
    expect(element.get('[data-champ="resume-indisponible"]').text()).toBe('Résumé non disponible pour le moment.')
    expect(element.get('[data-champ="extrait"]').text()).toBe('Extrait 1')
    expect(element.find('[data-champ="resume"]').exists()).toBe(false)
  })
})

describe('ActualitesView : aucun avis d’attente du résumé (IAG-06-S4 et cas limites)', () => {
  test('IAG-06-S4 : avec les faits seuls, ni résumé ni avis d’attente', async () => {
    const { wrapper } = await monterAvecContenu([actualite(1)], 'FAITS')

    const element = wrapper.get('[data-actualite]')
    expect(element.find('[data-champ="resume"]').exists()).toBe(false)
    expect(element.find('[data-champ="resume-indisponible"]').exists()).toBe(false)
  })

  test('des préférences illisibles laissent les faits seuls, sans avis d’attente', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]), [`GET ${PREFERENCES}`]: erreurApi(500, 'Préférences illisibles.') })
    const { wrapper } = await monter('/actualites')

    expect(wrapper.get('[data-actualite]').find('[data-champ="resume-indisponible"]').exists()).toBe(false)
    expect(wrapper.get('[data-actualite] [data-champ="extrait"]').text()).toBe('Extrait 1')
  })

  test('un élément d’entité suivie n’annonce pas de résumé : le modèle n’en produit pas', async () => {
    const sortie = actualite(1, { section: 'SORTIES', type: 'SORTIE' })
    const { wrapper } = await monterAvecContenu([sortie], 'FAITS_ET_RESUME', `/actualites?theme=${encodeURIComponent(THEME_CULTURE)}`)

    expect(wrapper.find('[data-champ="resume-indisponible"]').exists()).toBe(false)
  })
})

describe('ActualitesView, logo de TMDB dans les quatre mises en page (ENT-10)', () => {
  test.each(['classique', 'journal', 'fantaisie', 'gazette'])(
    'ENT-10 : la mise en page « %s » montre le logo de TMDB avec la mention du thème « Cinéma et séries »',
    async (identifiant) => {
      const reponse = preferences('FAITS')
      simulerApi({
        [`GET ${CHEMIN}`]: page([elementCulture(1, 'SORTIES')]),
        [`GET ${PREFERENCES}`]: { corps: { ...reponse.corps, miseEnPage: identifiant } },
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
      const reponse = preferences('FAITS')
      simulerApi({
        [`GET ${CHEMIN}`]: page([actualite(1), elementCulture(2, 'SORTIES')]),
        [`GET ${PREFERENCES}`]: { corps: { ...reponse.corps, miseEnPage: identifiant } },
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

/** Lecture des thèmes du filtre et de leurs nombres. */
const THEMES = `${CHEMIN}/themes`

describe('ActualitesView : filtre par thème (PRF-23)', () => {

  test('PRF-23-S1 : le filtre propose « Tous », choisi, puis les seuls thèmes non vides avec leur nombre', async () => {
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: page([actualite(1)]),
      [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }, { theme: 'Java', total: 12 }, { theme: 'Cinéma', total: 0 }] },
    })
    const { wrapper } = await monter('/actualites')

    expect(appelsVers(appels, 'GET', THEMES)).toHaveLength(1)
    expect(wrapper.get('[data-filtre-themes]').attributes('aria-label')).toBe('Thèmes des actualités')
    expect(textes(wrapper, '[data-filtre-themes] a')).toEqual(['Tous', 'IA (4)', 'Java (12)'])
    expect(textes(wrapper, '[data-filtre-themes] a[aria-current="page"]')).toEqual(['Tous'])
  })

  test('PRF-23-S2 : choisir « Java » mène à `?theme=Java`, qui ne lit que ce thème et repère son filtre', async () => {
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: page([actualite(1)]),
      [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }, { theme: 'Java', total: 12 }] },
    })
    const { wrapper, router } = await monter('/actualites')

    expect(wrapper.get('[data-theme-filtre="Java"]').attributes('href')).toBe('/actualites?theme=Java')
    await router.push('/actualites?theme=Java')
    await attendre()

    expect(appelsVers(appels, 'GET', CHEMIN).at(-1)?.chemin).toContain('theme=Java')
    expect(textes(wrapper, '[data-filtre-themes] a[aria-current="page"]')).toEqual(['Java (12)'])
    // Les nombres du filtre sont relus avec la page.
    expect(appelsVers(appels, 'GET', THEMES)).toHaveLength(2)
  })

})

describe('ActualitesView : filtre par thème, « Sans thème » et pannes (PRF-13, PRF-23)', () => {
  test('PRF-13-S5 : « Sans thème » suit les thèmes nommés, avec son nombre, et mène à son filtre', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([actualite(1)]),
      [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }, { theme: 'Sans thème', total: 3 }] },
    })
    const { wrapper } = await monter('/actualites')

    expect(textes(wrapper, '[data-filtre-themes] a')).toEqual(['Tous', 'IA (4)', 'Sans thème (3)'])
    expect(wrapper.get('[data-theme-filtre="Sans thème"]').attributes('href')).toBe('/actualites?theme=Sans+th%C3%A8me')
  })

  test('une panne de la lecture des actualités n’empêche pas le filtre de proposer les thèmes', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: erreurApi(503, 'Base indisponible.'),
      [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }] },
    })
    const { wrapper } = await monter('/actualites')

    expect(textes(wrapper, '[data-filtre-themes] a')).toEqual(['Tous', 'IA (4)'])
  })

  test('une panne de la lecture des thèmes laisse « Tous » et la liste des actualités', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([actualite(1)]), [`GET ${THEMES}`]: erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/actualites')

    expect(textes(wrapper, '[data-filtre-themes] a')).toEqual(['Tous'])
    expect(textes(wrapper, '[data-actualite] h2')).toEqual(['Article 1'])
  })
})
