// Contrôle d'intégrité des impacts (COR-15), réservé par le serveur à l'administrateur plateforme.
import { appelerApi } from './client'

/** Résultat du contrôle (schéma `IntegrityReport`) : impacts contrôlés et nombre d'impacts par anomalie. */
export interface RapportIntegrite {
  impacts: number
  withoutSignal: number
  withoutProject: number
  withoutComponent: number
  withoutMethod: number
  withoutProvenance: number
  /** Vrai quand aucun impact ne présente d'anomalie. */
  intact: boolean
}

/** Exécute le contrôle et rend son résultat. */
export function fetchIntegrite(signal?: AbortSignal): Promise<RapportIntegrite> {
  return appelerApi<RapportIntegrite>('/api/v1/ops/impacts/integrity', { signal })
}
