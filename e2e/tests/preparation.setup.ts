// Données des parcours, injectées une fois par l'API et par SQL (support/donnees.ts).
import { test as setup } from '@playwright/test'
import { preparerInventaire, preparerRadar, preparerRecherche, preparerVeille } from '../support/donnees'

setup('jeu de données de la recherche', async () => {
  await preparerRecherche()
})

setup('jeu de données de « Ma veille »', async () => {
  await preparerVeille()
})

setup('jeu de données de la vue d’inventaire', async () => {
  await preparerInventaire()
})

setup('jeu de données du radar paginé', async () => {
  await preparerRadar()
})
