#!/usr/bin/env node
// Contrôle de l'IHM construite (NOT-07-S4, securiser-publication-desktop) : aucune adresse de serveur local
// (localhost, 127.0.0.1, [::1], avec un port) ne doit être figée dans les fichiers du bundle embarqué par le client
// desktop, qui reçoit l'adresse de son serveur à l'exécution. Utilisé par argos-ui/tests/bundle.test.mjs et par le job
// « construction » de .github/workflows/publication-desktop.yml.
// Usage : node scripts/verifier-adresses-figees.mjs <dossier du bundle>
import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

/** Adresses de bouclage suivies d'un port : la forme d'une adresse de serveur figée. */
export const ADRESSE_LOCALE_FIGEE = /(?:localhost|127\.0\.0\.1|\[::1\]):\d+/g

/** @param {string} dossier */
function fichiers(dossier) {
  return readdirSync(dossier).flatMap((nom) => {
    const chemin = join(dossier, nom)
    return statSync(chemin).isDirectory() ? fichiers(chemin) : [chemin]
  })
}

/**
 * Adresses locales figées trouvées dans les fichiers texte du dossier, sous la forme « chemin : adresse ».
 * @param {string} dossier
 * @returns {string[]}
 */
export function adressesFigees(dossier) {
  const trouvees = []
  for (const chemin of fichiers(dossier)) {
    if (!/\.(?:js|mjs|css|html|json|map)$/.test(chemin)) continue
    const contenu = readFileSync(chemin, 'utf8')
    for (const adresse of new Set(contenu.match(ADRESSE_LOCALE_FIGEE) ?? [])) trouvees.push(`${chemin} : ${adresse}`)
  }
  return trouvees
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const dossier = process.argv[2]
  if (!dossier) {
    console.error('Usage : node scripts/verifier-adresses-figees.mjs <dossier du bundle>')
    process.exit(2)
  }
  const trouvees = adressesFigees(dossier)
  if (trouvees.length > 0) {
    console.error(`Adresses locales figées dans ${dossier} :\n${trouvees.join('\n')}`)
    process.exit(1)
  }
  console.log(`Aucune adresse locale figée dans ${dossier}.`)
}
