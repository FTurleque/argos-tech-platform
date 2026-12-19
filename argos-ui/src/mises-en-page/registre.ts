// Registre de la couche mise en page (ARCH-0023 point 1).
//
// Une mise en page est un composant qui reçoit `ProprietesMiseEnPage` (modele.ts) et affiche
// chaque élément avec `MentionsObligatoires`. Elle n'importe ni le client API ni aucune logique de
// droits : `tests/architecture.test.mjs` le vérifie. Le composant affiché est choisi par
// `MiseEnPage.vue` (selection.ts).
// Ajouter une mise en page = ajouter un dossier (composant, palette contrôlée par
// tests/contrastes.test.mjs, polices embarquées enregistrées dans argos-ui/NOTICE) et une entrée
// ici, puis la publier au catalogue du serveur après l'audit d'accessibilité (AFF-05).
import type { Component } from 'vue'
import ListeBarometresClassique from './classique/ListeBarometresClassique.vue'
import ListeEntitesClassique from './classique/ListeEntitesClassique.vue'
import ListeSujetsClassique from './classique/ListeSujetsClassique.vue'
import MiseEnPageClassique from './classique/MiseEnPageClassique.vue'
import ListeBarometresFantaisie from './fantaisie/ListeBarometresFantaisie.vue'
import ListeEntitesFantaisie from './fantaisie/ListeEntitesFantaisie.vue'
import ListeSujetsFantaisie from './fantaisie/ListeSujetsFantaisie.vue'
import MiseEnPageFantaisie from './fantaisie/MiseEnPageFantaisie.vue'
import ListeBarometresGazette from './gazette/ListeBarometresGazette.vue'
import ListeEntitesGazette from './gazette/ListeEntitesGazette.vue'
import ListeSujetsGazette from './gazette/ListeSujetsGazette.vue'
import MiseEnPageGazette from './gazette/MiseEnPageGazette.vue'
import ListeBarometresJournal from './journal/ListeBarometresJournal.vue'
import ListeEntitesJournal from './journal/ListeEntitesJournal.vue'
import ListeSujetsJournal from './journal/ListeSujetsJournal.vue'
import MiseEnPageJournal from './journal/MiseEnPageJournal.vue'

export const MISES_EN_PAGE: Readonly<Record<string, Component>> = {
  classique: MiseEnPageClassique,
  journal: MiseEnPageJournal,
  fantaisie: MiseEnPageFantaisie,
  gazette: MiseEnPageGazette,
}

/**
 * Liste de vignettes de sujets (page « Gérer ma veille », SUJ-02) de chaque mise en page : mêmes identifiants que
 * `MISES_EN_PAGE`, mêmes propriétés (`ProprietesListeSujets`), bouton de suivi reçu de la couche contenu.
 */
export const LISTES_SUJETS: Readonly<Record<string, Component>> = {
  classique: ListeSujetsClassique,
  journal: ListeSujetsJournal,
  fantaisie: ListeSujetsFantaisie,
  gazette: ListeSujetsGazette,
}

/**
 * Liste de vignettes d'entités (page « Gérer l’actualité », ENT-02, ENT-03) de chaque mise en page : mêmes identifiants que
 * `MISES_EN_PAGE`, mêmes propriétés (`ProprietesListeEntites`), boutons et panneau d'options reçus de la couche contenu.
 */
export const LISTES_ENTITES: Readonly<Record<string, Component>> = {
  classique: ListeEntitesClassique,
  journal: ListeEntitesJournal,
  fantaisie: ListeEntitesFantaisie,
  gazette: ListeEntitesGazette,
}

/**
 * Liste de vignettes de baromètres du marché du travail (page « Gérer l’actualité », EMP-03, EMP-07) de chaque mise en page : mêmes
 * identifiants que `MISES_EN_PAGE`, mêmes propriétés (`ProprietesListeBarometres`), bouton de suivi reçu de la couche contenu.
 */
export const LISTES_BAROMETRES: Readonly<Record<string, Component>> = {
  classique: ListeBarometresClassique,
  journal: ListeBarometresJournal,
  fantaisie: ListeBarometresFantaisie,
  gazette: ListeBarometresGazette,
}

export const IDENTIFIANTS_MISES_EN_PAGE: readonly string[] = Object.keys(MISES_EN_PAGE)
