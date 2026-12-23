// Contrôles d'inventaire de la documentation d'architecture, appelés par scripts/verifier-docs.mjs.
// Des inventaires tenus à la main ne peuvent plus prendre de retard sur le dépôt :
//   RI-1  statut de chaque ADR : le fichier d'un ADR actif, l'index adr/README.md et arc42 §9.1 concordent ; celui d'un ADR
//         historique concorde avec l'index docs/project/history/adr/README.md ; aucun ADR sans entrée ;
//   RI-2  migrations Flyway : chaque fichier db/migration a sa ligne en arc42 §8.7 et aucune ligne ne désigne un fichier absent ;
//   RI-3  tâches planifiées : chaque identité @Scheduled a sa ligne en arc42 §8.5, le décompte annoncé égale le nombre de lignes ;
//   RI-4  tag d'image PostgreSQL cité par la documentation durable : même version majeure que compose.yaml ;
//   RI-5  registre des spécifications : la ligne de chaque capacité cite les changements actifs qui portent un delta de sa spec ;
//   RI-6  registre des spécifications : le tableau d'inventaire OpenSpec donne le nombre et les noms des specs de référence,
//         des changements actifs et des changements archivés du dépôt ;
//   RI-14 interfaces sortantes : chaque adresse sortante configurée du serveur (propriété `argos.…` d'application.properties ou
//         d'un @ConfigProperty) est rattachée à une interface d'INTERFACES_SORTANTES, ou en est exclue avec son motif, et
//         chaque interface de cette table est nommée par arc42 §3.5 et par une ligne du tableau des frontières de D-12 ;
//   RI-15 plage « V1 à V<n> » de la ligne D-13 de l'inventaire des diagrammes : <n> est la dernière migration du dépôt ;
//   RI-16 skills cités par CLAUDE.md et la configuration de Claude : définis sous .claude/skills, déclarés dans le tableau
//         « Skills du poste » de .claude/README.md, ou fournis par un plugin d'enabledPlugins (`plugin:skill`).
// Les fonctions sont pures (texte en entrée, liste de messages en sortie) ; la lecture des fichiers est dans
// scripts/verifier-docs.mjs. Source de vérité : le fichier de l'ADR, les fichiers de migration, les identités du code.
// Un statut illisible, un numéro ou une identité listés deux fois sont des écarts, jamais un accord silencieux.
// Limites : une annotation @Scheduled sans identité littérale (identité calculée ou absente) n'est pas vue, et une
// annotation en commentaire est comptée. RI-14 ne lit que les propriétés dont le dernier segment porte le mot `url`, ou est
// `lien-base` : un hôte réglé par une liste (data.culture.gouv.fr), une adresse donnée par un utilisateur (veille web) ou
// propre au client desktop (GitHub Releases) reste à tenir à la main. Une propriété que `@ConfigProperty` nomme par une
// constante, ou qu'un @ConfigMapping porte, n'est vue que si application.properties la déclare. Les nœuds et les flux du
// diagramme D-12 ne sont pas lus : seul son tableau l'est, sans vérifier que le nom est à la ligne de sa frontière.
// RI-16 ne lit que « skill `nom` » et « skills `nom`, `nom` et `nom` » : un skill nommé autrement (`nom` seul, `/nom`) n'est
// pas vu, ni le champ `skills:` de l'en-tête d'un agent, ni ce qui suit « , et » ; tout nom entre accents graves joint à la
// liste compte comme un skill, et la présence d'un skill du poste ou d'un plugin n'est pas vérifiée. RI-15 ne contrôle pas
// les numéros que la ligne D-13 dit absents.

// Le statut est le premier mot du texte, en gras ou non dans l'index.
const STATUT = /^\*{0,2}(Proposé|Accepté|Remplacé|Déprécié|Rejeté)/;
const EMPLACEMENT_INDEX = "l'index des ADR";
// Identifiant d'un ADR : `ADR-NNNN` (ADR archivé) ou `{PRÉFIXE}-NNNN` (ADR actif, préfixe du domaine).
export const IDENTIFIANT_ADR = String.raw`(?:ADR|ARCH|BE|DATA|GEN|SEC)-\d{4}`;
const IDENTIFIANT_SEUL = new RegExp(`^${IDENTIFIANT_ADR}$`);
const EMPLACEMENT_SECTION = 'arc42 §9.1';

