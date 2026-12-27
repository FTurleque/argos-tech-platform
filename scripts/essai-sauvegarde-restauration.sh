#!/bin/sh
# Essai de la sauvegarde chiffrée et de la restauration (EXP-01 à EXP-04, EXP-20) contre une pile PostgreSQL jetable.
#
#   sh scripts/essai-sauvegarde-restauration.sh
#
# Copie compose.yaml, les dossiers deploiement/postgres et deploiement/age entiers et les scripts de sauvegarde dans un
# dossier temporaire, avec son propre .env (projet Compose « argos-essai-sauvegarde-<numéro du processus> », port
# ESSAI_SAUVEGARDE_PORT, 55433 par défaut) et une paire de clés age d'essai, générée pour l'occasion : la pile réelle
# n'est pas touchée. Seul un démon Docker local est accepté. Avant tout démarrage, chaque source montée par postgres et
# age (lue par « docker compose config ») doit exister dans la copie, sans quoi l'essai échoue en la nommant ; une
# construction de l'image age ou un démarrage de PostgreSQL en échec affiche la fin de sa sortie. Le dossier, ses clés
# et la pile sont supprimés à la fin. ESSAI_SAUVEGARDES (dossier existant, chemin absolu) accueille le sous-dossier
# jetable des sauvegardes ailleurs, par exemple sur un système de fichiers qui gère les permissions POSIX ; sans
# elles, les contrôles de permissions sont signalés comme non vérifiés. La lecture refusée à un autre compte
# (EXP-03-S2) ne se vérifie qu'en root : sinon, elle est comptée parmi les contrôles non vérifiés. Code de sortie non
# nul si un contrôle échoue.
set -eu

# Seul le .env jetable fait foi : les réglages ARGOS_* exportés par le poste, lus avant le .env par les scripts et par
# Compose, viseraient sinon le vrai dossier des sauvegardes ou la vraie base.
for NOM_HERITE in $(env | sed -n 's/^\(ARGOS_[A-Za-z0-9_]*\)=.*/\1/p'); do
  unset "$NOM_HERITE"
done
# Fichiers, .env et profils de Compose hérités du poste : ils feraient lire le compose.yaml ou le .env réels.
unset COMPOSE_FILE COMPOSE_ENV_FILES COMPOSE_PROFILES COMPOSE_PATH_SEPARATOR
# Démon Docker local seulement : DOCKER_HOST et DOCKER_CONTEXT hérités sont écartés, et un contexte courant qui désigne
# un autre hôte (« docker context use ») refuse l'essai, qui ne démarre jamais sa pile ailleurs, NAS compris.
unset DOCKER_HOST DOCKER_CONTEXT
HOTE_DOCKER=$(docker context inspect --format '{{.Endpoints.docker.Host}}' 2>/dev/null || true)
case "$HOTE_DOCKER" in
  unix://* | npipe://*) ;;
  *)
    echo "Essai impossible : le contexte Docker courant ne désigne pas un démon local (« ${HOTE_DOCKER:-inconnu} »)." >&2
    exit 2
    ;;
esac

RACINE=$(cd "$(dirname "$0")/.." && pwd)
# Projet Compose de l'essai, propre à cette exécution, exporté : il prime sur le « name: argos » de compose.yaml dans le
# script appelé aussi. Compose v2 est exigé : docker-compose v1 ne garantit pas cette priorité et viserait la pile réelle.
export COMPOSE_PROJECT_NAME="argos-essai-sauvegarde-$$"
# Port de PostgreSQL publié sur la boucle locale : deux essais simultanés sur un même poste demandent chacun leur
# ESSAI_SAUVEGARDE_PORT.
PORT_ESSAI="${ESSAI_SAUVEGARDE_PORT:-55433}"
if ! docker compose version >/dev/null 2>&1; then
  echo "Essai impossible : le plugin Docker Compose v2 (« docker compose ») est requis." >&2
  exit 2
