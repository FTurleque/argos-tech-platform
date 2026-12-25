// Partie « Réglementaire » d'un espace (REG-12, REG-13) : domaines, règles, experts, rappels, fiches, expertise et
// calendrier ; refus du serveur, saisies gardées, confirmations et focus.
import type { VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { etatSession } from '../../src/session/session'
import {
  appelsVers,
  attendre,
  cliquer,
  erreurApi,
  monter,
  retenirReponse,
  simulerApi,
  soumettre,
  texte,
  textes,
  type TableApi,
} from './support'

const ESPACE_ID = '31313131-3131-4313-8313-313131313131'
const AUTRE_ESPACE_ID = '32323232-3232-4323-8323-323232323232'
const FICHE_ID = '33333333-3333-4333-8333-333333333333'
const ALICE = '34343434-3434-4343-8343-343434343434'
const BEA = '35353535-3535-4353-8353-353535353535'
const CARL = '36363636-3636-4363-8363-363636363636'
const BASE = '/api/v1/reglementaire'
const DOMAINES = `${BASE}/espaces/${ESPACE_ID}/domaines`
const FICHE = `${BASE}/fiches/${FICHE_ID}`
const ADRESSE_FICHE = `/espaces/${ESPACE_ID}?partie=reglementaire&fiche=${FICHE_ID}`

const COMPTE = { id: ALICE, nomAffiche: 'Alice Martin', email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }
const membre = (compteId: string, nomAffiche: string, role: string) => ({ compteId, nomAffiche, role, depuis: '2026-01-01T12:00:00Z' })
const MEMBRES = [
  membre(ALICE, 'Alice Martin', 'ADMINISTRATEUR'),
  membre(BEA, 'Béa Durand', 'CONTRIBUTEUR'),
  membre(CARL, 'Carl Petit', 'LECTEUR'),
]
const REGLE_PAIE = { type: 'MOT_CLE', valeur: 'bulletin de paie' }
const REGLE_NOR = { type: 'NOR', valeur: 'TFPF' }
const PAIE = { code: 'paie', libelle: 'Paie', regles: [REGLE_PAIE], experts: [{ compteId: ALICE, email: 'alice@example.org' }] }
const CONGES = { code: 'conges', libelle: 'Congés', regles: [], experts: [] }

const FICHE_EN_ATTENTE = {
  id: FICHE_ID,
  espaceId: ESPACE_ID,
  texte: {
    identifiant: 'JORFTEXT000000000001',
    nature: 'DECRET',
    numero: '2026-1',
    nor: 'TFPF2600001D',
    ministere: 'Fonction publique',
    titre: 'Décret relatif au bulletin de paie',
    datePublication: '2026-12-01',
    codesModifies: [],
    lienPublie: 'https://www.legifrance.gouv.fr/jorf/id/JORFTEXT000000000001',
    lienConsolide: 'javascript:alert(1)',
  },
  etatValidation: 'EN_ATTENTE_VALIDATION',
  etatSuivi: 'NOUVEAU',
  libelleSuivi: 'nouveau',
  resume: 'Résumé proposé.',
  resumeOrigine: 'IA',
  mentionIa: 'produit par l’IA',
  dateEffet: null,
  dateEffetOrigine: null,
  dateEffetLibelle: 'date à confirmer',
  motifDateEffet: null,
  dateEffetIa: '2027-01-01',
  articlesModifies: [],
  domaines: [{ code: 'paie', libelle: 'Paie', origine: 'REGLE', confiance: null, motif: null }],
  demande: null,
  decideLe: null,
  peutExpertiser: true,
  mentionValidation: 'en attente de validation',
  mentionAvisJuridique: 'Les fiches informent ; elles ne constituent pas un avis juridique.',
  mentionSource: 'Source : DILA, Licence Ouverte.',
  historique: [],
}
const FICHE_VALIDEE = {
  ...FICHE_EN_ATTENTE,
  etatValidation: 'VALIDEE',
  etatSuivi: 'EN_ANALYSE',
  mentionValidation: 'validée par l’expert métier',
}

function lectures(role = 'ADMINISTRATEUR'): TableApi {
  return {
    [`GET /api/v1/espaces/${ESPACE_ID}`]: { corps: { id: ESPACE_ID, nom: 'Atelier', role, creeLe: '2026-01-01T00:00:00Z' } },
    [`GET /api/v1/espaces/${ESPACE_ID}/membres`]: { corps: MEMBRES },
    [`GET ${DOMAINES}`]: { corps: [PAIE] },
    [`GET ${BASE}/espaces/${ESPACE_ID}/rappels`]: { corps: { rappelsJours: [90, 30, 7] } },
    [`GET ${BASE}/fiches`]: { corps: [FICHE_EN_ATTENTE] },
    [`GET ${BASE}/calendrier`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    [`GET ${FICHE}`]: { corps: FICHE_EN_ATTENTE },
  }
}

async function ouvrir(table: TableApi, adresse = `/espaces/${ESPACE_ID}?partie=reglementaire`) {
  etatSession.compte = COMPTE
  const appels = simulerApi(table)
  return { ...(await monter(adresse)), appels }
}

async function confirmer(wrapper: VueWrapper, zone: string): Promise<void> {
  await cliquer(wrapper, `${zone} [data-action="DEMANDER"]`)
  await cliquer(wrapper, `${zone} [data-action="CONFIRMER"]`)
}

/** Domaines tenus en mémoire : chaque écriture est visible de la lecture suivante, comme sur le serveur. */
function domainesEnMemoire(initiaux: unknown[]): TableApi {
  let domaines = initiaux as (typeof PAIE)[]
  const changer = (code: string, champs: object) => {
    const precedent = domaines.find((domaine) => domaine.code === code) ?? { code, libelle: '', regles: [], experts: [] }
    const modifie = { ...precedent, ...champs } as typeof PAIE
    domaines = [...domaines.filter((domaine) => domaine.code !== code), modifie]
    return { corps: modifie }
  }
  return {
    [`GET ${DOMAINES}`]: () => ({ corps: domaines }),
    [`PUT ${DOMAINES}/paie`]: (appel) => changer('paie', appel.corps as object),
    [`PUT ${DOMAINES}/paie/regles`]: (appel) => changer('paie', appel.corps as object),
    [`PUT ${DOMAINES}/paie/experts`]: (appel) =>
      changer('paie', { experts: (appel.corps as { comptes: string[] }).comptes.map((compteId) => ({ compteId, email: null })) }),
    [`DELETE ${DOMAINES}/paie`]: () => {
      domaines = domaines.filter((domaine) => domaine.code !== 'paie')
      return { statut: 204 }
    },
  }
}

afterEach(() => {
  etatSession.compte = null
  document.body.replaceChildren()
})

describe('domaines : création et suppression', () => {
  test('REG-12-S1 : l’administrateur crée « Paie », y ajoute une règle et désigne une experte', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), ...domainesEnMemoire([]) })
    expect(wrapper.find('[data-aucun-domaine]').exists()).toBe(true)

    await wrapper.get('#nom-domaine').setValue('Paie')
    await soumettre(wrapper, '[data-formulaire="creation-domaine"]')
    await wrapper.get('#regle-valeur-paie').setValue(' bulletin de paie ')
    await soumettre(wrapper, '[data-formulaire="regle"]')
    await wrapper.get(`[data-formulaire="experts"] input[value="${BEA}"]`).setValue(true)
    await soumettre(wrapper, '[data-formulaire="experts"]')

    expect(appelsVers(appels, 'PUT', `${DOMAINES}/paie`)[0].corps).toEqual({ libelle: 'Paie' })
    expect(appelsVers(appels, 'PUT', `${DOMAINES}/paie/regles`)[0].corps).toEqual({ regles: [REGLE_PAIE] })
    expect(appelsVers(appels, 'PUT', `${DOMAINES}/paie/experts`)[0].corps).toEqual({ comptes: [BEA] })
    expect(textes(wrapper, '[data-liste="regles"] .nom')).toEqual(['Mot-clé du titre : bulletin de paie'])
    expect(textes(wrapper, '[data-liste="experts"] li')).toEqual(['Béa Durand'])
  })

  test('REG-12-S2 : un lecteur n’est pas proposé comme expert', async () => {
    const { wrapper } = await ouvrir(lectures())
    expect(textes(wrapper, '[data-formulaire="experts"] label')).toEqual(['Alice Martin', 'Béa Durand'])
  })

  test('un nom qui donne un code déjà pris n’écrase pas le domaine existant', async () => {
    const { wrapper, appels } = await ouvrir(lectures())
    await wrapper.get('#nom-domaine').setValue('PAIE')
    await soumettre(wrapper, '[data-formulaire="creation-domaine"]')

    expect(texte(wrapper, '[data-erreur="action-domaines"]')).toContain('« Paie » existe déjà')
    expect(appels.filter((appel) => appel.methode === 'PUT')).toEqual([])
  })

  test('REG-12-S3 : la suppression nomme le domaine, dit ce qui disparaît, puis rend le focus au titre', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), ...domainesEnMemoire([PAIE]) })
    await cliquer(wrapper, '[data-domaine="paie"] [data-action="DEMANDER"]')
    const question = texte(wrapper, '[data-domaine="paie"] [data-confirmation]')
    for (const attendu of ['« Paie »', 'règles', 'experts', 'rattachements']) expect(question).toContain(attendu)

    const fichesAvant = appelsVers(appels, 'GET', `${BASE}/fiches`).length
    await cliquer(wrapper, '[data-domaine="paie"] [data-action="CONFIRMER"]')

    expect(wrapper.find('[data-domaine="paie"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-annonce-domaines]')).toBe('Domaine « Paie » supprimé.')
    expect(document.activeElement).toBe(wrapper.get('#titre-domaines').element)
    expect(wrapper.get('#titre-domaines').attributes('tabindex')).toBe('-1')
    // Les rattachements ont disparu avec le domaine : la liste des fiches est relue.
    expect(appelsVers(appels, 'GET', `${BASE}/fiches`)).toHaveLength(fichesAvant + 1)
  })
})

