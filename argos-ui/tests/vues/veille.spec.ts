// « Ma veille » (PRF-02) : en-tête (PRF-18), pagination et lecture. Les abonnements ont leur vue (abonnements.spec.ts).
import { describe, expect, test, vi as simulation } from 'vitest'
import type { VueWrapper } from '@vue/test-utils'
import {
  appelsVers,
  attendre,
  erreurApi,
  monter,
  simulerApi,
  type AppelApi,
  type Repondeur,
  type ReponseSimulee,
  retenirReponse,
  type TableApi,
} from './support'

const ABONNEMENT = {
  id: '44444444-4444-4444-8444-444444444444',
  scope: 'PERSONAL',
  ownerWorkspaceId: null,
  ownerUserId: 'moi',
  filters: [{ type: 'TECHNOLOGY', value: 'java' }],
  channel: 'EMAIL',
  frequency: 'IMMEDIATE',
  mandatory: false,
  state: 'ACTIVE',
  createdAt: '2026-11-01T00:00:00Z',
}

/** Avis de sécurité minimal de la veille (schéma `ElementVeilleProfils`), titré « Avis <nom> ». */
function avis(nom: string) {
  return {
    type: 'AVIS_SECURITE', id: `id-${nom}`, source: 'OSV', identifiant: `GHSA-${nom}`, titre: `Avis ${nom}`,
    resume: null, gravite: 'HIGH', date: '2026-11-20T00:00:00Z', dateEffet: null, lien: null, profils: ['securite'],
    rubriques: [], gardeFous: [], mentionValidation: null, projets: [], abonnements: [], mentionIa: null, mentionSource: null,
  }
}

function lectures(veille: Repondeur): TableApi {
  return {
    'GET /api/v1/me/veille': veille,
    'GET /api/v1/catalogue/profils': { corps: [] },
    'GET /api/v1/subscriptions': { corps: [ABONNEMENT] },
    'GET /api/v1/preferences': erreurApi(500, 'Préférences illisibles.'),
  }
}

/** Veille de soixante éléments : la page demandée porte l'avis « premier » ou « second ». */
function deuxPages(appel: AppelApi): ReponseSimulee {
  const page = Number(new URLSearchParams(appel.chemin.split('?')[1]).get('page') ?? '0')
  return { corps: { profilsActifs: ['securite'], items: [avis(page === 0 ? 'premier' : 'second')], page, size: 50, total: 60 } }
}

/** Bouton dont le libellé commence ainsi ; le test échoue s'il manque. */
function bouton(wrapper: VueWrapper, libelle: string) {
  const trouve = wrapper.findAll('button').find((candidat) => candidat.text().startsWith(libelle))
  if (!trouve) throw new Error(`Bouton absent : ${libelle}`)
  return trouve
}

/** Clique sur ce bouton, puis attend les réponses de l'API simulée. */
async function cliquer(wrapper: VueWrapper, libelle: string): Promise<void> {
  await bouton(wrapper, libelle).trigger('click')
  await attendre()
}

/** `fetch` sans réponse, qui n'échoue qu'à l'abandon de l'appel. */
function appelSansReponse(_adresse: string, options: RequestInit): Promise<Response> {
  return new Promise((_resoudre, rejeter) => {
    options.signal?.addEventListener('abort', () => rejeter(new DOMException('Appel annulé', 'AbortError')))
  })
}

describe('VeilleView : en-tête', () => {
  test('PRF-18-S1 : profils actifs et nombre d’éléments, titre réservé aux aides techniques, aucun lien', async () => {
    simulerApi(lectures(deuxPages))
    const { wrapper } = await monter('/veille')
    const entete = wrapper.get('section[aria-labelledby="titre-veille"]')

    expect(entete.get('h1').text()).toBe('Ma veille')
    expect(entete.get('h1').classes()).toContain('sr-only')
    expect(entete.text()).toContain('Profils actifs : securite')
    expect(entete.get('[data-champ="synthese-veille"]').text()).toBe('60 éléments dans votre veille')
    expect(entete.findAll('a')).toHaveLength(0)
    expect(entete.findAll('p')).toHaveLength(2)
  })

  test('une veille vide le dit, sans liste d’abonnements', async () => {
    simulerApi(lectures({ corps: { profilsActifs: ['securite'], items: [], page: 0, size: 50, total: 0 } }))
    const { wrapper } = await monter('/veille')

    expect(wrapper.text()).toContain('Aucun élément dans votre veille')
    expect(wrapper.text()).not.toContain('Mes abonnements')
    expect(wrapper.find('button').exists()).toBe(false)
  })

  test('PRF-18-S2 : affiche l’échec de la lecture de la veille et propose de réessayer', async () => {
    simulerApi(lectures(erreurApi(400, 'Veille indisponible.')))
    const { wrapper } = await monter('/veille')

    expect(wrapper.get('[role="alert"]').text()).toContain('Veille indisponible.')
    expect(bouton(wrapper, 'Réessayer').exists()).toBe(true)
  })
})

