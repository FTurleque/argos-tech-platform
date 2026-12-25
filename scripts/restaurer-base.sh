#!/bin/sh
# Restauration des bases de la plateforme à partir d'une même sauvegarde (EXP-02, EXP-04, EXP-20 ; GEN-0026).
#
#   sh scripts/restaurer-base.sh <horodatage> <clé privée age> [base]
#       par exemple : sh scripts/restaurer-base.sh 20261124-031500 /media/cle-usb/argos-sauvegardes.age-key
#       une seule base : sh scripts/restaurer-base.sh 20261124-031500 /media/cle-usb/argos-sauvegardes.age-key keycloak
#
# Restaure <base Argos>-<horodatage>.sql.gz.age et, si elle existe, keycloak-<horodatage>.sql.gz.age, depuis
# ARGOS_BACKUP_DIR, en les déchiffrant avec la clé privée age donnée en argument : elle n'est jamais lue depuis le .env
# ni copiée dans le dossier des sauvegardes, et n'est montée qu'en lecture seule dans le conteneur age. Une archive en
# clair <base>-<horodatage>.sql.gz, écrite avant le chiffrement des sauvegardes, se restaure sans clé.
# Avec le nom d'une base en troisième argument, seule cette base est restaurée, depuis sa seule archive : l'autre base
# et son archive ne sont ni lues ni modifiées (EXP-02).
# Ordre : vérification des archives (déchiffrement complet compris, avec la clé donnée), arrêt d'Argos et de Keycloak,
# démarrage de PostgreSQL, puis pour chaque base : recréation vide (deploiement/postgres/initialiser-bases.sh,
# propriétaire et droits de connexion), rechargement dans une seule transaction sous le propriétaire de la base, arrêt
# à la première erreur. Sans clé, ou avec une autre clé, la restauration s'arrête avant d'arrêter quoi que ce soit.
# Le contenu restauré remplace celui de la base. Argos et Keycloak restent arrêtés : l'exploitant démarre Keycloak,
# puis Argos, une fois la restauration terminée, ce qui garantit que Keycloak retrouve son royaume au lieu de le
# réimporter. Destructif : sauvegarder l'état courant avant de restaurer (scripts/sauvegarder-base.sh).
set -eu
umask 077

# Dossier de l'appelant, pour résoudre un chemin de clé privée relatif avant de passer à la racine du déploiement.
REPERTOIRE_APPEL=$(pwd)
cd "$(dirname "$0")/.."
. ./scripts/sauvegarde-commun.sh
charger_configuration

ROLE_PROPRIETAIRE=$(reglage ARGOS_DB_OWNER argos)
ROLE_KEYCLOAK=$(reglage ARGOS_KEYCLOAK_DB_USER keycloak)

# Vrai dès l'arrêt d'Argos et de Keycloak : un échec antérieur les laisse dans leur état.
SERVICES_ARRETES=""

echouer() {
  MOTIF_ECHEC="$1"
  if [ -n "$SERVICES_ARRETES" ]; then
    echo "Restauration en échec : $MOTIF_ECHEC. Argos et Keycloak restent arrêtés." >&2
  else
    echo "Restauration en échec : $MOTIF_ECHEC. Rien n'a été arrêté ni modifié." >&2
  fi
  exit 1
}

HORODATAGE="${1:-}"
CLE_PRIVEE="${2:-}"
BASE_SEULE="${3:-}"
case "$HORODATAGE" in
  '' | *[!0-9-]*)
    echo "Usage : sh scripts/restaurer-base.sh <horodatage> <clé privée age> [base]" \
      "(par exemple 20261124-031500, voir $DEST)" >&2
    exit 2
    ;;
  *) ;;
esac
case "$BASE_SEULE" in
  '' | "$BASE_ARGOS" | "$BASE_KEYCLOAK") ;;
  *) echouer "base inconnue : $BASE_SEULE (bases de la plateforme : $BASE_ARGOS, $BASE_KEYCLOAK)" ;;
esac
for ROLE in "$ROLE_PROPRIETAIRE" "$ROLE_KEYCLOAK"; do
  case "$ROLE" in
    '' | *[!a-z0-9_]*) echouer "nom de rôle inattendu : $ROLE" ;;
    *) ;;
  esac
