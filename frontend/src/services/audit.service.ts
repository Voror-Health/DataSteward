import { api } from './apiClient'

export interface AuditEntry {
  id: string
  timestamp: string
  /** 0 add, 1 edit, 2 delete */
  auditType: number
  /** item_type ids (1 user … 10 application policy, 12 project … 19 data set) */
  itemType: number
  itemUuid?: string
  userId: string
  title?: string
  /** Only on /audit/detail. */
  auditJson?: string
}

export const auditActionOptions = [
  { num: 0, name: 'Add' },
  { num: 1, name: 'Edit' },
  { num: 2, name: 'Delete' },
]

export const auditItemTypeOptions = [
  { num: 1, name: 'User' },
  { num: 2, name: 'Delegation' },
  { num: 3, name: 'Delegation relationship' },
  { num: 5, name: 'Application' },
  { num: 6, name: 'Application profile' },
  { num: 10, name: 'Application policy' },
  { num: 12, name: 'Project' },
  { num: 13, name: 'Cohort' },
  { num: 14, name: 'Region' },
  { num: 15, name: 'Organisation' },
  { num: 16, name: 'Service' },
  { num: 17, name: 'Data processing agreement' },
  { num: 18, name: 'Data sharing agreement' },
  { num: 19, name: 'Data set' },
]

export async function getAudit(params: {
  page: number
  pageSize: number
  itemType?: number | null
  user?: string
  itemUuid?: string
}): Promise<{ count: number; entries: AuditEntry[] }> {
  const res = await api.get('/audit', { params })
  return res.data
}

export async function getAuditDetail(id: string): Promise<AuditEntry> {
  const res = await api.get('/audit/detail', { params: { id } })
  return res.data
}
