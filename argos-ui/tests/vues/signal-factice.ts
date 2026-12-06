// Signal et réponses de l'API simulée partagés par les tests des vues qui affichent un signal et ses impacts.

export const SIGNAL_ID = '12121212-1212-4121-8121-121212121212'

/** Réponse de `GET /api/v1/signals/{id}` (schéma `SignalDetail`). */
export const DETAIL_SIGNAL = {
  signal: {
    id: SIGNAL_ID,
    source: 'OSV',
    externalId: 'GHSA-1234',
    title: 'Injection dans <script>alert(1)</script>',
    summary: 'Une injection permet l’exécution de code.',
    severity: 'HIGH',
    publishedAt: '2026-11-01T00:00:00Z',
    modifiedAt: null,
    collectedAt: '2026-11-02T00:00:00Z',
    currentVersionId: null,
    aliases: ['CVE-2026-0001'],
    affected: [{ packageKey: 'npm:lodash', declaredPurl: true, ecosystem: 'npm', name: 'lodash', versions: ['4.17.20'] }],
  },
  versions: [{ id: 'v1', versionNo: 1, contentHash: 'abc', sourceModifiedAt: null, collectedAt: '2026-11-02T00:00:00Z' }],
  enrichments: [],
  exploited: true,
}
