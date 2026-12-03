// Tests du contrôle des versions recopiées (scripts/versions-docs.mjs) : textes construits, aucun accès au dépôt.
// Exécution : node --test scripts/*.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  ecartsTagsImages, ecartsVersionsComposants, ecartsVersionsNotice, imagesEmployees, versionsDuVerrou,
  versionsEmployees,
} from './versions-docs.mjs';

const POM = [
  '<quarkus.platform.version>3.40.1.2</quarkus.platform.version>',
  '<jsoup.version>1.24.1</jsoup.version>',
  '<maven-artifact.version>3.10.2</maven-artifact.version>',
  '<quarkus-mcp-server.version>2.1.0</quarkus-mcp-server.version>',
].join('\n');

const verrou = (paquets) => JSON.stringify({ packages: Object.fromEntries(
  Object.entries(paquets).map(([nom, version]) => [`node_modules/${nom}`, { version }]))});

const VERROUS = {
  'argos-desktop': versionsDuVerrou(verrou({ electron: '45.5.0' })),
  e2e: versionsDuVerrou(verrou({ '@playwright/test': '1.65.1', '@types/node': '22.20.7' })),
};

const COMPOSE = [
  '    image: postgres:18',
  '    image: quay.io/keycloak/keycloak:${ARGOS_KEYCLOAK_VERSION:-26.7.4}',
  '    image: "ollama/ollama:${ARGOS_OLLAMA_VERSION:-0.40.19}"',
  '    image: argos-keycloak:${ARGOS_KEYCLOAK_VERSION:-26.7.4}',
].join('\n');
const DOCKERFILE = [
  'FROM node:22-slim AS ui', 'FROM maven:3.10-eclipse-temurin-17 AS server', 'FROM eclipse-temurin:17-jre',
  'FROM quay.io/keycloak/keycloak:${VERSION_KEYCLOAK}',
].join('\n');

const VERSIONS = versionsEmployees({ pom: POM, verrous: VERROUS, compose: COMPOSE });
const IMAGES = imagesEmployees([COMPOSE, DOCKERFILE]);

const composants = (texte) => ecartsVersionsComposants(texte, VERSIONS).map((ecart) => `${ecart.ligne} ${ecart.message}`);
const tags = (texte) => ecartsTagsImages(texte, IMAGES).map((ecart) => `${ecart.ligne} ${ecart.message}`);

test('la version d’un paquet d’un verrou npm est celle de son installation directe', () => {
  const versionsLues = versionsDuVerrou(JSON.stringify({ packages: {
    '': { name: 'racine' },
    'node_modules/electron': { version: '45.5.0' },
    'node_modules/outil/node_modules/electron': { version: '44.0.0' },
  } }));
  assert.deepEqual([...versionsLues.get('electron')], ['45.5.0']);
});

test('un paquet présent seulement en dépendance imbriquée garde toutes ses versions', () => {
  const versionsLues = versionsDuVerrou(JSON.stringify({ packages: {
    'node_modules/outil/node_modules/fsevents': { version: '2.3.2' },
    'node_modules/autre/node_modules/fsevents': { version: '2.3.3' },
  } }));
  assert.deepEqual([...versionsLues.get('fsevents')], ['2.3.2', '2.3.3']);
});

test('une version recopiée à la suite du nom d’un composant est relevée sous chaque écriture', () => {
  const ecart = ['1 jsoup 1.22.1 citée, argos-server/pom.xml emploie 1.24.1'];
  for (const ligne of [
    'avec jsoup 1.22.1 pour les pages', 'avec **jsoup** 1.22.1', 'avec `jsoup` 1.22.1', 'jsoup v1.22.1',
    'jsoup (1.22.1)', 'jsoup : 1.22.1', '| jsoup | 1.22.1 | MIT |', '[jsoup](https://jsoup.org) 1.22.1',
    '`jsoup` (`1.22.1`)', 'jsoup version 1.22.1',
  ]) {
    assert.deepEqual(composants(ligne), ecart, ligne);
  }
});

test('chaque composant se compare à sa source : propriété du pom, verrou npm ou compose.yaml', () => {
  assert.deepEqual(composants([
    'org.apache.maven:maven-artifact (Maven Artifact 3.9.16, https://github.com/apache/maven)',
    'L’extension quarkus-mcp-server 2.0.4',
    'binaire Electron 45.3.2',
    'Playwright 1.61.1',
    'Ollama 0.40.17 ; Keycloak 26.0',
  ].join('\n')), [
    '1 Maven Artifact 3.9.16 citée, argos-server/pom.xml emploie 3.10.2',
    '2 quarkus-mcp-server 2.0.4 citée, argos-server/pom.xml emploie 2.1.0',
    '3 Electron 45.3.2 citée, argos-desktop/package-lock.json emploie 45.5.0',
    '4 Playwright 1.61.1 citée, e2e/package-lock.json emploie 1.65.1',
    '5 Keycloak 26.0 citée, compose.yaml emploie 26.7.4',
    '5 Ollama 0.40.17 citée, compose.yaml emploie 0.40.19',
  ]);
});

