/**
 * User Manager applications, access profiles and application policies (the Applications page). Port of the legacy
 * User Manager configuration services. Reads are open to signed-in users; writes need a Casdoor admin role.
 */
import { api } from './apiClient'

export interface Application {
  id: string
  name: string
  description: string
  applicationTree?: string
  profileCount: number
}

export interface AccessProfile {
  id: string
  applicationId: string
  applicationName: string
  name: string
  description: string
  superUser: boolean
}

export interface Policy {
  id: string
  name: string
  description: string
  jobCategoryId: string
  jobCategoryName?: string
  profileCount: number
  userCount: number
  projectCount: number
}

export interface JobCategory {
  id: string
  code: string
  name: string
}

export async function getApplications(): Promise<Application[]> {
  return (await api.get('/application')).data
}

export async function getApplication(id: string): Promise<{ application: Application; profiles: AccessProfile[] }> {
  return (await api.get('/application/detail', { params: { id } })).data
}

export async function getAllProfiles(): Promise<AccessProfile[]> {
  return (await api.get('/application/profiles')).data
}

/** Create (no id: returns the new id) or update. */
export async function saveApplication(app: { id?: string; name: string; description: string; applicationTree?: string }): Promise<string> {
  return (await api.post('/application', app)).data
}

export async function deleteApplications(ids: string[]): Promise<void> {
  const params = new URLSearchParams()
  ids.forEach((i) => params.append('ids', i))
  await api.delete(`/application?${params.toString()}`)
}

export async function saveProfile(p: { id?: string; applicationId: string; name: string; description: string; superUser: boolean }): Promise<string> {
  return (await api.post('/application/profile', p)).data
}

export async function deleteProfile(id: string): Promise<void> {
  await api.delete('/application/profile', { params: { id } })
}

/** Names of the policies that grant the profile. */
export async function getProfilePolicies(id: string): Promise<string[]> {
  return (await api.get('/application/profile/policies', { params: { id } })).data
}

export async function getPolicies(): Promise<Policy[]> {
  return (await api.get('/applicationPolicy')).data
}

export async function getPolicy(id: string): Promise<{ policy: Policy; profiles: AccessProfile[] }> {
  return (await api.get('/applicationPolicy/detail', { params: { id } })).data
}

export async function getJobCategories(): Promise<JobCategory[]> {
  return (await api.get('/applicationPolicy/jobCategories')).data
}

export async function savePolicy(p: { id?: string; name: string; description: string; jobCategoryId: string }): Promise<string> {
  return (await api.post('/applicationPolicy', p)).data
}

export async function setPolicyProfiles(policyId: string, profileIds: string[]): Promise<AccessProfile[]> {
  return (await api.post('/applicationPolicy/profiles', { policyId, profileIds })).data
}

export async function deletePolicy(id: string): Promise<void> {
  await api.delete('/applicationPolicy', { params: { id } })
}

/** The API's message for a 400/409, else a generic one (403: not an admin). */
export function apiErrorDetail(err: any, what: string): string {
  const status = err?.response?.status
  if (status === 403) return `Only DataSteward admins can change ${what}.`
  if (typeof err?.response?.data === 'string' && err.response.data) return err.response.data
  return 'The change was not saved.'
}
