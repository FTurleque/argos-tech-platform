// Cible de repli du focus quand l'élément qui le portait est retiré de l'écran (RGAA).
import { nextTick } from 'vue'

/**
 * Porte le focus sur le titre de la vue affichée, ce qui l'annonce. Tant que ce titre attend les données de la vue, la
 * zone de contenu le reçoit : elle reste en place pendant la lecture.
 */
export function focaliserVueOuverte(): void {
  const contenu = document.querySelector<HTMLElement>('main')
  const cible = contenu?.querySelector<HTMLElement>('h1') ?? contenu
  cible?.setAttribute('tabindex', '-1')
  // La zone de contenu sert toutes les vues : elle n'est focalisable que tant qu'elle garde ce focus.
  if (cible === contenu) cible?.addEventListener('blur', () => cible.removeAttribute('tabindex'), { once: true })
  cible?.focus()
}

/** Rend le focus à `cible` quand l'élément qui le portait a disparu de la page. */
export async function redonnerFocusSiPerdu(cible: { readonly value: HTMLElement | null }): Promise<void> {
  await nextTick()
  const actif = document.activeElement
  if (actif !== null && actif !== document.body && actif.isConnected) return
  cible.value?.focus({ preventScroll: true })
}
