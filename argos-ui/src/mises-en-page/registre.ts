// Registre de la couche mise en page (ADR-0023 point 1).
//
// Une mise en page est un composant qui reçoit `ProprietesMiseEnPage` (modele.ts) et affiche
// chaque élément avec `MentionsObligatoires`. Elle n'importe ni le client API ni aucune logique de
// droits : `tests/architecture.test.mjs` le vérifie. Le composant affiché est choisi par
// `MiseEnPage.vue` (selection.ts).
// Ajouter une mise en page = ajouter un dossier (composant, palette contrôlée par
// tests/contrastes.test.mjs, polices embarquées enregistrées dans argos-ui/NOTICE) et une entrée
// ici, puis la publier au catalogue du serveur après l'audit d'accessibilité (AFF-05).
import type { Component } from 'vue'
import ListeEntitesClassique from './classique/ListeEntitesClassique.vue'
import ListeSujetsClassique from './classique/ListeSujetsClassique.vue'
import MiseEnPageClassique from './classique/MiseEnPageClassique.vue'
import ListeEntitesFantaisie from './fantaisie/ListeEntitesFantaisie.vue'
import ListeSujetsFantaisie from './fantaisie/ListeSujetsFantaisie.vue'
import MiseEnPageFantaisie from './fantaisie/MiseEnPageFantaisie.vue'
import ListeEntitesGazette from './gazette/ListeEntitesGazette.vue'
import ListeSujetsGazette from './gazette/ListeSujetsGazette.vue'
import MiseEnPageGazette from './gazette/MiseEnPageGazette.vue'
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
 * Liste de vignettes de sujets (page « Découvrir », SUJ-02) de chaque mise en page : mêmes identifiants que
 * `MISES_EN_PAGE`, mêmes propriétés (`ProprietesListeSujets`), bouton de suivi reçu de la couche contenu.
 */
export const LISTES_SUJETS: Readonly<Record<string, Component>> = {
  classique: ListeSujetsClassique,
  journal: ListeSujetsJournal,
  fantaisie: ListeSujetsFantaisie,
  gazette: ListeSujetsGazette,
}

/**
 * Liste de vignettes d'entités (page « Découvrir », ENT-02, ENT-03) de chaque mise en page : mêmes identifiants que
 * `MISES_EN_PAGE`, mêmes propriétés (`ProprietesListeEntites`), boutons et panneau d'options reçus de la couche contenu.
 */
export const LISTES_ENTITES: Readonly<Record<string, Component>> = {
  classique: ListeEntitesClassique,
  journal: ListeEntitesJournal,
  fantaisie: ListeEntitesFantaisie,
  gazette: ListeEntitesGazette,
}

export const IDENTIFIANTS_MISES_EN_PAGE: readonly string[] = Object.keys(MISES_EN_PAGE)
