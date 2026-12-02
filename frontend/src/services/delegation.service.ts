/** User Manager delegations (the Delegations page and the Users page organisation filter). */
import { api } from './apiClient'

export interface Delegation {
  uuid: string
  name: string
  rootOrganisation: string
  rootOrganisationName?: string
  rootOdsCode?: string
  organisationCount: number
}

export interface DelegationNode {
  organisationId: string
  name: string
  odsCode?: string
  /** Null for the root. */
  relationshipUuid: string | null
  createUsers: boolean
  createSuperUsers: boolean
  children: DelegationNode[]
}

export interface DelegatedOrganisation {
  uuid: string
  name: string
  odsCode?: string
  createUsers: boolean
  createSuperUsers: boolean
  /** The organisation asked about (first in the list). */
  own: boolean
}

export async function getDelegations(organisationId?: string): Promise<Delegation[]> {
  return (await api.get('/delegation', { params: organisationId ? { organisationId } : {} })).data
}

export async function getTree(uuid: string): Promise<{ delegation: Delegation; tree: DelegationNode | null }> {
  return (await api.get('/delegation/tree', { params: { uuid } })).data
}

export async function saveDelegation(d: { uuid?: string; name: string; rootOrganisation: string }): Promise<string> {
  return (await api.post('/delegation', d)).data
}

export async function deleteDelegation(uuid: string): Promise<void> {
  await api.delete('/delegation', { params: { uuids: uuid } })
}

export async function addOrganisation(delegation: string, parentUuid: string, childUuid: string, createUsers: boolean, createSuperUsers: boolean): Promise<string> {
  return (await api.post('/delegation/relationship', { delegation, parentUuid, childUuid, createUsers, createSuperUsers })).data
}

export async function setFlags(uuid: string, createUsers: boolean, createSuperUsers: boolean): Promise<void> {
  await api.post('/delegation/relationship', { uuid, createUsers, createSuperUsers })
}

/** Removes the organisation and everything below it. Returns how many were removed. */
export async function removeOrganisation(relationshipUuid: string): Promise<number> {
  return (await api.delete('/delegation/relationship', { params: { uuid: relationshipUuid } })).data
}

/** The organisation itself, then those delegated to it. */
export async function getDelegatedOrganisations(organisationId: string): Promise<DelegatedOrganisation[]> {
  return (await api.get('/delegation/delegatedOrganisations', { params: { organisationId } })).data
}

/** Every organisation in a delegation (super users). */
export async function getAllDelegatedOrganisations(): Promise<DelegatedOrganisation[]> {
  return (await api.get('/delegation/allOrganisations')).data
}