describe('domaines : règles et experts', () => {
  test('REG-12-S4 : une règle refusée affiche son motif et garde la saisie', async () => {
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`PUT ${DOMAINES}/paie/regles`]: erreurApi(400, 'Un préfixe NOR commence par des lettres.', 'DONNEE_INVALIDE'),
    })
    await wrapper.get('#regle-type-paie').setValue('NOR')
    await wrapper.get('#regle-valeur-paie').setValue('12')
    await soumettre(wrapper, '[data-formulaire="regle"]')

    expect(texte(wrapper, '[data-erreur="domaine"]')).toBe('Un préfixe NOR commence par des lettres.')
    expect(wrapper.get<HTMLInputElement>('#regle-valeur-paie').element.value).toBe('12')
    expect(wrapper.get<HTMLSelectElement>('#regle-type-paie').element.value).toBe('NOR')
  })

  test('ajouter une règle garde celle qu’un autre administrateur vient d’enregistrer', async () => {
    let lecture = 0
    const { wrapper, appels } = await ouvrir({
      ...lectures(),
      [`GET ${DOMAINES}`]: () => ({ corps: [(lecture += 1) === 1 ? PAIE : { ...PAIE, regles: [REGLE_PAIE, REGLE_NOR] }] }),
      [`PUT ${DOMAINES}/paie/regles`]: { corps: PAIE },
    })
    await wrapper.get('#regle-valeur-paie').setValue('salaire')
    await soumettre(wrapper, '[data-formulaire="regle"]')

    expect(appelsVers(appels, 'PUT', `${DOMAINES}/paie/regles`)[0].corps).toEqual({
      regles: [REGLE_PAIE, REGLE_NOR, { type: 'MOT_CLE', valeur: 'salaire' }],
    })
  })

  test('désigner une experte garde celle qu’un autre administrateur vient de désigner', async () => {
    let lecture = 0
    const avecCarl = { ...PAIE, experts: [...PAIE.experts, { compteId: CARL, email: null }] }
    const { wrapper, appels } = await ouvrir({
      ...lectures(),
      [`GET /api/v1/espaces/${ESPACE_ID}/membres`]: {
        corps: [MEMBRES[0], MEMBRES[1], membre(CARL, 'Carl Petit', 'CONTRIBUTEUR')],
      },
      [`GET ${DOMAINES}`]: () => ({ corps: [(lecture += 1) === 1 ? PAIE : avecCarl] }),
      [`PUT ${DOMAINES}/paie/experts`]: { corps: PAIE },
    })
    await wrapper.get(`[data-formulaire="experts"] input[value="${BEA}"]`).setValue(true)
    await wrapper.get(`[data-formulaire="experts"] input[value="${ALICE}"]`).setValue(false)
    await soumettre(wrapper, '[data-formulaire="experts"]')

    expect(appelsVers(appels, 'PUT', `${DOMAINES}/paie/experts`)[0].corps).toEqual({ comptes: [BEA, CARL] })
  })
})