/** Fin de support d'un produit retenue par deux sujets suivis (schéma `ElementVeilleProfils`, PRF-15 et SUJ-10). */
const FIN_DE_SUPPORT = {
  type: 'ECHEANCE_PRODUIT', id: 'echeance-temurin', source: 'endoflife.date', identifiant: 'eclipse-temurin',
  titre: 'eclipse-temurin 17', resume: 'Fin des mises à jour publiques.', gravite: null, date: '2027-09-30T00:00:00Z',
  dateEffet: '2027-09-30', lien: null, profils: ['developpeur'],
  rubriques: [{ profil: 'developpeur', identifiant: 'fins-de-support', libelle: 'Fins de support' }],
  gardeFous: [], mentionValidation: null, projets: [], abonnements: [ABONNEMENT.id], mentionIa: null, mentionSource: null,
  motifs: [{ type: 'SUJET', id: 'openjdk', libelle: 'OpenJDK' }, { type: 'SUJET', id: 'java', libelle: 'Java' }],
  echeance: { produit: 'eclipse-temurin', version: '17', nature: 'FIN_DE_SUPPORT' },
}

function preferencesDe(miseEnPage: string) {
  return {
    miseEnPage, miseEnPageChoisie: miseEnPage, miseEnPageIndisponible: false, message: null,
    profilsActifs: ['developpeur'], profilsParDefaut: false, profilsIndisponibles: [],
  }
}

describe('VeilleView : motifs et échéances de produits dans les quatre mises en page', () => {
  test.each(['classique', 'journal', 'fantaisie', 'gazette'])(
    'PRF-15, SUJ-10 (%s) : l’échéance nomme sa nature, son produit, sa date, sa source et ses sujets',
    async (miseEnPage) => {
      simulerApi({
        ...lectures({ corps: { profilsActifs: ['developpeur'], items: [FIN_DE_SUPPORT, avis('premier')], page: 0, size: 50, total: 2 } }),
        'GET /api/v1/preferences': { corps: preferencesDe(miseEnPage) },
      })
      const { wrapper } = await monter('/veille')
      expect(wrapper.find(`[data-mise-en-page="${miseEnPage}"]`).exists()).toBe(true)

      const echeance = wrapper.findAll('[data-element]').find((article) => article.text().includes('eclipse-temurin 17'))
      if (!echeance) throw new Error('Échéance absente')
      expect(echeance.get('[data-champ="type"]').text()).toBe('Fin de support')
      expect(echeance.get('[data-champ="titre"]').text()).toBe('eclipse-temurin 17')
      expect(echeance.get('[data-mention="source"]').text()).toBe('endoflife.date')
      expect(echeance.get('[data-mention="date"]').text()).toBe('30 septembre 2027')
      expect(echeance.get('[data-mention="sujets"]').text()).toBe('OpenJDK · Java')
      expect(echeance.text()).not.toContain('ECHEANCE_PRODUIT')

      const sansSujet = wrapper.findAll('[data-element]').find((article) => article.text().includes('Avis premier'))
      expect(sansSujet?.find('[data-mention="sujets"]').exists()).toBe(false)
    },
  )
})

