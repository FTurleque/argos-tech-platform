// Contrôle des versions recopiées dans la documentation, appelé par scripts/verifier-docs.mjs. La version employée se lit
// dans sa source (propriété de argos-server/pom.xml, verrou npm, Dockerfile ou fichier Compose) ; toute recopie la suit :
//   RI-11 nom d'un composant de COMPOSANTS suivi d'une version (« jsoup 1.24.1 », « | Playwright | 1.65.1 | ») ;
//   RI-12 tag d'une image employée (« maven:3.10-eclipse-temurin-17 ») ; PostgreSQL relève de RI-4 ;
//   RI-13 entrée « paquet version » d'un fichier NOTICE, polices @fontsource exceptées (tests/polices.test.mjs d'argos-ui).
// Une version tronquée de la version employée est exacte (« Quarkus 3.40 » pour 3.40.1.2). Une ligne qui porte « relevé
// le AAAA-MM-JJ » ou « relevé du AAAA-MM-JJ » dit une observation datée : RI-11 et RI-12 ne la contrôlent pas.
// Les fonctions sont pures (texte en entrée, écarts en sortie) ; la lecture des fichiers est dans scripts/verifier-docs.mjs.
// Limites : seuls les composants de COMPOSANTS sont reconnus, et seulement quand la version suit leur nom ; une version
// sans nom (« l'extension 2.0.4 », « la ligne `3.9` ») n'est pas lue. Une version citée comme repère (« depuis Keycloak
// 26.4 », version affectée par un avis) se lit comme une recopie : sa ligne se date (« relevé le ») ou sépare nom et version.

import { versionsImagesCompose } from './verifier-configuration.mjs';

const FICHIER_POM = 'argos-server/pom.xml';

/** Composants dont une version recopiée est contrôlée, avec la source de la version employée. */
export const COMPOSANTS = [
  { nom: 'jsoup', propriete: 'jsoup.version' },
  { nom: 'ROME', propriete: 'rome.version' },
  { nom: 'quarkus-mcp-server', propriete: 'quarkus-mcp-server.version' },
  { nom: 'Maven Artifact', motif: 'maven[ -]artifact', propriete: 'maven-artifact.version' },
  { nom: 'ArchUnit', propriete: 'archunit.version' },
  { nom: 'exec-maven-plugin', propriete: 'exec-plugin.version' },
  { nom: 'Quarkus', propriete: 'quarkus.platform.version' },
  { nom: 'Electron', verrou: 'argos-desktop', paquet: 'electron' },
  { nom: 'electron-updater', verrou: 'argos-desktop', paquet: 'electron-updater' },
  { nom: 'Playwright', verrou: 'e2e', paquet: '@playwright/test' },
  { nom: 'Keycloak', variable: 'ARGOS_KEYCLOAK_VERSION' },
  { nom: 'Ollama', variable: 'ARGOS_OLLAMA_VERSION' },
];

// Entre le nom et sa version : fin d'habillage ou de lien, puis blanc, « : », « ( » ou cellule de tableau.
const ENTRE_NOM_ET_VERSION = String.raw`(?:\*\*|\x60)?(?:\]\([^)\s]*\))?(?:\*\*)?`
  + String.raw`(?:\s*[:(|]\s*|\s+)(?:\*\*|\x60)?(?:(?:v|version\s+)(?=\d))?`;
// Une version n'est suivie ni d'un port ni d'une unité de mesure.
const VERSION = String.raw`(\d+(?:\.\d+)+)(?!\.?\d)(?!:\d)(?!\s?(?:ms|min|s|Ko|Mo|Go|%)(?![\p{L}\d’']))`;
const ADRESSE_IPV4 = /^(?:0|10|127|172|192)(?:\.\d{1,3}){3}$/;
// Leur version se compare à package.json dans argos-ui/tests/polices.test.mjs.
const PAQUETS_DE_POLICES = '@fontsource/';
const RELEVE_DATE = /relevée?s? (?:le|du) \d{4}-\d{2}-\d{2}/i;
const ENTREE_NOTICE = /^\s+((?:@[\w.-]+\/)?[a-z][\w.-]*)\s+(\d+\.\d+\.\d[\w.-]*)(?=\s|$)/;
const LIGNE_IMAGE = /^[ \t]*(?:FROM|image:)[ \t]+["']?([^\s"']+)/gm;
const DEFAUT_DE_VARIABLE = /\$\{\w+:-([^}]*)\}/g;
const IMAGE_DE_LA_BASE = 'postgres';

const estLaVersion = (citee, employee) => employee === citee || employee.startsWith(`${citee}.`);
const echapper = (texte) => texte.replace(/[.*+?^${}()|[\]\\]/g, String.raw`\$&`);

/** Version de chaque paquet d'un package-lock.json : celle de l'installation directe, sinon toutes les imbriquées. */
export function versionsDuVerrou(texte) {
  const directes = new Map();
  const imbriquees = new Map();
  for (const [chemin, { version }] of Object.entries(JSON.parse(texte).packages)) {
    const segments = chemin.split('node_modules/');
    if (segments.length < 2 || !version) continue;
    const nom = segments.at(-1);
    if (segments.length === 2) directes.set(nom, new Set([version]));
    else imbriquees.set(nom, (imbriquees.get(nom) ?? new Set()).add(version));
  }
  return new Map([...imbriquees, ...directes]);
}

