# syntax=docker/dockerfile:1
# Outil de chiffrement des sauvegardes (EXP-20, AUD-SEC-07) : age, de Filippo Valsorda (https://age-encryption.org,
# licence BSD-3-Clause), installé depuis le dépôt « community » d'Alpine Linux, dont les paquets sont signés par
# Alpine et vérifiés par apk. Lancé par scripts/sauvegarder-base.sh (chiffrement vers la clé publique) et
# scripts/restaurer-base.sh (déchiffrement avec la clé privée montée en lecture seule), par
# « docker compose run --rm -T age » : jamais démarré par « docker compose up » (profil « outils »).
# Version d'Alpine suivie par Renovate ; reconstruire l'image après une mise à jour (docker compose --profile outils
# build age). La version d'age installée est affichée à la construction.
FROM alpine:3.24
RUN apk add --no-cache age && age --version
# Utilisateur sans privilège par défaut ; la restauration lance le conteneur sous l'utilisateur qui détient la clé.
USER 65534:65534
ENTRYPOINT ["age"]