describe('domaines : focus, lecture et rappels', () => {
  test('un domaine supprimé entre-temps : le refus reste affiché et le titre reçoit le focus', async () => {
    let lecture = 0
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`GET ${DOMAINES}`]: () => ({ corps: (lecture += 1) === 1 ? [PAIE, CONGES] : [CONGES] }),
      [`PUT ${DOMAINES}/paie/regles`]: erreurApi(404, 'Domaine introuvable.', 'DOMAINE_INTROUVABLE'),
    })
    await wrapper.get('#regle-valeur-paie').setValue('salaire')
    wrapper.get<HTMLElement>('#regle-valeur-paie').element.focus()
    await soumettre(wrapper, '[data-domaine="paie"] [data-formulaire="regle"]')
    await attendre()

    expect(wrapper.find('[data-domaine="paie"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-erreur="action-domaines"]')).toBe('Domaine introuvable.')
    expect(document.activeElement).toBe(wrapper.get('#titre-domaines').element)
  })

  test('une règle retirée cède le focus au nom du domaine', async () => {
    const { wrapper } = await ouvrir({ ...lectures(), ...domainesEnMemoire([PAIE]) })
    const bouton = wrapper.get<HTMLButtonElement>('[data-liste="regles"] button')
    bouton.element.focus()
    await bouton.trigger('click')
    await attendre()

    expect(wrapper.find('[data-liste="regles"]').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('[data-domaine="paie"] summary').element)
  })

  test('un membre lit les domaines et les rappels, sans commande', async () => {
    const { wrapper } = await ouvrir(lectures('LECTEUR'))
    expect(textes(wrapper, '[data-liste="experts"] li')).toEqual(['Alice Martin'])
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-90, J-30, J-7')
    for (const formulaire of ['creation-domaine', 'regle', 'experts', 'nom-domaine', 'rappels']) {
      expect(wrapper.find(`[data-formulaire="${formulaire}"]`).exists(), formulaire).toBe(false)
    }
  })

  test('les rappels réglementaires s’enregistrent par leur propre adresse', async () => {
    const { wrapper, appels } = await ouvrir({
      ...lectures(),
      [`PUT ${BASE}/espaces/${ESPACE_ID}/rappels`]: { corps: { rappelsJours: [60] } },
    })
    await wrapper.get('#rappels-jours').setValue('60')
    await soumettre(wrapper, '[data-formulaire="rappels"]')

    expect(appelsVers(appels, 'PUT', `${BASE}/espaces/${ESPACE_ID}/rappels`)[0].corps).toEqual({ rappelsJours: [60] })
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-60')
  })
})