function proprietePom(pom, nom) {
  return new RegExp(`<${echapper(nom)}>([^<]+)</${echapper(nom)}>`).exec(pom)?.[1];
}

function sourceDe(composant, { pom, verrous, variables }) {
  if (composant.propriete) {
    const version = proprietePom(pom, composant.propriete);
    return { origine: FICHIER_POM, employees: version ? [version] : [] };
  }
  if (composant.verrou) {
    return { origine: `${composant.verrou}/package-lock.json`,
      employees: [...(verrous[composant.verrou]?.get(composant.paquet) ?? [])] };
  }
  const version = variables.get(composant.variable);
  return { origine: 'compose.yaml', employees: version ? [version] : [] };
}

/**
 * Version employée de chaque composant : `pom` est le texte du pom.xml, `verrous` associe un dossier à son
 * {@link versionsDuVerrou}, `compose` est le texte de compose.yaml. Un composant sans source garde une liste vide.
 */
export function versionsEmployees({ pom, verrous, compose }) {
  const sources = { pom, verrous, variables: versionsImagesCompose(compose) };
  return COMPOSANTS.map((composant) => ({
    nom: composant.nom,
    motif: new RegExp(
      String.raw`(?<![\w./-])(?:${composant.motif ?? echapper(composant.nom)})(?![\w-])${ENTRE_NOM_ET_VERSION}${VERSION}`, 'giu'),
    ...sourceDe(composant, sources),
  }));
}

/** Applique `ecartsDeLigne` aux lignes qui ne sont pas des relevés datés : couples { ligne (à partir de 1), message }. */
function ecartsHorsReleves(texte, ecartsDeLigne) {
  return texte.split('\n').flatMap((ligne, rang) => (RELEVE_DATE.test(ligne) ? [] : ecartsDeLigne(ligne.trimEnd()))
    .map((message) => ({ ligne: rang + 1, message })));
}

/** RI-11 : versions recopiées à la suite d'un nom de composant ; `versions` vient de {@link versionsEmployees}. */
export function ecartsVersionsComposants(texte, versions) {
  return ecartsHorsReleves(texte, (ligne) => versions.filter(({ employees }) => employees.length > 0)
    .flatMap(({ nom, motif, origine, employees }) => [...ligne.matchAll(motif)]
      .filter(([, citee]) => !ADRESSE_IPV4.test(citee) && !employees.some((employee) => estLaVersion(citee, employee)))
      .map(([, citee]) => `${nom} ${citee} citée, ${origine} emploie ${employees.join(', ')}`)));
}

/** Tags de chaque image des instructions FROM et des clés « image » données, défauts de variable résolus. */
export function imagesEmployees(textes) {
  const images = new Map();
  for (const texte of textes) {
    for (const [, reference] of texte.matchAll(LIGNE_IMAGE)) {
      const resolue = reference.replace(DEFAUT_DE_VARIABLE, '$1');
      const deuxPoints = resolue.indexOf(':');
      const image = resolue.slice(0, deuxPoints);
      const tag = resolue.slice(deuxPoints + 1);
      if (deuxPoints < 0 || image === IMAGE_DE_LA_BASE) continue;
      const tags = images.get(image) ?? new Set();
      if (!tag.startsWith('$')) tags.add(tag);
      images.set(image, tags);
    }
  }
  return images;
}

const estUnTagDe = (cite, employe) => employe === cite || employe.startsWith(`${cite}-`) || employe.startsWith(`${cite}.`);

/** RI-12 : tags cités qu'aucun Dockerfile ni fichier Compose n'emploie ; `images` vient de {@link imagesEmployees}. */
export function ecartsTagsImages(texte, images) {
  return ecartsHorsReleves(texte, (ligne) => [...images].filter(([, tags]) => tags.size > 0).flatMap(([image, tags]) => {
    // La ponctuation qui suit un tag (« . », « - ») n'en fait pas partie.
    const motif = new RegExp(String.raw`(?<![\w./-])${echapper(image)}:(\d\w*(?:[.-]+\w+)*)`, 'g');
    const employees = [...tags].map((tag) => `${image}:${tag}`).join(', ');
    return [...ligne.matchAll(motif)].map((trouve) => trouve[1])
      .filter((cite) => ![...tags].some((employe) => estUnTagDe(cite, employe)))
      .map((cite) => `image ${image}:${cite} citée, le dépôt emploie ${employees}`);
  }));
}

/** Versions d'un paquet : celles du verrou du dossier du NOTICE, sinon celles d'un autre verrou. */
function versionsDuPaquet(paquet, verrous, dossier) {
  return [verrous[dossier], ...Object.values(verrous)].map((verrou) => verrou?.get(paquet)).find(Boolean);
}

/** RI-13 : entrées « paquet version » d'un fichier NOTICE du dossier `dossier` que les verrous ne confirment pas. */
export function ecartsVersionsNotice(texte, verrous, dossier) {
  return texte.split('\n').flatMap((ligne, rang) => {
    const [, paquet, version] = ENTREE_NOTICE.exec(ligne) ?? [];
    if (!paquet || paquet.startsWith(PAQUETS_DE_POLICES)) return [];
    const employees = versionsDuPaquet(paquet, verrous, dossier);
    if (employees?.has(version)) return [];
    const constat = employees ? `le verrou donne ${[...employees].join(', ')}` : 'paquet absent des verrous';
    return [{ ligne: rang + 1, message: `${paquet} ${version} recopiée, ${constat}` }];
  });
}
