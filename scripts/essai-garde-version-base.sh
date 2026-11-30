#!/bin/sh
# Essai de la garde de version des données du service postgres (EXP-27-S1 à S3), exécuté par l'intégration continue.
#
#   sh scripts/essai-garde-version-base.sh
#
# Démarre l'image postgres de compose.yaml, durcie comme le service (lecture seule, sans capacité, utilisateur
# postgres), avec deploiement/postgres/verifier-version-donnees.sh pour point d'entrée, sur des volumes jetables propres
# à l'essai, en authentification « trust » comme toute base jetable (aucun mot de passe) :
#   - volume vide : la base est initialisée (S3) ;
#   - même volume, nouveau conteneur : la base démarre sur ses données, rien n'est recréé (S1) ;
#   - volume qui ne porte que les données d'une autre version majeure (disposition 18 et suivantes, puis disposition
#     antérieure « data ») : démarrage refusé, code non nul, message qui nomme les deux versions, aucun dossier créé
#     (S2).
# Seuls les conteneurs et volumes nommés argos-essai-garde-<pid> sont créés, puis supprimés à la fin : la pile réelle
# n'est pas touchée. Code de sortie non nul si un contrôle échoue, 2 si Docker est absent.
set -eu

RACINE=$(cd "$(dirname "$0")/.." && pwd)
if ! docker version >/dev/null 2>&1; then
  echo "Essai impossible : Docker est requis." >&2
  exit 2
fi
# Docker Desktop sous Windows (Git Bash) attend un chemin Windows pour un montage ; pwd -W le donne.
if CHEMIN_WINDOWS=$(cd "$RACINE" && pwd -W 2>/dev/null); then
  RACINE_HOTE="$CHEMIN_WINDOWS"
else
  RACINE_HOTE="$RACINE"
fi
export MSYS_NO_PATHCONV=1

IMAGE=$(sed -n 's/^    image: \(postgres:[^[:space:]]*\)[[:space:]]*$/\1/p' "$RACINE/compose.yaml" | head -n 1)
if [ -z "$IMAGE" ]; then
  echo "Essai impossible : aucune image postgres:<version> dans compose.yaml." >&2
  exit 2
fi
VERSION_IMAGE=$(echo "$IMAGE" | sed 's/^postgres:\([0-9]*\).*/\1/')
AUTRE_VERSION=$((VERSION_IMAGE - 1))
ANCIENNE_VERSION=16
GARDE_CONTENEUR=/usr/local/lib/argos/verifier-version-donnees.sh
PREFIXE="argos-essai-garde-$$"
TENTATIVES_DISPONIBILITE=60
ECHECS=0
SORTIE=$(mktemp)

nettoyer() {
  for SUFFIXE in vide reprise autre ancienne; do
    docker rm -f "$PREFIXE-$SUFFIXE" >/dev/null 2>&1 || true
  done
  for SUFFIXE in vide autre ancienne; do
    docker volume rm "$PREFIXE-$SUFFIXE" >/dev/null 2>&1 || true
  done
  rm -f "$SORTIE"
}
trap nettoyer EXIT
trap 'exit 130' INT TERM

reussi() { echo "  ok    $1"; }
rate() {
  echo "  ÉCHEC $1" >&2
  sed 's/^/          | /' "$SORTIE" | tail -n 5 >&2
  ECHECS=$((ECHECS + 1))
}

# $1 : nom du conteneur ; $2 : volume ; $3 (facultatif) : « -d » pour démarrer en arrière-plan.
lancer() {
  NOM_CONTENEUR="$1"
  VOLUME="$2"
  shift 2
  docker run "$@" --name "$NOM_CONTENEUR" --user postgres --read-only --tmpfs /tmp --tmpfs /var/run/postgresql \
    --cap-drop ALL --security-opt no-new-privileges:true -e POSTGRES_HOST_AUTH_METHOD=trust \
    --mount "type=volume,source=$VOLUME,target=/var/lib/postgresql" \
    --mount "type=bind,source=$RACINE_HOTE/deploiement/postgres/verifier-version-donnees.sh,target=$GARDE_CONTENEUR,readonly" \
    --entrypoint sh "$IMAGE" "$GARDE_CONTENEUR" postgres
}

# $1 : nom du conteneur ; code nul quand le serveur accepte les connexions.
attendre_disponible() {
  TENTATIVE=0
  while [ "$TENTATIVE" -lt "$TENTATIVES_DISPONIBILITE" ]; do
    if docker exec "$1" pg_isready -U postgres -q >/dev/null 2>&1; then
      return 0
    fi
    TENTATIVE=$((TENTATIVE + 1))
    sleep 1
  done
  docker logs "$1" > "$SORTIE" 2>&1 || true
  return 1
}