fi
COMPOSE="docker compose"
CODE_INTERRUPTION=130
# Tailles des archives tronquées : un export coupé en cours de route, une archive dont même l'en-tête gzip est partiel.
OCTETS_EXPORT_TRONQUE=512
OCTETS_ARCHIVE_TRONQUEE=300
# Lignes affichées de la sortie d'une préparation en échec : construction de l'image age, journal de PostgreSQL.
LIGNES_JOURNAL=30
CONSERVEES=3
ECHECS=0
NON_VERIFIES=0
CHEMIN_INITIAL="$PATH"
DOSSIER=$(mktemp -d)
SAUVEGARDES="$DOSSIER/sauvegardes"

nettoyer() {
  PATH="$CHEMIN_INITIAL"
  (cd "$DOSSIER" && $COMPOSE --profile idp-local down -v --remove-orphans >/dev/null 2>&1) || true
  rm -rf "$DOSSIER" "$SAUVEGARDES"
}
# Pièges posés dès la création du dossier jetable : un échec de la suite de la préparation le supprime aussi.
trap nettoyer EXIT
trap 'exit "$CODE_INTERRUPTION"' INT TERM
# Sous-dossier jetable, même avec ESSAI_SAUVEGARDES : l'essai ne touche jamais un dossier existant.
if [ -n "${ESSAI_SAUVEGARDES:-}" ]; then
  SAUVEGARDES=$(mktemp -d "$ESSAI_SAUVEGARDES/essai.XXXXXX")
fi

reussi() { echo "  ok    $1"; }
rate() {
  echo "  ÉCHEC $1" >&2
  if [ -f "$DOSSIER/sortie.txt" ]; then
    sed 's/^/          | /' "$DOSSIER/sortie.txt" | tail -n 5 >&2
    : > "$DOSSIER/sortie.txt"
  fi
  ECHECS=$((ECHECS + 1))
}
verifier() {
  LIBELLE="$1"
  shift
  if "$@"; then reussi "$LIBELLE"; else rate "$LIBELLE"; fi
}

# Dossiers montés ou construits par postgres et age copiés entiers : un fichier ajouté et monté par compose.yaml suit.
mkdir -p "$DOSSIER/scripts" "$DOSSIER/deploiement"
cp "$RACINE/compose.yaml" "$DOSSIER/"
cp -R "$RACINE/deploiement/postgres" "$RACINE/deploiement/age" "$DOSSIER/deploiement/"
cp "$RACINE/scripts/sauvegarde-commun.sh" "$RACINE/scripts/sauvegarder-base.sh" "$RACINE/scripts/restaurer-base.sh" \
  "$DOSSIER/scripts/"
# Mots de passe tirés au hasard pour cette pile jetable ; celui de connexion contient « ; » pour vérifier que les
# scripts lisent le .env comme du texte.
aleatoire() { od -An -N16 -tx1 /dev/urandom | tr -d ' \n'; }
cat > "$DOSSIER/.env" <<ENV
COMPOSE_PROJECT_NAME=$COMPOSE_PROJECT_NAME
ARGOS_DB_PORT=$PORT_ESSAI
ARGOS_DB_ADMIN_PASSWORD=$(aleatoire)
ARGOS_DB_OWNER_PASSWORD=$(aleatoire)
ARGOS_DB_PASSWORD=$(aleatoire);echo injecte > injecte.txt
ARGOS_KEYCLOAK_DB_PASSWORD=$(aleatoire)
ARGOS_BACKUP_DIR=$SAUVEGARDES
ARGOS_BACKUP_KEEP=$CONSERVEES
ENV
cd "$DOSSIER"