describe('fiches : liste et filtres', () => {
  test('la liste mène à la fiche ; l’experte filtre par état, les autres membres seulement par domaine', async () => {
    const { wrapper, appels } = await ouvrir(lectures())
    expect(texte(wrapper, `[data-fiche="${FICHE_ID}"] [data-champ="etat"]`)).toBe('À valider')
    expect(wrapper.get(`[data-fiche="${FICHE_ID}"] a`).attributes('href')).toBe(ADRESSE_FICHE)
    await wrapper.get('#filtre-etat').setValue('VALIDEE')
    await wrapper.get('#filtre-domaine').setValue('paie')
    await attendre()
    const demandes = appelsVers(appels, 'GET', `${BASE}/fiches`).map((appel) => appel.chemin.split('?')[1])
    expect(demandes.at(-1)).toBe(`espace=${ESPACE_ID}&limite=200&etat=VALIDEE&domaine=paie`)

    etatSession.compte = { ...COMPTE, id: CARL }
    await attendre()
    expect(wrapper.find('#filtre-etat').exists()).toBe(false)
    // Le filtre par état part avec son champ : il ne retient plus la liste sans être visible.
    expect(appelsVers(appels, 'GET', `${BASE}/fiches`).at(-1)?.chemin).not.toContain('etat=')
  })

  test('devenue experte, la personne voit aussitôt les fiches à valider de son domaine', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), ...domainesEnMemoire([{ ...PAIE, experts: [] }]) })
    const avant = appelsVers(appels, 'GET', `${BASE}/fiches`).length
    await wrapper.get(`[data-formulaire="experts"] input[value="${ALICE}"]`).setValue(true)
    await soumettre(wrapper, '[data-formulaire="experts"]')
    expect(appelsVers(appels, 'GET', `${BASE}/fiches`)).toHaveLength(avant + 1)
  })

  test('de la liste à la fiche et retour, le titre reçoit le focus et les filtres restent', async () => {
    const { wrapper, router } = await ouvrir(lectures())
    await wrapper.get('#filtre-domaine').setValue('paie')
    await router.push(ADRESSE_FICHE)
    await attendre()
    expect(document.activeElement).toBe(wrapper.get('#titre-fiche').element)
    await router.push(`/espaces/${ESPACE_ID}?partie=reglementaire`)
    await attendre()
    expect(document.activeElement).toBe(wrapper.get('#titre-fiches').element)
    expect(wrapper.get('#titre-fiches').attributes('tabindex')).toBe('-1')
    expect(wrapper.get<HTMLSelectElement>('#filtre-domaine').element.value).toBe('paie')
  })
})

