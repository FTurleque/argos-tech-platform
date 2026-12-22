import { test } from 'node:test';
import assert from 'node:assert/strict';
import { RUBRIQUES_GUIDE } from '../argos-ui/src/contenu/guide.ts';
import { guideAJour, guideEnMarkdown, litteral } from './generer-guide-portail.mjs';

test('le guide versionné est celui que produit l’IHM', () => {
  assert.ok(guideAJour(), 'lancer : node scripts/generer-guide-portail.mjs');
});

test('chaque rubrique a son titre, ses étapes et sa capture', () => {
  const guide = guideEnMarkdown();
  for (const rubrique of RUBRIQUES_GUIDE) {
    assert.ok(guide.includes(`\n## ${rubrique.menu}\n`), rubrique.id);
    assert.ok(guide.includes(`/${rubrique.capture.fichier})`), rubrique.id);
    assert.ok(guide.includes(`1. ${litteral(rubrique.etapes[0])}`), rubrique.id);
  }
});

test('une rubrique modifiée change le guide', () => {
  const [premiere, ...suivantes] = RUBRIQUES_GUIDE;
  const modifiee = { ...premiere, etapes: [...premiere.etapes, 'Étape ajoutée.'] };
  assert.notEqual(guideEnMarkdown([modifiee, ...suivantes]), guideEnMarkdown());
});

test('la répartition précède la première page du menu « S’abonner »', () => {
  const guide = guideEnMarkdown();
  const premiere = RUBRIQUES_GUIDE.find((rubrique) => rubrique.sousMenu === 'S’abonner');
  assert.ok(guide.indexOf('## S’abonner : ce qui va où') < guide.indexOf(`## ${premiere.menu}\n`));
});

test('le texte de l’IHM reste littéral en Markdown', () => {
  assert.equal(litteral('*gras* _x_ [lien] #1 `code`'), '\\*gras\\* \\_x\\_ \\[lien\\] \\#1 \\`code\\`');
});

test('un titre de rubrique reste littéral en Markdown', () => {
  const [premiere] = RUBRIQUES_GUIDE;
  assert.ok(guideEnMarkdown([{ ...premiere, menu: 'Veille *test*' }]).includes(String.raw`## Veille \*test\*`));
});
