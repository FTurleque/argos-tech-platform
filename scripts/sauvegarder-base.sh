#!/bin/sh
# Sauvegarde des bases de la plateforme (ADR-0026 ; EXP-01 à EXP-03, EXP-20) : la base d'Argos et, si elle existe dans
# l'instance, la base keycloak, chacune dans une archive chiffrée horodatée (même horodatage), restaurable seule.
#
# Chaque export compressé est chiffré par age dans le tube, avec la clé publique ARGOS_BACKUP_CLE_PUBLIQUE (destinataire
# age « age1… ») : aucun octet en clair n'est écrit dans le dossier des sauvegardes, et seule la clé privée, gardée
# hors du NAS, permet de relire une archive. Le flux en clair est contrôlé au passage (intégrité gzip et fin d'export) ;
# l'archive chiffrée est écrite dans un fichier temporaire, renommée si tout a réussi, puis accompagnée de sa somme
# SHA-256 (<archive>.sha256, vérifiable sans la clé par « sha256sum -c »). age tourne dans le conteneur du service
# « age » de compose.yaml (image argos-age, construite au premier usage).
#
# La rotation (ARGOS_BACKUP_KEEP archives par base, chiffrées et en clair confondues, ordonnées par l'horodatage du
# nom) n'a lieu qu'après le succès de toutes les bases. En cas d'échec, le script sort avec un code non nul en nommant
# la base, sans laisser d'archive invalide ni en supprimer aucune. Sans clé publique valide ou sans age, il s'arrête
# avant tout export. Archives en 0600 et dossier en 0700, quel que soit le masque du système : le dossier des
# sauvegardes est réservé à ce script. Un fichier « .partiel » laissé par une exécution interrompue brutalement est
# supprimé au démarrage.
#
# PC : sh scripts/sauvegarder-base.sh
# NAS : tâche planifiée DSM (utilisateur root) : sh /volume1/docker/argos/scripts/sauvegarder-base.sh
# Restauration : scripts/restaurer-base.sh, avec la clé privée.
set -eu
umask 077

cd "$(dirname "$0")/.."
. ./scripts/sauvegarde-commun.sh
charger_configuration

ARCHIVES_CONSERVEES_PAR_DEFAUT=14
NOMBRE_CONSERVE=$(reglage ARGOS_BACKUP_KEEP "$ARCHIVES_CONSERVEES_PAR_DEFAUT")
CLE_PUBLIQUE=$(reglage ARGOS_BACKUP_CLE_PUBLIQUE "")
NIVEAU_COMPRESSION=6
PARTIEL=""
ECRITES=""
TRAVAIL=""

echouer() {
  echo "Sauvegarde en échec : $1. Aucune sauvegarde existante n'a été supprimée." >&2
  exit 1
}

nettoyer() {
  if [ -n "$PARTIEL" ]; then
    rm -f "$PARTIEL"
  fi
  if [ -n "$TRAVAIL" ]; then
    rm -rf "$TRAVAIL"
  fi
}
trap nettoyer EXIT
trap 'exit "$CODE_INTERRUPTION"' INT TERM

case "$NOMBRE_CONSERVE" in
  '' | *[!0-9]* | 0) echouer "ARGOS_BACKUP_KEEP doit être un entier positif (valeur lue : $NOMBRE_CONSERVE)" ;;
  *) ;;
esac
case "$CLE_PUBLIQUE" in
  '') echouer "ARGOS_BACKUP_CLE_PUBLIQUE absente : renseigner le destinataire age (clé publique « age1… »)" ;;
  age1*[!a-z0-9]* | age1) echouer "ARGOS_BACKUP_CLE_PUBLIQUE illisible : clé publique age « age1… » attendue" ;;
  age1*) ;;
  *) echouer "ARGOS_BACKUP_CLE_PUBLIQUE illisible : clé publique age « age1… » attendue" ;;
esac
age_disponible || echouer "outil age indisponible (construire l'image : docker compose --profile outils build age)"

