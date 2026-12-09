-- Lecture des invitations réservée en base aux administrateurs de l'espace et au destinataire (ACC-19).
-- Changement OpenSpec : durcir-ia-invitations-et-liens-desktop. ADR-0016 (RLS), ADR-0032 (Flyway).
--
-- La politique de V2 ouvrait la lecture à tout membre de l'espace courant : le service exigeait le rôle
-- ADMINISTRATEUR pour lister les invitations, la base ne le refaisait pas. Elle reprend ici la condition des politiques
-- d'écriture (invitation_emission, invitation_revocation) ; le destinataire garde la lecture de son invitation, qui sert
-- à l'accepter et à l'inscription (lower(email) = argos_email_courant()).
--
-- argos_compte_visible ne rend plus l'auteur d'une invitation à un membre non administrateur de l'espace : ce membre ne
-- lit plus l'invitation, il n'a plus de raison d'en voir l'auteur (moindre privilège). Le destinataire et les
-- administrateurs de l'espace le voient toujours ; l'appartenance commune reste inchangée.
--
-- Les politiques invitation_technique (V22) ne visent que argos_technique : elles ne changent pas. Aucune donnée n'est
-- modifiée ni lue. Retour arrière : recréer la politique et la fonction de V2 (arc42 §8.7).

DROP POLICY invitation_lecture ON invitation;
CREATE POLICY invitation_lecture ON invitation FOR SELECT TO argos_app
    USING ((argos_espace_autorise(espace_id) AND argos_role_dans(espace_id) = 'ADMINISTRATEUR')
           OR lower(email) = argos_email_courant());

-- Mêmes attributs et mêmes droits d'exécution que V2 : CREATE OR REPLACE les conserve.
CREATE OR REPLACE FUNCTION argos_compte_visible(p_compte uuid) RETURNS boolean
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM appartenance moi
        JOIN appartenance autre ON autre.espace_id = moi.espace_id
        WHERE moi.compte_id = argos_compte_courant() AND autre.compte_id = p_compte
    ) OR EXISTS (
        SELECT 1 FROM invitation i
        WHERE i.invite_par = p_compte
          AND (lower(i.email) = argos_email_courant() OR argos_role_dans(i.espace_id) = 'ADMINISTRATEUR')
    )
$$;
