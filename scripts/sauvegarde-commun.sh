# Fonctions communes à sauvegarder-base.sh et restaurer-base.sh, lues par « . » depuis le dossier du déploiement.
# POSIX sh : le shell des tâches planifiées de DSM n'est pas garanti bash, donc aucun pipefail ; chaque code de retour
# utile est lu hors pipeline.

# Ligne écrite par pg_dump à la fin d'un export complet, recherchée dans les dernières lignes de l'archive.
FIN_EXPORT='-- PostgreSQL database dump complete'
LIGNES_FIN_EXPORT=8
# Même nom que BASE_KEYCLOAK de deploiement/postgres/initialiser-bases.sh (création des bases, côté conteneur).
BASE_KEYCLOAK=keycloak
# Code de sortie d'un script interrompu (Ctrl+C ou arrêt demandé), selon la convention des shells.
CODE_INTERRUPTION=130
# Archives chiffrées par age (EXP-20) : <base>-<horodatage>.sql.gz.age ; les archives .sql.gz en clair écrites avant
# le chiffrement restent lisibles par la restauration jusqu'à leur retrait par la rotation.
EXTENSION_CLAIRE=.sql.gz
EXTENSION_CHIFFREE=.sql.gz.age
# Emplacement de la clé privée dans le conteneur age pendant une restauration (montage en lecture seule).
CLE_PRIVEE_CONTENEUR=/run/cle-age

# $1 : nom ; $2 : valeur par défaut. Valeur de l'environnement, sinon dernière ligne « NOM=valeur » du .env, sinon
# défaut. Le .env est lu comme du texte, jamais exécuté : un mot de passe qui contient « $ », « ; » ou une espace ne
# change pas la lecture des autres réglages. Les guillemets ou apostrophes qui entourent la valeur sont retirés.
reglage() {
  NOM_REGLAGE="$1"
  DEFAUT_REGLAGE="$2"
  VALEUR=$(printenv "$NOM_REGLAGE" || true)
  if [ -z "$VALEUR" ] && [ -f .env ]; then
    VALEUR=$(grep -E "^$NOM_REGLAGE=" .env | tail -n 1 | cut -d= -f2- | sed -e 's/^"\(.*\)"$/\1/' -e "s/^'\(.*\)'\$/\1/")
  fi
  printf '%s\n' "${VALEUR:-$DEFAUT_REGLAGE}"
}

charger_configuration() {
  DEST=$(reglage ARGOS_BACKUP_DIR ./sauvegardes)
  BASE_ARGOS=$(reglage ARGOS_DB_NAME argos)
  if docker compose version >/dev/null 2>&1; then
    COMPOSE="docker compose"
  else
    COMPOSE="docker-compose"
  fi
}

# Vrai si l'outil age du service « age » de compose.yaml répond (image argos-age construite ou constructible).
age_disponible() {
  $COMPOSE run --rm -T age --version >/dev/null 2>&1
}

# $1 : destinataire age (clé publique). Chiffre l'entrée standard vers la sortie standard, dans le conteneur age.
chiffrer() {
  DESTINATAIRE_AGE="$1"
  $COMPOSE run --rm -T age --encrypt --recipient "$DESTINATAIRE_AGE"
}

# $1 : fichier de la clé privée age, sur le poste qui restaure. Déchiffre l'entrée standard vers la sortie standard ;
# la clé est montée en lecture seule dans le conteneur et lue sous l'utilisateur courant, son propriétaire.
# MSYS_NO_PATHCONV : sous Git Bash (PC Windows), le chemin du conteneur ne doit pas être converti.
dechiffrer() {
  CLE_HOTE="$1"
  if command -v cygpath >/dev/null 2>&1; then
    CLE_HOTE=$(cygpath -w "$CLE_HOTE")
  fi
  MSYS_NO_PATHCONV=1 $COMPOSE run --rm -T --user "$(id -u):$(id -g)" -v "$CLE_HOTE:$CLE_PRIVEE_CONTENEUR:ro" age \
    --decrypt --identity "$CLE_PRIVEE_CONTENEUR"
}

# Entrée standard : export compressé par gzip. Vrai si le flux est un gzip intègre qui contient un export allé à son
# terme. Seules les dernières lignes de l'export transitent par tail et grep, rien n'est écrit sur disque.
flux_valide() {
  CODE_GZIP_FICHIER=$(mktemp)
  { gzip -dc; echo "$?" > "$CODE_GZIP_FICHIER"; } | tail -n "$LIGNES_FIN_EXPORT" | grep -qF -- "$FIN_EXPORT"
  CODE_FIN=$?
  CODE_GZIP=$(cat "$CODE_GZIP_FICHIER")
  rm -f "$CODE_GZIP_FICHIER"
  [ "$CODE_FIN" = 0 ] && [ "$CODE_GZIP" = 0 ]
}

# $1 : archive en clair (.sql.gz). Vrai si l'archive est un gzip intègre qui contient un export allé à son terme.
archive_valide() {
  ARCHIVE_CONTROLEE="$1"
  flux_valide < "$ARCHIVE_CONTROLEE"
}

# $1 : archive chiffrée (.sql.gz.age) ; $2 : fichier de la clé privée. Vrai si l'archive se déchiffre avec cette clé
# et contient un export intègre allé à son terme.
archive_chiffree_valide() {
  ARCHIVE_CONTROLEE="$1"
  CLE_CONTROLE="$2"
  CODE_DECHIFFREMENT_FICHIER=$(mktemp)
  { dechiffrer "$CLE_CONTROLE" < "$ARCHIVE_CONTROLEE" 2>/dev/null; echo "$?" > "$CODE_DECHIFFREMENT_FICHIER"; } | flux_valide
  CODE_FLUX=$?
  CODE_DECHIFFREMENT=$(cat "$CODE_DECHIFFREMENT_FICHIER")
  rm -f "$CODE_DECHIFFREMENT_FICHIER"
  [ "$CODE_FLUX" = 0 ] && [ "$CODE_DECHIFFREMENT" = 0 ]
}

# $1 : base. Code 0 si la base existe dans l'instance, 1 si elle est absente, 2 si l'instance ne répond pas.
base_existe() {
  BASE_CHERCHEE="$1"
  if ! PRESENCE=$(printf "SELECT 1 FROM pg_database WHERE datname = :'base';\n" \
      | $COMPOSE exec -T -e ARGOS_BASE="$BASE_CHERCHEE" postgres \
        sh -c 'psql -X -tA -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d postgres -v base="$ARGOS_BASE"'); then
    return 2
  fi
  [ "$PRESENCE" = 1 ]
}