# $1 : volume ; $2 : commande shell exécutée sur le volume, sous l'utilisateur postgres.
sur_volume() {
  docker run --rm --user postgres --mount "type=volume,source=$1,target=/var/lib/postgresql" --entrypoint sh \
    "$IMAGE" -c "$2"
}

# $1 : volume ; $2 : dossier de données, relatif au volume ; $3 : version écrite dans son PG_VERSION.
preparer_donnees() {
  docker volume create "$1" >/dev/null
  sur_volume "$1" "mkdir -p /var/lib/postgresql/$2 && echo $3 > /var/lib/postgresql/$2/PG_VERSION"
}

# $1 : nom du conteneur ; code nul quand il s'est arrêté avant le délai, avec un code de sortie non nul ; sa sortie
# est recopiée dans $SORTIE.
arrete_en_echec() {
  TENTATIVE=0
  while [ "$(docker inspect -f '{{.State.Running}}' "$1")" = true ]; do
    TENTATIVE=$((TENTATIVE + 1))
    if [ "$TENTATIVE" -ge "$TENTATIVES_DISPONIBILITE" ]; then
      docker logs "$1" > "$SORTIE" 2>&1 || true
      return 1
    fi
    sleep 1
  done
  docker logs "$1" > "$SORTIE" 2>&1 || true
  [ "$(docker inspect -f '{{.State.ExitCode}}' "$1")" != 0 ]
}

# $1 : libellé ; $2 : volume ; $3 : conteneur ; $4 : version des données préparées.
verifier_refus() {
  if ! lancer "$3" "$2" -d > "$SORTIE" 2>&1; then
    rate "$1 : conteneur non lancé"
    return
  fi
  if ! arrete_en_echec "$3"; then
    rate "$1 : démarrage accepté"
    return
  fi
  if ! grep -q "données PostgreSQL $4" "$SORTIE" || ! grep -q "version $VERSION_IMAGE" "$SORTIE"; then
    rate "$1 : refus sans les deux versions dans le message"
    return
  fi
  if sur_volume "$2" "test -e /var/lib/postgresql/$VERSION_IMAGE" >/dev/null 2>&1; then
    rate "$1 : dossier de données $VERSION_IMAGE créé malgré le refus"
    return
  fi
  reussi "$1 : démarrage refusé, versions $4 et $VERSION_IMAGE nommées, aucun dossier créé"
}

echo "Garde de version des données ($IMAGE)"

docker volume create "$PREFIXE-vide" >/dev/null
if lancer "$PREFIXE-vide" "$PREFIXE-vide" -d > "$SORTIE" 2>&1 && attendre_disponible "$PREFIXE-vide" \
  && docker exec "$PREFIXE-vide" psql -U postgres -q -c 'CREATE DATABASE marque_essai' > "$SORTIE" 2>&1; then
  reussi "EXP-27-S3 : volume vide initialisé"
else
  rate "EXP-27-S3 : volume vide non initialisé"
fi
docker rm -f "$PREFIXE-vide" >/dev/null 2>&1 || true

if lancer "$PREFIXE-reprise" "$PREFIXE-vide" -d > "$SORTIE" 2>&1 && attendre_disponible "$PREFIXE-reprise" \
  && docker exec "$PREFIXE-reprise" psql -U postgres -tA -c "SELECT 1 FROM pg_database WHERE datname = 'marque_essai'" \
    > "$SORTIE" 2>&1 && grep -qx 1 "$SORTIE"; then
  reussi "EXP-27-S1 : même version majeure, base reprise avec ses données"
else
  rate "EXP-27-S1 : base non reprise sur ses données"
fi

preparer_donnees "$PREFIXE-autre" "$AUTRE_VERSION/docker" "$AUTRE_VERSION"
verifier_refus "EXP-27-S2 (dossier $AUTRE_VERSION/docker)" "$PREFIXE-autre" "$PREFIXE-autre" "$AUTRE_VERSION"

preparer_donnees "$PREFIXE-ancienne" data "$ANCIENNE_VERSION"
verifier_refus "EXP-27-S2 (dossier data)" "$PREFIXE-ancienne" "$PREFIXE-ancienne" "$ANCIENNE_VERSION"

if [ "$ECHECS" -gt 0 ]; then
  echo "$ECHECS contrôle(s) en échec." >&2
  exit 1
fi
echo "Garde de version des données : tous les contrôles ont réussi."