# Sources des montages liés de postgres et age, telles que Compose les montera, une par ligne ; $1 : fichier écrit.
sources_montees() {
  LISTE_ECRITE="$1"
  CONFIGURATION="$DOSSIER/configuration.yaml"
  $COMPOSE --profile outils config postgres age > "$CONFIGURATION"
  awk '
    /^ *- type: / { lie = ($3 == "bind"); next }
    lie && /^ *source: / { sub(/^ *source: /, ""); print; lie = 0 }' "$CONFIGURATION" > "$LISTE_ECRITE"
  rm -f "$CONFIGURATION"
  if [ ! -s "$LISTE_ECRITE" ]; then
    echec_preparation "aucune source montée lue dans la configuration de postgres."
  fi
}
# Chemin d'une source rendu par Compose (forme Windows sous Git Bash) en chemin du shell.
chemin_shell() {
  SOURCE_RENDUE="$1"
  if command -v cygpath >/dev/null 2>&1; then cygpath -u "$SOURCE_RENDUE"; else echo "$SOURCE_RENDUE"; fi
}
echec_preparation() {
  echo "ÉCHEC préparation : $1" >&2
  exit 1
}
# Docker crée en dossier une source de montage absente, sans erreur : chaque source doit se trouver dans la copie
# jetable, jamais dans le dépôt ni ailleurs, et exister avant tout démarrage, en fichier quand son pendant du dépôt est
# un fichier.
verifier_sources_montees() {
  SOURCES="$DOSSIER/sources-montees.txt"
  sources_montees "$SOURCES"
  while IFS= read -r SOURCE_RENDUE; do
    SOURCE=$(chemin_shell "$SOURCE_RENDUE")
    RELATIF="${SOURCE#"$DOSSIER"/}"
    if [ "$RELATIF" = "$SOURCE" ]; then
      echec_preparation "source montée hors de la copie jetable : $SOURCE_RENDUE"
    fi
    if [ ! -e "$SOURCE" ] || { [ -f "$RACINE/$RELATIF" ] && [ ! -f "$SOURCE" ]; }; then
      echec_preparation "source montée absente : $RELATIF"
    fi
  done < "$SOURCES"
  rm -f "$SOURCES"
}
verifier_sources_montees

# Paires de clés age d'essai, hors du dossier des sauvegardes : la clé publique de la première est le destinataire
# configuré ; la seconde est une autre clé, qui ne doit pas déchiffrer les archives.
SORTIE_CONSTRUCTION="$DOSSIER/construction-age.txt"
if ! $COMPOSE --profile outils build age > "$SORTIE_CONSTRUCTION" 2>&1; then
  tail -n "$LIGNES_JOURNAL" "$SORTIE_CONSTRUCTION" >&2
  echec_preparation "construction de l'image age (fin de la sortie ci-dessus)"
fi
rm -f "$SORTIE_CONSTRUCTION"
CLE_PRIVEE="$DOSSIER/cle-essai.txt"
AUTRE_CLE="$DOSSIER/autre-cle.txt"
$COMPOSE run --rm -T --entrypoint age-keygen age > "$CLE_PRIVEE" 2>/dev/null
$COMPOSE run --rm -T --entrypoint age-keygen age > "$AUTRE_CLE" 2>/dev/null
CLE_PUBLIQUE=$(sed -n 's/^# public key: //p' "$CLE_PRIVEE")
echo "ARGOS_BACKUP_CLE_PUBLIQUE=$CLE_PUBLIQUE" >> .env

