// Banc d'essai des mises en page (voir banc/index.html) : jeu d'exemple, aucune requête au serveur.
import { createApp, h as creerNoeud } from 'vue'
import { VEILLE_APERCU } from '../src/contenu/apercu'
import MiseEnPage from '../src/mises-en-page/MiseEnPage.vue'
import type { VeilleAffichee } from '../src/mises-en-page/modele'
import { avecValeursLongues } from './valeurs-longues'
import '../src/assets/theme.css'

const parametres = new URLSearchParams(window.location.search)
const identifiant = parametres.get('mise-en-page') ?? 'classique'
/** Jeu d'exemple répété une fois (`&jeu=double`) : assez d'éléments pour remplir plusieurs lignes. */
function repete(veille: VeilleAffichee): VeilleAffichee {
  const copies = veille.elements.map((element) => ({ ...element, identifiant: `${element.identifiant}-bis` }))
  return { ...veille, elements: [...veille.elements, ...copies] }
}

/** Premier extrait allongé (`&extrait=long`) : il dépasse les lignes montrées, les autres non. */
function avecExtraitLong(veille: VeilleAffichee): VeilleAffichee {
  const [premier, ...suivants] = veille.elements
  const faits = premier.faits && { ...premier.faits, extrait: `${premier.faits.extrait} `.repeat(12) }
  return { ...veille, elements: [{ ...premier, faits }, ...suivants] }
}

const double = parametres.get('jeu') === 'double' ? repete(VEILLE_APERCU) : VEILLE_APERCU
const jeu = parametres.get('extrait') === 'long' ? avecExtraitLong(double) : double
const veille: VeilleAffichee = parametres.get('valeurs') === 'longues' ? avecValeursLongues(jeu) : jeu
document.body.style.margin = '0'
/** Thème d'affichage (`&theme=sombre`, AFF-12) : variante sombre des palettes, clair sinon. */
document.documentElement.dataset.theme = parametres.get('theme') === 'sombre' ? 'sombre' : 'clair'

createApp({
  render: () =>
    creerNoeud('main', { style: 'padding: 16px; max-width: 120rem; margin: 0 auto; font-family: system-ui, sans-serif' }, [
      creerNoeud('h1', { style: 'font-size: 1.1rem; margin: 0 0 12px' }, 'Banc d’essai des mises en page (données d’exemple)'),
      creerNoeud(MiseEnPage, { identifiant, veille, niveauTitre: 2 }),
    ]),
}).mount('#app')