mkdir -p "$DEST"
chmod 700 "$DEST"
rm -f "$DEST"/*"$EXTENSION_CLAIRE".partiel "$DEST"/*"$EXTENSION_CHIFFREE".partiel
# Dossier de travail privé, hors du dossier des sauvegardes : il ne reçoit que le tube nommé du contrôle et des codes
# de retour, jamais l'export.
TRAVAIL=$(mktemp -d)
HORODATAGE=$(date +%Y%m%d-%H%M%S)

# $1 : base. Export compressé par pg_dump dans le conteneur postgres, copié par tee vers le contrôle du flux en clair
# (tube nommé) et chiffré par age vers le fichier partiel. Chaque étape écrit son code de retour hors du tube.
exporter() {
  BASE_EXPORTEE="$1"
  ARCHIVE="$DEST/$BASE_EXPORTEE-$HORODATAGE$EXTENSION_CHIFFREE"
  PARTIEL="$ARCHIVE.partiel"
  rm -f "$TRAVAIL/flux" "$TRAVAIL/code-export" "$TRAVAIL/code-controle"
  mkfifo "$TRAVAIL/flux"
  { if flux_valide < "$TRAVAIL/flux"; then echo 0; else echo 1; fi > "$TRAVAIL/code-controle"; } &
  CONTROLE=$!
  CODE_CHIFFREMENT=0
  { $COMPOSE exec -T -e ARGOS_BASE="$BASE_EXPORTEE" -e ARGOS_COMPRESSION="$NIVEAU_COMPRESSION" postgres \
      sh -c 'pg_dump -U "$POSTGRES_USER" -d "$ARGOS_BASE" --no-owner --compress="$ARGOS_COMPRESSION"'; \
    echo "$?" > "$TRAVAIL/code-export"; } \
    | tee "$TRAVAIL/flux" | chiffrer "$CLE_PUBLIQUE" > "$PARTIEL" || CODE_CHIFFREMENT=$?
  wait "$CONTROLE" || true
  if [ "$(cat "$TRAVAIL/code-export" 2>/dev/null)" != 0 ]; then
    echouer "export de la base $BASE_EXPORTEE"
  fi
  if [ "$(cat "$TRAVAIL/code-controle" 2>/dev/null)" != 0 ]; then
    echouer "archive de la base $BASE_EXPORTEE illisible ou incomplète"
  fi
  if [ "$CODE_CHIFFREMENT" != 0 ] || [ ! -s "$PARTIEL" ]; then
    echouer "chiffrement de l'archive de la base $BASE_EXPORTEE"
  fi
  mv "$PARTIEL" "$ARCHIVE"
  PARTIEL=""
  (cd "$DEST" && sha256sum "$(basename "$ARCHIVE")" > "$(basename "$ARCHIVE").sha256")
  ECRITES="$ECRITES $BASE_EXPORTEE"
  echo "Sauvegarde écrite : $ARCHIVE"
}

# $1 : base. Garde ses NOMBRE_CONSERVE archives les plus récentes, chiffrées et en clair confondues (l'horodatage du nom les
# ordonne), et supprime les autres avec leur somme SHA-256.
tourner() {
  BASE_TOURNEE="$1"
  ls -1 "$DEST/$BASE_TOURNEE"-*"$EXTENSION_CLAIRE" "$DEST/$BASE_TOURNEE"-*"$EXTENSION_CHIFFREE" 2>/dev/null \
    | sort -r | tail -n +"$((NOMBRE_CONSERVE + 1))" | while IFS= read -r ANCIENNE; do
      rm -f "$ANCIENNE" "$ANCIENNE.sha256"
    done
}

exporter "$BASE_ARGOS"

CODE_PRESENCE=0
base_existe "$BASE_KEYCLOAK" || CODE_PRESENCE=$?
case "$CODE_PRESENCE" in
  0) exporter "$BASE_KEYCLOAK" ;;
  1) echo "Base $BASE_KEYCLOAK absente de l'instance : rien à sauvegarder pour Keycloak." ;;
  *) echouer "recherche de la base $BASE_KEYCLOAK" ;;
esac

for BASE in $ECRITES; do
  tourner "$BASE"
done
echo "Sauvegarde terminée ($HORODATAGE)."
