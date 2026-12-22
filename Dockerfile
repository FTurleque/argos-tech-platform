# syntax=docker/dockerfile:1
# Image unique d'Argos : IHM Vue.js 3 + API Quarkus (GEN-0026).
# Construite pour x86-64 : Synology DS1522+ (AMD Ryzen R1600) et PC.
# Images de base épinglées par tag, sans empreinte (digest) : décision H2 du porteur du projet,
# 2026-11-19 (docs/user/deploiement/synology-et-pc.md, « Images de base »).

# 1. IHM : servie par le même serveur, donc appels API relatifs (VITE_ARGOS_API_URL vide).
FROM node:22-slim AS ui
WORKDIR /src/argos-ui
COPY argos-ui/package.json argos-ui/package-lock.json ./
# --ignore-scripts, comme toutes les installations npm de l'intégration continue (integration-continue.yml) : aucun
# script d'installation des paquets ne s'exécute pendant la construction de l'image.
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY argos-ui/ ./
ENV VITE_ARGOS_API_URL=
RUN npm run build
# Licences des dépendances npm livrées (AUD-DEP-19, ADR-0021 points 4 et 6) : le build échoue sur une licence non
# admise ; l'avis (vue, vue-router, polices… avec leurs textes) rejoint /opt/argos/licenses.
COPY scripts/verifier-licences-npm.mjs ../scripts/
COPY argos-server/licenses ../argos-server/licenses
RUN node ../scripts/verifier-licences-npm.mjs --paquet . --sortie /src/THIRD-PARTY-npm.txt

# Dépôt Maven fourni à la construction. Vide ici : toutes les dépendances viennent de Maven Central. L'intégration
# continue remplace cet étage par le dépôt restauré de son cache (« docker build --build-context depot-maven=<dossier> »,
# arc42 §8.11).
FROM scratch AS depot-maven

# 2. Serveur : l'IHM est copiée dans les ressources statiques de Quarkus.
#    Les tests demandent Docker (base jetable) : ils se lancent hors de l'image avec « mvn verify ».
FROM maven:3.10-eclipse-temurin-17 AS server
WORKDIR /src/argos-server
# Node.js, pour le contrôle des licences : binaire de l'étage « ui » (image officielle node:22-slim,
# licence MIT), si bien que la version de Node n'est écrite qu'une fois.
COPY --from=ui /usr/local/bin/node /usr/local/bin/node
# Les versions viennent du pom.xml : le dépôt fourni évite des téléchargements sans changer l'image livrée, dont cet
# étage ne fait pas partie.
COPY --from=depot-maven / /root/.m2/repository/
COPY argos-server/pom.xml ./
RUN mvn -B -P licences dependency:go-offline
# Contrôle des licences des dépendances livrées (décision G2 du porteur du projet, 2026-11-19 ;
# ADR-0021 points 4 et 6) : profil « licences » (inventaire CycloneDX, puis
# scripts/verifier-licences-serveur.mjs). Le build de l'image échoue si une dépendance n'a aucune
# licence déclarée ou porte une licence non admise ; target/THIRD-PARTY.txt est produit. Le script copie
# aussi dans target/licenses/ les textes versionnés (argos-server/licenses/) des licences retenues :
# Apache-2.0, MIT, BSD (variantes présentes) et EPL-2.0 (décision H1 du porteur du projet, 2026-11-19),
# ainsi que la licence de JDOM (décision du porteur du projet du 2026-11-19, consignée dans argos-server/README.md).
COPY argos-server/licenses ./licenses
COPY scripts/verifier-licences-serveur.mjs ../scripts/
RUN mvn -B -P licences validate
COPY argos-server/src ./src
COPY --from=ui /src/argos-ui/dist ./src/main/resources/META-INF/resources
RUN mvn -B package -DskipTests

# 3. Exécution : JRE 17 seul, utilisateur non privilégié.
#    Le code de l'application (quarkus-app) et /opt/argos/licenses appartiennent à root : l'utilisateur
#    d'exécution les lit sans pouvoir les modifier (EXP-12). /opt/argos/licenses : avis NOTICE du serveur,
#    liste générée des dépendances tierces, de leurs licences, des titulaires des droits et des adresses du
#    code source EPL-2.0 (THIRD-PARTY.txt), textes des licences retenues (Apache-2.0, MIT, MIT-0,
#    BSD-2-Clause, BSD-3-Clause, EPL-2.0, JDOM) et avis des dépendances npm de l'IHM avec leurs textes
#    (THIRD-PARTY-npm.txt), dossier en 0755 et avis en 0444.
FROM eclipse-temurin:17-jre
WORKDIR /opt/argos
# Répertoire des archives OSV de l'amorçage (COL-13, EXP-18), propriété de l'utilisateur d'exécution : le volume nommé
# argos-sync de compose.yaml y est monté et en reprend le propriétaire à sa création.
RUN useradd --system --uid 1001 --no-create-home argos && mkdir -m 0755 licenses \
    && mkdir -p -m 0700 /var/lib/argos/osv && chown -R argos:argos /var/lib/argos
COPY --from=server /src/argos-server/target/quarkus-app/ ./
COPY --chmod=0444 argos-server/NOTICE ./licenses/
COPY --from=server --chmod=0444 /src/argos-server/target/THIRD-PARTY.txt /src/argos-server/target/licenses/ ./licenses/
COPY --from=ui --chmod=0444 /src/THIRD-PARTY-npm.txt ./licenses/
USER 1001
EXPOSE 8080
# Tas à 60 % du plafond mémoire du conteneur, le reste pour la pile, le métaspace et les tampons ; arrêt du
# processus sur OutOfMemoryError, que la politique de redémarrage relance (EXP-10).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError -Djava.util.logging.manager=org.jboss.logmanager.LogManager"
# Contrôle de santé sans outil ajouté (EXP-09) : requête sur /q/health/ready par /dev/tcp de bash ; sain si
# le serveur répond 200, non sain s'il répond 503 (base injoignable, par exemple) ou ne répond pas.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=4 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/localhost/8080 \
&& printf 'GET /q/health/ready HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n' >&3 \
&& head -n 1 <&3 | grep -q ' 200 '"]
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar quarkus-run.jar"]
