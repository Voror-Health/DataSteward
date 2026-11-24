import { api } from './apiClient'

export interface JsonDataSet {
  uuid: string
  name: string
  description?: string
  technicalDefinition?: string
}

export async function getAllDataSets(): Promise<JsonDataSet[]> {
  const res = await api.get('/dataSet')
  return res.data
}

export async function getDataSet(uuid: string): Promise<JsonDataSet> {
  const res = await api.get('/dataSet', { params: { uuid } })
  return res.data
}

export async function searchDataSets(searchData: string): Promise<JsonDataSet[]> {
  const res = await api.get('/dataSet', { params: { searchData } })
  return res.data
}

export async function getDataSetDsas(uuid: string) {
  const res = await api.get('/dataSet/dsas', { params: { uuid } })
  return res.data
}

export async function getDataSetDpas(uuid: string) {
  const res = await api.get('/dataSet/dpas', { params: { uuid } })
  return res.data
}

export async function getDataSetProjects(uuid: string) {
  const res = await api.get('/dataSet/projects', { params: { uuid } })
  return res.data
}

export async function getDataSetRegions(uuid: string) {
  const res = await api.get('/dataSet/regions', { params: { uuid } })
  return res.data
}
