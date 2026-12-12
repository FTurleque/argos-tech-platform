// Lecture des types de l'IHM par l'API du compilateur TypeScript, et confrontation des interfaces marquées
// `(schéma `Nom`)` aux schémas de l'instantané OpenAPI. Marque « réduit » : vue partielle déclarée d'un schéma décrit
// ailleurs par son interface complète.
import { readdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import typescript from 'typescript'

const MARQUE = /\(schéma (?:OpenAPI )?`([\w.]+)`([^)]*)\)/
const FONCTIONS_APPEL = new Set(['appelerApi', 'getJson', 'postJson', 'putJson'])
const OPTIONS = {
  strict: true,
  target: typescript.ScriptTarget.ES2022,
  module: typescript.ModuleKind.ESNext,
  moduleResolution: typescript.ModuleResolutionKind.Bundler,
  allowImportingTsExtensions: true,
  noEmit: true,
  types: [],
}

/** Fichiers .ts d'un dossier de src, en chemins absolus avec des « / ». */
export function fichiersTs(dossier) {
  const racine = fileURLToPath(new URL(`../../src/${dossier}/`, import.meta.url)).replaceAll('\\', '/')
  return readdirSync(racine)
    .filter((fichier) => fichier.endsWith('.ts'))
    .map((fichier) => `${racine}${fichier}`)
}

/** Programme TypeScript sur les fichiers donnés ; `sources` remplace le contenu de fichiers fictifs. */
export function programme(fichiers, sources = {}) {
  const hote = typescript.createCompilerHost(OPTIONS)
  const lireSource = hote.getSourceFile.bind(hote)
  const existe = hote.fileExists.bind(hote)
  hote.getSourceFile = (nom, version, ...reste) =>
    nom in sources ? typescript.createSourceFile(nom, sources[nom], version, true) : lireSource(nom, version, ...reste)
  hote.fileExists = (nom) => nom in sources || existe(nom)
  const compilation = typescript.createProgram([...fichiers, ...Object.keys(sources)], OPTIONS, hote)
  const demandes = new Set([...fichiers, ...Object.keys(sources)])
  return {
    verificateur: compilation.getTypeChecker(),
    fichiers: compilation.getSourceFiles().filter((source) => demandes.has(source.fileName)),
  }
}

/** Marque d'une déclaration, lue dans ses commentaires de tête ; absente : `undefined`. */
function marqueDe(declaration) {
  const source = declaration.getSourceFile().text
  const commentaires = (typescript.getLeadingCommentRanges(source, declaration.pos) ?? [])
    .map(({ pos, end }) => source.slice(pos, end))
    .join('\n')
    .replace(/\n[ \t]*\*/g, ' ')
  const trouvee = MARQUE.exec(commentaires)
  return trouvee ? { schema: trouvee[1], reduite: trouvee[2].includes('réduit') } : undefined
}

/** Interfaces et alias marqués : nom TypeScript, fichier, schéma visé et marque de réduction. */
export function interfacesMarquees({ fichiers }) {
  return fichiers.flatMap((source) =>
    source.statements
      .filter((noeud) => typescript.isInterfaceDeclaration(noeud) || typescript.isTypeAliasDeclaration(noeud))
      .map((noeud) => ({ noeud, marque: marqueDe(noeud) }))
      .filter(({ marque }) => marque !== undefined)
      .map(({ noeud, marque }) => ({
        nom: noeud.name.text,
        fichier: source.fileName.split('/').pop(),
        noeud,
        ...marque,
      })),
  )
}

/** Forme d'un type TypeScript, `null` et `undefined` retirés (la nullabilité n'est pas publiée par le contrat). */
function forme(type, verificateur) {
  const present = verificateur.getNonNullableType(type)
  if (present.flags & typescript.TypeFlags.BooleanLike) return { genre: 'boolean' }
  if (present.isUnion()) return formeUnion(present, verificateur)
  if (present.flags & typescript.TypeFlags.StringLike) return { genre: 'string' }
  if (present.flags & typescript.TypeFlags.NumberLike) return { genre: 'number' }
  if (['Array', 'ReadonlyArray'].includes(present.getSymbol()?.getName())) {
    return { genre: 'array', element: forme(verificateur.getTypeArguments(present)[0], verificateur) }
  }
  if (present.flags & typescript.TypeFlags.Object) return formeObjet(present)
  return { genre: 'inconnu' }
}

/** Union admise quand tous ses membres ont la même forme simple (littéraux de chaînes, de nombres). */
function formeUnion(type, verificateur) {
  const formes = type.types.map((membre) => forme(membre, verificateur))
  const genres = new Set(formes.map(({ genre }) => genre))
  return genres.size === 1 ? formes[0] : { genre: 'inconnu' }
}

function formeObjet(type) {
  const declaration = type.getSymbol()?.declarations?.find((noeud) => typescript.isInterfaceDeclaration(noeud))
  return { genre: 'object', schema: declaration ? marqueDe(declaration)?.schema : undefined, type }
}