describe('fiches : annonce des fiches restantes', () => {
  const validees = (nombre: number) =>
    Array.from({ length: nombre }, (_, rang) => ({
      ...FICHE_VALIDEE,
      id: `37373737-3737-4373-8373-${String(rang).padStart(12, '0')}`,
    }))
  const SIGNALEMENT = { 'Argos-Fiches-Restantes': 'true' }
  const LIGNES = '[data-liste="fiches"] [data-fiche]'

  test('REG-22-S1 : le signalement reçu affiche l’annonce', async () => {
    const { wrapper } = await ouvrir({ ...lectures(), [`GET ${BASE}/fiches`]: { corps: validees(200), entetes: SIGNALEMENT } })

    expect(wrapper.findAll(LIGNES)).toHaveLength(200)
    const annonce = texte(wrapper, '[data-limite]')
    expect(annonce).toContain('200 fiches les plus récentes')
    expect(annonce).toContain('un filtre montre')
  })

  test('REG-22-S2 : 200 fiches sans signalement, pas d’annonce', async () => {
    const { wrapper } = await ouvrir({ ...lectures(), [`GET ${BASE}/fiches`]: { corps: validees(200) } })

    expect(wrapper.findAll(LIGNES)).toHaveLength(200)
    expect(wrapper.find('[data-limite]').exists()).toBe(false)
  })

  test('REG-22-S3 : un filtre qui ramène toutes les fiches retire l’annonce', async () => {
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`GET ${BASE}/fiches`]: { corps: validees(200), entetes: SIGNALEMENT },
      [`GET ${BASE}/fiches?espace=${ESPACE_ID}&limite=200&domaine=paie`]: { corps: validees(10) },
    })
    expect(wrapper.find('[data-limite]').exists()).toBe(true)

    await wrapper.get('#filtre-domaine').setValue('paie')
    await attendre()

    expect(wrapper.findAll(LIGNES)).toHaveLength(10)
    expect(wrapper.find('[data-limite]').exists()).toBe(false)
  })
})

describe('fiches : lecture', () => {
  test('une réponse dépassée par un filtre plus récent est ignorée', async () => {
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`GET ${BASE}/fiches?espace=${ESPACE_ID}&limite=200&etat=REJETEE`]: { corps: [FICHE_VALIDEE] },
      [`GET ${BASE}/fiches?espace=${ESPACE_ID}&limite=200&etat=VALIDEE`]: { corps: [] },
    })
    const liberer = retenirReponse('etat=REJETEE')
    await wrapper.get('#filtre-etat').setValue('REJETEE')
    await wrapper.get('#filtre-etat').setValue('VALIDEE')
    await attendre()
    await liberer()
    expect(wrapper.find('[data-aucune-fiche]').exists()).toBe(true)
  })

  test('REG-13-S2 : une fiche validée, vue par un membre non expert, n’a aucune commande et porte ses mentions', async () => {
    const { wrapper } = await ouvrir(
      { ...lectures('LECTEUR'), [`GET ${FICHE}`]: { corps: { ...FICHE_VALIDEE, peutExpertiser: false } } },
      ADRESSE_FICHE,
    )
    expect(wrapper.find('[data-expertise]').exists()).toBe(false)
    expect(texte(wrapper, '[data-mention="ia"]')).toBe('produit par l’IA')
    expect(texte(wrapper, '[data-mention="avis-juridique"]')).toContain('avis juridique')
    expect(texte(wrapper, '[data-mention="source"]')).toContain('Licence Ouverte')
    // Le lien « javascript: » du texte n'est pas rendu.
    expect(textes(wrapper, '.liens a')).toEqual(['Texte publié au Journal officiel'])
  })

  test('une fiche d’un autre espace n’est pas montrée', async () => {
    const { wrapper } = await ouvrir(
      { ...lectures(), [`GET ${FICHE}`]: { corps: { ...FICHE_EN_ATTENTE, espaceId: AUTRE_ESPACE_ID } } },
      ADRESSE_FICHE,
    )
    expect(texte(wrapper, '[data-erreur="fiche"]')).toContain('Fiche introuvable dans cet espace.')
    expect(wrapper.find('[data-champ="resume"]').exists()).toBe(false)
  })
})