/** Identifiant d'un ADR d'après le nom de son fichier : `SEC-0055-x.md` donne `SEC-0055`, `0016-x.md` donne `ADR-0016`. */
export function identifiantDeFichierAdr(nom) {
  const correspondance = /^(?:([A-Z]+)-)?(\d{4})-/.exec(nom.split('/').pop());
  return correspondance ? `${correspondance[1] ?? 'ADR'}-${correspondance[2]}` : null;
}

// Statut au féminin des gabarits (« **Statut : acceptée (2026-12-19).** »), accordé avec « décision ».
const STATUTS_DE_DECISION = new Map([
  ['proposée', 'Proposé'], ['acceptée', 'Accepté'], ['remplacée', 'Remplacé'], ['dépréciée', 'Déprécié'], ['rejetée', 'Rejeté'],
]);

/**
 * Statut d'un fichier d'ADR, ou null : ligne `**Statut : acceptée (date).**` des gabarits, à défaut ligne
 * `- **Statut** : Accepté…` des ADR historiques.
 */
export function statutDeFichierAdr(texte) {
  const decision = /^\*\*Statut : (\p{L}+)/mu.exec(texte);
  if (decision) return STATUTS_DE_DECISION.get(decision[1]) ?? null;
  const ligne = /^- \*\*Statut\*\* : (.*)$/m.exec(texte);
  return ligne ? (STATUT.exec(ligne[1])?.[1] ?? null) : null;
}

/** Entrées [identifiant, statut] de l'index des ADR : lignes `- [ID — titre](fichier) — **Statut…**`. */
export function statutsDeIndex(texte) {
  const entrees = [];
  for (const ligne of texte.split('\n')) {
    const entree = new RegExp(String.raw`^- \[(${IDENTIFIANT_ADR})\b[^\]]*\]\([^)]*\) — (.*)$`).exec(ligne.trim());
    if (entree) entrees.push([entree[1], STATUT.exec(entree[2])?.[1] ?? null]);
  }
  return entrees;
}

/** Entrées [identifiant, statut] du tableau de arc42 §9.1 : lignes `| ID | titre | Statut … |`. */
export function statutsDeSection91(texte) {
  const entrees = [];
  for (const ligne of texte.split('\n')) {
    const colonnes = ligne.split('|').map((colonne) => colonne.trim());
    const identifiant = IDENTIFIANT_SEUL.test(colonnes[1] ?? '') ? colonnes[1] : null;
    if (identifiant) entrees.push([identifiant, STATUT.exec(colonnes[3] ?? '')?.[1] ?? null]);
  }
  return entrees;
}

/** Table identifiant vers statut d'un emplacement ; un identifiant répété ou un statut illisible est un écart. */
function tableDesStatuts(nom, entrees, ecarts) {
  const table = new Map();
  for (const [identifiant, statut] of entrees) {
    if (table.has(identifiant)) ecarts.push(`${identifiant} listé deux fois dans ${nom}`);
    if (statut === null) ecarts.push(`${identifiant} : statut illisible dans ${nom}`);
    table.set(identifiant, statut);
  }
  return table;
}

/**
 * RI-1 : écarts entre les emplacements du statut d'un ADR. `section` est omise pour les ADR historiques, qu'arc42 §9.1
 * ne liste pas. `fichiers`, `index` et `section` sont des listes
 * d'entrées [identifiant (« SEC-0055 », « ADR-0042 »), statut (premier mot, null si illisible)] ; le fichier de l'ADR fait foi.
 */
export function ecartsStatutsAdr({ fichiers, index, section }) {
  const ecarts = [];
  const tableFichiers = tableDesStatuts('les fichiers d\'ADR', fichiers, ecarts);
  const emplacements = [
    { libelle: EMPLACEMENT_INDEX, table: tableDesStatuts(EMPLACEMENT_INDEX, index, ecarts) },
    ...(section ? [{ libelle: EMPLACEMENT_SECTION, table: tableDesStatuts(EMPLACEMENT_SECTION, section, ecarts) }] : []),
  ];
  for (const [identifiant, statut] of tableFichiers) {
    for (const { libelle, table } of emplacements) {
      if (!table.has(identifiant)) ecarts.push(`${identifiant} absent de ${libelle}`);
      else if (table.get(identifiant) !== statut) {
        ecarts.push(`${identifiant} : statut « ${table.get(identifiant)} » dans ${libelle}, « ${statut} » dans son fichier`);
      }
    }
  }
  for (const { libelle, table } of emplacements) {
    for (const identifiant of table.keys()) {
      if (!tableFichiers.has(identifiant)) ecarts.push(`${identifiant} listé dans ${libelle} sans fichier d'ADR`);
    }
  }
  return ecarts;
}

