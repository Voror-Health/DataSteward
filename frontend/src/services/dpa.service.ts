import { api } from './apiClient'
import type { JsonPurpose, JsonDocumentation } from './dsa.service'

export interface JsonDPA {
  uuid: string
  name: string
  description?: string
  derivation?: string
  publisherInformation?: string
  publisherContractInformation?: string
  publisherDataset?: string
  dsaStatusId?: number
  dataFlow?: string
  returnToSenderPolicy?: string
  startDate?: string
  endDate?: string
}

export async function addDpa(dpa: {
  name: string
  description?: string
  dsaStatusId: number
  startDate?: string
  endDate?: string
}): Promise<string> {
  const res = await api.post('/dpa', dpa)
  return res.data
}

export async function getAllDpas(): Promise<JsonDPA[]> {
  const res = await api.get('/dpa')
  return res.data
}

export async function getDpa(uuid: string): Promise<JsonDPA> {
  const res = await api.get('/dpa', { params: { uuid } })
  return res.data
}

export async function searchDpas(searchData: string): Promise<JsonDPA[]> {
  const res = await api.get('/dpa', { params: { searchData } })
  return res.data
}

export async function getDpaRegions(uuid: string) {
  const res = await api.get('/dpa/regions', { params: { uuid } })
  return res.data
}

export async function getDpaPublishers(uuid: string) {
  const res = await api.get('/dpa/publishers', { params: { uuid } })
  return res.data
}

export async function getDpaPurposes(uuid: string): Promise<JsonPurpose[]> {
  const res = await api.get('/dpa/purposes', { params: { uuid } })
  return res.data
}

export async function getDpaBenefits(uuid: string): Promise<JsonPurpose[]> {
  const res = await api.get('/dpa/benefits', { params: { uuid } })
  return res.data
}

export async function getDpaCohorts(uuid: string) {
  const res = await api.get('/dpa/cohorts', { params: { uuid } })
  return res.data
}

export async function getDpaDataSets(uuid: string) {
  const res = await api.get('/dpa/datasets', { params: { uuid } })
  return res.data
}

export async function getDpaDocuments(uuid: string): Promise<JsonDocumentation[]> {
  const res = await api.get('/dpa/documents', { params: { uuid } })
  return res.data
}

export async function updateDpaMappings(dpa: JsonDPA): Promise<string> {
  const res = await api.post('/dpa/updateMappings', dpa)
  return res.data
}

/** Replace an existing DPA's core fields (POST /dpa with its uuid; a null date keeps the stored one). */
export async function updateDpa(dpa: JsonDPA): Promise<string> {
  const res = await api.post('/dpa', dpa)
  return res.data
}