describe('expertise : validation', () => {
  test('REG-13-S1 : la validation confirmée montre la fiche validée, et le titre reçoit le focus', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), [`POST ${FICHE}/validation`]: { corps: FICHE_VALIDEE } }, ADRESSE_FICHE)
    await confirmer(wrapper, '[data-decision="validation"]')
    await attendre()

    expect(appelsVers(appels, 'POST', `${FICHE}/validation`)).toHaveLength(1)
    expect(texte(wrapper, '[data-champ="etat"]')).toContain('Validée')
    expect(texte(wrapper, '[data-annonce-expertise]')).toBe('Fiche validée : les membres de l’espace la voient.')
    expect(wrapper.find('[data-formulaire="correction"]').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('#titre-fiche').element)
    expect(wrapper.get('#titre-fiche').attributes('tabindex')).toBe('-1')
  })

  test('REG-13-S3 : sans résumé, le refus s’affiche et la fiche reste à valider', async () => {
    const sansResume = { ...FICHE_EN_ATTENTE, resume: null }
    const { wrapper } = await ouvrir(
      {
        ...lectures(),
        [`GET ${FICHE}`]: { corps: sansResume },
        [`POST ${FICHE}/validation`]: erreurApi(409, 'Rédigez le résumé de la fiche avant de la valider.', 'RESUME_REQUIS'),
      },
      ADRESSE_FICHE,
    )
    expect(texte(wrapper, '[data-champ="resume"]')).toBe('Résumé à rédiger par un expert.')
    await confirmer(wrapper, '[data-decision="validation"]')

    expect(texte(wrapper, '[data-erreur="expertise"]')).toBe('Rédigez le résumé de la fiche avant de la valider.')
    expect(texte(wrapper, '[data-champ="etat"]')).toContain('À valider')
  })

  test('REG-13-S4 : la date de l’IA est une proposition ; reprise, elle part dans la correction avec elle seule', async () => {
    const { wrapper, appels } = await ouvrir(
      { ...lectures(), [`PUT ${FICHE}`]: { corps: { ...FICHE_EN_ATTENTE, dateEffet: '2027-01-01', dateEffetOrigine: 'EXPERT' } } },
      ADRESSE_FICHE,
    )
    expect(texte(wrapper, '[data-champ="date-effet"]')).toContain('à confirmer ; l’IA propose le 1 janvier 2027')
    await cliquer(wrapper, '[data-date-ia]')
    await soumettre(wrapper, '[data-formulaire="correction"]')

    expect(appelsVers(appels, 'PUT', FICHE)[0].corps).toEqual({ dateEffet: '2027-01-01' })
    expect(texte(wrapper, '[data-champ="date-effet"]')).toBe('1 janvier 2027')
    expect(texte(wrapper, '[data-annonce-expertise]')).toBe('Correction enregistrée.')
  })
})