const parOrdreAlphabetique = (gauche, droite) => gauche.localeCompare(droite);

/** Texte d'une section Markdown : de son titre (début de ligne) au titre suivant de même niveau ou supérieur. */
export function sectionDe(texte, titre, niveau) {
  const debut = `\n${texte}`.indexOf(`\n${titre}`);
  if (debut < 0) return '';
  const reste = texte.slice(debut + titre.length);
  const fin = new RegExp(String.raw`\n#{1,${niveau}} `).exec(reste);
  return fin ? reste.slice(0, fin.index) : reste;
}

/** Valeurs apparaissant plus d'une fois dans une liste, chacune une fois. */
function doublons(valeurs) {
  return [...new Set(valeurs.filter((valeur, rang) => valeurs.indexOf(valeur) !== rang))];
}

/** RI-2 : fichiers `V<n>__*.sql` sans ligne dans la section §8.7, lignes sans fichier ou répétées. */
export function ecartsMigrations(sectionPersistance, nomsDeFichiers) {
  const fichiers = nomsDeFichiers.map((nom) => /^V(\d+)__.+\.sql$/.exec(nom)).filter(Boolean).map((nom) => Number(nom[1]));
  const lignes = [...sectionPersistance.matchAll(/^\| V(\d+) \|/gm)].map((ligne) => Number(ligne[1]));
  return [
    ...fichiers.filter((version) => !lignes.includes(version)).map((version) => `migration V${version} sans ligne en §8.7`),
    ...lignes.filter((version) => !fichiers.includes(version)).map((version) => `ligne V${version} de §8.7 sans fichier de migration`),
    ...doublons(lignes).map((version) => `ligne V${version} répétée en §8.7`),
  ].sort(parOrdreAlphabetique);
}

/** RI-3 : identités `@Scheduled` sans ligne dans la section §8.5, lignes sans identité ou répétées, décompte annoncé faux. */
export function ecartsTachesPlanifiees(sectionResilience, identites) {
  const sectionDesTaches = sectionDe(sectionResilience, '### Tâches planifiées', 3);
  const lignes = [...sectionDesTaches.matchAll(/^\| `([a-z0-9-]+)` \|/gm)].map((ligne) => ligne[1]);
  const ecarts = [
    ...identites.filter((identite) => !lignes.includes(identite)).map((identite) => `tâche ${identite} sans ligne en §8.5`),
    ...lignes.filter((identite) => !identites.includes(identite)).map((identite) => `ligne ${identite} de §8.5 sans @Scheduled`),
    ...doublons(lignes).map((identite) => `ligne ${identite} répétée en §8.5`),
  ].sort(parOrdreAlphabetique);
  const annonce = /\((\d+) tâches\)/.exec(sectionDesTaches);
  if (!annonce) ecarts.push('décompte « (N tâches) » absent de l\'introduction de §8.5');
  else if (Number(annonce[1]) !== lignes.length) ecarts.push(`§8.5 annonce ${annonce[1]} tâches pour ${lignes.length} lignes`);
  return ecarts;
}

/** Identités littérales des annotations `@Scheduled(identity = "…")` d'un source Java. */
export function identitesPlanifiees(sourceJava) {
  return [...sourceJava.matchAll(/@Scheduled\s*\([^)]*?identity\s*=\s*"([^"]+)"/g)].map((ligne) => ligne[1]);
}

/** Version majeure de l'image PostgreSQL de compose.yaml (`image: postgres:18`), ou null. */
export function versionPostgresDeCompose(texteCompose) {
  const ligne = /^[ \t]*image:[ \t]*postgres:(\d+)\b/m.exec(texteCompose);
  return ligne ? ligne[1] : null;
}

