---
name: texte-de-source
description: Transformer un texte externe (Markdown, HTML) sans altérer de fait : analyseur de la norme, jamais des motifs maison
metadata:
  type: feedback
---

Pour tirer du texte brut d'une source externe, employer l'analyseur du format annoncé par la source et recopier ce qu'il ne sait pas trancher. Proposer au porteur la dépendance dès qu'une réduction par motifs montre un premier fait altéré.

**Why:** choix du porteur, 2026-12-04, après plusieurs relectures qui trouvaient chaque fois de nouveaux faits faux (nombres soudés, phrases effacées) dans une réduction par expressions régulières.

**How to apply:** extraits, résumés et titres issus d'avis, de flux ou de pages. Tester les retours à la ligne souples, les comparaisons en tête de ligne, les identifiants entre soulignés et les mentions de balises. Le champ `details` d'OSV est du CommonMark. Voir [[decisions-au-porteur]].
