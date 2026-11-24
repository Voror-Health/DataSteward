import { api } from './apiClient'

export interface JsonRegion {
  uuid: string
  name: string
  description?: string
  organisationCount?: number
  organisations?: Record<string, string>
  parentRegions?: Record<string, string>
  childRegions?: Record<string, string>
  sharingAgreements?: Record<string, string>
  processingAgreements?: Record<string, string>
}

export async function addRegion(region: { name: string; description?: string }): Promise<string> {
  const res = await api.post('/region', region)
  return res.data
}

export async function getAllRegions(): Promise<JsonRegion[]> {
  const res = await api.get('/region')
  return res.data
}

export async function getRegion(uuid: string): Promise<JsonRegion> {
  const res = await api.get('/region', { params: { uuid } })
  return res.data
}

export async function searchRegions(searchData: string): Promise<JsonRegion[]> {
  const res = await api.get('/region', { params: { searchData } })
  return res.data
}

export async function getParentRegions(uuid: string): Promise<JsonRegion[]> {
  const res = await api.get('/region/parentRegions', { params: { uuid } })
  return res.data
}

export async function getChildRegions(uuid: string): Promise<JsonRegion[]> {
  const res = await api.get('/region/childRegions', { params: { uuid } })
  return res.data
}

export async function getOrganisationsForRegion(uuid: string) {
  const res = await api.get('/region/organisations', { params: { uuid } })
  return res.data
}

export async function getSharingAgreementsForRegion(uuid: string) {
  const res = await api.get('/region/sharingAgreements', { params: { uuid } })
  return res.data
}

export async function getProcessingAgreementsForRegion(uuid: string) {
  const res = await api.get('/region/processingAgreements', { params: { uuid } })
  return res.data
}

export async function updateRegionMappings(region: JsonRegion): Promise<string> {
  const res = await api.post('/region/updateMappings', region)
  return res.data
}
