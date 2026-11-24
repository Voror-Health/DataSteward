import { api } from './apiClient'
import { ADMIN_ROLES, isDataStewardAdmin } from './admin'

export interface JsonProject {
  uuid: string
  name: string
  leadUser?: string
  technicalLeadUser?: string
  consentModelId?: number
  deidentificationLevel?: number
  projectTypeId?: number
  securityInfrastructureId?: number
  ipAddress?: string
  summary?: string
  businessCase?: string
  businessCaseStatus?: number
  objectives?: string
  securityArchitectureId?: number
  storageProtocolId?: number
  flowScheduleId?: number
  projectStatusId?: number
  startDate?: string
  endDate?: string
  /** Subscriber config record a distribution (type 4) or API (type 2) project feeds. */
  configName?: string
  /** Casdoor user name of whoever authorised the project (legacy rows: a Keycloak user UUID). */
  authorisedBy?: string
  /** ISO local date-time, e.g. 2026-11-17T10:15:30. */
  authorisedDate?: string
}

/** Relationship maps for POST /project/updateMappings: uuid -> name. A map left out is not changed. */
export interface ProjectMappings {
  publishers?: Record<string, string>
  subscribers?: Record<string, string>
  dsas?: Record<string, string>
  cohorts?: Record<string, string>
  dataSets?: Record<string, string>
}

/** Legacy DSM option lists (ItemLinkage.ts); ids match the reference tables. */
export const projectTypeOptions = [
  { num: 0, name: 'Extract' },
  { num: 1, name: 'Query' },
  { num: 2, name: 'API' },
  { num: 3, name: 'Data Assurance' },
  { num: 4, name: 'Distribution' },
  { num: 5, name: 'Query - view down to practice level' },
  { num: 6, name: 'Query - view down to CCG/Borough level' },
  { num: 7, name: 'Query - view down to STP level' },
]
export const projectStatusOptions = [
  { num: 0, name: 'Active' },
  { num: 1, name: 'Inactive' },
]
export const consentModelOptions = [
  { num: 0, name: 'Explicit Consent' },
  { num: 1, name: 'Implied Consent' },
]
export const businessCaseStatusOptions = [
  { num: 0, name: 'Submitted' },
  { num: 1, name: 'Approved' },
]
export const storageProtocolOptions = [
  { num: 0, name: 'Audit only' },
  { num: 1, name: 'Temporary Store And Forward' },
  { num: 2, name: 'Permanent Record Store' },
]
export const deidentificationLevelOptions = [
  { num: 0, name: 'Patient identifiable data' },
  { num: 1, name: 'Pseudonymised data' },
]

/** Project types that have a config name (legacy editor: API and Distribution). */
export function projectTypeHasConfigName(projectTypeId?: number | null): boolean {
  return projectTypeId === 2 || projectTypeId === 4
}

/** Roles the API accepts for project writes (ProjectEndpoint @RequiresAdmin). */
export const PROJECT_ADMIN_ROLES = ADMIN_ROLES

/** Whether to show project edit controls (see isDataStewardAdmin). */
export function canEditProjects(): boolean {
  return isDataStewardAdmin()
}

/** authorised_by as shown to people: a legacy Keycloak UUID is labelled as such. */
export function formatAuthorisedBy(authorisedBy?: string | null): string {
  if (!authorisedBy) return ''
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(authorisedBy)
    ? `${authorisedBy} (legacy user id)`
    : authorisedBy
}

/** Create (no uuid, returns the new uuid) or update the core fields (uuid set). */
export async function saveProject(project: Partial<JsonProject>): Promise<string> {
  const res = await api.post('/project', project)
  return res.data
}

export async function updateProjectMappings(uuid: string, mappings: ProjectMappings): Promise<string> {
  const res = await api.post('/project/updateMappings', { uuid, ...mappings })
  return res.data
}

export async function getAllProjects(): Promise<JsonProject[]> {
  const res = await api.get('/project')
  return res.data
}

export async function getProject(uuid: string): Promise<JsonProject> {
  const res = await api.get('/project', { params: { uuid } })
  return res.data
}

export async function searchProjects(searchData: string): Promise<JsonProject[]> {
  const res = await api.get('/project', { params: { searchData } })
  return res.data
}

export async function getProjectPublishers(uuid: string) {
  const res = await api.get('/project/publishers', { params: { uuid } })
  return res.data
}

export async function getProjectSubscribers(uuid: string) {
  const res = await api.get('/project/subscribers', { params: { uuid } })
  return res.data
}

export async function getProjectCohorts(uuid: string) {
  const res = await api.get('/project/cohorts', { params: { uuid } })
  return res.data
}

export async function getProjectDataSets(uuid: string) {
  const res = await api.get('/project/dataSets', { params: { uuid } })
  return res.data
}

export async function getProjectDsas(uuid: string) {
  const res = await api.get('/project/dsas', { params: { uuid } })
  return res.data
}

export async function getProjectDocuments(uuid: string) {
  const res = await api.get('/project/documents', { params: { uuid } })
  return res.data
}
