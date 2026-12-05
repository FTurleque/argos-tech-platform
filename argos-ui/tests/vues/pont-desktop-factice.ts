// Pont du client desktop posé sur `window` dès l'import : `platform.ts` le lit à son chargement. Un test qui importe
// ce module avant ceux de l'IHM s'exécute comme dans le client desktop.
const reglages = { notificationsPoste: true, demarrageSession: false, demarrageSessionDisponible: true, version: '0.2.0' }

;(window as unknown as { argosDesktop: unknown }).argosDesktop = {
  platform: 'win32',
  getSettings: () => Promise.resolve(reglages),
  onSettingsChanged: () => () => {},
  onOpenAlert: () => () => {},
  setAlertCount: () => Promise.resolve(),
  notifyAlert: () => Promise.resolve(true),
}