/** RI-4 : tags `postgres:<n>` d'un texte dont `<n>` diffère de la version de compose.yaml (lignes à partir de 1). */
export function ecartsTagsPostgres(texte, versionCompose) {
  const ecarts = [];
  texte.split('\n').forEach((ligne, rang) => {
    for (const tag of ligne.matchAll(/(?<![\w-])postgres:(\d{1,2})(?!\d)/g)) {
      if (tag[1] !== versionCompose) {
        ecarts.push({ ligne: rang + 1, message: `tag postgres:${tag[1]} cité, compose.yaml porte postgres:${versionCompose}` });
      }
    }
  });
  return ecarts;
}

const LIGNE_CAPACITE = /^\| `([a-z0-9-]+)` \| `[A-Z]+` \|/;
const LIGNE_INVENTAIRE = /^\| (Specs de référence|Changements actifs|Changements archivés) \| (\d+) \| (.*)$/;

/** Lignes rangées par clé (`cle(ligne)` rend undefined pour une ligne sans objet) ; une clé vue deux fois est un écart. */
function lignesParCle(lignes, cle, nature, ecarts) {
  const table = new Map();
  for (const ligne of lignes) {
    const valeur = cle(ligne);
    if (valeur === undefined) continue;
    if (table.has(valeur)) ecarts.push(`${nature} « ${valeur} » listé deux fois dans le registre`);
    table.set(valeur, ligne);
  }
  return table;
}

/** Noms entre accents graves d'une cellule, hors parenthèses (qui portent des capacités ou des exigences). */
function nomsListes(cellule) {
  return [...cellule.replace(/\([^()]*\)/g, '').matchAll(/`([^`]+)`/g)].map((nom) => nom[1]);
}

/** RI-5 : les changements actifs figurent à la ligne de leur capacité, et seuls des changements actifs y sont « en cours ». */
function ecartsLignesCapacites(lignes, depot) {
  const ecarts = [];
  const capacites = lignesParCle(lignes, (ligne) => LIGNE_CAPACITE.exec(ligne)?.[1], 'capacité', ecarts);
  for (const { nom, capacites: touchees } of depot.actifs) {
    for (const capacite of touchees) {
      if (!capacites.has(capacite)) ecarts.push(`capacité ${capacite} sans ligne dans le registre (changement actif ${nom})`);
      else if (!capacites.get(capacite).includes(`\`${nom}\``)) {
        ecarts.push(`changement actif ${nom} absent de la ligne de la capacité ${capacite}`);
      }
    }
  }
  const actifs = new Set(depot.actifs.map((actif) => actif.nom));
  for (const [capacite, ligne] of capacites) {
    for (const perime of ligne.matchAll(/`([^`]+)` \(en cours/g)) {
      if (!actifs.has(perime[1])) {
        ecarts.push(`\`${perime[1]}\` cité « en cours » à la capacité ${capacite} sans être un changement actif`);
      }
    }
  }
  return ecarts;
}

/** RI-6 : nombre et noms du tableau d'inventaire OpenSpec contre ceux du dépôt, noms absents ou périmés compris. */
function ecartsTableauInventaire(lignes, depot) {
  const ecarts = [];
  const inventaire = lignesParCle(lignes, (ligne) => LIGNE_INVENTAIRE.exec(ligne)?.[1], 'ligne', ecarts);
  const attendus = [
    ['Specs de référence', depot.specs],
    ['Changements actifs', depot.actifs.map((actif) => actif.nom)],
    ['Changements archivés', depot.archives],
  ];
  for (const [libelle, noms] of attendus) {
    if (!inventaire.has(libelle)) {
      ecarts.push(`ligne « ${libelle} » absente du tableau d'inventaire OpenSpec`);
      continue;
    }
    const [, , nombre, detail] = LIGNE_INVENTAIRE.exec(inventaire.get(libelle));
    const cites = nomsListes(detail);
    if (Number(nombre) !== noms.length) ecarts.push(`« ${libelle} » annonce ${nombre} pour ${noms.length} dans le dépôt`);
    for (const nom of noms.filter((attendu) => !cites.includes(attendu))) ecarts.push(`« ${libelle} » ne cite pas \`${nom}\``);
    for (const nom of cites.filter((cite) => !noms.includes(cite))) ecarts.push(`« ${libelle} » cite \`${nom}\`, absent du dépôt`);
  }
  return ecarts;
}

