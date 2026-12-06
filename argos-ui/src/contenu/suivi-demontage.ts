// Une action dont la réponse arrive après le démontage de son composant ne navigue plus et ne relit plus rien : la
// personne est passée à autre chose.
import { onBeforeUnmount } from 'vue'

/** À appeler à la création d'un composant ; la fonction rendue dit s'il a été démonté depuis. */
export function suivreDemontage(): () => boolean {
  let demonte = false
  onBeforeUnmount(() => {
    demonte = true
  })
  return () => demonte
}
