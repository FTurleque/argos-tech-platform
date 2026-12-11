---
name: env-example-pilote
description: en session pilotée, `.env.example` tombe sous l'interdit « .env.* » — ni lecture ni écriture, même par script ; préférer une propriété sans variable ARGOS_*
metadata:
  type: feedback
---

En session pilotée par un coordinateur, la consigne « ne lis jamais `.env` ni `.env.*` » couvre aussi `.env.example` : ne pas le lire ni le modifier, même par un script Python ou `sed`.

**Why:** le 2026-12-11 (changement `fiabiliser-resumes-ia`), une variable `ARGOS_IA_JETONS_SORTIE_MAX` a été ajoutée par script à `.env.example`, puis annulée par `git checkout` : contourner un interdit par un autre outil reste un contournement.

**How to apply:** pour un réglage nouveau, préférer une propriété `argos.*` sans interpolation `${ARGOS_*}` (comme `argos.ia.taille-max-entree`) : `verifier-configuration.mjs` n'exige alors ni `.env.example` ni `compose.yaml`. Si une variable `ARGOS_*` est vraiment nécessaire, la consigner comme question au coordinateur. Voir [[feedback-decisions]].
