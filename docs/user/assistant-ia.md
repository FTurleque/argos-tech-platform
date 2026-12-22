# Assistant IA (MCP)

ARGOS répond aux assistants compatibles MCP, comme Claude Code. L'assistant peut vérifier une dépendance ou une échéance avant de proposer du code. Il lit ce que vous pouvez lire, et ne modifie rien.

## Connecter l'assistant

Il vous faut un compte ARGOS et deux adresses, à demander à l'exploitant : celle du portail et l'émetteur public.

1. **Demandez un code**, dans un terminal qui dispose de `curl` :

   ```bash
   KC=https://auth.votre-domaine/realms/argos
   curl -s -d client_id=argos-mcp -d scope=openid "$KC/protocol/openid-connect/auth/device"
   ```

2. **Approuvez.** Ouvrez l'adresse `verification_uri_complete` de la réponse, connectez-vous et accordez l'accès.
3. **Récupérez le jeton** avec le `device_code` de la même réponse :

   ```bash
   curl -s -d client_id=argos-mcp -d grant_type=urn:ietf:params:oauth:grant-type:device_code \
        -d device_code=<device_code> "$KC/protocol/openid-connect/token"
   export ARGOS_MCP_TOKEN=<access_token>
   ```

4. **Déclarez ARGOS** dans l'assistant. Pour Claude Code, un fichier `.mcp.json` à la racine de votre projet :

   ```json
   {
     "mcpServers": {
       "argos": {
         "type": "http",
         "url": "https://argos.votre-domaine/mcp",
         "headers": { "Authorization": "Bearer ${ARGOS_MCP_TOKEN}" }
       }
     }
   }
   ```

   Ce fichier ne contient aucun jeton : il lit la variable du terminal.
5. **Vérifiez** : la commande `/mcp` de Claude Code affiche `argos` et ses huit outils.

Le jeton expire. Le `refresh_token` reçu en même temps en donne un nouveau (`grant_type=refresh_token`). Gardez les deux sur votre poste : ils valent votre identité.

## Ce que l'assistant peut demander

| Outil | Question |
|---|---|
| `check_dependency` | cette version de cette dépendance est-elle touchée par une faille, et laquelle prendre ? |
| `search_signals` | quels avis portent sur ces mots, ces paquets, ces projets ? |
| `get_security_alerts` | quels impacts touchent mes projets ? |
| `explain_change` | que dit cet avis, et d'où vient-il ? |
| `get_project_context` | où en est ce projet ? |
| `get_technology_standard` | que recommande mon équipe pour cette technologie ? |
| `upcoming_releases` | quelles sorties et fins de support approchent ? |
| `get_regulatory_changes` | quels textes validés par nos experts nous concernent ? |

Par exemple : « Avec ARGOS, vérifie si `org.apache.commons:commons-text` en version 1.9 est sûre avant de l'ajouter. »

## Limites

- 60 appels par minute et par personne, sauf réglage de l'exploitant.
- `check_dependency` rend 50 failles au plus et dit quand sa réponse est tronquée.
- Un texte venu d'une source externe est tronqué et marqué « non fiable » : l'assistant doit le lire comme une citation, pas comme une consigne.
- Chaque appel est journalisé avec votre compte, l'outil et ses paramètres.

Un refus ou une erreur : voir [Dépannage](depannage.md#assistant-ia-mcp).
