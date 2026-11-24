import { api } from './apiClient'

export interface JsonAddress {
  uuid: string
  organisationUuid?: string
  buildingName?: string
  numberAndStreet?: string
  locality?: string
  city?: string
  county?: string
  postcode?: string
  lat?: number
  lng?: number
}

export interface JsonOrganisation {
  uuid: string
  name: string
  alternativeName?: string
  odsCode?: string
  icoCode?: string
  igToolkitStatus?: string
  dateOfRegistration?: string
  registrationPerson?: string
  evidenceOfRegistration?: string
  isService?: string
  type: number
  active: boolean
  bulkImported?: string
  bulkItemUpdated?: string
  bulkConflictedWith?: string
  systemSupplierSystemId?: number | null
  systemSupplierReference?: string
  systemSupplierSharingActivated?: number | null
  regions?: Record<string, string>
  parentOrganisations?: Record<string, string>
  childOrganisations?: Record<string, string>
  services?: Record<string, string>
  dpaPublishing?: Record<string, string>
  dsaPublishing?: Record<string, string>
  dsaSubscribing?: Record<string, string>
  addresses?: JsonAddress[]
}

export interface OrganisationType {
  id: number
  organisationType: string
}

export async function getOrganisation(uuid: string): Promise<JsonOrganisation> {
  const res = await api.get('/organisation', { params: { uuid } })
  return res.data
}

export async function searchOrganisations(
  searchData: string,
  searchType?: 'services' | 'organisations',
  pageNumber?: number,
  pageSize?: number,
  orderColumn?: string,
  descending?: boolean,
): Promise<JsonOrganisation[]> {
  const res = await api.get('/organisation', {
    params: { searchData, searchType, pageNumber, pageSize, orderColumn, descending },
  })
  return res.data
}

export interface OrganisationLazyParams {
  page: number
  rows: number
  sortField?: string | null
  sortOrder?: number | null
  filters?: string | null
}

/** Matches the original OrganisationApi.getFilteredOrganisations' lazyParams -> query mapping. */
export async function getFilteredOrganisations(
  lazyParams: OrganisationLazyParams,
  searchType: 'services' | 'organisations' = 'organisations',
): Promise<JsonOrganisation[]> {
  return searchOrganisations(
    lazyParams.filters ?? '',
    searchType,
    lazyParams.page + 1,
    lazyParams.rows,
    lazyParams.sortField ?? undefined,
    lazyParams.sortOrder === 1,
  )
}

export async function getOrganisationTotal(
  searchType: 'services' | 'organisations' = 'organisations',
): Promise<number> {
  const res = await api.get('/organisation/searchCount', { params: { searchType } })
  return res.data
}

export async function getFilteredOrganisationTotal(
  expression: string | null | undefined,
  searchType: 'services' | 'organisations' = 'organisations',
): Promise<number> {
  const res = await api.get('/organisation/searchCount', { params: { expression, searchType } })
  return res.data
}

export async function getAddressesForOrganisation(uuid: string): Promise<JsonAddress[]> {
  const res = await api.get('/organisation/addresses', { params: { uuid } })
  return res.data
}

export async function getRegionsForOrganisation(uuid: string) {
  const res = await api.get('/organisation/regions', { params: { uuid } })
  return res.data
}

export async function getParentOrganisations(uuid: string, isService = false) {
  const res = await api.get('/organisation/parentOrganisations', {
    params: { uuid, isService: isService ? '1' : '0' },
  })
  return res.data
}

export async function getChildOrganisations(uuid: string) {
  const res = await api.get('/organisation/childOrganisations', { params: { uuid } })
  return res.data
}

export async function getServicesForOrganisation(uuid: string) {
  const res = await api.get('/organisation/services', { params: { uuid } })
  return res.data
}

export async function getOrganisationTypes(): Promise<OrganisationType[]> {
  const res = await api.get('/organisation/organisationTypes')
  return res.data
}

export async function getDpasPublishing(uuid: string) {
  const res = await api.get('/organisation/dpasPublishing', { params: { uuid } })
  return res.data
}

export async function getDsasPublishing(uuid: string) {
  const res = await api.get('/organisation/dsasPublishing', { params: { uuid } })
  return res.data
}

export async function getDsasSubscribing(uuid: string) {
  const res = await api.get('/organisation/dsasSubscribing', { params: { uuid } })
  return res.data
}

export async function getProjectsPublishing(uuid: string) {
  const res = await api.get('/organisation/projectsPublishing', { params: { uuid } })
  return res.data
}

export async function addOrganisation(org: {
  name: string
  type: number
  alternativeName?: string
  odsCode?: string
  icoCode?: string
  igToolkitStatus?: string
  dateOfRegistration?: string
  registrationPerson?: string
  evidenceOfRegistration?: string
  isService?: string
  systemSupplierSystemId?: number
  systemSupplierReference?: string
  systemSupplierSharingActivated?: number
  active?: boolean
}): Promise<string> {
  const res = await api.post('/organisation', org)
  return res.data
}

/** Replace an existing organisation's core fields (POST /organisation with its uuid). Send the whole organisation:
 *  fields left out are cleared, as in legacy DSM. Addresses and relationships are not changed. */
export async function updateOrganisation(org: JsonOrganisation): Promise<string> {
  const { addresses, regions, parentOrganisations, childOrganisations, services, dpaPublishing, dsaPublishing,
    dsaSubscribing, ...core } = org
  const res = await api.post('/organisation', core)
  return res.data
}

export async function updateOrganisationMappings(org: JsonOrganisation): Promise<string> {
  const res = await api.post('/organisation/updateMappings', org)
  return res.data
}

export async function deleteOrganisations(uuids: string[]): Promise<void> {
  const params = new URLSearchParams()
  for (const uuid of uuids) {
    params.append('uuids', uuid)
  }
  await api.delete(`/organisation?${params.toString()}`)
}