/**
 * RI-5 et RI-6 : écarts du registre des spécifications contre le dépôt. `depot` donne les changements actifs avec les
 * capacités dont ils portent un delta de spec (`actifs: [{ nom, capacites }]`), les noms des changements archivés
 * (`archives`) et des specs de référence (`specs`).
 */
export function ecartsRegistre(texte, depot) {
  const lignes = texte.split('\n').map((ligne) => ligne.trimEnd());
  return [...ecartsLignesCapacites(lignes, depot), ...ecartsTableauInventaire(lignes, depot)];
}

/**
 * RI-14 : interface (`nom`, tel qu'arc42 §3.5 et D-12 l'écrivent) ou motif d'exclusion (`exclusion`) de chaque préfixe de
 * propriété d'adresse sortante du serveur. `homonyme` est une autre interface dont le nom contient celui-ci.
 */
export const INTERFACES_SORTANTES = new Map([
  ['argos.sources.osv', { nom: 'OSV' }],
  ['argos.sources.nvd', { nom: 'NVD' }],
  ['argos.sources.kev', { nom: 'KEV' }],
  ['argos.sources.epss', { nom: 'EPSS' }],
  ['argos.sources.certfr', { nom: 'CERT-FR' }],
  ['argos.radar.endoflife', { nom: 'endoflife.date' }],
  ['argos.reglementaire.jorf', { nom: 'JORF' }],
  ['argos.scm.github', { nom: 'GitHub', homonyme: 'GitHub Releases' }],
  ['argos.scm.gitlab', { nom: 'GitLab' }],
  ['argos.entites.tmdb', { nom: 'TMDB' }],
  ['argos.entites.musicbrainz', { nom: 'MusicBrainz' }],
  ['argos.emploi.francetravail', { nom: 'France Travail' }],
  ['argos.ia.ollama', { nom: 'Ollama' }],
  ['argos.ia.heimdall', { nom: 'HEIMDALL' }],
  ['argos.alerting.lien-base', { exclusion: "adresse de l'IHM écrite dans les liens des messages, aucun appel" }],
  ['argos.reglementaire.legifrance', { exclusion: 'base des liens vers les textes de Légifrance, aucun appel' }],
]);

const PROPRIETE_ADRESSE = String.raw`argos\.(?:[a-z0-9-]+\.)*(?:(?:[a-z0-9]+-)*url(?:-[a-z0-9]+)*|lien-base)`;

const sansDoublon = (valeurs) => [...new Set(valeurs)];

/** Propriétés d'adresse déclarées dans un fichier application.properties, sans leur profil (`%prod.`), chacune une fois. */
export function proprietesAdresse(texteProprietes) {
  const declaration = new RegExp(String.raw`^(?:%[\w,-]+\.)?(${PROPRIETE_ADRESSE})[ \t]*[=:]`, 'gm');
  return sansDoublon([...texteProprietes.matchAll(declaration)].map((trouve) => trouve[1]));
}

// Attributs écrits avant `name`, chaînes comprises : leur contenu (parenthèses, « name = ») n'est pas lu comme du code.
const ATTRIBUTS_PRECEDENTS = String.raw`(?:[^()"]|"(?:[^"\\]|\\.)*")*?`;

/** Propriétés d'adresse injectées par `@ConfigProperty(name = "…")` dans un source Java. */
export function proprietesAdresseInjectees(sourceJava) {
  const annotation = new RegExp(String.raw`@ConfigProperty\s*\(${ATTRIBUTS_PRECEDENTS}\bname\s*=\s*"(${PROPRIETE_ADRESSE})"`, 'g');
  return sansDoublon([...sourceJava.matchAll(annotation)].map((trouve) => trouve[1]));
}

/** Lignes `| B<n> … |` du tableau des frontières de D-12. */
export function lignesDesFrontieres(texte) {
  return texte.split('\n').filter((ligne) => /^\| B\d+ /.test(ligne)).join('\n');
}

/**
 * RI-14 : propriétés d'adresse sans entrée dans la table, puis interfaces de la table que ne nomme pas un des `documents`
 * (`{ libelle, texte }`).
 */
