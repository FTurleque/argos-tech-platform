-- Départ volontaire d'un espace (ACC-20) et nom de l'espace lisible du destinataire d'une invitation (ACC-22).
-- Changement OpenSpec : completer-le-parametrage. ADR-0016 (RLS), ADR-0032 (Flyway).
--
-- appartenance_depart s'ajoute à appartenance_revocation, réservée aux administrateurs : un membre ne supprime que sa
-- propre ligne, dans l'espace courant. Le service garde un administrateur par espace (INV-1).
--
-- La politique espace_lecture réserve l'espace à ses membres et à son créateur. argos_nom_espace_invite rend le seul nom, et
-- seulement à un membre ou au destinataire d'une invitation en attente et non expirée. L'expiration se compare à now(),
-- comme dans argos_peut_rejoindre (V2) : un instant fourni par l'appelant affaiblirait la garde.
--
-- Aucune table ni donnée modifiée. Retour arrière : revenir au serveur antérieur, puis supprimer la politique et la
-- fonction (arc42 §8.7).

CREATE POLICY appartenance_depart ON appartenance FOR DELETE TO argos_app
    USING (argos_espace_autorise(espace_id) AND compte_id = argos_compte_courant());

CREATE FUNCTION argos_nom_espace_invite(p_espace uuid) RETURNS text
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT e.nom FROM espace e
    WHERE e.id = p_espace
      AND (argos_est_membre(e.id)
           OR EXISTS (SELECT 1 FROM invitation i
                      WHERE i.espace_id = e.id
                        AND i.etat = 'EN_ATTENTE'
                        AND i.expire_le > now()
                        AND lower(i.email) = argos_email_courant()))
$$;

REVOKE EXECUTE ON FUNCTION argos_nom_espace_invite(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION argos_nom_espace_invite(uuid) TO argos_app;