test('une version égale ou tronquée, une majeure seule et un nom composé ne sont pas relevés', () => {
  assert.deepEqual(composants([
    'jsoup 1.24.1, Quarkus 3.40 (Quarkus 4 exigera Java 21), Electron 45.x',
    'quarkus-mcp-server 2.1.0 ; electron-builder 26.18.0 ; Keycloak-js 1.0',
    'SBOM CycloneDX 1.6, voir keycloak.org',
  ].join('\n')), []);
});

test('un relevé daté garde la version observée à sa date', () => {
  assert.deepEqual(composants('Playwright 1.61.1, relevés du 2026-11-17'), []);
  assert.deepEqual(composants('Keycloak 26.0.0 se déclare prêt (relevé le 2026-11-24)'), []);
  assert.equal(composants('[DÉCISION — porteur du projet, 2026-11-19] Keycloak 26.0.0').length, 1);
});

test('les images employées sont lues des FROM et des clés image, défaut de variable résolu', () => {
  assert.deepEqual([...IMAGES.keys()].sort(),
    ['argos-keycloak', 'eclipse-temurin', 'maven', 'node', 'ollama/ollama', 'quay.io/keycloak/keycloak']);
  assert.deepEqual([...IMAGES.get('quay.io/keycloak/keycloak')], ['26.7.4']);
});

test('un tag d’image cité qui n’est pas employé est relevé, un préfixe de tag employé ne l’est pas', () => {
  assert.deepEqual(tags([
    '| `maven:3.9-eclipse-temurin-17` | construction |',
    'image ollama/ollama:0.40.17.',
    'quay.io/keycloak/keycloak:26.0',
  ].join('\n')), [
    '1 image maven:3.9-eclipse-temurin-17 citée, le dépôt emploie maven:3.10-eclipse-temurin-17',
    '2 image ollama/ollama:0.40.17 citée, le dépôt emploie ollama/ollama:0.40.19',
    '3 image quay.io/keycloak/keycloak:26.0 citée, le dépôt emploie quay.io/keycloak/keycloak:26.7.4',
  ]);
  assert.deepEqual(tags('`maven:3.10`, `node:22-slim`, pkg:maven/org.x/y@1.0, keycloak:8080, nodejs:18'), []);
});

test('une version recopiée dans un NOTICE suit le verrou de son dossier, sinon celui d’un autre', () => {
  const notice = [
    '  @playwright/test 1.61.1   Apache-2.0   https://github.com/microsoft/playwright',
    '  @types/node 22.20.7       MIT',
    '  electron 45.3.2           MIT          dépendance de développement',
    '  fsevents 2.3.2            MIT          dépendance facultative',
    'Texte libre 1.2.3',
  ].join('\n');
  assert.deepEqual(ecartsVersionsNotice(notice, VERROUS, 'e2e').map((ecart) => `${ecart.ligne} ${ecart.message}`), [
    '1 @playwright/test 1.61.1 recopiée, le verrou donne 1.65.1',
    '3 electron 45.3.2 recopiée, le verrou donne 45.5.0',
    '4 fsevents 2.3.2 recopiée, paquet absent des verrous',
  ]);
});

test('une adresse, un port et une mesure à la suite d’un nom de composant ne sont pas des versions', () => {
  assert.deepEqual(composants([
    'Keycloak (127.0.0.1:8180) ; Keycloak (127.0.0.1)',
    '| Ollama | 127.0.0.1:11434 |',
    'démarrage de Keycloak (12.5 s), Keycloak : 12.55 ms',
    '| Ollama | 4.5 Go | Playwright (97.5 %)',
  ].join('\n')), []);
});

test('une version suivie d’une ponctuation ou d’un mot commençant comme une unité reste relevée', () => {
  for (const ligne of ['jsoup 1.22.1.', 'jsoup 1.22.1 s’emploie', 'jsoup 1.22.1 sans réglage', 'jsoup 1.22.1: lecture']) {
    assert.equal(composants(ligne).length, 1, ligne);
  }
});

test('une police @fontsource d’un NOTICE relève de son propre test, qui la compare à package.json', () => {
  assert.deepEqual(ecartsVersionsNotice('  @fontsource/inter 5.3.0   OFL-1.1', VERROUS, 'argos-ui'), []);
});