export function ecartsInterfacesSortantes(proprietes, documents, table = INTERFACES_SORTANTES) {
  const prefixes = [...table.keys()];
  const couverte = (propriete) => prefixes.some((prefixe) => propriete === prefixe || propriete.startsWith(`${prefixe}.`));
  const interfaces = [...table.values()].filter((entree) => entree.nom);
  const absentes = documents.flatMap(({ libelle, texte }) => {
    const contenu = texte.replace(/\s+/g, ' ');
    const nommee = ({ nom, homonyme }) => (homonyme ? contenu.replaceAll(homonyme, '') : contenu).includes(nom);
    return interfaces.filter((entree) => !nommee(entree)).map(({ nom }) => `interface sortante « ${nom} » absente de ${libelle}`);
  });
  return [
    ...proprietes.filter((propriete) => !couverte(propriete))
      .map((propriete) => `adresse sortante ${propriete} sans interface dans la table de scripts/inventaires-docs.mjs`),
    ...absentes,
  ];
}

/** RI-15 : borne haute de la plage de migrations de la ligne D-13 contre le plus grand numéro de `db/migration`. */
export function ecartsPlageMigrations(texteInventaire, nomsDeFichiers) {
  const ligne = texteInventaire.split('\n').find((candidate) => candidate.startsWith('| D-13 |')) ?? '';
  const plage = /\bV1 à V(\d+)\b/.exec(ligne);
  if (!plage) return ['plage « V1 à V<n> » absente de la ligne D-13'];
  const versions = nomsDeFichiers.map((nom) => /^V(\d+)__.+\.sql$/.exec(nom)).filter(Boolean).map((nom) => Number(nom[1]));
  if (versions.length === 0) return ['aucune migration lisible : plage de la ligne D-13 non contrôlée'];
  const derniere = Math.max(...versions);
  return Number(plage[1]) === derniere ? []
    : [`ligne D-13 : migrations « V1 à V${plage[1]} », la dernière du dépôt est V${derniere}`];
}

const NOM_SKILL = String.raw`\x60[a-z0-9-]+(?::[a-z0-9-]+)?\x60`;
const SKILLS_CITES = new RegExp(String.raw`\bskills?\s+(${NOM_SKILL}(?:(?:,\s+|\s+(?:et|ou)\s+)${NOM_SKILL})*)`, 'gi');

/** Skills du tableau « Skills du poste » de .claude/README.md : lignes `| \`nom\` | origine | … |` dont l'origine est écrite. */
export function skillsDuPoste(texteLisezmoi) {
  return [...sectionDe(texteLisezmoi, '### Skills du poste', 3).matchAll(/^\| `([a-z0-9-]+)` \|[ \t]*[^|\s]/gm)]
    .map((ligne) => ligne[1]);
}

/** Noms des plugins activés par .claude/settings.json (`nom@catalogue`). */
export function pluginsActives(texteReglages) {
  return Object.entries(JSON.parse(texteReglages).enabledPlugins ?? {}).filter(([, active]) => active === true)
    .map(([cle]) => cle.split('@')[0]);
}

function ecartDeSkill(cite, { locaux, declares, plugins }) {
  const [plugin, skill] = cite.split(':');
  if (skill !== undefined) return plugins.includes(plugin) ? null : `skill \`${cite}\` : plugin \`${plugin}\` absent de enabledPlugins`;
  return locaux.includes(cite) || declares.includes(cite) ? null
    : `skill \`${cite}\` ni défini sous .claude/skills ni déclaré dans .claude/README.md`;
}

/** RI-16 : skills cités que rien ne définit ; `connus` donne les skills du dépôt, ceux du poste et les plugins activés. */
export function ecartsSkillsCites(texte, connus) {
  return [...texte.matchAll(SKILLS_CITES)].flatMap((citation) => {
    const debut = citation.index + citation[0].length - citation[1].length;
    return [...citation[1].matchAll(/`([^`]+)`/g)].map((nom) => ({
      ligne: texte.slice(0, debut + nom.index).split('\n').length, message: ecartDeSkill(nom[1], connus),
    }));
  }).filter((ecart) => ecart.message !== null);
}
