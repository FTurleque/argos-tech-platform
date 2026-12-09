// Variante du jeu d'exemple aux valeurs sans espace (identifiant de paquet, vecteur, adresse) : elle éprouve la
// tenue du texte dans son cadre (banc/index.html?valeurs=longues, e2e/accessibilite/).
import type { VeilleAffichee } from '../src/mises-en-page/modele'

const PAQUET_LONG = 'io.modelcontextprotocol.sdk:mcp-core-transport-streamable-http-reactif'
const VECTEUR_LONG = 'CVSS:4.0/AV:N/AC:L/AT:P/PR:N/UI:P/VC:H/VI:H/VA:H/SC:N/SI:N/SA:N'
const ADRESSE_LONGUE = 'https://exemple.invalid/avis/identifiant-tres-long-sans-aucune-espace-pour-eprouver-la-tenue'

export function avecValeursLongues(veille: VeilleAffichee): VeilleAffichee {
  return {
    ...veille,
    elements: veille.elements.map((element) => ({
      ...element,
      titre: `${element.titre} ${PAQUET_LONG}`,
      resume: element.resume && `${element.resume} ${ADRESSE_LONGUE}`,
      faits: element.faits && {
        extrait: element.faits.extrait && `${element.faits.extrait} ${ADRESSE_LONGUE}`,
        paquets: element.faits.paquets.map(
          (paquet) => ({ ...paquet, nom: PAQUET_LONG, versions: VECTEUR_LONG, correctif: `${paquet.correctif} ${VECTEUR_LONG}` }),
        ),
        precision: element.faits.precision && `${element.faits.precision} ${ADRESSE_LONGUE}`,
      },
      action: element.action && `${element.action} ${PAQUET_LONG}`,
      gravite: element.gravite && { ...element.gravite, libelle: VECTEUR_LONG },
      projets: element.projets.map((projet) => ({ ...projet, nom: `${projet.nom} ${PAQUET_LONG}` })),
      mentions: {
        ...element.mentions,
        source: { ...element.mentions.source, nom: ADRESSE_LONGUE },
        attribution: ADRESSE_LONGUE,
        origines: [`Abonnement personnel (paquets : ${PAQUET_LONG} (Maven))`],
        sujets: [PAQUET_LONG],
      },
    })),
  }
}
