import { api } from './apiClient'

export interface JsonCohort {
  uuid: string
  name: string
  description?: string
  technicalDefinition?: string
  consentModelId?: number
}

export async function getAllCohorts(): Promise<JsonCohort[]> {
  const res = await api.get('/cohort')
  return res.data
}

export async function getCohort(uuid: string): Promise<JsonCohort> {
  const res = await api.get('/cohort', { params: { uuid } })
  return res.data
}

export async function searchCohorts(searchData: string): Promise<JsonCohort[]> {
  const res = await api.get('/cohort', { params: { searchData } })
  return res.data
}

export async function getCohortDsas(uuid: string) {
  const res = await api.get('/cohort/dsas', { params: { uuid } })
  return res.data
}

export async function getCohortDpas(uuid: string) {
  const res = await api.get('/cohort/dpas', { params: { uuid } })
  return res.data
}

export async function getCohortProjects(uuid: string) {
  const res = await api.get('/cohort/projects', { params: { uuid } })
  return res.data
}

export async function getCohortRegions(uuid: string) {
  const res = await api.get('/cohort/regions', { params: { uuid } })
  return res.data
}
