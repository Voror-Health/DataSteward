import { api } from './apiClient'

export interface JsonPurpose {
  uuid: string
  title?: string
  detail?: string
}

export interface JsonDocumentation {
  uuid: string
  title?: string
  filename?: string
  /** Base64-encoded file content, included in list responses (see DocumentationDal). */
  fileData?: string
}

/** Agreement status (dsa_status reference table), shared by DPAs and DSAs. 0 = Active. */
export const agreementStatusOptions = [
  { num: 0, name: 'Active' },
  { num: 1, name: 'Inactive' },
]

export interface JsonDSA {
  uuid: string
  name: string
  description?: string
  derivation?: string
  dsaStatusId?: number
  consentModelId?: number
  startDate?: string
  endDate?: string
}

export async function addDsa(dsa: {
  name: string
  description?: string
  dsaStatusId: number
  consentModelId?: number
  startDate?: string
  endDate?: string
}): Promise<string> {
  const res = await api.post('/dsa', dsa)
  return res.data
}

export async function getAllDsas(): Promise<JsonDSA[]> {
  const res = await api.get('/dsa')
  return res.data
}

export async function getDsa(uuid: string): Promise<JsonDSA> {
  const res = await api.get('/dsa', { params: { uuid } })
  return res.data
}

export async function searchDsas(searchData: string): Promise<JsonDSA[]> {
  const res = await api.get('/dsa', { params: { searchData } })
  return res.data
}

export async function getDsaRegions(uuid: string) {
  const res = await api.get('/dsa/regions', { params: { uuid } })
  return res.data
}

export async function getDsaPublishers(uuid: string) {
  const res = await api.get('/dsa/publishers', { params: { uuid } })
  return res.data
}

export async function getDsaSubscribers(uuid: string) {
  const res = await api.get('/dsa/subscribers', { params: { uuid } })
  return res.data
}

export async function getDsaPurposes(uuid: string): Promise<JsonPurpose[]> {
  const res = await api.get('/dsa/purposes', { params: { uuid } })
  return res.data
}

export async function getDsaBenefits(uuid: string): Promise<JsonPurpose[]> {
  const res = await api.get('/dsa/benefits', { params: { uuid } })
  return res.data
}

export async function getDsaCohorts(uuid: string) {
  const res = await api.get('/dsa/cohorts', { params: { uuid } })
  return res.data
}

export async function getDsaDataSets(uuid: string) {
  const res = await api.get('/dsa/dataSets', { params: { uuid } })
  return res.data
}

export async function getDsaProjects(uuid: string) {
  const res = await api.get('/dsa/projects', { params: { uuid } })
  return res.data
}

export async function getDsaDocuments(uuid: string): Promise<JsonDocumentation[]> {
  const res = await api.get('/dsa/documents', { params: { uuid } })
  return res.data
}

/** Replace an existing DSA's core fields (POST /dsa with its uuid; a null date keeps the stored one). */
export async function updateDsa(dsa: JsonDSA): Promise<string> {
  const res = await api.post('/dsa', dsa)
  return res.data
}

/** Set the DSA's relationships: each map sent replaces that relationship, maps left out are unchanged. */
export async function updateDsaMappings(dsa: {
  uuid: string
  name: string
  regions?: Record<string, string>
  publishers?: Record<string, string>
  subscribers?: Record<string, string>
  projects?: Record<string, string>
  cohorts?: Record<string, string>
  dataSets?: Record<string, string>
}): Promise<string> {
  const res = await api.post('/dsa/updateMappings', dsa)
  return res.data
}
