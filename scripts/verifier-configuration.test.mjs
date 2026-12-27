// Tests du contrôle de la configuration (scripts/verifier-configuration.mjs) : parité (EXP-07) et durcissement
// (EXP-12, EXP-16), version majeure de la base (EXP-27), variable en double dans le modèle (AUD-DOC-60),
// mots de passe de base obligatoires (EXP-06), espace temporaire et archives du service argos (EXP-18).
// Exécution : node --test scripts/*.test.mjs (aucune dépendance, aucun accès réseau).
import { test } from 'node:test';
import { copyFileSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import assert from 'node:assert/strict';
import {
  FICHIER_COMPOSE, FICHIER_COMPOSE_E2E, FICHIER_GUIDE, FICHIER_IMAGE_KEYCLOAK, FICHIER_MODELE, FICHIER_PROPRIETES,
  clesServices, ecartsDepot, ecartsDoublons, ecartsDurcissement, ecartsGuide, ecartsIsolementModeleIa, ecartsOptionsKeycloak,
  ecartsMotsDePasseBase, ecartsParite, ecartsSecrets, ecartsStockageArgos,
  ecartsVersionBase, ecartsVersionsCitees, optionsConstructionKeycloak, variablesGuide, versionMajeureBase,
  versionsImagesCompose,
  variablesInterpolees, variablesProduction, variablesService,
} from './verifier-configuration.mjs';

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..');

const PROPRIETES = [
  '# ${ARGOS_COMMENTEE} ignorée',
  '%prod.quarkus.datasource.jdbc.url=${ARGOS_DB_URL}',
  'quarkus.mailer.host=${ARGOS_SMTP_HOST:localhost}',
  '%dev.quarkus.datasource.password=${ARGOS_DEV_SEULEMENT}',
  '%test.argos.valeur=${ARGOS_TEST_SEULEMENT:1}',
].join('\n');

const COMPOSE = [
  'services:',
  '  postgres:',
  '    environment:',
  '      ARGOS_SMTP_HOST: autre-service',
  '      POSTGRES_PASSWORD: ${ARGOS_DB_ADMIN_PASSWORD:?obligatoire}',
  '    healthcheck:',
  '      test: ["CMD-SHELL", "pg_isready -U $${POSTGRES_USER}"]',
  '  argos:',
  '    environment:',
  '      # commentaire',
  '      ARGOS_DB_URL: jdbc:postgresql://postgres:5432/${ARGOS_DB_NAME:-argos}',
  '      ARGOS_SMTP_HOST: ${ARGOS_SMTP_HOST:-localhost}',
  '    mem_limit: ${ARGOS_MEM_LIMIT:-1g}',
].join('\n');

const MODELE = [
  'ARGOS_DB_NAME=argos',
  'ARGOS_DB_ADMIN_PASSWORD=',
  '# ARGOS_SMTP_HOST=relais.exemple.fr',
  'ARGOS_DB_URL=',
  'ARGOS_MEM_LIMIT=1g',
].join('\n');

test('seules les variables lues sans profil ou en %prod. sont des variables de production', () => {
  assert.deepEqual([...variablesProduction(PROPRIETES)].sort(), ['ARGOS_DB_URL', 'ARGOS_SMTP_HOST']);
});

test('le bloc environment du service argos est lu sans celui des autres services', () => {
  assert.deepEqual([...variablesService(COMPOSE, 'argos')].sort(), ['ARGOS_DB_URL', 'ARGOS_SMTP_HOST']);
});

test('les interpolations de Compose sont relevées, dollars échappés exclus', () => {
  assert.deepEqual([...variablesInterpolees(COMPOSE)].sort(),
    ['ARGOS_DB_ADMIN_PASSWORD', 'ARGOS_DB_NAME', 'ARGOS_MEM_LIMIT', 'ARGOS_SMTP_HOST']);
});

test('EXP-07-S3 : une configuration à parité ne produit aucun écart', () => {
  assert.deepEqual(ecartsParite({ proprietes: PROPRIETES, compose: COMPOSE, modele: MODELE }), []);
});

test('EXP-07-S2 : une variable lue mais non transmise est nommée avec le fichier où elle manque', () => {
  const proprietes = `${PROPRIETES}\nargos.scm.github.token=\${ARGOS_GITHUB_TOKEN:}`;
  assert.deepEqual(ecartsParite({ proprietes, compose: COMPOSE, modele: MODELE }), [
    'ARGOS_GITHUB_TOKEN : lue par argos-server/src/main/resources/application.properties, absente de .env.example',
    'ARGOS_GITHUB_TOKEN : lue par argos-server/src/main/resources/application.properties, absente du bloc '
      + 'environment du service argos de compose.yaml',
  ]);
});

test('une variable interpolée par Compose mais absente du modèle est nommée', () => {
  const compose = `${COMPOSE}\n  ollama:\n    mem_limit: \${ARGOS_OLLAMA_MEM_LIMIT:-3g}`;
  assert.deepEqual(ecartsParite({ proprietes: PROPRIETES, compose, modele: MODELE }),
    ['ARGOS_OLLAMA_MEM_LIMIT : interpolée par compose.yaml, absente de .env.example']);
});

test('COL-16-S3 : la clé NVD lue mais non transmise est nommée, comme toute variable de production', () => {
  const proprietes = `${PROPRIETES}\nargos.sources.nvd.api-key=\${ARGOS_NVD_API_KEY:}`;
  assert.deepEqual(ecartsParite({ proprietes, compose: COMPOSE, modele: `${MODELE}\nARGOS_NVD_API_KEY=` }), [
    'ARGOS_NVD_API_KEY : lue par argos-server/src/main/resources/application.properties, absente du bloc '
      + 'environment du service argos de compose.yaml',
  ]);
});

test('COL-16-S3 : une valeur renseignée pour la clé NVD dans le modèle est signalée, même commentée', () => {
  assert.deepEqual(ecartsSecrets(`${MODELE}\nARGOS_NVD_API_KEY=\n# ARGOS_NVD_API_KEY=`), []);
  for (const ligne of ['ARGOS_NVD_API_KEY=0000-factice', '# ARGOS_NVD_API_KEY=0000-factice']) {
    assert.deepEqual(ecartsSecrets(`${MODELE}\n${ligne}`),
      ['ARGOS_NVD_API_KEY : secret renseigné dans .env.example, qui le déclare sans valeur']);
  }
});

test('une variable déclarée une seule fois dans le modèle, active ou commentée, ne produit aucun écart', () => {
  assert.deepEqual(ecartsDoublons(MODELE), []);
  assert.deepEqual(ecartsDoublons(`${MODELE}\n# Voir ARGOS_DB_NAME et ARGOS_SMTP_HOST ci-dessus.\n`), []);
});

test('une variable déclarée deux fois dans le modèle est refusée avec ses numéros de ligne', () => {
  assert.deepEqual(ecartsDoublons(`${MODELE}\nARGOS_DB_NAME=autre`),
    ['ARGOS_DB_NAME : déclarée 2 fois dans .env.example (lignes 1, 6), une seule déclaration est admise']);
});

test('un doublon commenté est refusé comme un doublon actif, fins de ligne Windows comprises', () => {
  const modele = `${MODELE}\n# ARGOS_DB_NAME=autre\n#ARGOS_SMTP_HOST=\nARGOS_SMTP_HOST=`.replaceAll('\n', '\r\n');
  assert.deepEqual(ecartsDoublons(modele), [
    'ARGOS_DB_NAME : déclarée 2 fois dans .env.example (lignes 1, 6), une seule déclaration est admise',
    'ARGOS_SMTP_HOST : déclarée 3 fois dans .env.example (lignes 3, 7, 8), une seule déclaration est admise',
  ]);
});

const FRAGMENT = [
  'x-durcissement: &durcissement',
  '  read_only: true',
  '  cap_drop:',
  '    - ALL',
  '  security_opt:',
  '    - no-new-privileges:true',
].join('\n');

const COMPOSE_DURCI = [
  FRAGMENT,
  '',
  'services:',
  '  postgres:',
  '    <<: *durcissement',
  '    user: postgres',
  '    tmpfs:',
  '      - /tmp',
  '  ollama:',
  '    image: ollama/ollama:0.12.6',
  '    <<: *durcissement',
  '',
  'volumes:',
  '  argos-pgdata:',
].join('\n');

test('les clés de chaque service sont relevées sans les volumes de premier niveau', () => {
  assert.deepEqual([...clesServices(COMPOSE_DURCI).keys()], ['postgres', 'ollama']);
  assert.deepEqual(clesServices(COMPOSE_DURCI).get('postgres'), ['<<: *durcissement', 'user: postgres', 'tmpfs:']);
});

test('EXP-16-S1 : des services qui fusionnent le fragment complet ne produisent aucun écart', () => {
  assert.deepEqual(ecartsDurcissement(COMPOSE_DURCI), []);
});

test('EXP-16-S1 : une capacité réajoutée ou un service sans fusion est nommé', () => {
  const compose = COMPOSE_DURCI
    .replace('    user: postgres', '    user: postgres\n    cap_add:\n      - CHOWN')
    .replace('    image: ollama/ollama:0.12.6\n    <<: *durcissement', '    image: ollama/ollama:0.12.6');
  assert.deepEqual(ecartsDurcissement(compose), [
    'service ollama de compose.yaml : « <<: *durcissement » absent',
    'service postgres de compose.yaml : « cap_add » redéfini, le durcissement vient de x-durcissement',
  ]);
});

test('EXP-16-S1 : un fragment sans interdiction d\'élévation de privilèges est signalé', () => {
  const compose = COMPOSE_DURCI.replace('    - no-new-privileges:true\n', '');
  assert.deepEqual(ecartsDurcissement(compose), [
    'x-durcissement de compose.yaml : « security_opt: [no-new-privileges:true] » absent',
  ]);
});

test('EXP-16-S1 : read_only à false ou ALL hors de cap_drop ne passent pas le contrôle du fragment', () => {
  const compose = COMPOSE_DURCI
    .replace('  read_only: true', '  read_only: false')
    .replace('  cap_drop:\n    - ALL\n  security_opt:', '  cap_drop:\n    - NET_RAW\n  security_opt:\n    - ALL');
  assert.deepEqual(ecartsDurcissement(compose), [
    'x-durcissement de compose.yaml : « cap_drop: [ALL] » absent',
    'x-durcissement de compose.yaml : « read_only: true » absent',
  ]);
});

const COMPOSE_RESEAU_IA = [
  'services:',
  '  argos:',
  '    networks:',
  '      - default',
  '      - ia',
  '  ollama:',
  '    image: ollama/ollama:0.12.6',
  '    networks:',
  '      - ia',
  '  ollama-telechargement:',
  '    image: ollama/ollama:0.12.6',
  '    networks:',
  '      - telechargement',
  '',
  'networks:',
  '  ia:',
  '    internal: true',
  '  telechargement:',
  '    driver: bridge',
  '',
  'volumes:',
  '  donnees:',
].join('\n');

test('EXP-29-S2 : ollama seul sur un réseau interne ne produit aucun écart', () => {
  assert.deepEqual(ecartsIsolementModeleIa(COMPOSE_RESEAU_IA), []);
});

test('EXP-29-S2 : un réseau ia non interne ou ollama relié à un autre réseau est nommé', () => {
  const ouvert = COMPOSE_RESEAU_IA.replace('    internal: true', '    driver: bridge');
  assert.deepEqual(ecartsIsolementModeleIa(ouvert), ['réseau ia de compose.yaml : « internal: true » absent (EXP-29)']);
  const relie = COMPOSE_RESEAU_IA.replace('      - ia\n  ollama-telechargement:', '      - ia\n      - default\n  ollama-telechargement:');
  assert.deepEqual(ecartsIsolementModeleIa(relie), [
    'service ollama de compose.yaml : seul réseau attendu « ia », trouvé « ia, default » (EXP-29)',
  ]);
  const sans = COMPOSE_RESEAU_IA.replace('    networks:\n      - ia\n  ollama-telechargement:', '  ollama-telechargement:');
  assert.deepEqual(ecartsIsolementModeleIa(sans), [
    'service ollama de compose.yaml : seul réseau attendu « ia », trouvé «  » (EXP-29)',
  ]);
});

test('EXP-29-S5 : le téléchargement du modèle hors de son réseau, ou ce réseau interne, est nommé', () => {
  const partage = COMPOSE_RESEAU_IA.replace('      - telechargement', '      - default');
  assert.deepEqual(ecartsIsolementModeleIa(partage), [
    'service ollama-telechargement de compose.yaml : seul réseau attendu « telechargement », trouvé « default » (EXP-29)',
  ]);
  const interne = COMPOSE_RESEAU_IA.replace('    driver: bridge', '    internal: true');
  assert.deepEqual(ecartsIsolementModeleIa(interne), [
    'réseau telechargement de compose.yaml : « internal: true » interdit, le téléchargement du modèle doit pouvoir sortir (EXP-29)',
  ]);
  const sans = COMPOSE_RESEAU_IA.replace('    networks:\n      - telechargement\n', '');
  assert.deepEqual(ecartsIsolementModeleIa(sans), [
    'service ollama-telechargement de compose.yaml : seul réseau attendu « telechargement », trouvé «  » (EXP-29)',
  ]);
});

test('EXP-29-S5 : un autre service sur le réseau de téléchargement est nommé', () => {
  const partage = COMPOSE_RESEAU_IA.replace('      - default', '      - default' + '\n      - telechargement');
  assert.deepEqual(ecartsIsolementModeleIa(partage), [
    'réseau telechargement de compose.yaml : partagé avec le service argos, réservé à ollama-telechargement (EXP-29)',
  ]);
});

const DOCKERFILE_KEYCLOAK = [
  'ARG VERSION_KEYCLOAK',
  'FROM quay.io/keycloak/keycloak:${VERSION_KEYCLOAK} AS construction',
  'ENV KC_DB=postgres \\',
  '    KC_HEALTH_ENABLED=true',
  'RUN /opt/keycloak/bin/kc.sh build',
].join('\n');

const COMPOSE_KEYCLOAK = [
  'services:',
  '  keycloak:',
  '    environment:',
  '      KC_DB: postgres',
  '      KC_HEALTH_ENABLED: "true"',
  '      KC_HTTP_ENABLED: "true"',
].join('\n');

test('les options de construction KC_* sont lues sur une instruction ENV multiligne', () => {
  assert.deepEqual([...optionsConstructionKeycloak(DOCKERFILE_KEYCLOAK)],
    [['KC_DB', 'postgres'], ['KC_HEALTH_ENABLED', 'true']]);
});

test('EXP-16-S3 : options de construction et d\'exécution de Keycloak concordantes', () => {
  assert.deepEqual(ecartsOptionsKeycloak(DOCKERFILE_KEYCLOAK, COMPOSE_KEYCLOAK), []);
});

test('EXP-16-S3 : une option de construction absente ou divergente à l\'exécution est nommée', () => {
  const compose = COMPOSE_KEYCLOAK.replace('      KC_DB: postgres\n', '').replace('"true"', '"false"');
  assert.deepEqual(ecartsOptionsKeycloak(DOCKERFILE_KEYCLOAK, compose), [
    'KC_DB : postgres dans deploiement/keycloak/Dockerfile, absente dans le service keycloak de compose.yaml',
    'KC_HEALTH_ENABLED : true dans deploiement/keycloak/Dockerfile, false dans le service keycloak de compose.yaml',
  ]);
});

test('EXP-07, EXP-16 : application.properties, compose.yaml et .env.example du dépôt sont sans écart', () => {
  assert.deepEqual(ecartsDepot(), []);
});

test('le contrôle du dépôt relève une variable en double dans le modèle', () => {
  const depot = mkdtempSync(join(tmpdir(), 'argos-configuration-'));
  try {
    for (const fichier of [FICHIER_PROPRIETES, FICHIER_COMPOSE, FICHIER_COMPOSE_E2E, FICHIER_GUIDE, FICHIER_IMAGE_KEYCLOAK]) {
      mkdirSync(dirname(join(depot, fichier)), { recursive: true });
      copyFileSync(join(RACINE, fichier), join(depot, fichier));
    }
    writeFileSync(join(depot, FICHIER_MODELE), `${MODELE}\n# ARGOS_DB_NAME=autre`);
    assert.ok(ecartsDepot(depot).includes(
      'ARGOS_DB_NAME : déclarée 2 fois dans .env.example (lignes 1, 6), une seule déclaration est admise'));
  } finally {
    rmSync(depot, { recursive: true, force: true });
  }
});

const GUIDE = [
  '| `ARGOS_DB_URL` | adresse JDBC |',
  '| `ARGOS_SMTP_HOST` / `ARGOS_DB_NAME` | relais SMTP, nom de la base |',
  '| `ARGOS_DB_ADMIN_PASSWORD` | obligatoire |',
  'ARGOS_MEM_LIMIT=1g',
].join('\n');

test('le guide cite une variable seulement entre accents graves', () => {
  assert.deepEqual([...variablesGuide(GUIDE)].sort(),
    ['ARGOS_DB_ADMIN_PASSWORD', 'ARGOS_DB_NAME', 'ARGOS_DB_URL', 'ARGOS_SMTP_HOST']);
});

test('une variable de production absente du guide est nommée avec le guide', () => {
  assert.deepEqual(ecartsGuide({ proprietes: PROPRIETES, compose: COMPOSE, guide: GUIDE }), [
    'ARGOS_MEM_LIMIT : interpolée par compose.yaml, absente de docs/user/deploiement/synology-et-pc.md',
  ]);
});

test('un guide qui cite toutes les variables de production ne produit aucun écart', () => {
  const complet = `${GUIDE}\n| \`ARGOS_MEM_LIMIT\` | mémoire |`;
  assert.deepEqual(ecartsGuide({ proprietes: PROPRIETES, compose: COMPOSE, guide: complet }), []);
});

const COMPOSE_BASE = ['services:', '  postgres:', '    image: postgres:18', '  argos:', '    image: argos:latest']
  .join('\n');
const COMPOSE_E2E_BASE = ['name: argos-e2e', '', 'services:', '  postgres:', '    image: "postgres:18"'].join('\n');
const PROPRIETES_BASE = '%test.quarkus.datasource.devservices.image-name=postgres:18.1\r\n%test.argos.autre=1';

test('EXP-27 : version majeure lue dans une référence d\'image postgres', () => {
  assert.equal(versionMajeureBase('postgres:18'), '18');
  assert.equal(versionMajeureBase('postgres:18.1-alpine'), '18');
  assert.equal(versionMajeureBase('"postgres:19"'), '19');
  assert.equal(versionMajeureBase('postgres'), undefined);
  assert.equal(versionMajeureBase(undefined), undefined);
});

test('EXP-27-S5 : même version majeure pour le déploiement, l\'e2e et les tests', () => {
  const declarations = { compose: COMPOSE_BASE, composeE2e: COMPOSE_E2E_BASE, proprietes: PROPRIETES_BASE };
  assert.deepEqual(ecartsVersionBase(declarations), []);
});

test('EXP-27-S5 : une version divergente ou absente est nommée', () => {
  const ecarts = ecartsVersionBase({
    compose: COMPOSE_BASE,
    composeE2e: COMPOSE_E2E_BASE.replace('postgres:18', 'postgres:19'),
    proprietes: '%test.argos.autre=1',
  });
  assert.deepEqual(ecarts, [
    'argos-server/src/main/resources/application.properties (Dev Services) : aucune image postgres:<version> déclarée',
    'e2e/compose.yaml (service postgres) : PostgreSQL 19, alors que compose.yaml déploie 18',
  ]);
});

const COMPOSE_VERSIONS = [
  '    image: argos:${ARGOS_VERSION:-local}',
  '    image: argos-keycloak:${ARGOS_KEYCLOAK_VERSION:-26.7.4}',
  '    image: ollama/ollama:${ARGOS_OLLAMA_VERSION:-0.40.19}',
].join('\n');

test("les versions d'image réglables sont lues dans compose.yaml", () => {
  assert.deepEqual([...versionsImagesCompose(COMPOSE_VERSIONS)],
    [['ARGOS_KEYCLOAK_VERSION', '26.7.4'], ['ARGOS_OLLAMA_VERSION', '0.40.19']]);
});

test("une version d'image citée qui diffère de compose.yaml est nommée avec son fichier et sa ligne", () => {
  const guide = [
    '| `ARGOS_OLLAMA_VERSION` / `ARGOS_OLLAMA_KEEP_ALIVE` | `0.40.17` / `10m` | version |',
    '| `ollama/ollama:${ARGOS_OLLAMA_VERSION:-0.40.17}` | modèle |',
    '| `ARGOS_KEYCLOAK_VERSION` | `26.0.0` | version |',
    '# ARGOS_OLLAMA_VERSION=0.12.6',
  ].join('\n');
  assert.deepEqual(ecartsVersionsCitees(guide, versionsImagesCompose(COMPOSE_VERSIONS), 'guide.md'), [
    'guide.md:1 : ARGOS_OLLAMA_VERSION 0.40.17 citée, compose.yaml emploie 0.40.19',
    'guide.md:2 : ARGOS_OLLAMA_VERSION 0.40.17 citée, compose.yaml emploie 0.40.19',
    'guide.md:3 : ARGOS_KEYCLOAK_VERSION 26.0.0 citée, compose.yaml emploie 26.7.4',
    'guide.md:4 : ARGOS_OLLAMA_VERSION 0.12.6 citée, compose.yaml emploie 0.40.19',
  ]);
});

test('une version égale, un renvoi à compose.yaml et une autre variable ne produisent aucun écart', () => {
  const guide = [
    '| `ARGOS_OLLAMA_VERSION` / `ARGOS_OLLAMA_KEEP_ALIVE` | valeur de `compose.yaml` / `10m` | version |',
    '| `ollama/ollama:${ARGOS_OLLAMA_VERSION}` | modèle |',
    '# ARGOS_KEYCLOAK_VERSION=26.7.4',
    '| `ARGOS_MEM_LIMIT` | `1g` | mémoire |',
  ].join('\n');
  assert.deepEqual(ecartsVersionsCitees(guide, versionsImagesCompose(COMPOSE_VERSIONS), 'guide.md'), []);
});

test("une version d'image citée après sa variable avec « : », des guillemets ou des parenthèses est relevée", () => {
  const versions = versionsImagesCompose(COMPOSE_VERSIONS);
  for (const ligne of [
    '      ARGOS_OLLAMA_VERSION: 0.40.17',
    'ARGOS_OLLAMA_VERSION="0.40.17"',
    "export ARGOS_OLLAMA_VERSION='0.40.17'",
    '`ARGOS_OLLAMA_VERSION` (`0.40.17`)',
    '`ARGOS_OLLAMA_VERSION` (défaut : `0.40.17`)',
    '`ARGOS_OLLAMA_VERSION`, par défaut `0.40.17`,',
    '`ARGOS_OLLAMA_VERSION` vaut `0.40.17`',
  ]) {
    assert.deepEqual(ecartsVersionsCitees(ligne, versions, 'guide.md'),
      ['guide.md:1 : ARGOS_OLLAMA_VERSION 0.40.17 citée, compose.yaml emploie 0.40.19'], ligne);
  }
});

const COMPOSE_MOTS_DE_PASSE = [
  'services:',
  '  postgres:',
  '    environment:',
  '      POSTGRES_PASSWORD: ${ARGOS_DB_ADMIN_PASSWORD:?ARGOS_DB_ADMIN_PASSWORD obligatoire}',
  '      ARGOS_DB_OWNER_PASSWORD: &proprietaire-mdp ${ARGOS_DB_OWNER_PASSWORD:?ARGOS_DB_OWNER_PASSWORD obligatoire}',
  '      ARGOS_DB_PASSWORD: ${ARGOS_DB_PASSWORD:?ARGOS_DB_PASSWORD obligatoire}',
  '      ARGOS_KEYCLOAK_DB_PASSWORD: ${ARGOS_KEYCLOAK_DB_PASSWORD:?ARGOS_KEYCLOAK_DB_PASSWORD obligatoire}',
].join('\n');

test('EXP-06 : quatre mots de passe de base obligatoires et nommés ne produisent aucun écart', () => {
  assert.deepEqual(ecartsMotsDePasseBase(COMPOSE_MOTS_DE_PASSE), []);
});

test('EXP-06 : un mot de passe de base facultatif, vide admis, sans nom dans son message ou absent est refusé', () => {
  const obligatoire = '${ARGOS_DB_PASSWORD:?ARGOS_DB_PASSWORD obligatoire}';
  for (const interpolation of [
    '${ARGOS_DB_PASSWORD:-argos}', '${ARGOS_DB_PASSWORD}', '${ARGOS_DB_PASSWORD?ARGOS_DB_PASSWORD obligatoire}',
    '${ARGOS_DB_PASSWORD:?mot de passe obligatoire}', 'argos', `${obligatoire}\n      AUTRE: \${ARGOS_DB_PASSWORD:-argos}`,
  ]) {
    assert.deepEqual(ecartsMotsDePasseBase(COMPOSE_MOTS_DE_PASSE.replace(obligatoire, () => interpolation)), [
      'compose.yaml : mot de passe de base ARGOS_DB_PASSWORD attendu sous la seule forme '
        + '« ${ARGOS_DB_PASSWORD:?message} », le message nommant la variable (EXP-06)',
    ], interpolation);
  }
});

const COMPOSE_STOCKAGE = [
  'services:',
  '  argos:',
  '    tmpfs:',
  '      - /tmp:size=128m',
  '    volumes:',
  '      - argos-sync:/var/lib/argos/osv',
  '  keycloak:',
  '    tmpfs:',
  '      - /tmp',
  'volumes:',
  '  argos-sync:',
].join('\n');
const ECART_TMPFS = 'service argos de compose.yaml : tmpfs « /tmp » de taille « size=128m » attendu (EXP-18)';
const ECART_ARCHIVES = 'service argos de compose.yaml : volume nommé attendu sur /var/lib/argos/osv (EXP-18)';

test('EXP-18-S1 : /tmp borné à 128 Mio et archives sur un volume nommé ne produisent aucun écart', () => {
  assert.deepEqual(ecartsStockageArgos(COMPOSE_STOCKAGE), []);
  assert.deepEqual(ecartsStockageArgos(COMPOSE_STOCKAGE.replace('size=128m', 'mode=1777,size=128m')), []);
});

test('EXP-18-S1 : un /tmp sans taille, d\'une autre taille ou absent est refusé', () => {
  for (const montage of ['/tmp', '/tmp:size=1280m', '/tmp:size=1g', '/run:size=128m']) {
    assert.deepEqual(ecartsStockageArgos(COMPOSE_STOCKAGE.replace('/tmp:size=128m', montage)), [ECART_TMPFS], montage);
  }
});

test('EXP-18-S1 : des archives sans volume, sur un dossier du poste ou un volume non déclaré sont refusées', () => {
  for (const montage of ['argos-sync:/var/lib/argos/autre', './osv:/var/lib/argos/osv', 'inconnu:/var/lib/argos/osv']) {
    assert.deepEqual(ecartsStockageArgos(COMPOSE_STOCKAGE.replace('argos-sync:/var/lib/argos/osv', montage)),
      [ECART_ARCHIVES], montage);
  }
});