/** Nom du schéma désigné par une référence, `undefined` pour un schéma écrit sur place. */
export function nomReference(schema) {
  return schema?.$ref?.split('/').pop()
}

function resoudre(schema, schemas) {
  return schema.$ref ? schemas[nomReference(schema)] : schema
}

const GENRES_COMPATIBLES = {
  string: ['string'],
  number: ['integer', 'number'],
  boolean: ['boolean'],
  array: ['array'],
  object: ['object'],
  inconnu: [],
}

/** Écarts entre la forme d'une propriété et son schéma ; `chemin` désigne la propriété dans le message. */
function comparer(attendu, propriete, contexte, chemin) {
  const { schemas } = contexte
  const resolu = resoudre(propriete, schemas)
  const typeContrat = resolu.type ?? (resolu.properties ? 'object' : undefined)
  if (!GENRES_COMPATIBLES[attendu.genre].includes(typeContrat)) {
    return [`${chemin} : type ${attendu.genre} dans l'IHM, ${typeContrat} dans le contrat`]
  }
  if (attendu.genre === 'array') return comparer(attendu.element, resolu.items, contexte, `${chemin}[]`)
  if (attendu.genre !== 'object') return []
  if (attendu.schema === undefined) return comparerProprietes(attendu.type, resolu, contexte, chemin)
  const reference = nomReference(propriete)
  return attendu.schema === reference ? [] : [`${chemin} : schéma ${attendu.schema} dans l'IHM, ${reference} dans le contrat`]
}

/** Chaque propriété du type existe dans le schéma avec une forme compatible ; un sous-ensemble est admis. */
function comparerProprietes(type, schema, contexte, chemin) {
  const { verificateur } = contexte
  return verificateur.getPropertiesOfType(type).flatMap((propriete) => {
    const nom = propriete.getName()
    const declaree = schema.properties?.[nom]
    if (declaree === undefined) return [`${chemin}.${nom} : propriété absente du contrat`]
    const attendu = forme(verificateur.getTypeOfSymbol(propriete), verificateur)
    return comparer(attendu, declaree, contexte, `${chemin}.${nom}`)
  })
}

/** Écarts des interfaces marquées avec les schémas de l'instantané. */
export function ecartsDeContrat(compilation, schemas) {
  const contexte = { schemas, verificateur: compilation.verificateur }
  return interfacesMarquees(compilation).flatMap(({ nom, fichier, schema, noeud }) => {
    const origine = `${fichier} : ${nom}`
    const vise = schemas[schema]
    if (vise === undefined) return [`${origine} : schéma ${schema} absent du contrat`]
    const type = compilation.verificateur.getTypeAtLocation(noeud.name)
    return comparerProprietes(type, vise, contexte, origine)
  })
}

/** Schémas décrits par plus d'une interface complète. */
export function doublons(interfaces) {
  const completes = new Map()
  for (const { schema, nom, fichier, reduite } of interfaces) {
    if (!reduite) completes.set(schema, [...(completes.get(schema) ?? []), `${fichier} : ${nom}`])
  }
  return [...completes].filter(([, noms]) => noms.length > 1).map(([schema, noms]) => `${schema} → ${noms.join(', ')}`)
}

/** Interface (ou alias) désignée par l'argument de type d'un appel, `[]` et `void` retirés. */
function reponseNonDecrite(argument, verificateur) {
  const noeud = typescript.isArrayTypeNode(argument) ? argument.elementType : argument
  if (noeud.kind === typescript.SyntaxKind.VoidKeyword) return false
  if (!typescript.isTypeReferenceNode(noeud)) return true
  let symbole = verificateur.getSymbolAtLocation(noeud.typeName)
  if (symbole && symbole.flags & typescript.SymbolFlags.Alias) symbole = verificateur.getAliasedSymbol(symbole)
  return !symbole?.declarations?.some((declaration) => marqueDe(declaration) !== undefined)
}

/**
 * Appels dont le type de réponse (argument de type de la fonction d'appel) n'est pas une interface marquée, y compris
 * pour un chemin construit à l'exécution. Un paramètre de type générique transmis tel quel n'est pas une réponse.
 */
export function reponsesNonDecrites({ verificateur, fichiers }) {
  const ecarts = []
  const visiter = (noeud, source) => {
    if (typescript.isCallExpression(noeud) && FONCTIONS_APPEL.has(noeud.expression.getText(source))) {
      const [argument] = noeud.typeArguments ?? []
      const generique = argument && verificateur.getTypeFromTypeNode(argument).flags & typescript.TypeFlags.TypeParameter
      if (!argument || (!generique && reponseNonDecrite(argument, verificateur))) {
        ecarts.push(`${source.fileName.split('/').pop()} : ${argument?.getText(source) ?? noeud.getText(source)}`)
      }
    }
    typescript.forEachChild(noeud, (enfant) => visiter(enfant, source))
  }
  for (const source of fichiers) visiter(source, source)
  return ecarts
}
