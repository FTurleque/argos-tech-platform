// Jeu d'icônes neutres des sujets (SUJ-07) : dessins sur une grille de 24 unités, tracés au trait, sans logo de marque
// ni image externe (la politique de sécurité du contenu du portail n'autorise que `'self'` et `data:`). Les noms sont
// ceux que le validateur du catalogue accepte dans une fiche (`argos-server/src/main/resources/catalog/icones-sujets.json`) ;
// tests/icones-sujets.test.mjs vérifie que les deux listes sont les mêmes. Module pur, sans import.

/** Tracés (attribut `d` d'un chemin SVG) de chaque icône, par nom. */
export const ICONES_SUJETS: Readonly<Record<string, readonly string[]>> = {
  langage: ['M8 7 3 12l5 5', 'M16 7l5 5-5 5', 'M14 4l-4 16'],
  framework: ['M12 3 3 8l9 5 9-5-9-5Z', 'M3 12l9 5 9-5', 'M3 16l9 5 9-5'],
  'base-de-donnees': [
    'M4 6c0-1.7 3.6-3 8-3s8 1.3 8 3-3.6 3-8 3-8-1.3-8-3Z',
    'M4 6v6c0 1.7 3.6 3 8 3s8-1.3 8-3V6',
    'M4 12v6c0 1.7 3.6 3 8 3s8-1.3 8-3v-6',
  ],
  outil: ['M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4 2.5-2.5Z'],
  film: ['M4 4h16v16H4Z', 'M8 4v16', 'M16 4v16', 'M4 9h4', 'M4 15h4', 'M16 9h4', 'M16 15h4'],
  musique: ['M9 18V5l11-2v13', 'M9 18a3 3 0 1 1-3-3 3 3 0 0 1 3 3Z', 'M20 16a3 3 0 1 1-3-3 3 3 0 0 1 3 3Z'],
}

/** Icône dessinée quand la fiche d'un serveur plus récent nomme une icône que cette IHM ne connaît pas. */
export const ICONE_DE_REPLI = 'outil'

/** Nom de l'icône dessinée pour `nom` : celui-ci s'il est connu, sinon l'icône de repli. */
export function nomIcone(nom: string): string {
  return Object.hasOwn(ICONES_SUJETS, nom) ? nom : ICONE_DE_REPLI
}

/** Tracés de l'icône `nom`, ou de l'icône de repli. */
export function tracesIcone(nom: string): readonly string[] {
  return ICONES_SUJETS[nomIcone(nom)] as readonly string[]
}
