-- Résumés en français produits par la passerelle IA pour les éléments de veille (changement OpenSpec enrichir-ma-veille,
-- tâche 4.1 ; IAG-06, design D1).
--
-- Une ligne par (nature, élément, version du prompt) : la clé rend la demande idempotente, deux consultations
-- simultanées conservent au plus un résumé. Le résumé est un texte produit par un modèle à partir de contenu externe : il
-- reste une donnée non fiable, rendue comme texte, qui ne remplace jamais un fait (INV-3). La table n'a pas de clé
-- étrangère vers l'élément (sa nature désigne une table ou une autre) ; elle est purgée par la règle de conservation
-- resumes-ia (ADR-0041), et une ligne d'un élément disparu n'est jamais restituée : la politique de lecture exige
-- l'élément visible.
--
-- Écriture : le module aigateway seul, sous l'utilisateur de connexion (le résumé est produit hors requête, sans contexte
-- utilisateur). Lecture : argos_app, sous la RLS alignée sur l'élément :
--   - ACTUALITE : le résumé est lisible si l'actualité l'est (périmètre et source visible, politique actualite_lecture) ;
--   - AVIS_SECURITE : un avis est une donnée publique (signal), son résumé l'est aussi.
-- Additive : la version antérieure de l'application fonctionne sans la défaire.
-- Retour arrière : DROP TABLE ia_resume et retrait de la ligne de flyway_schema_history ; les résumés sont perdus, ils
-- sont reproduits à la consultation suivante (arc42 §8.7).
CREATE TABLE ia_resume (
    nature         varchar(24)  NOT NULL,
    element_id     uuid         NOT NULL,
    version_prompt integer      NOT NULL,
    resume         text         NOT NULL,
    modele         varchar(200) NOT NULL,
    cree_le        timestamptz  NOT NULL,
    CONSTRAINT ia_resume_pk PRIMARY KEY (nature, element_id, version_prompt),
    CONSTRAINT ia_resume_nature_ck CHECK (nature IN ('ACTUALITE', 'AVIS_SECURITE')),
    CONSTRAINT ia_resume_version_ck CHECK (version_prompt >= 1),
    CONSTRAINT ia_resume_texte_ck CHECK (length(resume) BETWEEN 1 AND 4000)
);
-- Purge par lots, lue par index (ADR-0041).
CREATE INDEX ia_resume_cree_le ON ia_resume (cree_le);

REVOKE ALL ON ia_resume FROM PUBLIC;
GRANT SELECT ON ia_resume TO argos_app;

ALTER TABLE ia_resume ENABLE ROW LEVEL SECURITY;
CREATE POLICY ia_resume_lecture ON ia_resume FOR SELECT TO argos_app
    USING ((nature = 'ACTUALITE' AND EXISTS (SELECT 1 FROM actualite a WHERE a.id = ia_resume.element_id))
           OR (nature = 'AVIS_SECURITE' AND EXISTS (SELECT 1 FROM signal s WHERE s.id = ia_resume.element_id)));
CREATE POLICY ia_resume_technique ON ia_resume FOR ALL TO argos_technique
    USING (argos_hors_contexte_utilisateur()) WITH CHECK (argos_hors_contexte_utilisateur());
