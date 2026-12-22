#!/usr/bin/env node
// Hook PreToolUse des outils d'écriture : refuse ou soumet à confirmation les modifications qui contredisent un
// invariant du projet. Ne renvoie jamais « allow » : sans objection, la décision reste aux permissions habituelles.

import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { branchePrincipale, cheminRelatif, decider, git, lireEntreeHook, racineDe } from '../lib/depot.mjs';

const MIGRATIONS = 'argos-server/src/main/resources/db/migration/';
const ADR = /^docs\/(?:architecture\/adr|project\/history\/adr)\/(?:[A-Z]+-)?\d{4}-[^/]+\.md$/;
// Ligne des gabarits (« **Statut : acceptée (date).** ») ou fiche d'identité des ADR historiques.
const ADR_ACCEPTE = /^\*\*Statut\s*:\s*acceptée|^-\s*\*\*Statut\*\*\s*:\s*\*{0,2}Accepté/m;
// .env et ses variantes du poste (.env.local, .env.production, .env.avant-maj.local…), hors modèles .env.example.
const SECRETS = /(^|\/)\.env(\.(?!example$)[\w.-]+)?$|^sauvegardes\//;
const TEST = /(^|\/)(src\/test|tests?|e2e)\/|\.(test|spec)\.[a-z]+$/;
const TEST_AFFAIBLI = /@Disabled\b|\b(it|test|describe)\.(only|skip)\s*\(|\bassumeTrue\s*\(\s*false\s*\)/;

/** Fichiers dont une modification engage une décision du porteur du projet. */
const SOUS_DECISION = [
  { motif: /^LICENSE$/, raison: 'La licence du produit relève d’une décision du porteur (GEN-0062).' },
  { motif: /^argos-server\/pmd-regles\.xml$/, raison: 'Les seuils de longueur et de complexité des méthodes sont une décision du porteur.' },
];

/** Contenu ajouté par l'appel, quel que soit l'outil d'écriture. */
export function contenuEcrit(saisie) {
  return [saisie.content, saisie.new_string, saisie.new_source, ...(saisie.edits ?? []).map((edition) => edition.new_string)]
    .filter((texte) => typeof texte === 'string')
    .join('\n');
}

function contenuRemplace(saisie) {
  return [saisie.old_string, ...(saisie.edits ?? []).map((edition) => edition.old_string)]
    .filter((texte) => typeof texte === 'string')
    .join('\n');
}

// Les références sont communes aux worktrees : ce dépôt répond pour toutes ses copies de travail.
// `undefined` quand la fusion ne peut pas être établie (Git absent, aucune branche principale).
function fusionnee(relatif) {
  const base = branchePrincipale();
  if (!base) return undefined;
  return git(['cat-file', '-e', `${base}:${relatif}`]) !== undefined;
}

function lireSiPresent(chemin) {
  return existsSync(chemin) ? readFileSync(chemin, 'utf8') : '';
}

function toucheSeuilCouverture(saisie, actuel) {
  const seuils = (texte) => [...texte.matchAll(/<argos\.couverture\.[a-z]+>[^<]*</g)].map((trouve) => trouve[0]).join();
  if (typeof saisie.content === 'string') return seuils(actuel) !== seuils(saisie.content);
  return /argos\.couverture\./.test(`${contenuRemplace(saisie)}\n${contenuEcrit(saisie)}`);
}

const BUDGET_IHM = 'scripts/verifier-budget-ihm.mjs';

function toucheBudgetIhm(saisie, actuel) {
  const budget = (texte) => [...texte.matchAll(/BUDGET_PAQUET_INITIAL\s*=[^\n]*/g)].map((trouve) => trouve[0]).join();
  if (typeof saisie.content === 'string') return budget(actuel) !== budget(saisie.content);
  return /BUDGET_PAQUET_INITIAL\s*=/.test(`${contenuRemplace(saisie)}\n${contenuEcrit(saisie)}`);
}

/**
 * Décision pour une écriture : `{ decision, raison }`, ou `undefined` sans objection.
 * `contexte` fournit le chemin relatif, le contenu actuel du fichier et sa présence sur la branche principale
 * (`estFusionne` : vrai, faux, ou `undefined` quand elle ne peut pas être établie).
 */
export function juger(saisie, { relatif, actuel, estFusionne }) {
  const ajoute = contenuEcrit(saisie);
  if (SECRETS.test(relatif)) {
    return { decision: 'deny', raison: `${relatif} porte des secrets ou des sauvegardes : modification réservée au porteur. `
      + 'Documenter la variable dans .env.example.' };
  }
  const fusion = relatif.startsWith(MIGRATIONS) ? estFusionne() : false;
  if (fusion === true) {
    return { decision: 'deny', raison: `${relatif} est fusionnée : une migration fusionnée est immuable (DATA-0054). `
      + 'Créer une nouvelle migration au numéro donné par « node .claude/scripts/numeros-libres.mjs ».' };
  }
  if (fusion === undefined) {
    return { decision: 'ask', raison: `${relatif} : impossible de vérifier si la migration est fusionnée (Git ou branche `
      + 'principale introuvable). Une migration fusionnée est immuable (DATA-0054) : confirmer qu’elle ne l’est pas.' };
  }
  if (relatif === 'argos-ui/src/api/openapi.json') {
    return { decision: 'deny', raison: 'openapi.json est l’instantané du contrat servi : le régénérer par '
      + '« mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest -Dargos.contrat.regenerer=true ».' };
  }
  if (ADR.test(relatif) && ADR_ACCEPTE.test(actuel)) {
    return { decision: 'ask', raison: `${relatif} est un ADR accepté : sa décision ne change que par un nouvel ADR qui le remplace. `
      + 'Confirmer qu’il s’agit d’une clarification, d’un lien ou d’une mise à jour de statut.' };
  }
  const sousDecision = SOUS_DECISION.find((entree) => entree.motif.test(relatif));
  if (sousDecision) return { decision: 'ask', raison: sousDecision.raison };
  if (relatif === 'argos-server/pom.xml' && toucheSeuilCouverture(saisie, actuel)) {
    return { decision: 'ask', raison: 'Un seuil de couverture ne baisse pas sans décision du porteur (arc42 §8.11).' };
  }
  if (relatif === BUDGET_IHM && toucheBudgetIhm(saisie, actuel)) {
    return { decision: 'ask', raison: 'Le budget du paquet initial de l’IHM ne se relève que sur décision du porteur (arc42 §8.10).' };
  }
  if (TEST.test(relatif) && TEST_AFFAIBLI.test(ajoute) && !TEST_AFFAIBLI.test(contenuRemplace(saisie))) {
    return { decision: 'ask', raison: `${relatif} : un test désactivé, isolé (« only ») ou ignoré affaiblit la non-régression. `
      + 'Corriger la cause plutôt que le test.' };
  }
  return undefined;
}

function principal() {
  const entree = lireEntreeHook();
  const saisie = entree.tool_input ?? {};
  const chemin = saisie.file_path ?? saisie.notebook_path ?? saisie.path;
  if (typeof chemin !== 'string') return;
  const absolu = resolve(entree.cwd ?? process.cwd(), chemin);
  const racine = racineDe(absolu);
  const relatif = cheminRelatif(racine, absolu);
  if (relatif.startsWith('..')) return;
  const verdict = juger(saisie, { relatif, actuel: lireSiPresent(absolu), estFusionne: () => fusionnee(relatif) });
  if (verdict) decider(verdict.decision, verdict.raison);
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  principal();
}
