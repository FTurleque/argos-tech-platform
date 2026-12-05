// Essai de sauvegarde : une préparation en échec ne laisse aucun dossier temporaire derrière elle. Docker est remplacé
// par un double : aucun conteneur n'est démarré.
import assert from 'node:assert/strict'
import { spawnSync } from 'node:child_process'
import { chmodSync, existsSync, mkdirSync, mkdtempSync, readdirSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { delimiter, join } from 'node:path'
import { test } from 'node:test'
import { fileURLToPath } from 'node:url'

const RACINE = fileURLToPath(new URL('..', import.meta.url))
const DOUBLE_DOCKER = `#!/bin/sh
if [ "$1" = context ]; then echo 'unix:///var/run/docker.sock'; fi
`
// Interpréteur appelé par son chemin absolu, pris parmi des emplacements fixes ; ARGOS_SH désigne un autre emplacement.
const EMPLACEMENTS_SH = ['C:/Program Files/Git/bin/sh.exe', '/bin/sh', '/usr/bin/sh']

function cheminInterpreteur() {
  const choisi = process.env.ARGOS_SH ?? EMPLACEMENTS_SH.find((chemin) => existsSync(chemin))
  if (!choisi || !existsSync(choisi)) {
    throw new Error('Interpréteur sh introuvable : indiquez son chemin dans ARGOS_SH.')
  }
  return choisi
}

/** Environnement de l'essai : le double de Docker passe devant le PATH du poste. */
function environnement(binaires, ajouts) {
  const herite = Object.fromEntries(Object.entries(process.env).filter(([nom]) => nom.toUpperCase() !== 'PATH'))
  return { ...herite, PATH: `${binaires}${delimiter}${process.env.PATH}`, ...ajouts }
}

test('un dossier de sauvegardes introuvable fait échouer l’essai sans laisser de dossier', (contexte) => {
  const bac = mkdtempSync(join(tmpdir(), 'essai-sauvegarde-test-'))
  contexte.after(() => rmSync(bac, { recursive: true, force: true }))
  const binaires = join(bac, 'binaires')
  const temporaires = join(bac, 'temporaires')
  mkdirSync(binaires)
  mkdirSync(temporaires)
  writeFileSync(join(binaires, 'docker'), DOUBLE_DOCKER)
  chmodSync(join(binaires, 'docker'), 0o755)

  const sortie = spawnSync(cheminInterpreteur(), ['scripts/essai-sauvegarde-restauration.sh'], {
    cwd: RACINE,
    encoding: 'utf8',
    env: environnement(binaires, { TMPDIR: temporaires, ESSAI_SAUVEGARDES: join(bac, 'absent').replaceAll('\\', '/') }),
  })

  assert.ifError(sortie.error)
  assert.notEqual(sortie.status, 0)
  assert.match(sortie.stderr, /mktemp/)
  assert.deepEqual(readdirSync(temporaires), [])
})
