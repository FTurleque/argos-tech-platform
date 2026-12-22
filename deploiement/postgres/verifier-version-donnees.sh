#!/bin/sh
# Garde de version des données du service postgres (EXP-27, SEC-0055).
#
# Point d'entrée du conteneur postgres (compose.yaml) : vérifie le volume, puis passe la main au point d'entrée de
# l'image officielle avec les mêmes arguments. À partir de PostgreSQL 18, l'image range ses données dans un dossier
# propre à sa version majeure (PGDATA = /var/lib/postgresql/<majeure>/docker) et initialise une base vide quand ce
# dossier est vide. Sur un volume qui ne porte que les données d'une autre version majeure, le serveur démarrerait
# donc sur une base vide, sans erreur. Ce script refuse ce démarrage :
#   - PGDATA contient des données : leur version (PG_VERSION) doit être celle de l'image ;
#   - PGDATA est vide : aucun autre dossier de données du volume (<majeure>/docker, ou data pour les versions
#     antérieures à 18) ne doit porter de PG_VERSION.
# Il ne fait que lire le volume. Un refus rend un code non nul, avec un message sur la sortie d'erreur ; la montée de
# version majeure suit la procédure du guide de déploiement.
set -eu

RACINE_DONNEES=/var/lib/postgresql
GUIDE='docs/user/deploiement/synology-et-pc.md, section « Monter de version majeure de PostgreSQL »'
VERSION_IMAGE="${PG_MAJOR:?PG_MAJOR absent : image postgres officielle attendue}"
DONNEES_IMAGE="${PGDATA:?PGDATA absent : image postgres officielle attendue}"

# $1 : fichier PG_VERSION lisible ; écrit la version qu'il déclare.
version_declaree() {
  FICHIER_LU="$1"
  tr -d '[:space:]' < "$FICHIER_LU"
}

# $1 : dossier de données trouvé ; $2 : version qu'il déclare.
refuser() {
  DOSSIER_TROUVE="$1"
  VERSION_DOSSIER="$2"
  echo "Démarrage refusé : le volume contient des données PostgreSQL $VERSION_DOSSIER ($DOSSIER_TROUVE)," \
    "et l'image est en version $VERSION_IMAGE." >&2
  echo "Aucune base n'a été créée ni modifiée. Pour monter de version majeure, suivez $GUIDE ;" >&2
  echo "sinon, revenez à l'image postgres:$VERSION_DOSSIER." >&2
  exit 1
}

# $1 : fichier PG_VERSION présent mais illisible.
refuser_illisible() {
  FICHIER_ILLISIBLE="$1"
  echo "Démarrage refusé : $FICHIER_ILLISIBLE est illisible ; la version des données ne peut pas être vérifiée." >&2
  echo "Aucune base n'a été créée ni modifiée." >&2
  exit 1
}

# $1 : fichier PG_VERSION d'un dossier de données ; refuse s'il est illisible ou déclare une autre version.
verifier_version() {
  FICHIER_VERSION_LU="$1"
  if [ ! -r "$FICHIER_VERSION_LU" ]; then
    refuser_illisible "$FICHIER_VERSION_LU"
  fi
  VERSION_TROUVEE=$(version_declaree "$FICHIER_VERSION_LU")
  if [ "$VERSION_TROUVEE" != "$VERSION_IMAGE" ]; then
    refuser "$(dirname "$FICHIER_VERSION_LU")" "$VERSION_TROUVEE"
  fi
}

if [ -e "$DONNEES_IMAGE/PG_VERSION" ]; then
  verifier_version "$DONNEES_IMAGE/PG_VERSION"
else
  for FICHIER_VERSION in "$RACINE_DONNEES"/*/docker/PG_VERSION "$RACINE_DONNEES/data/PG_VERSION"; do
    # Un motif sans correspondance reste tel quel : il ne désigne aucun fichier.
    if [ -e "$FICHIER_VERSION" ]; then
      verifier_version "$FICHIER_VERSION"
    fi
  done
fi

exec docker-entrypoint.sh "$@"