describe('expertise : correction', () => {
  test('une correction non enregistrée retient la validation', async () => {
    const { wrapper, appels } = await ouvrir(lectures(), ADRESSE_FICHE)
    await wrapper.get('#correction-resume').setValue('Résumé relu.')
    await confirmer(wrapper, '[data-decision="validation"]')

    expect(texte(wrapper, '[data-erreur="expertise"]')).toContain('Enregistrez d’abord votre correction')
    expect(appelsVers(appels, 'POST', `${FICHE}/validation`)).toEqual([])
    expect(wrapper.get<HTMLTextAreaElement>('#correction-resume').element.value).toBe('Résumé relu.')
  })

  test('un refus de correction garde la saisie', async () => {
    const { wrapper } = await ouvrir(
      { ...lectures(), [`PUT ${FICHE}`]: erreurApi(400, 'Le résumé compte de 1 à 2 000 caractères.', 'DONNEE_INVALIDE') },
      ADRESSE_FICHE,
    )
    await wrapper.get('#correction-resume').setValue('')
    await soumettre(wrapper, '[data-formulaire="correction"]')
    expect(texte(wrapper, '[data-erreur="expertise"]')).toContain('de 1 à 2 000')
    expect(wrapper.get<HTMLTextAreaElement>('#correction-resume').element.value).toBe('')
  })

  test('une correction refusée n’écrase pas la date qu’une autre experte vient de fixer', async () => {
    let lecture = 0
    const { wrapper, appels } = await ouvrir(
      {
        ...lectures(),
        [`GET ${FICHE}`]: () => ({ corps: (lecture += 1) === 1 ? FICHE_EN_ATTENTE : { ...FICHE_EN_ATTENTE, dateEffet: '2027-03-01' } }),
        [`PUT ${FICHE}`]: erreurApi(409, 'Gardez un domaine dont vous êtes experte.', 'EXPERT_DU_DOMAINE_REQUIS'),
      },
      ADRESSE_FICHE,
    )
    await wrapper.get('#correction-resume').setValue('Résumé relu.')
    await soumettre(wrapper, '[data-formulaire="correction"]')
    await attendre()
    await soumettre(wrapper, '[data-formulaire="correction"]')

    expect(appelsVers(appels, 'PUT', FICHE)[1].corps).toEqual({ resume: 'Résumé relu.' })
    expect(wrapper.get<HTMLInputElement>('#correction-date').element.value).toBe('2027-03-01')
  })

  test('une date incomplète n’est pas enregistrée comme « à confirmer »', async () => {
    const { wrapper, appels } = await ouvrir(
      { ...lectures(), [`GET ${FICHE}`]: { corps: { ...FICHE_EN_ATTENTE, dateEffet: '2027-03-01' } } },
      ADRESSE_FICHE,
    )
    const champ = wrapper.get<HTMLInputElement>('#correction-date')
    await champ.setValue('')
    Object.defineProperty(champ.element, 'validity', { value: { badInput: true } })
    await soumettre(wrapper, '[data-formulaire="correction"]')

    expect(appelsVers(appels, 'PUT', FICHE)).toEqual([])
    expect(texte(wrapper, '[data-erreur="expertise"]')).toContain('Complétez la date')
    expect(document.activeElement).toBe(champ.element)
  })
})

describe('expertise : changements concurrents', () => {
  test('une experte retirée entre-temps voit pourquoi ses commandes ont disparu', async () => {
    let lecture = 0
    const { wrapper } = await ouvrir(
      {
        ...lectures(),
        [`GET ${FICHE}`]: () => ({ corps: { ...FICHE_VALIDEE, peutExpertiser: (lecture += 1) === 1 } }),
        [`POST ${FICHE}/transitions`]: erreurApi(403, 'Seul un expert du domaine fait avancer le suivi.', 'ROLE_INSUFFISANT'),
      },
      ADRESSE_FICHE,
    )
    await confirmer(wrapper, '[data-etape="IMPACT_PRODUIT"]')
    await attendre()

    expect(wrapper.find('[data-expertise]').exists()).toBe(false)
    expect(texte(wrapper, '[data-erreur="refus"]')).toBe('Seul un expert du domaine fait avancer le suivi.')
    // L'espace est relu en même temps que la fiche : le titre de l'un ou de l'autre reçoit le focus.
    expect(document.activeElement?.matches('h1[tabindex="-1"], #titre-fiche')).toBe(true)
  })

  test('sans les domaines, l’expertise dit l’échec de leur lecture', async () => {
    const { wrapper } = await ouvrir({ ...lectures(), [`GET ${DOMAINES}`]: erreurApi(500, 'Base indisponible.') }, ADRESSE_FICHE)
    expect(texte(wrapper, '[data-erreur="domaines-fiche"]')).toContain('Base indisponible.')
  })

  test('une fiche décidée entre-temps par une autre experte est relue', async () => {
    let lecture = 0
    const { wrapper } = await ouvrir(
      {
        ...lectures(),
        [`GET ${FICHE}`]: () => ({ corps: (lecture += 1) === 1 ? FICHE_EN_ATTENTE : FICHE_VALIDEE }),
        [`POST ${FICHE}/rejet`]: erreurApi(409, 'Cette fiche a déjà été validée ou rejetée.', 'FICHE_DECIDEE'),
      },
      ADRESSE_FICHE,
    )
    await wrapper.get('#rejet-motif').setValue('Hors sujet')
    await confirmer(wrapper, '[data-decision="rejet"]')

    expect(texte(wrapper, '[data-erreur="expertise"]')).toBe('Cette fiche a déjà été validée ou rejetée.')
    expect(texte(wrapper, '[data-champ="etat"]')).toContain('Validée')
  })
})

