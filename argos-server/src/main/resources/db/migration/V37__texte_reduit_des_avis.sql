-- Texte réduit du texte de la source d'un avis (changement OpenSpec fiabiliser-ma-veille ; PRF-07-S4, PRF-11-S7,
-- AUD-PER-43 ; ADR-0032). Conception : design.md, D3 et « Persistance et intégrité ».
--
-- signal.summary_reduit porte le début de signal.summary lu comme du Markdown CommonMark et ramené à du texte brut,
-- suivi d'une suspension quand seul ce début a été lu (io.argos.signal.TexteSource). Le module signal le calcule à
-- l'enregistrement du signal, dans l'instruction qui écrit summary ; « Ma veille » n'en coupe que le début. Une chaîne
-- vide signifie que la source ne donne aucun texte lisible.
--
-- Colonne nullable sans défaut : l'ajout ne réécrit pas la table. Le Markdown ne s'analyse pas en SQL : la tâche
-- signal-reprise-textes (io.argos.signal.RepriseTextesAvis) remplit par lots les signaux existants, une mise à jour par
-- signal ; tant qu'un signal n'est pas repris, « Ma veille » calcule son texte réduit à la lecture, avec le même
-- résultat. L'index partiel ne contient que les signaux à reprendre et se vide avec la reprise. Une évolution de la
-- réduction remet la colonne à NULL par une nouvelle migration, pour que la reprise la recalcule.
--
-- Aucun droit ni aucune politique RLS ne change (signal est une donnée publique, ADR-0016). Retour arrière (arc42
-- §8.7) : DROP INDEX signal_texte_a_reduire ; ALTER TABLE signal DROP COLUMN summary_reduit ; retrait de la ligne V37
-- de flyway_schema_history. La colonne gardée sous une application antérieure, qui réécrit summary sans elle, est
-- remise à NULL pour les signaux modifiés depuis le retour arrière avant de revenir à une version qui la lit.
ALTER TABLE signal ADD COLUMN summary_reduit text;

CREATE INDEX signal_texte_a_reduire ON signal (id) WHERE summary_reduit IS NULL AND summary IS NOT NULL;
