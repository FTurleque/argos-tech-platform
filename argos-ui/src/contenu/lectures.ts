/**
 * Lectures successives d'une même donnée : chaque appel ouvre une lecture et rend de quoi savoir si elle est encore la
 * dernière. La réponse d'une lecture dépassée est ignorée.
 */
export function suiteDeLectures(): () => () => boolean {
  let dernierRang = 0
  return () => {
    const rang = (dernierRang += 1)
    return () => rang === dernierRang
  }
}