describe('VeilleView : retour en tête de page', () => {
  test('après un changement de page, revient en tête de « Ma veille »', async () => {
    const defilement = simulation.spyOn(Element.prototype, 'scrollIntoView')
    const appels = simulerApi(lectures(deuxPages))
    const { wrapper } = await monter('/veille')
    const titre = wrapper.get('#titre-veille')

    await cliquer(wrapper, 'Page précédente')
    expect(appelsVers(appels, 'GET', '/api/v1/me/veille')).toHaveLength(1)
    expect(defilement).not.toHaveBeenCalled()
    expect(document.activeElement).not.toBe(titre.element)

    await cliquer(wrapper, 'Page suivante')
    expect(defilement).toHaveBeenCalledExactlyOnceWith({ block: 'start' })
    expect(defilement.mock.contexts).toEqual([titre.element])
    expect(titre.attributes('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(titre.element)
    wrapper.unmount()
  })

  test('l’échec de lecture d’une page ramène aussi en tête, où il est signalé', async () => {
    const defilement = simulation.spyOn(Element.prototype, 'scrollIntoView')
    simulerApi(lectures((appel) => (appel.chemin.includes('page=1') ? erreurApi(400, 'Page illisible.') : deuxPages(appel))))
    const { wrapper } = await monter('/veille')

    await cliquer(wrapper, 'Page suivante')
    expect(wrapper.get('[role="alert"]').text()).toContain('Page illisible.')
    expect(defilement).toHaveBeenCalledExactlyOnceWith({ block: 'start' })
    expect(document.activeElement).toBe(wrapper.get('#titre-veille').element)
    wrapper.unmount()
  })
})

describe('VeilleView : pagination', () => {
  test('une lecture de page abandonnée ne déplace rien', async () => {
    const defilement = simulation.spyOn(Element.prototype, 'scrollIntoView')
    simulerApi(lectures((appel) => (appel.chemin.includes('page=1') ? erreurApi(400, 'Page illisible.') : deuxPages(appel))))
    const { wrapper } = await monter('/veille')
    await cliquer(wrapper, 'Page suivante')
    ;(document.activeElement as HTMLElement).blur()
    defilement.mockClear()
    const apiSimulee = globalThis.fetch
    simulation.stubGlobal('fetch', (adresse: string, options: RequestInit) =>
      adresse.includes('page=1') ? appelSansReponse(adresse, options) : apiSimulee(adresse, options),
    )

    // « Réessayer » relit toute la veille et abandonne la lecture de la page 2, encore sans réponse.
    await bouton(wrapper, 'Page suivante').trigger('click')
    await cliquer(wrapper, 'Réessayer')
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 1 sur 2')
    expect(defilement).not.toHaveBeenCalled()
    expect(document.activeElement).not.toBe(wrapper.get('#titre-veille').element)
    wrapper.unmount()
  })

  test('le sommaire compte toute la veille, le même à chaque page', async () => {
    const sommaire = [{ profil: 'developpeur', identifiant: 'securite', libelle: 'Sécurité', nombre: 42 }]
    simulerApi(lectures((appel) => ({ corps: { ...(deuxPages(appel).corps as object), sommaire } })))
    const { wrapper } = await monter('/veille')
    const rubriques = () => wrapper.findAll('[data-rubrique]').map((rubrique) => rubrique.text())

    expect(rubriques()).toEqual([expect.stringMatching(/Sécurité.*42 éléments/)])
    await cliquer(wrapper, 'Page suivante')
    expect(rubriques()).toEqual([expect.stringMatching(/Sécurité.*42 éléments/)])
    wrapper.unmount()
  })

  test('PRF-09-S4 : affiche le total et passe à la page suivante', async () => {
    const appels = simulerApi(lectures(deuxPages))
    const { wrapper } = await monter('/veille')
    expect(wrapper.get('[data-champ="synthese-veille"]').text()).toBe('60 éléments dans votre veille')
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 1 sur 2')
    expect(wrapper.get('[data-champ="position-veille"]').element.tagName).toBe('OUTPUT')
    expect(wrapper.get('[data-champ="position-veille"]').attributes('aria-live')).toBe('polite')
    expect(wrapper.get('nav[aria-label="Pagination de ma veille"]').classes()).toContain('card')
    await cliquer(wrapper, 'Page suivante')
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 2 sur 2')
    expect(wrapper.text()).toContain('Avis second')
    const chemins = appelsVers(appels, 'GET', '/api/v1/me/veille').map((appel) => appel.chemin)
    expect(chemins).toEqual(['/api/v1/me/veille?page=0&size=50', '/api/v1/me/veille?page=1&size=50'])
  })
})

describe('VeilleView : présentation par date ou par priorité (PRF-14-S3)', () => {
  /** Préférences effectives avec la présentation donnée. */
  function preferencesPresentation(presentation: 'DATE' | 'PRIORITE') {
    return { ...preferencesDe('classique'), presentation, presentationChoisie: presentation === 'DATE' ? null : presentation }
  }

  function boutonRadio(wrapper: VueWrapper, valeur: string) {
    return wrapper.get(`[data-champ="presentation-veille"] input[value="${valeur}"]`)
  }

  test('propose les deux présentations et coche celle de la préférence', async () => {
    simulerApi({ ...lectures(deuxPages), 'GET /api/v1/preferences': { corps: preferencesPresentation('PRIORITE') } })
    const { wrapper } = await monter('/veille')

    expect(wrapper.get('[data-champ="presentation-veille"] legend').text()).toBe('Présentation de votre veille')
    expect((boutonRadio(wrapper, 'PRIORITE').element as HTMLInputElement).checked).toBe(true)
    expect((boutonRadio(wrapper, 'DATE').element as HTMLInputElement).checked).toBe(false)
    wrapper.unmount()
  })

  test('choisir la priorité l’enregistre côté serveur puis relit la veille depuis la première page', async () => {
    let enregistree: 'DATE' | 'PRIORITE' = 'DATE'
    const appels = simulerApi({
      ...lectures(deuxPages),
      'GET /api/v1/preferences': () => ({ corps: preferencesPresentation(enregistree) }),
      'PUT /api/v1/preferences/presentation': (appel) => {
        enregistree = (appel.corps as { presentation: 'DATE' | 'PRIORITE' }).presentation
        return { corps: preferencesPresentation(enregistree) }
      },
    })
    const { wrapper } = await monter('/veille')
    await cliquer(wrapper, 'Page suivante')

    await boutonRadio(wrapper, 'PRIORITE').setValue(true)
    await attendre()

    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/presentation').map((appel) => appel.corps)).toEqual([
      { presentation: 'PRIORITE' },
    ])
    expect((boutonRadio(wrapper, 'PRIORITE').element as HTMLInputElement).checked).toBe(true)
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 1 sur 2')
    const cheminsLus = appelsVers(appels, 'GET', '/api/v1/me/veille').map((appel) => appel.chemin)
    expect(cheminsLus.at(-1)).toBe('/api/v1/me/veille?page=0&size=50')
    wrapper.unmount()
  })

  test('un refus du serveur est signalé et laisse la présentation affichée', async () => {
    simulerApi({
      ...lectures(deuxPages),
      'GET /api/v1/preferences': { corps: preferencesPresentation('DATE') },
      'PUT /api/v1/preferences/presentation': erreurApi(400, 'La présentation doit valoir DATE ou PRIORITE.', 'PRESENTATION_INCONNUE'),
    })
    const { wrapper } = await monter('/veille')

    await boutonRadio(wrapper, 'PRIORITE').setValue(true)
    await attendre()

    expect(wrapper.get('[role="alert"]').text()).toContain('La présentation doit valoir DATE ou PRIORITE.')
    expect((boutonRadio(wrapper, 'DATE').element as HTMLInputElement).checked).toBe(true)
    wrapper.unmount()
  })

  test('sans préférences lisibles, aucun choix n’est proposé et la veille reste affichée', async () => {
    simulerApi(lectures(deuxPages))
    const { wrapper } = await monter('/veille')

    expect(wrapper.find('[data-champ="presentation-veille"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('Avis premier')
    wrapper.unmount()
  })
})

/** Avis de la veille avec et sans résumé, et préférences de contenu, partagés par les blocs IAG-06. */
const FAITS_DE_L_AVIS = { extrait: 'Une faille permet de lire des fichiers.', paquets: [], autresPaquets: 0, action: null }
const AVIS_RESUME = {
  ...avis('resume'),
  resume: 'Une faille de lecture de fichiers touche une bibliothèque Java.',
  mentionIa: 'produit par l’IA',
  faits: FAITS_DE_L_AVIS,
}
const AVIS_SANS_RESUME = { ...avis('attente'), faits: FAITS_DE_L_AVIS }

function preferencesContenu(miseEnPage: string, contenu: 'FAITS' | 'FAITS_ET_RESUME') {
  return { ...preferencesDe(miseEnPage), contenu, contenuChoisi: contenu === 'FAITS' ? null : contenu }
}

function boutonContenu(wrapper: VueWrapper, valeur: string) {
  return wrapper.get(`[data-champ="contenu-veille"] input[value="${valeur}"]`)
}

function article(wrapper: VueWrapper, titre: string) {
  const trouve = wrapper.findAll('[data-element]').find((candidat) => candidat.text().includes(titre))
  if (!trouve) throw new Error(`Élément absent : ${titre}`)
  return trouve
}

describe('VeilleView : affichage du résumé dans les quatre mises en page (IAG-06)', () => {
  test.each(['classique', 'journal', 'fantaisie', 'gazette'])(
    'IAG-06-S1, S2 (%s) : le résumé vient avec sa mention et sa source sous les faits, son absence est annoncée',
    async (miseEnPage) => {
      simulerApi({
        ...lectures({ corps: { profilsActifs: ['securite'], items: [AVIS_RESUME, AVIS_SANS_RESUME], page: 0, size: 50, total: 2 } }),
        'GET /api/v1/preferences': { corps: preferencesContenu(miseEnPage, 'FAITS_ET_RESUME') },
      })
      const { wrapper } = await monter('/veille')
      expect(wrapper.find(`[data-mise-en-page="${miseEnPage}"]`).exists()).toBe(true)

      const avecResume = article(wrapper, 'Avis resume')
      expect(avecResume.get('[data-champ="resume"]').text()).toBe('Une faille de lecture de fichiers touche une bibliothèque Java.')
      expect(avecResume.get('[data-mention="ia"]').text()).toContain('produit par l\'IA')
      expect(avecResume.get('[data-mention="source"]').text()).toBe('OSV')
      expect(avecResume.find('[data-champ="resume-indisponible"]').exists()).toBe(false)
      const html = avecResume.html()
      expect(html.indexOf('Une faille permet de lire des fichiers.')).toBeLessThan(html.indexOf('Une faille de lecture de fichiers touche'))

      const sansResume = article(wrapper, 'Avis attente')
      expect(sansResume.get('[data-champ="resume-indisponible"]').text()).toBe('Résumé non disponible pour le moment.')
      expect(sansResume.text()).toContain('Une faille permet de lire des fichiers.')
      expect(sansResume.find('[data-mention="ia"]').exists()).toBe(false)
      wrapper.unmount()
    },
  )

  test.each(['classique', 'journal', 'fantaisie', 'gazette'])(
    'IAG-06-S4 (%s) : avec les faits seuls, aucun résumé ni aucun avis d’attente n’est affiché',
    async (miseEnPage) => {
      simulerApi({
        ...lectures({ corps: { profilsActifs: ['securite'], items: [AVIS_SANS_RESUME], page: 0, size: 50, total: 1 } }),
        'GET /api/v1/preferences': { corps: preferencesContenu(miseEnPage, 'FAITS') },
      })
      const { wrapper } = await monter('/veille')

      const element = article(wrapper, 'Avis attente')
      expect(element.find('[data-champ="resume"]').exists()).toBe(false)
      expect(element.find('[data-champ="resume-indisponible"]').exists()).toBe(false)
      expect(element.text()).toContain('Une faille permet de lire des fichiers.')
      wrapper.unmount()
    },
  )
})

describe('VeilleView : choix du contenu proposé selon les préférences (IAG-06)', () => {
  test('propose les deux contenus et coche celui de la préférence', async () => {
    simulerApi({ ...lectures(deuxPages), 'GET /api/v1/preferences': { corps: preferencesContenu('classique', 'FAITS_ET_RESUME') } })
    const { wrapper } = await monter('/veille')

    expect(wrapper.get('[data-champ="contenu-veille"] legend').text()).toBe('Contenu de votre veille')
    expect((boutonContenu(wrapper, 'FAITS_ET_RESUME').element as HTMLInputElement).checked).toBe(true)
    expect((boutonContenu(wrapper, 'FAITS').element as HTMLInputElement).checked).toBe(false)
    wrapper.unmount()
  })

  test('un serveur qui ne connaît pas le contenu n’en propose pas le choix', async () => {
    simulerApi({ ...lectures(deuxPages), 'GET /api/v1/preferences': { corps: preferencesDe('classique') } })
    const { wrapper } = await monter('/veille')

    expect(wrapper.find('[data-champ="presentation-veille"]').exists()).toBe(true)
    expect(wrapper.find('[data-champ="contenu-veille"]').exists()).toBe(false)
    wrapper.unmount()
  })

  test('sans préférences lisibles, aucun choix de contenu n’est proposé', async () => {
    simulerApi(lectures(deuxPages))
    const { wrapper } = await monter('/veille')

    expect(wrapper.find('[data-champ="contenu-veille"]').exists()).toBe(false)
    wrapper.unmount()
  })
})

describe('VeilleView : enregistrement du contenu choisi (IAG-06)', () => {
  test('choisir le résumé l’enregistre côté serveur puis relit la veille depuis la première page', async () => {
    let enregistre: 'FAITS' | 'FAITS_ET_RESUME' = 'FAITS'
    const appels = simulerApi({
      ...lectures(deuxPages),
      'GET /api/v1/preferences': () => ({ corps: preferencesContenu('classique', enregistre) }),
      'PUT /api/v1/preferences/contenu': (appel) => {
        enregistre = (appel.corps as { contenu: 'FAITS' | 'FAITS_ET_RESUME' }).contenu
        return { corps: preferencesContenu('classique', enregistre) }
      },
    })
    const { wrapper } = await monter('/veille')
    await cliquer(wrapper, 'Page suivante')

    await boutonContenu(wrapper, 'FAITS_ET_RESUME').setValue(true)
    await attendre()

    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/contenu').map((appel) => appel.corps)).toEqual([
      { contenu: 'FAITS_ET_RESUME' },
    ])
    expect((boutonContenu(wrapper, 'FAITS_ET_RESUME').element as HTMLInputElement).checked).toBe(true)
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 1 sur 2')
    expect(appelsVers(appels, 'GET', '/api/v1/me/veille').map((appel) => appel.chemin).at(-1)).toBe('/api/v1/me/veille?page=0&size=50')
    wrapper.unmount()
  })

  test('un refus du serveur est signalé et laisse le contenu affiché', async () => {
    simulerApi({
      ...lectures(deuxPages),
      'GET /api/v1/preferences': { corps: preferencesContenu('classique', 'FAITS') },
      'PUT /api/v1/preferences/contenu': erreurApi(400, 'Le contenu doit valoir FAITS ou FAITS_ET_RESUME.', 'CONTENU_INCONNU'),
    })
    const { wrapper } = await monter('/veille')

    await boutonContenu(wrapper, 'FAITS_ET_RESUME').setValue(true)
    await attendre()

    expect(wrapper.get('[role="alert"]').text()).toContain('Le contenu doit valoir FAITS ou FAITS_ET_RESUME.')
    expect((boutonContenu(wrapper, 'FAITS').element as HTMLInputElement).checked).toBe(true)
    wrapper.unmount()
  })

  test('l’avis « résumé non disponible » attend la page relue après le choix du contenu', async () => {
    let enregistre: 'FAITS' | 'FAITS_ET_RESUME' = 'FAITS'
    simulerApi({
      ...lectures({ corps: { profilsActifs: ['securite'], items: [AVIS_SANS_RESUME], page: 0, size: 50, total: 1 } }),
      'GET /api/v1/preferences': () => ({ corps: preferencesContenu('classique', enregistre) }),
      'PUT /api/v1/preferences/contenu': () => {
        enregistre = 'FAITS_ET_RESUME'
        return { corps: preferencesContenu('classique', enregistre) }
      },
    })
    const { wrapper } = await monter('/veille')
    const liberer = retenirReponse('/api/v1/me/veille?page=0&size=50')

    await boutonContenu(wrapper, 'FAITS_ET_RESUME').setValue(true)
    await attendre()
    expect(wrapper.find('[data-champ="resume-indisponible"]').exists()).toBe(false)

    await liberer()
    expect(wrapper.find('[data-champ="resume-indisponible"]').exists()).toBe(true)
    wrapper.unmount()
  })

})
