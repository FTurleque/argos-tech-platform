#!/usr/bin/env node
// Contrôle de parité de la configuration de déploiement (EXP-07, changement completer-configuration-conteneurs) :
//   - toute variable ${ARGOS_*} lue par argos-server/src/main/resources/application.properties en production
//     (lignes sans profil ou en %prod.) est transmise par le bloc environment du service argos de compose.yaml
//     et figure dans .env.example ;
//   - toute variable interpolée par compose.yaml (${NOM}, ${NOM:-défaut}, ${NOM:?message}) figure dans .env.example.
// Une variable figure dans .env.example si une ligne « NOM=… » ou « # NOM=… » la déclare (réglage facultatif commenté).
// Secrets déclarés sans valeur : .env.example ne renseigne aucune valeur pour les variables de SECRETS_SANS_VALEUR.
// Déclaration unique (AUD-DOC-60) : .env.example ne déclare chaque variable qu'une fois, commentée ou non ; Compose ne
// retient que la dernière définition d'un .env, une valeur écrite dans la première serait sans effet.
// Mots de passe de base (EXP-06) : compose.yaml n'interpole chacun que sous la forme ${NOM:?message}, message qui le nomme.
// Stockage du service argos (EXP-18-S1) : /tmp en tmpfs de 128 Mio, archives de synchronisation sur un volume nommé.
// Couverture du guide de déploiement (critère de sortie du sprint 12, AUD-DOC-03) :
//   - toute variable ARGOS_* lue par le serveur en production ou interpolée par compose.yaml est citée entre accents
//     graves (`ARGOS_…`) dans docs/user/deploiement/synology-et-pc.md.
// Contrôle du durcissement (EXP-12, EXP-16, changement durcir-conteneurs-de-service) :
//   - le fragment x-durcissement de compose.yaml déclare read_only: true, cap_drop: ALL et no-new-privileges:true ;
//   - chaque service le fusionne (« <<: *durcissement ») et ne déclare ni cap_add, ni read_only, ni cap_drop, ni
//     security_opt qui le contrediraient ;
//   - chaque option de construction KC_* du Dockerfile de l'image Keycloak a la même valeur dans le bloc environment
//     du service keycloak (« start --optimized » refuse ou signale une option d'exécution qui la contredit).
// Isolement du modèle d'IA local (EXP-29, changement durcir-ia-invitations-et-liens-desktop) :
//   - le réseau ia de compose.yaml est « internal: true » et ollama n'est relié qu'à lui ;
//   - ollama-telechargement n'est relié qu'au réseau telechargement, non interne, que nul autre service n'utilise.
// Version majeure de la base (EXP-27, changement encadrer-montee-majeure-postgres) :
//   - l'image postgres du service postgres de compose.yaml, celle de e2e/compose.yaml et celle des Dev Services de test
//     (quarkus.datasource.devservices.image-name) déclarent la même version majeure.
// Versions d'image citées (AUD-DOC-26) :
//   - une version d'ARGOS_…_VERSION citée par le guide de déploiement ou .env.example (interpolation, affectation,
//     « NOM: valeur », ligne de tableau, « `NOM` (`valeur`) » ou « `NOM` vaut `valeur` ») est la valeur par défaut de
//     compose.yaml. Les versions citées sous le nom d'un composant ou d'une image sont contrôlées par verifier-docs.
// Usage : node scripts/verifier-configuration.mjs
// Code de sortie : 0 sans écart, sans sortie ; 1 sinon, une ligne par écart sur la sortie d'erreur, nommant la variable
// et le fichier où elle manque (guide compris), le service et la clé de durcissement en cause, ou l'option de Keycloak divergente.

import { readFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..');

export const FICHIER_PROPRIETES = 'argos-server/src/main/resources/application.properties';
export const FICHIER_COMPOSE = 'compose.yaml';
export const FICHIER_MODELE = '.env.example';
export const SERVICE_APPLICATIF = 'argos';
export const FICHIER_GUIDE = 'docs/user/deploiement/synology-et-pc.md';

/** Secrets de déploiement que le modèle versionné déclare sans aucune valeur. */
export const SECRETS_SANS_VALEUR = ['ARGOS_NVD_API_KEY', 'ARGOS_IA_HEIMDALL_JETON'];

/** Mots de passe de base sans lesquels Compose refuse de démarrer (EXP-06). */
const MOTS_DE_PASSE_BASE = [
  'ARGOS_DB_ADMIN_PASSWORD', 'ARGOS_DB_OWNER_PASSWORD', 'ARGOS_DB_PASSWORD', 'ARGOS_KEYCLOAK_DB_PASSWORD',
];
/** Espace temporaire borné du service argos et dossier de ses archives de synchronisation (EXP-18). */
const TMPFS_ARGOS = '/tmp';
const TAILLE_TMPFS_ARGOS = 'size=128m';
const DOSSIER_ARCHIVES = '/var/lib/argos/osv';

const VARIABLE_ARGOS = /\$\{(ARGOS_[A-Z0-9_]+)/g;
// « $${NOM} » est un dollar échappé (variable lue par le conteneur, pas par Compose) : il est ignoré.
const INTERPOLATION_COMPOSE = /(?<!\$)\$\{([A-Za-z_]\w*)/g;
const PROFIL_HORS_PRODUCTION = /^%(?!prod\.)[^.]+\./;
const DECLARATION_MODELE = /^#?\s*([A-Za-z_]\w*)=/;
const CITATION_GUIDE = /`(ARGOS_[A-Z0-9_]+)`/g;
const INDENTATION_SERVICE = 2;
const INDENTATION_CLE_SERVICE = 4;
const INDENTATION_VARIABLE = 6;
export const FRAGMENT_DURCISSEMENT = 'x-durcissement';
const FUSION_DURCISSEMENT = '<<: *durcissement';
const DURCISSEMENT_ATTENDU = [
  { cle: 'read_only', valeur: 'true', libelle: 'read_only: true' },
  { cle: 'cap_drop', element: 'ALL', libelle: 'cap_drop: [ALL]' },
  { cle: 'security_opt', element: 'no-new-privileges:true', libelle: 'security_opt: [no-new-privileges:true]' },
];
export const FICHIER_IMAGE_KEYCLOAK = 'deploiement/keycloak/Dockerfile';
export const SERVICE_KEYCLOAK = 'keycloak';
// Options de construction de Keycloak figées par « kc.sh build » : ENV KC_*=valeur, sur une ou plusieurs lignes.
const OPTION_CONSTRUCTION_KEYCLOAK = /\b(KC_[A-Z0-9_]+)=(\S+)/g;
export const FICHIER_COMPOSE_E2E = 'e2e/compose.yaml';
export const SERVICE_BASE = 'postgres';
const IMAGE_BASE = /^postgres:(\S+)$/;
const IMAGE_BASE_DEV_SERVICES = /^%test\.quarkus\.datasource\.devservices\.image-name=(\S+)\r?$/m;
const VARIABLE_DE_VERSION = '(ARGOS_(?:[A-Z0-9]+_)+VERSION)';
const DEFAUT_VERSION_COMPOSE = new RegExp(String.raw`\$\{${VARIABLE_DE_VERSION}:-(\d[^}\s]*)\}`, 'g');
// « ARGOS_X_VERSION:-1.2.3 » (interpolation), « =1.2.3 » (modèle de .env) ou « : 1.2.3 » (YAML), guillemets admis.
const VERSION_CITEE = new RegExp(String.raw`${VARIABLE_DE_VERSION}(?::-|=|:[ \t]+)["']?(\d[\w.-]*)`, 'g');
// « `ARGOS_X_VERSION` (`1.2.3`) », « (défaut : `1.2.3`) », « , par défaut `1.2.3` » ou « vaut `1.2.3` ».
const ENTRE_VARIABLE_ET_VALEUR = String.raw`,?\s*(?:\(\s*)?(?:(?:vaut|(?:par )?défaut)(?:\s*:)?\s*)?`;
const VERSION_ENONCEE = new RegExp(
  String.raw`\x60${VARIABLE_DE_VERSION}\x60${ENTRE_VARIABLE_ET_VALEUR}\x60(\d[\w.-]*)\x60`, 'g');
const CLES_INTERDITES_DANS_SERVICE = new Set(['cap_add', 'read_only', 'cap_drop', 'security_opt']);

function lignesUtiles(texte) {
  return texte.split(/\r?\n/).filter((ligne) => ligne.trim() !== '' && !ligne.trim().startsWith('#'));
}

function indentation(ligne) {
  return ligne.length - ligne.trimStart().length;
}

/** Variables ${ARGOS_*} lues par application.properties sans profil ou en profil %prod. */
export function variablesProduction(proprietes) {
  const variables = new Set();
  for (const ligne of lignesUtiles(proprietes)) {
    if (PROFIL_HORS_PRODUCTION.test(ligne.trim())) continue;
    for (const correspondance of ligne.matchAll(VARIABLE_ARGOS)) variables.add(correspondance[1]);
  }
  return variables;
}

/** Clés du bloc environment d'un service de compose.yaml (forme « CLE: valeur »). */
export function variablesService(compose, service) {
  return new Set(environnementService(compose, service).keys());
}

/** Bloc environment d'un service de compose.yaml : valeur de chaque clé, guillemets retirés. */
export function environnementService(compose, service) {
  const variables = new Map();
  let dansService = false;
  let dansEnvironnement = false;
  for (const ligne of lignesUtiles(compose)) {
    const decalage = indentation(ligne);
    const contenu = ligne.trim();
    if (decalage <= INDENTATION_SERVICE) {
      dansService = decalage === INDENTATION_SERVICE && contenu === `${service}:`;
      dansEnvironnement = false;
      continue;
    }
    if (!dansService) continue;
    if (decalage === INDENTATION_CLE_SERVICE) {
      dansEnvironnement = contenu === 'environment:';
      continue;
    }
    if (!dansEnvironnement || decalage !== INDENTATION_VARIABLE) continue;
    for (const { nom, valeur } of clesEtValeurs(contenu)) variables.set(nom, valeur);
  }
  return variables;
}

/**
 * Ligne « cle: valeur » découpée sans expression à retour arrière : une paire { nom, valeur } (valeur sans guillemets),
 * ou aucune si la ligne n'est pas de cette forme.
 */
function clesEtValeurs(contenu) {
  const cle = /^[A-Za-z_]\w*:/.exec(contenu);
  if (!cle) return [];
  return [{ nom: cle[0].slice(0, -1), valeur: sansGuillemets(contenu.slice(cle[0].length)) }];
}

function sansGuillemets(valeur) {
  return valeur.trim().replace(/^(["'])(.*)\1$/, '$2');
}

/** Variables interpolées par compose.yaml. */
export function variablesInterpolees(compose) {
  const variables = new Set();
  for (const ligne of lignesUtiles(compose)) {
    for (const correspondance of ligne.matchAll(INTERPOLATION_COMPOSE)) variables.add(correspondance[1]);
  }
  return variables;
}

/** Numéros des lignes qui déclarent chaque variable de .env.example, réglages commentés compris. */
function declarationsModele(modele) {
  const declarations = new Map();
  for (const [rang, ligne] of modele.split(/\r?\n/).entries()) {
    const nom = DECLARATION_MODELE.exec(ligne.trim())?.[1];
    if (nom) declarations.set(nom, [...(declarations.get(nom) ?? []), rang + 1]);
  }
  return declarations;
}

/** Variables déclarées par .env.example, réglages commentés compris. */
export function variablesModele(modele) {
  return new Set(declarationsModele(modele).keys());
}

/** Écarts d'unicité : une phrase par variable que .env.example déclare plusieurs fois, même en commentaire. */
export function ecartsDoublons(modele) {
  return [...declarationsModele(modele)].filter(([, lignes]) => lignes.length > 1)
    .map(([nom, lignes]) => `${nom} : déclarée ${lignes.length} fois dans ${FICHIER_MODELE} (lignes ${lignes.join(', ')}), `
      + 'une seule déclaration est admise');
}

/** Écarts des secrets : une phrase par variable de {@link SECRETS_SANS_VALEUR} renseignée, même en commentaire. */
export function ecartsSecrets(modele) {
  const renseignees = new Set();
  for (const ligne of modele.split(/\r?\n/)) {
    const [declaration, nom] = DECLARATION_MODELE.exec(ligne.trim()) ?? [];
    if (nom && SECRETS_SANS_VALEUR.includes(nom) && ligne.trim().slice(declaration.length).trim() !== '') {
      renseignees.add(`${nom} : secret renseigné dans ${FICHIER_MODELE}, qui le déclare sans valeur`);
    }
  }
  return [...renseignees];
}

/** Lignes utiles d'un bloc de premier niveau de compose.yaml (« nom: » en colonne 0), sans sa ligne de titre. */
function blocPremierNiveau(compose, nom) {
  const bloc = [];
  let dansBloc = false;
  for (const ligne of lignesUtiles(compose)) {
    if (indentation(ligne) === 0) {
      dansBloc = ligne.trim().startsWith(`${nom}:`);
      continue;
    }
    if (dansBloc) bloc.push(ligne);
  }
  return bloc;
}

/** Clés de premier niveau (indentation 4) de chaque service de compose.yaml, par nom de service. */
export function clesServices(compose) {
  const services = new Map();
  let courant = null;
  for (const ligne of blocPremierNiveau(compose, 'services')) {
    const decalage = indentation(ligne);
    const contenu = ligne.trim();
    if (decalage === INDENTATION_SERVICE) {
      courant = contenu.replace(/:$/, '');
      services.set(courant, []);
    } else if (decalage === INDENTATION_CLE_SERVICE && courant !== null) {
      services.get(courant).push(contenu);
    }
  }
  return services;
}

/**
 * Clés d'un fragment de premier niveau : valeur scalaire (« cle: valeur ») et éléments de liste (« - element »)
 * placés sous chaque clé.
 */
export function structureFragment(compose, nom) {
  const cles = new Map();
  let courante = null;
  for (const ligne of blocPremierNiveau(compose, nom)) {
    const contenu = ligne.trim();
    if (contenu.startsWith('-') && courante !== null) {
      cles.get(courante).elements.push(sansGuillemets(contenu.slice(1)));
      continue;
    }
    if (indentation(ligne) !== INDENTATION_SERVICE) continue;
    for (const { nom, valeur } of clesEtValeurs(contenu)) {
      courante = nom;
      cles.set(courante, { valeur, elements: [] });
    }
  }
  return cles;
}

/** Éléments de la liste `cle` (« - element ») d'un service de compose.yaml. */
function elementsService(compose, service, cle) {
  const elements = [];
  let dansService = false;
  let dansListe = false;
  for (const ligne of blocPremierNiveau(compose, 'services')) {
    const decalage = indentation(ligne);
    const contenu = ligne.trim();
    if (decalage === INDENTATION_SERVICE) {
      dansService = contenu === `${service}:`;
      dansListe = false;
    } else if (!dansService) {
      continue;
    } else if (decalage === INDENTATION_CLE_SERVICE) {
      dansListe = contenu === `${cle}:`;
    } else if (dansListe && contenu.startsWith('- ')) {
      elements.push(sansGuillemets(contenu.slice(2)));
    }
  }
  return elements;
}

/** Réseaux déclarés (liste « networks: ») par un service de compose.yaml. */
export function reseauxService(compose, service) {
  return elementsService(compose, service, 'networks');
}

/** Écarts des mots de passe de base (EXP-06) : absent, ou interpolé au moins une fois sans refus qui le nomme. */
export function ecartsMotsDePasseBase(compose) {
  const utile = lignesUtiles(compose).join('\n');
  return MOTS_DE_PASSE_BASE.filter((nom) => {
    const interpolations = utile.match(new RegExp(String.raw`(?<!\$)\$\{${nom}\b[^}]*\}?`, 'g')) ?? [];
    const obligatoire = new RegExp(String.raw`^\$\{${nom}:\?[^}]*\b${nom}\b[^}]*\}$`);
    return interpolations.length === 0 || !interpolations.every((interpolation) => obligatoire.test(interpolation));
  }).map((nom) => `${FICHIER_COMPOSE} : mot de passe de base ${nom} attendu sous la seule forme `
    + `« \${${nom}:?message} », le message nommant la variable (EXP-06)`);
}

/** Écarts du stockage du service argos (EXP-18-S1) : /tmp sans la taille bornée, archives hors d'un volume nommé. */
export function ecartsStockageArgos(compose) {
  const ecarts = [];
  const borne = elementsService(compose, SERVICE_APPLICATIF, 'tmpfs').some((montage) => {
    const [chemin, options = ''] = montage.split(':');
    return chemin === TMPFS_ARGOS && options.split(',').includes(TAILLE_TMPFS_ARGOS);
  });
  if (!borne) {
    ecarts.push(`service ${SERVICE_APPLICATIF} de ${FICHIER_COMPOSE} : tmpfs « ${TMPFS_ARGOS} » de taille `
      + `« ${TAILLE_TMPFS_ARGOS} » attendu (EXP-18)`);
  }
  const volumesNommes = new Set(blocPremierNiveau(compose, 'volumes').map((ligne) => ligne.trim()));
  const persistant = elementsService(compose, SERVICE_APPLICATIF, 'volumes').some((montage) => {
    const [source, cible] = montage.split(':');
    return cible === DOSSIER_ARCHIVES && volumesNommes.has(`${source}:`);
  });
  if (!persistant) {
    ecarts.push(`service ${SERVICE_APPLICATIF} de ${FICHIER_COMPOSE} : volume nommé attendu sur ${DOSSIER_ARCHIVES} (EXP-18)`);
  }
  return ecarts;
}

/** Vrai si le réseau de premier niveau `nom` de compose.yaml déclare « internal: true ». */
export function reseauInterne(compose, nom) {
  let dansReseau = false;
  for (const ligne of blocPremierNiveau(compose, 'networks')) {
    if (indentation(ligne) === INDENTATION_SERVICE) {
      dansReseau = ligne.trim() === `${nom}:`;
    } else if (dansReseau && ligne.trim() === 'internal: true') {
      return true;
    }
  }
  return false;
}

/** Réseau du modèle d'IA local (EXP-29) : interne, et seul réseau d'ollama. */
export const RESEAU_MODELE_IA = 'ia';

/** Réseau du téléchargement du modèle (EXP-29-S5) : non interne, réservé à ollama-telechargement. */
export const RESEAU_TELECHARGEMENT_MODELE = 'telechargement';
const SERVICE_TELECHARGEMENT_MODELE = 'ollama-telechargement';

/** Écarts du seul réseau d'un service : la liste de ses réseaux doit être exactement `attendu`. */
function ecartsReseauUnique(compose, service, attendu) {
  const reseaux = reseauxService(compose, service);
  if (reseaux.length === 1 && reseaux[0] === attendu) return [];
  return [`service ${service} de compose.yaml : seul réseau attendu « ${attendu} », trouvé « ${reseaux.join(', ')} » (EXP-29)`];
}

/** Écarts du réseau de téléchargement (EXP-29-S5) : interne, ou partagé avec un autre service. */
function ecartsReseauTelechargement(compose) {
  const ecarts = [];
  if (reseauInterne(compose, RESEAU_TELECHARGEMENT_MODELE)) {
    ecarts.push(`réseau ${RESEAU_TELECHARGEMENT_MODELE} de compose.yaml : « internal: true » interdit, `
      + 'le téléchargement du modèle doit pouvoir sortir (EXP-29)');
  }
  for (const service of clesServices(compose).keys()) {
    if (service !== SERVICE_TELECHARGEMENT_MODELE
      && reseauxService(compose, service).includes(RESEAU_TELECHARGEMENT_MODELE)) {
      ecarts.push(`réseau ${RESEAU_TELECHARGEMENT_MODELE} de compose.yaml : partagé avec le service ${service}, `
        + `réservé à ${SERVICE_TELECHARGEMENT_MODELE} (EXP-29)`);
    }
  }
  return ecarts;
}

/**
 * Écarts d'isolement du modèle d'IA local (EXP-29-S2, S5) : réseau ia non interne, ollama relié à un autre réseau,
 * téléchargement du modèle sur un autre réseau que le sien ou sur un réseau interne.
 */
export function ecartsIsolementModeleIa(compose) {
  const ecarts = [];
  if (!reseauInterne(compose, RESEAU_MODELE_IA)) {
    ecarts.push(`réseau ${RESEAU_MODELE_IA} de compose.yaml : « internal: true » absent (EXP-29)`);
  }
  return [
    ...ecarts,
    ...ecartsReseauUnique(compose, 'ollama', RESEAU_MODELE_IA),
    ...ecartsReseauUnique(compose, SERVICE_TELECHARGEMENT_MODELE, RESEAU_TELECHARGEMENT_MODELE),
    ...ecartsReseauTelechargement(compose),
  ];
}

/** Écarts de durcissement, triés : fragment incomplet, service sans fusion, clé qui contredit le fragment. */
export function ecartsDurcissement(compose) {
  const ecarts = [];
  const fragment = structureFragment(compose, FRAGMENT_DURCISSEMENT);
  for (const { cle, valeur, element, libelle } of DURCISSEMENT_ATTENDU) {
    const declaree = fragment.get(cle);
    const conforme = declaree !== undefined
      && (valeur === undefined || declaree.valeur === valeur)
      && (element === undefined || declaree.elements.includes(element));
    if (!conforme) ecarts.push(`${FRAGMENT_DURCISSEMENT} de ${FICHIER_COMPOSE} : « ${libelle} » absent`);
  }
  for (const [service, cles] of clesServices(compose)) {
    if (!cles.includes(FUSION_DURCISSEMENT)) {
      ecarts.push(`service ${service} de ${FICHIER_COMPOSE} : « ${FUSION_DURCISSEMENT} » absent`);
    }
    for (const cle of cles) {
      const nom = /^([A-Za-z_]\w*):/.exec(cle)?.[1];
      if (CLES_INTERDITES_DANS_SERVICE.has(nom)) {
        ecarts.push(`service ${service} de ${FICHIER_COMPOSE} : « ${nom} » redéfini, le durcissement vient de `
          + FRAGMENT_DURCISSEMENT);
      }
    }
  }
  return ecarts.sort((premier, second) => premier.localeCompare(second, 'fr'));
}

/** Options de construction KC_* déclarées par les instructions ENV du Dockerfile de l'image Keycloak. */
export function optionsConstructionKeycloak(dockerfile) {
  const options = new Map();
  const instructions = dockerfile.replace(/\\\r?\n/g, ' ').split(/\r?\n/);
  for (const instruction of instructions) {
    if (!/^\s*ENV\s/.test(instruction)) continue;
    for (const option of instruction.matchAll(OPTION_CONSTRUCTION_KEYCLOAK)) options.set(option[1], option[2]);
  }
  return options;
}

/**
 * Écarts, triés, entre les options de construction de l'image Keycloak et le bloc environment du service keycloak :
 * « start --optimized » échoue ou avertit si l'exécution les contredit.
 */
export function ecartsOptionsKeycloak(dockerfile, compose) {
  const execution = environnementService(compose, SERVICE_KEYCLOAK);
  const ecarts = [];
  for (const [option, valeur] of optionsConstructionKeycloak(dockerfile)) {
    if (execution.get(option) !== valeur) {
      ecarts.push(`${option} : ${valeur} dans ${FICHIER_IMAGE_KEYCLOAK}, `
        + `${execution.get(option) ?? 'absente'} dans le service ${SERVICE_KEYCLOAK} de ${FICHIER_COMPOSE}`);
    }
  }
  return ecarts.sort((premier, second) => premier.localeCompare(second, 'fr'));
}

/** Écarts de parité, triés : une phrase par variable manquante, avec le fichier où elle manque. */
export function ecartsParite({ proprietes, compose, modele }) {
  const transmises = variablesService(compose, SERVICE_APPLICATIF);
  const documentees = variablesModele(modele);
  const ecarts = [];
  for (const variable of variablesProduction(proprietes)) {
    if (!transmises.has(variable)) {
      ecarts.push(`${variable} : lue par ${FICHIER_PROPRIETES}, absente du bloc environment du service `
        + `${SERVICE_APPLICATIF} de ${FICHIER_COMPOSE}`);
    }
    if (!documentees.has(variable)) {
      ecarts.push(`${variable} : lue par ${FICHIER_PROPRIETES}, absente de ${FICHIER_MODELE}`);
    }
  }
  for (const variable of variablesInterpolees(compose)) {
    if (!documentees.has(variable)) {
      ecarts.push(`${variable} : interpolée par ${FICHIER_COMPOSE}, absente de ${FICHIER_MODELE}`);
    }
  }
  return [...new Set(ecarts)].sort((premier, second) => premier.localeCompare(second, 'fr'));
}

/** Variables ARGOS_* citées entre accents graves par le guide de déploiement. */
export function variablesGuide(guide) {
  return new Set([...guide.matchAll(CITATION_GUIDE)].map((citation) => citation[1]));
}

/**
 * Écarts, triés, entre les variables ARGOS_* lues en production (serveur ou compose.yaml) et le guide de déploiement :
 * une phrase par variable absente du guide.
 */
export function ecartsGuide({ proprietes, compose, guide }) {
  const citees = variablesGuide(guide);
  const ecarts = [];
  for (const variable of variablesProduction(proprietes)) {
    if (!citees.has(variable)) ecarts.push(`${variable} : lue par ${FICHIER_PROPRIETES}, absente de ${FICHIER_GUIDE}`);
  }
  for (const variable of variablesInterpolees(compose)) {
    if (variable.startsWith('ARGOS_') && !citees.has(variable)) {
      ecarts.push(`${variable} : interpolée par ${FICHIER_COMPOSE}, absente de ${FICHIER_GUIDE}`);
    }
  }
  return [...new Set(ecarts)].sort((premier, second) => premier.localeCompare(second, 'fr'));
}

/** Version majeure d'une référence d'image postgres (« postgres:18 », « postgres:18.1-alpine ») ; undefined sinon. */
export function versionMajeureBase(image) {
  const correspondance = IMAGE_BASE.exec(sansGuillemets(image ?? ''));
  return correspondance ? correspondance[1].split(/[.-]/)[0] : undefined;
}

/** Image déclarée par la clé « image » d'un service d'un fichier Compose ; undefined si absente. */
export function imageService(compose, service) {
  const ligneImage = clesServices(compose).get(service)?.find((contenu) => contenu.startsWith('image:'));
  return ligneImage?.slice('image:'.length).trim();
}

/**
 * Écarts de version majeure de la base entre compose.yaml, e2e/compose.yaml et les Dev Services de test : une
 * déclaration absente ou une version différente de celle de compose.yaml.
 */
export function ecartsVersionBase({ compose, composeE2e, proprietes }) {
  const declarations = [
    { origine: `${FICHIER_COMPOSE} (service ${SERVICE_BASE})`, image: imageService(compose, SERVICE_BASE) },
    { origine: `${FICHIER_COMPOSE_E2E} (service ${SERVICE_BASE})`, image: imageService(composeE2e, SERVICE_BASE) },
    { origine: `${FICHIER_PROPRIETES} (Dev Services)`, image: IMAGE_BASE_DEV_SERVICES.exec(proprietes)?.[1] },
  ];
  const ecarts = declarations.filter((declaration) => versionMajeureBase(declaration.image) === undefined)
    .map((declaration) => `${declaration.origine} : aucune image postgres:<version> déclarée`);
  const reference = versionMajeureBase(declarations[0].image);
  if (reference === undefined) return ecarts;
  for (const declaration of declarations.slice(1)) {
    const version = versionMajeureBase(declaration.image);
    if (version !== undefined && version !== reference) {
      ecarts.push(`${declaration.origine} : PostgreSQL ${version}, alors que ${FICHIER_COMPOSE} déploie ${reference}`);
    }
  }
  return ecarts;
}

/** Valeur par défaut de chaque variable ARGOS_…_VERSION d'image interpolée par compose.yaml. */
export function versionsImagesCompose(compose) {
  return new Map([...compose.matchAll(DEFAUT_VERSION_COMPOSE)].map((defaut) => [defaut[1], defaut[2]]));
}

/**
 * Couples { variable, version } d'une ligne de tableau « | A / B | valeur A / valeur B | … » (noms et valeurs entre
 * accents graves) : la valeur de rang n de la deuxième cellule est celle de la variable de rang n de la première.
 */
function versionsDeTableau(ligne) {
  const cellules = ligne.split('|').map((cellule) => cellule.trim());
  if (cellules.length < 3 || !cellules[1].startsWith('\x60')) return [];
  const valeurs = cellules[2].split(' / ');
  return cellules[1].split(' / ').map((nom, rang) => ({
    variable: nom.replaceAll('\x60', ''),
    version: /^\x60(\d[\w.-]*)\x60$/.exec(valeurs[rang] ?? '')?.[1],
  })).filter((citation) => citation.version !== undefined);
}

/** Écarts entre les versions d'image citées par un texte et les valeurs par défaut de compose.yaml. */
export function ecartsVersionsCitees(texte, versions, fichier) {
  return texte.split(/\r?\n/).flatMap((ligne, rang) => {
    const citations = [
      ...[VERSION_CITEE, VERSION_ENONCEE].flatMap((motif) => [...ligne.matchAll(motif)])
        .map((citee) => ({ variable: citee[1], version: citee[2] })),
      ...versionsDeTableau(ligne),
    ];
    return citations.filter(({ variable, version }) => versions.has(variable) && versions.get(variable) !== version)
      .map(({ variable, version }) => `${fichier}:${rang + 1} : ${variable} ${version} citée, `
        + `${FICHIER_COMPOSE} emploie ${versions.get(variable)}`);
  });
}

/** Tous les écarts du dépôt : parité, doublons, secrets, guide, durcissement, stockage, options de Keycloak et versions. */
export function ecartsDepot(racine = RACINE) {
  const lire = (fichier) => readFileSync(join(racine, fichier), 'utf8');
  const compose = lire(FICHIER_COMPOSE);
  const proprietes = lire(FICHIER_PROPRIETES);
  const modele = lire(FICHIER_MODELE);
  const guide = lire(FICHIER_GUIDE);
  const versions = versionsImagesCompose(compose);
  return [
    ...ecartsParite({ proprietes, compose, modele }),
    ...ecartsDoublons(modele),
    ...ecartsSecrets(modele),
    ...ecartsGuide({ proprietes, compose, guide }),
    ...ecartsVersionsCitees(guide, versions, FICHIER_GUIDE),
    ...ecartsVersionsCitees(modele, versions, FICHIER_MODELE),
    ...ecartsMotsDePasseBase(compose),
    ...ecartsStockageArgos(compose),
    ...ecartsDurcissement(compose),
    ...ecartsIsolementModeleIa(compose),
    ...ecartsOptionsKeycloak(lire(FICHIER_IMAGE_KEYCLOAK), compose),
    ...ecartsVersionBase({ compose, composeE2e: lire(FICHIER_COMPOSE_E2E), proprietes }),
  ];
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  const ecarts = ecartsDepot();
  for (const ecart of ecarts) console.error(ecart);
  process.exit(ecarts.length === 0 ? 0 : 1);
}
