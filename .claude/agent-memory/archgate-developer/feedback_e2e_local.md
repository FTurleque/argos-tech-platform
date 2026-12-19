---
name: e2e-local-sequence
description: Campagnes E2E locales — un seul Vite à la fois (banc 5174 et pile E2E se verrouillent), Keycloak de test sur 8181, restaurer e2e/resultats avant commit
metadata:
  type: feedback
---

Lancer le banc d'accessibilité (`playwright -c accessibilite.config.ts`) et une campagne `scripts/lancer.mjs` l'un après l'autre, jamais ensemble : Vite refuse un second serveur du même projet (« Found another Vite dev process »), et la campagne échoue avant tout test. Sur le poste, la pile installée tient 8180 : Keycloak de test sur 8181 (`_DEV_QUARKUS_KEYCLOAK_DEVSERVICES_PORT=8181`, `_DEV_ARGOS_UI_OIDC_EMETTEUR` et `ARGOS_E2E_EMETTEUR` sur `http://localhost:8181/realms/argos`). Les campagnes réécrivent les images suivies de `e2e/resultats/` : `git checkout -- e2e/resultats` avant `git add -A`.

**Why:** campagne perdue le 2026-12-11 par le verrou Vite ; images de résultats indexées par mégarde évitées de justesse.
**How to apply:** avant toute campagne E2E locale ou tout commit après une campagne.

Voir [[feedback_maven_partage]].

Captures du guide : choisir les parcours par nom de fichier (`-- --project=captures guide.spec.ts`), pas par `-g "a|b"`, dont les alternatives accentuées ne sont pas retenues sous Windows. Le projet `captures` réécrit toutes les images de `argos-ui/src/assets/guide/` : ne garder que celle de l'écran modifié, restaurer les autres.

Les parcours s'enchaînent vite : `/me/veille` refuse au-delà de 60 requêtes par minute et par compte, et les parcours de jules s'additionnent (429 vu en CI seulement). Réutiliser la réponse reçue par la page (`page.waitForResponse`) plutôt que relire l'API.

Dans un parcours, `page.reload()` ferme la session (jetons en mémoire, SEC-0057) : recharger puis cliquer « Se connecter ». Sous Windows, `-g` ne retient aucun motif accentué, quel que soit le projet : filtrer par fichier ou par un mot sans accent. Un écran nouveau passe par `auditerZone` avant d'être dit accessible : les champs de date et les `<summary>` ont des contours de focus natifs que les tests Vitest ne voient pas.