# $1 : base ; $2 : rôle ; entrée standard : SQL. Exécuté dans le conteneur par le superutilisateur d'administration.
sql() {
  BASE_REQUETEE="$1"
  ROLE_REQUETE="$2"
  $COMPOSE exec -T -e ARGOS_BASE="$BASE_REQUETEE" -e ARGOS_ROLE="$ROLE_REQUETE" postgres \
    sh -c 'psql -X -q -tA -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$ARGOS_BASE" -c "SET ROLE \"$ARGOS_ROLE\"" -f -'
}
contenu_argos() { echo "SELECT string_agg(id || ':' || libelle, ',' ORDER BY id) FROM essai;" | sql argos argos; }
contenu_keycloak() { echo "SELECT string_agg(sujet, ',' ORDER BY sujet) FROM utilisateur;" | sql keycloak keycloak; }
archives() {
  BASE_LISTEE="$1"
  ls -1 "$SAUVEGARDES"/"$BASE_LISTEE"-*.sql.gz.age 2>/dev/null | sort
}
archives_claires() {
  BASE_LISTEE="$1"
  ls -1 "$SAUVEGARDES"/"$BASE_LISTEE"-*.sql.gz 2>/dev/null | sort
}
nombre_archives() {
  BASE_COMPTEE="$1"
  archives "$BASE_COMPTEE" | wc -l | tr -d ' '
}
mode_de() {
  CHEMIN_EXAMINE="$1"
  stat -c %a "$CHEMIN_EXAMINE" 2>/dev/null || stat -f %Lp "$CHEMIN_EXAMINE"
}
modes_posix() {
  TEMOIN="$SAUVEGARDES/.temoin-modes"
  : > "$TEMOIN"
  chmod 600 "$TEMOIN"
  MODE=$(mode_de "$TEMOIN")
  rm -f "$TEMOIN"
  [ "$MODE" = 600 ]
}
sauvegarder() { : > "$DOSSIER/sortie.txt"; sh scripts/sauvegarder-base.sh > "$DOSSIER/sortie.txt" 2>&1; }
# $1 : horodatage ; $2 : clé privée (facultative).
restaurer() {
  HORODATAGE_RESTAURE="$1"
  CLE_DONNEE="${2:-}"
  sh scripts/restaurer-base.sh "$HORODATAGE_RESTAURE" ${CLE_DONNEE:+"$CLE_DONNEE"} > "$DOSSIER/sortie.txt" 2>&1
}
restaurer_avec_cle() {
  HORODATAGE_AVEC_CLE="$1"
  restaurer "$HORODATAGE_AVEC_CLE" "$CLE_PRIVEE"
}
# $1 : horodatage ; $2 : seule base à restaurer.
restaurer_seule() {
  HORODATAGE_SEUL="$1"
  BASE_SEULE="$2"
  sh scripts/restaurer-base.sh "$HORODATAGE_SEUL" "$CLE_PRIVEE" "$BASE_SEULE" > "$DOSSIER/sortie.txt" 2>&1
}
# Entrée standard chiffrée vers la sortie standard avec la clé publique d'essai.
chiffrer_essai() { $COMPOSE run --rm -T age --encrypt --recipient "$CLE_PUBLIQUE"; }
# $1 : archive chiffrée ; $2 : clé privée. Export compressé en clair vers la sortie standard.
dechiffrer_essai() {
  ARCHIVE_DECHIFFREE="$1"
  CLE_LUE="$2"
  if command -v cygpath >/dev/null 2>&1; then CLE_LUE=$(cygpath -w "$CLE_LUE"); fi
  MSYS_NO_PATHCONV=1 $COMPOSE run --rm -T -v "$CLE_LUE:/run/cle-age:ro" age --decrypt --identity /run/cle-age \
    < "$ARCHIVE_DECHIFFREE"
}
lisible_sans_cle() {
  ARCHIVE_EXAMINEE="$1"
  gzip -t "$ARCHIVE_EXAMINEE" 2>/dev/null || grep -qa "CREATE TABLE" "$ARCHIVE_EXAMINEE"
}
lisible_par_nobody() {
  FICHIER_LU="$1"
  su -s /bin/sh nobody -c "cat '$FICHIER_LU' > /dev/null 2>&1"
}
somme_valide() {
  ARCHIVE_SOMMEE="$1"
  (cd "$SAUVEGARDES" && sha256sum -c "$(basename "$ARCHIVE_SOMMEE").sha256" >/dev/null 2>&1)
}
sortie_contient() {
  TEXTE_ATTENDU="$1"
  grep -qF -- "$TEXTE_ATTENDU" "$DOSSIER/sortie.txt"
}
aucun_partiel() { ! ls "$SAUVEGARDES"/*.partiel >/dev/null 2>&1; }
code_non_nul() { ! "$@"; }
# Conteneurs témoins au nom des services argos et keycloak, sans leur image, leurs ports ni leurs montages (la source de
# keycloak, absente de la copie, serait créée par le démon au nom de root) : une restauration les arrête
# comme les vrais. Compose lit compose.override.yaml de lui-même, dans restaurer-base.sh aussi.
demarrer_temoins() {
  IMAGE_TEMOIN=$(docker inspect --format '{{.Config.Image}}' "$($COMPOSE ps -q postgres)")
  : > compose.override.yaml
  echo "services:" >> compose.override.yaml
  for SERVICE_TEMOIN in argos keycloak; do
    cat >> compose.override.yaml <<TEMOIN
  $SERVICE_TEMOIN:
    image: $IMAGE_TEMOIN
    build: !reset null
    init: true
    entrypoint: ["sleep", "infinity"]
    ports: !reset []
    volumes: !reset []
    healthcheck: !reset null
TEMOIN
  done
  $COMPOSE --profile idp-local up -d --no-deps --no-build argos keycloak > "$DOSSIER/sortie.txt" 2>&1
}
services_applicatifs_actifs() {
  $COMPOSE --profile idp-local ps --status running --services | grep -xE 'argos|keycloak' | sort | tr '\n' ' '
}
# « up --wait » en échec ne dit que « unhealthy » : l'état du conteneur et la fin du journal du service en donnent la
# cause, même quand le point d'entrée s'arrête sans rien écrire.
demarrer_postgres() {
  if ! $COMPOSE up -d --wait postgres >/dev/null 2>&1; then
    echo "ÉCHEC démarrage de PostgreSQL ; état du conteneur et fin du journal du service :" >&2
    $COMPOSE ps -a postgres >&2 || true
    $COMPOSE logs --no-color --tail "$LIGNES_JOURNAL" postgres >&2 || true
    exit 1
  fi
}

echo "Pile jetable : démarrage de PostgreSQL."
demarrer_postgres
sql argos argos <<'SQL'
CREATE TABLE essai (id integer PRIMARY KEY, libelle text NOT NULL);
INSERT INTO essai VALUES (1, 'un'), (2, 'deux'), (3, 'trois');
SQL
sql keycloak keycloak <<'SQL'
CREATE TABLE utilisateur (sujet text PRIMARY KEY);
INSERT INTO utilisateur VALUES ('sujet-alice'), ('sujet-bob');
SQL
CONTENU_ARGOS=$(contenu_argos)
CONTENU_KEYCLOAK=$(contenu_keycloak)

echo "EXP-20-S2 : aucune clé publique configurée."
mkdir -p "$SAUVEGARDES"
cp .env .env.complet
grep -v '^ARGOS_BACKUP_CLE_PUBLIQUE=' .env.complet > .env
verifier "code de sortie non nul" code_non_nul sauvegarder
verifier "message nommant la clé absente" sortie_contient "ARGOS_BACKUP_CLE_PUBLIQUE absente"
verifier "aucune archive écrite" test -z "$(archives argos)$(archives_claires argos)"
cp .env.complet .env

echo "EXP-01-S1, EXP-02-S1, EXP-03-S1, EXP-20-S1 : sauvegarde chiffrée des deux bases sous umask 000."
chmod 777 "$SAUVEGARDES"
verifier "code de sortie nul" sh -c "umask 000; sh scripts/sauvegarder-base.sh > '$DOSSIER/sortie.txt' 2>&1"
ARCHIVE_ARGOS=$(archives argos | tail -n 1)
HORODATAGE=$(basename "$ARCHIVE_ARGOS" .sql.gz.age | sed 's/^argos-//')
verifier "archive argos chiffrée écrite" test -f "$ARCHIVE_ARGOS"
verifier "archive keycloak chiffrée de même horodatage" test -f "$SAUVEGARDES/keycloak-$HORODATAGE.sql.gz.age"
verifier "aucune archive en clair écrite" test -z "$(archives_claires argos)$(archives_claires keycloak)"
verifier "EXP-20-S1 : archive illisible sans la clé privée" code_non_nul lisible_sans_cle "$ARCHIVE_ARGOS"
verifier "EXP-20-S1 : archive au format age" sh -c "head -c 21 '$ARCHIVE_ARGOS' | grep -q 'age-encryption.org/v1'"
verifier "EXP-20-S1 : somme SHA-256 vérifiable sans la clé" somme_valide "$ARCHIVE_ARGOS"
DECHIFFRE="$DOSSIER/dechiffre.sql.gz"
dechiffrer_essai "$ARCHIVE_ARGOS" "$CLE_PRIVEE" > "$DECHIFFRE" 2>/dev/null || true
verifier "EXP-20-S1 : export déchiffré intègre et allé à son terme" \
  sh -c "gzip -dc '$DECHIFFRE' | tail -n 8 | grep -qF -- '-- PostgreSQL database dump complete'"
rm -f "$DECHIFFRE"
if modes_posix; then
  verifier "archive argos en 0600" test "$(mode_de "$ARCHIVE_ARGOS")" = 600
  verifier "archive keycloak en 0600" test "$(mode_de "$SAUVEGARDES/keycloak-$HORODATAGE.sql.gz.age")" = 600
  verifier "dossier en 0700" test "$(mode_de "$SAUVEGARDES")" = 700
  if [ "$(id -u)" = 0 ] && command -v su >/dev/null 2>&1; then
    # Le dossier jetable, fermé par mktemp, s'ouvre au passage le temps du contrôle : seules les permissions posées par la
    # sauvegarde refusent alors la lecture, ce que montre un fichier voisin que nobody lit.
    chmod 711 "$DOSSIER"
    VOISIN=$(mktemp "$(dirname "$SAUVEGARDES")/voisin.XXXXXX")
    chmod 644 "$VOISIN"
    verifier "EXP-03-S2 : fichier voisin lisible par le compte nobody" lisible_par_nobody "$VOISIN"
    verifier "EXP-03-S2 : lecture refusée au compte nobody" code_non_nul lisible_par_nobody "$ARCHIVE_ARGOS"
    rm -f "$VOISIN"
    chmod 700 "$DOSSIER"
  else
    echo "  non vérifié : EXP-03-S2, lecture par un autre compte (essai à lancer en root)"
    NON_VERIFIES=$((NON_VERIFIES + 1))
  fi
else
  echo "  non vérifié : permissions (système de fichiers sans modes POSIX, voir ESSAI_SAUVEGARDES)"
  NON_VERIFIES=$((NON_VERIFIES + 1))
fi

verifier ".env lu comme du texte : mot de passe avec « ; » non exécuté" test ! -e "$DOSSIER/injecte.txt"

echo "EXP-01-S1, EXP-20-S5 : rotation commune aux archives chiffrées et en clair après une sauvegarde réussie."
REFERENCE="$DOSSIER/reference.sql.gz.age"
REFERENCE_CLAIRE="$DOSSIER/reference.sql.gz"
cp "$ARCHIVE_ARGOS" "$REFERENCE"
dechiffrer_essai "$REFERENCE" "$CLE_PRIVEE" > "$REFERENCE_CLAIRE" 2>/dev/null
rm -f "$SAUVEGARDES"/*.sql.gz.age "$SAUVEGARDES"/*.sha256
for ANCIENNE in 19990101-000001 19990101-000002; do
  cp "$REFERENCE_CLAIRE" "$SAUVEGARDES/argos-$ANCIENNE.sql.gz"
done
for ANCIENNE in 20000101-000001 20000101-000002 20000101-000003; do
  cp "$REFERENCE" "$SAUVEGARDES/argos-$ANCIENNE.sql.gz.age"
  (cd "$SAUVEGARDES" && sha256sum "argos-$ANCIENNE.sql.gz.age" > "argos-$ANCIENNE.sql.gz.age.sha256")
done
verifier "code de sortie nul" sauvegarder
verifier "$CONSERVEES archives argos conservées" test "$(nombre_archives argos)" = "$CONSERVEES"
verifier "EXP-20-S5 : plus aucune archive en clair après la rotation" test -z "$(archives_claires argos)"
verifier "seule la plus ancienne chiffrée est supprimée" test ! -f "$SAUVEGARDES/argos-20000101-000001.sql.gz.age"
verifier "sa somme SHA-256 est supprimée avec elle" test ! -f "$SAUVEGARDES/argos-20000101-000001.sql.gz.age.sha256"
verifier "la suivante est conservée" test -f "$SAUVEGARDES/argos-20000101-000002.sql.gz.age"
VALIDES=$(archives argos)

echo "EXP-01-S2, EXP-01-S3 : PostgreSQL arrêté, $CONSERVEES échecs consécutifs."
$COMPOSE stop postgres >/dev/null 2>&1
TENTATIVE=0
while [ "$TENTATIVE" -lt "$CONSERVEES" ]; do
  TENTATIVE=$((TENTATIVE + 1))
  verifier "échec $TENTATIVE : code de sortie non nul" code_non_nul sauvegarder
done
verifier "message nommant la base argos" sortie_contient "base argos"
verifier "aucun fichier temporaire laissé" aucun_partiel
verifier "sauvegardes valides intactes" test "$(archives argos)" = "$VALIDES"
demarrer_postgres

echo "EXP-01 : export tronqué alors que l'export se dit réussi."
BIN="$DOSSIER/bin"
mkdir -p "$BIN"
DOCKER_REEL=$(command -v docker)
cat > "$BIN/docker" <<SHIM
#!/bin/sh
case "\$*" in
  *pg_dump*) "$DOCKER_REEL" "\$@" | head -c $OCTETS_EXPORT_TRONQUE; exit 0 ;;
esac
exec "$DOCKER_REEL" "\$@"
SHIM
chmod +x "$BIN/docker"
PATH="$BIN:$PATH"
verifier "code de sortie non nul" code_non_nul sauvegarder
PATH="$CHEMIN_INITIAL"
verifier "message nommant l'archive incomplète" sortie_contient "archive de la base argos illisible ou incomplète"
verifier "aucun fichier temporaire laissé" aucun_partiel
verifier "sauvegardes valides intactes" test "$(archives argos)" = "$VALIDES"

echo "EXP-04-S3, EXP-20-S3 : restauration avec la clé privée sur des bases modifiées depuis la sauvegarde."
DERNIERE=$(archives argos | tail -n 1)
HORODATAGE=$(basename "$DERNIERE" .sql.gz.age | sed 's/^argos-//')
sql argos argos <<'SQL'
DELETE FROM essai WHERE id = 1;
INSERT INTO essai VALUES (4, 'quatre');
SQL
echo "INSERT INTO utilisateur VALUES ('sujet-intrus');" | sql keycloak keycloak
CONTENU_MODIFIE=$(contenu_argos)

echo "EXP-20-S4 : restauration sans la clé privée, puis avec une autre clé."
verifier "sans clé : code de sortie non nul" code_non_nul restaurer "$HORODATAGE"
verifier "message demandant la clé privée" sortie_contient "clé privée age attendue"
verifier "aucun service annoncé arrêté" sortie_contient "Rien n'a été arrêté ni modifié"
verifier "aucun succès annoncé" code_non_nul sortie_contient "Restauration terminée"
verifier "base argos laissée en l'état" test "$(contenu_argos)" = "$CONTENU_MODIFIE"
verifier "autre clé : code de sortie non nul" code_non_nul restaurer "$HORODATAGE" "$AUTRE_CLE"
verifier "message nommant l'archive indéchiffrable" sortie_contient "indéchiffrable avec cette clé"
verifier "base argos laissée en l'état" test "$(contenu_argos)" = "$CONTENU_MODIFIE"

verifier "avec la clé : code de sortie nul" restaurer_avec_cle "$HORODATAGE"
verifier "contenu argos égal à la sauvegarde" test "$(contenu_argos)" = "$CONTENU_ARGOS"
verifier "contenu keycloak égal à la sauvegarde" test "$(contenu_keycloak)" = "$CONTENU_KEYCLOAK"
PROPRIETAIRES=$(echo "SELECT tableowner FROM pg_tables WHERE tablename = 'essai';" | sql argos argos)
verifier "objets restaurés sous le propriétaire de la base" test "$PROPRIETAIRES" = argos
verifier "rejouée une seconde fois sans erreur" restaurer_avec_cle "$HORODATAGE"
verifier "toujours aucune ligne en double" test "$(contenu_argos)" = "$CONTENU_ARGOS"

echo "EXP-20-S5 : restauration d'une archive en clair écrite avant le chiffrement, sans clé."
cp "$REFERENCE_CLAIRE" "$SAUVEGARDES/argos-20990101-000002.sql.gz"
echo "DELETE FROM essai WHERE id = 2;" | sql argos argos
verifier "code de sortie nul" restaurer 20990101-000002
verifier "contenu argos égal à la sauvegarde" test "$(contenu_argos)" = "$CONTENU_ARGOS"
rm -f "$SAUVEGARDES/argos-20990101-000002.sql.gz"

echo "EXP-04-S2, EXP-04-S4 : archive chiffrée tronquée, puis archive intègre dont une instruction échoue."
head -c "$OCTETS_ARCHIVE_TRONQUEE" "$DERNIERE" > "$SAUVEGARDES/argos-20990101-000000.sql.gz.age"
verifier "archive tronquée : code de sortie non nul" code_non_nul restaurer_avec_cle 20990101-000000
verifier "message nommant la base argos" sortie_contient "base argos"
verifier "aucun succès annoncé" code_non_nul sortie_contient "Restauration terminée"
verifier "base argos laissée intacte" test "$(contenu_argos)" = "$CONTENU_ARGOS"
printf 'CREATE TABLE essai_partiel (id integer);\nSELECT 1 / 0;\n%s\n' "-- PostgreSQL database dump complete" \
  | gzip | chiffrer_essai 2>/dev/null > "$SAUVEGARDES/argos-20990101-000001.sql.gz.age"
verifier "conteneurs témoins argos et keycloak démarrés" demarrer_temoins
verifier "argos et keycloak en cours d'exécution avant la restauration" \
  test "$(services_applicatifs_actifs)" = "argos keycloak "
verifier "erreur de rechargement : code de sortie non nul" code_non_nul restaurer_avec_cle 20990101-000001
verifier "message nommant la base argos" sortie_contient "rechargement de la base argos"
verifier "aucun succès annoncé" code_non_nul sortie_contient "Restauration terminée"
PARTIELLES=$(echo "SELECT count(*) FROM pg_tables WHERE tablename = 'essai_partiel';" | sql argos argos)
verifier "transaction annulée : aucun objet partiel" test "$PARTIELLES" = 0
TABLES=$(echo "SELECT count(*) FROM pg_tables WHERE schemaname NOT IN ('pg_catalog', 'information_schema');" | sql argos argos)
verifier "EXP-04-S4 : base argos laissée vide" test "$TABLES" = 0
verifier "EXP-04-S4 : argos et keycloak arrêtés" test -z "$(services_applicatifs_actifs)"
$COMPOSE --profile idp-local rm -sf argos keycloak >/dev/null 2>&1
rm -f compose.override.yaml

echo "EXP-02 : chaque archive se restaure seule, l'autre base reste en l'état."
verifier "bases remises à l'état de la sauvegarde" restaurer_avec_cle "$HORODATAGE"
echo "INSERT INTO essai VALUES (5, 'cinq');" | sql argos argos
echo "INSERT INTO utilisateur VALUES ('sujet-intrus');" | sql keycloak keycloak
ARGOS_MODIFIE=$(contenu_argos)
KEYCLOAK_MODIFIE=$(contenu_keycloak)
verifier "base inconnue : code de sortie non nul" code_non_nul restaurer_seule "$HORODATAGE" autre
verifier "aucun service annoncé arrêté" sortie_contient "Rien n'a été arrêté ni modifié"
verifier "keycloak seul : code de sortie nul" restaurer_seule "$HORODATAGE" keycloak
verifier "contenu keycloak égal à la sauvegarde" test "$(contenu_keycloak)" = "$CONTENU_KEYCLOAK"
verifier "base argos laissée en l'état" test "$(contenu_argos)" = "$ARGOS_MODIFIE"
rm -f "$DERNIERE"
verifier "keycloak seul sans archive argos : code de sortie nul" restaurer_seule "$HORODATAGE" keycloak
echo "INSERT INTO utilisateur VALUES ('sujet-intrus');" | sql keycloak keycloak
verifier "argos seul sans son archive : code de sortie non nul" code_non_nul restaurer_seule "$HORODATAGE" argos
verifier "message nommant l'archive introuvable" sortie_contient "archive introuvable"
verifier "base keycloak laissée en l'état" test "$(contenu_keycloak)" = "$KEYCLOAK_MODIFIE"

echo "EXP-02-S2 : instance sans base keycloak."
echo "DROP DATABASE keycloak WITH (FORCE);" | $COMPOSE exec -T postgres sh -c 'psql -X -q -U "$POSTGRES_USER" -d postgres'
AVANT=$(nombre_archives keycloak)
verifier "code de sortie nul" sauvegarder
verifier "absence de la base keycloak signalée" sortie_contient "Base keycloak absente"
verifier "aucune archive keycloak ajoutée" test "$(nombre_archives keycloak)" = "$AVANT"

echo
if [ "$ECHECS" -gt 0 ]; then
  echo "Essai en échec : $ECHECS contrôle(s) en échec, $NON_VERIFIES non vérifié(s)." >&2
  exit 1
fi
echo "Essai réussi ($NON_VERIFIES contrôle(s) non vérifié(s))."
