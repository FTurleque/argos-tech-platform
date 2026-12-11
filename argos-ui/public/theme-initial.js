// Thème appliqué avant le premier rendu (AFF-12) : sans session et avant la lecture de la préférence du compte, l'IHM
// suit le thème du système. Script classique et bloquant, chargé depuis l'origine de l'IHM (la politique de sécurité
// du contenu du desktop n'admet aucun script en ligne) ; src/theme.ts prend le relais une fois l'application montée.
;(function poserThemeInitial() {
  var sombre = typeof window.matchMedia === 'function' && window.matchMedia('(prefers-color-scheme: dark)').matches
  document.documentElement.setAttribute('data-theme', sombre ? 'sombre' : 'clair')
})()