done
if [ -n "$CLE_PRIVEE" ]; then
  case "$CLE_PRIVEE" in
    /* | [A-Za-z]:*) ;;
    *) CLE_PRIVEE="$REPERTOIRE_APPEL/$CLE_PRIVEE" ;;
  esac
  [ -f "$CLE_PRIVEE" ] || echouer "clé privée introuvable : $CLE_PRIVEE"
  CLE_PRIVEE="$(cd "$(dirname "$CLE_PRIVEE")" && pwd)/$(basename "$CLE_PRIVEE")"
fi

# $1 : base. Archive de la base pour l'horodatage, chiffrée de préférence ; chaîne vide s'il n'y en a pas.
archive_de() {
  BASE_CHERCHEE="$1"
  if [ -f "$DEST/$BASE_CHERCHEE-$HORODATAGE$EXTENSION_CHIFFREE" ]; then
    printf '%s\n' "$DEST/$BASE_CHERCHEE-$HORODATAGE$EXTENSION_CHIFFREE"
  elif [ -f "$DEST/$BASE_CHERCHEE-$HORODATAGE$EXTENSION_CLAIRE" ]; then
    printf '%s\n' "$DEST/$BASE_CHERCHEE-$HORODATAGE$EXTENSION_CLAIRE"
  fi
}

# $1 : base ; $2 : archive. Arrêt si l'archive ne se lit pas jusqu'à la fin de l'export (clé exigée si chiffrée).
verifier_archive() {
  BASE_VERIFIEE="$1"
  ARCHIVE_VERIFIEE="$2"
  case "$ARCHIVE_VERIFIEE" in
    *"$EXTENSION_CHIFFREE")
      [ -n "$CLE_PRIVEE" ] || echouer "archive chiffrée de la base $BASE_VERIFIEE : clé privée age attendue en second argument"
      age_disponible || echouer "outil age indisponible (construire l'image : docker compose --profile outils build age)"
      archive_chiffree_valide "$ARCHIVE_VERIFIEE" "$CLE_PRIVEE" \
        || echouer "archive de la base $BASE_VERIFIEE indéchiffrable avec cette clé, illisible ou incomplète : $ARCHIVE_VERIFIEE"
      ;;
    *)
      archive_valide "$ARCHIVE_VERIFIEE" \
        || echouer "archive de la base $BASE_VERIFIEE illisible ou incomplète : $ARCHIVE_VERIFIEE"
      ;;
  esac
}

# $1 : archive. Export compressé de l'archive vers la sortie standard, déchiffré si besoin.
lire_archive() {
  ARCHIVE_LUE="$1"
  case "$ARCHIVE_LUE" in
    *"$EXTENSION_CHIFFREE") dechiffrer "$CLE_PRIVEE" < "$ARCHIVE_LUE" ;;
    *) cat "$ARCHIVE_LUE" ;;
  esac
}

# Archives retenues : celle de la base demandée, obligatoire, ou à défaut celle d'Argos, obligatoire, et celle de
# Keycloak si elle existe. Une base sans archive retenue reste en l'état.
ARCHIVE_ARGOS=""
ARCHIVE_KEYCLOAK=""
if [ "$BASE_SEULE" != "$BASE_KEYCLOAK" ]; then
  ARCHIVE_ARGOS=$(archive_de "$BASE_ARGOS")
  [ -n "$ARCHIVE_ARGOS" ] || echouer "archive introuvable : $DEST/$BASE_ARGOS-$HORODATAGE$EXTENSION_CHIFFREE"
  verifier_archive "$BASE_ARGOS" "$ARCHIVE_ARGOS"
fi
if [ "$BASE_SEULE" != "$BASE_ARGOS" ]; then
  ARCHIVE_KEYCLOAK=$(archive_de "$BASE_KEYCLOAK")
  if [ -n "$ARCHIVE_KEYCLOAK" ]; then
    verifier_archive "$BASE_KEYCLOAK" "$ARCHIVE_KEYCLOAK"
  elif [ -n "$BASE_SEULE" ]; then
    echouer "archive introuvable : $DEST/$BASE_KEYCLOAK-$HORODATAGE$EXTENSION_CHIFFREE"
  else
    echo "Aucune archive $BASE_KEYCLOAK pour $HORODATAGE : la base $BASE_KEYCLOAK reste en l'état."
  fi
fi
if [ -n "$BASE_SEULE" ]; then
  echo "Restauration de la seule base $BASE_SEULE : l'autre base reste en l'état."
fi

SERVICES_ARRETES=oui
$COMPOSE --profile idp-local stop argos keycloak || echouer "arrêt d'Argos et de Keycloak"
$COMPOSE up -d --wait postgres || echouer "démarrage de PostgreSQL"

# $1 : base ; $2 : propriétaire sous lequel les objets sont recréés ; $3 : archive.
restaurer() {
  BASE_RESTAUREE="$1"
  ROLE_RESTAURATION="$2"
  ARCHIVE_RESTAUREE="$3"
  # Chemin donné dans la commande : sous Git Bash (PC Windows), un argument commençant par « / » serait converti.
  $COMPOSE exec -T -e ARGOS_BASE_A_RECREER="$BASE_RESTAUREE" postgres \
    sh -c 'exec sh /docker-entrypoint-initdb.d/initialiser-bases.sh' || echouer "recréation de la base $BASE_RESTAUREE"
  # L'archive est intègre (vérifiée ci-dessus) : le code du pipeline est celui de psql, arrêté à la première erreur.
  if ! lire_archive "$ARCHIVE_RESTAUREE" | gzip -dc \
      | $COMPOSE exec -T -e ARGOS_BASE="$BASE_RESTAUREE" -e ARGOS_ROLE="$ROLE_RESTAURATION" postgres sh -c \
        'psql -X -q -o /dev/null -v ON_ERROR_STOP=1 --single-transaction -U "$POSTGRES_USER" -d "$ARGOS_BASE" \
           -c "SET ROLE \"$ARGOS_ROLE\"" -f -'; then
    echouer "rechargement de la base $BASE_RESTAUREE (transaction annulée, base vide)"
  fi
  echo "Base $BASE_RESTAUREE restaurée depuis $ARCHIVE_RESTAUREE"
}

if [ -n "$ARCHIVE_ARGOS" ]; then
  restaurer "$BASE_ARGOS" "$ROLE_PROPRIETAIRE" "$ARCHIVE_ARGOS"
fi
if [ -n "$ARCHIVE_KEYCLOAK" ]; then
  restaurer "$BASE_KEYCLOAK" "$ROLE_KEYCLOAK" "$ARCHIVE_KEYCLOAK"
fi
echo "Restauration terminée. Démarrez Keycloak puis Argos : docker compose --profile idp-local up -d keycloak," \
  "puis docker compose up -d argos (sans Keycloak local : docker compose up -d)."
