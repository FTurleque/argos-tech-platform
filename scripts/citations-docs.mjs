// Chemins du dépôt et ancres de méthode Java cités entre accents graves dans la documentation, appelé par
// scripts/verifier-docs.mjs. Une ancre de méthode s'écrit `dossier/Classe.java#methode`, `Classe#methode`,
// `paquet/Classe#methode` (ou `paquet.Classe#methode`), puis `#methode` pour une autre méthode de la dernière classe
// citée dans la même unité de lecture.
// Les fonctions sont pures (texte en entrée, citations et écarts en sortie) ; la lecture des fichiers est faite par
// l'appelant.

// Chemins cités : seuls ceux qui commencent par un dossier du dépôt et désignent un fichier (nom avec extension) ou un
// dossier (« / » final) sont retenus ; un chemin généré (sortie de build, rapports), un motif (joker, gabarit) ou un
// nom de dépôt de forge (`e2e/chaine-front`) ne l'est pas.
const DOSSIERS_CITES = new Set(['docs', 'openspec', 'argos-server', 'argos-ui', 'argos-desktop', 'e2e', 'scripts',
  'deploiement', '.github', '.archgate']);
const CHEMIN_GENERE = /(^|\/)(target|node_modules|release|resultats|dist|test-results|playwright-report)(\/|$)/;
const CHEMIN_MOTIF = /[<>*{}$|\s]|\.\.\./;

const sansAncre = (chemin) => (chemin.includes('#') ? chemin.slice(0, chemin.indexOf('#')) : chemin);

/** Chemin sans numéro de ligne final (« :12 » ou « :12-20 »). */
function sansNumeroDeLigne(chemin) {
  const deuxPoints = chemin.lastIndexOf(':');
  return deuxPoints >= 0 && /^\d+(?:-\d+)?$/.test(chemin.slice(deuxPoints + 1)) ? chemin.slice(0, deuxPoints) : chemin;
}

/**
 * Chemins du dépôt cités entre accents graves dans une ligne : début par un dossier du dépôt (« / » initial admis),
 * ancre et numéro de ligne retirés ; motifs, chemins générés et noms sans extension ni « / » final exclus.
 */
export function cheminsCites(ligne) {
  const chemins = [];
  for (const code of ligne.matchAll(/`([^`]+)`/g)) {
    const brut = sansNumeroDeLigne(sansAncre(code[1].trim().replace(/^\//, '')));
    const premier = brut.split('/')[0];
    if (!brut.includes('/') || !DOSSIERS_CITES.has(premier)) continue;
    if (CHEMIN_MOTIF.test(brut) || CHEMIN_GENERE.test(brut)) continue;
    const dossier = brut.endsWith('/');
    if (!dossier && !/\.[A-Za-z0-9]+$/.test(brut.split('/').pop())) continue;
    chemins.push(dossier ? brut.slice(0, -1) : brut);
  }
  return chemins;
}

const FORME_ANCRE_METHODE = /^([A-Za-z_]\w*)(?:\([^)]*\))?(?::\d+(?:-\d+)?)?$/;
// Classe Java citée sans chemin du dépôt : paquet facultatif en minuscules, nom de classe (capturé avec son paquet),
// puis classes imbriquées facultatives.
const FORME_CLASSE = /^((?:[a-z]\w*[./])*[A-Z]\w*)(?:\.[A-Z]\w*)*(?:\.java)?$/;
// Sans ancre, seuls une classe de test et un fichier .java désignent la classe qu'une ancre seule prolonge.
const CLASSE_SANS_ANCRE = /(?:[a-z\d](?:Test|IT)|\.java)$/;
// « #f7d9d2 » : une suite hexadécimale portant un chiffre est une couleur.
const COULEUR = /^#(?=[a-f]*\d)[\da-f]{3,8}$/i;

/** Cible d'une ancre : `{ chemin }` d'un fichier Java du dépôt, `{ classe }` avec son paquet éventuel, ou null. */
function cibleDe(tete) {
  const chemin = cheminsCites(`\`${tete}\``)[0];
  if (chemin?.endsWith('.java')) return { chemin };
  const classe = FORME_CLASSE.exec(tete.replace(/\.java$/, ''))?.[1];
  return classe ? { classe: classe.replaceAll('.', '/') } : null;
}