describe('expertise : rejet et suivi', () => {
  test('le rejet, définitif, se confirme et envoie son motif', async () => {
    const { wrapper, appels } = await ouvrir(
      { ...lectures(), [`POST ${FICHE}/rejet`]: { corps: { ...FICHE_EN_ATTENTE, etatValidation: 'REJETEE' } } },
      ADRESSE_FICHE,
    )
    await wrapper.get('#rejet-motif').setValue(' Hors sujet ')
    await cliquer(wrapper, '[data-decision="rejet"] [data-action="DEMANDER"]')
    expect(appelsVers(appels, 'POST', `${FICHE}/rejet`)).toEqual([])
    await cliquer(wrapper, '[data-decision="rejet"] [data-action="CONFIRMER"]')

    expect(appelsVers(appels, 'POST', `${FICHE}/rejet`)[0].corps).toEqual({ motif: 'Hors sujet' })
    expect(texte(wrapper, '[data-champ="etat"]')).toContain('Rejetée')
  })

  test('le suivi avance dans l’ordre, et une demande d’évolution s’associe à partir de « impact produit »', async () => {
    const impact = { ...FICHE_VALIDEE, etatSuivi: 'IMPACT_PRODUIT' }
    const demande = { adresse: 'https://github.com/org/depot/issues/1', forge: 'GITHUB', etat: 'open' }
    const { wrapper, appels } = await ouvrir(
      {
        ...lectures(),
        [`GET ${FICHE}`]: { corps: FICHE_VALIDEE },
        [`POST ${FICHE}/transitions`]: { corps: impact },
        [`PUT ${FICHE}/demande-evolution`]: { corps: { ...impact, demande } },
      },
      ADRESSE_FICHE,
    )
    expect(wrapper.find('[data-formulaire="demande"]').exists()).toBe(false)
    await confirmer(wrapper, '[data-etape="IMPACT_PRODUIT"]')
    await attendre()
    expect(appelsVers(appels, 'POST', `${FICHE}/transitions`)[0].corps).toEqual({ etat: 'IMPACT_PRODUIT' })
    expect(texte(wrapper, '[data-champ="suivi"]')).toBe('impact produit')
    expect(wrapper.find('[data-etape="SPECIFIE"]').exists()).toBe(true)

    await wrapper.get('#demande-adresse').setValue(demande.adresse)
    await soumettre(wrapper, '[data-formulaire="demande"]')
    expect(appelsVers(appels, 'PUT', `${FICHE}/demande-evolution`)[0].corps).toEqual({ adresse: demande.adresse })
    expect(wrapper.get('[data-champ="demande"] a').attributes('href')).toBe(demande.adresse)
    expect(texte(wrapper, '[data-champ="demande"]')).toContain('ouverte')
  })
})

test('REG-13-S5 : le calendrier garde l’ordre du serveur et se lit par pages', async () => {
  const datee = (id: string, titre: string, dateEffet: string) => ({
    ...FICHE_VALIDEE,
    id,
    dateEffet,
    texte: { ...FICHE_VALIDEE.texte, titre },
  })
  const premiere = [datee(ALICE, 'Premier texte', '2027-01-01'), datee(BEA, 'Deuxième texte', '2027-02-01')]
  const { wrapper } = await ouvrir({
    ...lectures(),
    [`GET ${BASE}/calendrier?espace=${ESPACE_ID}&page=0`]: { corps: { items: premiere, page: 0, size: 2, total: 3 } },
    [`GET ${BASE}/calendrier?espace=${ESPACE_ID}&page=1`]: {
      corps: { items: [datee(CARL, 'Troisième texte', '2027-03-01')], page: 1, size: 2, total: 3 },
    },
  })
  expect(textes(wrapper, '[data-liste="calendrier"] [data-champ="date"]')).toEqual(['1 janvier 2027', '1 février 2027'])
  await cliquer(wrapper, '[data-page="suivante"]')
  expect(textes(wrapper, '[data-liste="calendrier"] a')).toEqual(['Troisième texte'])
})

test('un domaine sans règle ni expert : la page dit ce que cela empêche', async () => {
  const { wrapper } = await ouvrir({ ...lectures('LECTEUR'), [`GET ${DOMAINES}`]: { corps: [CONGES] } })
  const domaine = texte(wrapper, '[data-domaine="conges"]')
  expect(domaine).toContain('seule l’IA, si elle est active, peut proposer un texte')
  expect(domaine).toContain('aucune fiche ne peut être validée')
})