/** Citations d'une ligne : le code entre accents graves, découpé devant chaque « #methode » d'une liste. */
const citationsDe = (ligne) => [...ligne.matchAll(/`([^`]+)`/g)].flatMap((code) => code[1].trim().split(/,\s*(?=#)/));

/**
 * Lecture d'une citation à la suite de la classe `precedente` : l'ancre qu'elle porte, ou null, et la classe que les
 * citations suivantes prolongent.
 */
function lireCitation(brut, precedente) {
  const diese = brut.indexOf('#');
  if (diese < 0) {
    const citee = CLASSE_SANS_ANCRE.test(brut) ? cibleDe(brut) : null;
    return { ancre: null, derniere: citee ?? precedente };
  }
  if (COULEUR.test(brut)) return { ancre: null, derniere: precedente };
  const cible = diese === 0 ? precedente : cibleDe(brut.slice(0, diese));
  const forme = FORME_ANCRE_METHODE.exec(brut.slice(diese + 1));
  return { ancre: cible && forme ? { ...cible, methode: forme[1] } : null, derniere: cible };
}

/**
 * Ancres de méthode d'une unité de lecture (ligne de tableau, item de liste, titre ou paragraphe) : rang de la ligne
 * dans l'unité (à partir de 0), cible et nom de méthode. « #methode », « #methode() », « #methode(String) » et
 * « #methode:12 » désignent la même méthode ; une ancre sans classe prolonge la dernière classe citée.
 */
export function ancresDeMethodes(unite) {
  const ancres = [];
  let derniere = null;
  unite.split('\n').forEach((ligne, rang) => {
    for (const brut of citationsDe(ligne)) {
      const lue = lireCitation(brut, derniere);
      derniere = lue.derniere;
      if (lue.ancre) ancres.push({ rang, ...lue.ancre });
    }
  });
  return ancres;
}

const LIGNE_COMMENTAIRE_JAVA = /^\s*(?:\/\/|\/\*|\*)/;

/**
 * Vrai quand une ligne du source Java hors commentaire déclare la méthode `nom` : annotations et modificateurs
 * facultatifs, un type de retour, puis `nom(`. Un appel (`nom();`, `return nom();`) ou une citation de Javadoc ne compte pas.
 */
export function methodeDeclaree(source, nom) {
  const annotations = String.raw`^\s*(?:@\w+(?:\([^)]*\))?\s+)*`;
  const typeDeRetour = String.raw`(?!(?:return|new|throw|else)\b)[\w<>\[\],.?][\w<>\[\],.? ]*`;
  const motif = new RegExp(String.raw`${annotations}${typeDeRetour}\s+${nom}\s*\(`);
  return source.split('\n').some((ligne) => !LIGNE_COMMENTAIRE_JAVA.test(ligne) && motif.test(ligne));
}

/** Sources Java (chemins relatifs au dépôt, « / » comme séparateur) dont le chemin finit par la classe citée. */
export function sourcesDeClasse(classe, sources) {
  return sources.filter((source) => source.endsWith(`/${classe}.java`));
}

/**
 * Écart d'une ancre citée sous la forme d'une classe, ou null : la classe doit désigner une seule source Java, qui
 * déclare la méthode. `lire(source)` rend le texte de la source.
 */
export function ecartAncreDeClasse({ classe, methode }, sources, lire) {
  const candidates = sourcesDeClasse(classe, sources);
  const ancre = `${classe}#${methode}`;
  if (candidates.length === 0) return `classe introuvable : ${ancre}`;
  if (candidates.length > 1) return `classe homonyme, citer son paquet : ${ancre} (${candidates.join(', ')})`;
  return methodeDeclaree(lire(candidates[0]), methode) ? null : `méthode introuvable : ${ancre}`;
}
