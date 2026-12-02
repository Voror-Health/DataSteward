/**
 * The signed-in user's User Manager profile and the role selector (port of the original DSM
 * API/UserManager/UserManager.ts + AccessManager.ts).
 *
 * The user picks which of their project assignments (organisation + project) they act as. That project's access
 * profiles for DataSteward's UM application decide their level, with the original DSM's rules:
 * Super User (or a profile flagged super user) > Admin > Config > Viewer; Viewer or better may open DataSteward,
 * Admin or Super User may edit. The selection is remembered per user in this browser; the star sets the default.
 *
 * Fallback, so that nobody is locked out before User Manager data is set up: a user with no assignment that grants
 * any DataSteward profile keeps the Casdoor-role behaviour (everyone may view, the Casdoor admin roles may edit).
 *
 * Editing still needs a Casdoor admin role too: the API's @RequiresAdmin checks those roles, not the selector.
 */
import { reactive } from 'vue'
import { api } from './apiClient'
import CasdoorService from './casdoor'

export interface UserProject {
  id: string
  userId?: string
  organisationId: string
  organisationName?: string
  projectId: string
  projectName?: string
  default: boolean
  accessProfiles?: string[]
  superUser?: boolean
  userLabel?: string
  userName?: string
}

export interface UserProfile {
  name: string
  displayName?: string
  userId?: string | null
  casdoorAdmin: boolean
  applicationName?: string
  regionId?: string
  regionName?: string
  projects: UserProject[]
  userManagerError?: string
}

export type AccessLevel = 'Super User' | 'Admin' | 'Config' | 'Viewer' | 'None'

export const state = reactive({
  loaded: false,
  profile: null as UserProfile | null,
  selected: null as UserProject | null,
})

/** The ADMIN_ROLES of services/admin.ts (kept here to avoid an import cycle). */
const CASDOOR_ADMIN_ROLES = ['vhp_ui_admin', 'datasteward_admin']

function storageKey() {
  return `datasteward.selectedProject.${state.profile?.name ?? ''}`
}

function readStored(): string | null {
  try {
    return localStorage.getItem(storageKey())
  } catch {
    return null
  }
}

function writeStored(id: string) {
  try {
    localStorage.setItem(storageKey(), id)
  } catch {
    /* private window etc.: the selection just isn't remembered */
  }
}

/** Load the profile (call once before mounting). Never throws: on failure the Casdoor-role fallback applies. */
export async function loadProfile(): Promise<void> {
  try {
    const res = await api.get('/me/profile')
    state.profile = res.data
  } catch (err) {
    console.error('Could not load the User Manager profile', err)
    const roles = CasdoorService.GetRoles()
    state.profile = {
      name: CasdoorService.GetUserName() ?? '',
      casdoorAdmin: roles === null || roles.some((r) => CASDOOR_ADMIN_ROLES.includes(r)),
      projects: [],
      userManagerError: 'Your User Manager assignments could not be loaded.',
    }
  }
  const projects = state.profile?.projects ?? []
  const stored = readStored()
  state.selected =
    projects.find((p) => p.id === stored) ?? projects.find((p) => p.default) ?? projects[0] ?? null
  state.loaded = true
}

/** True when User Manager decides access (the user has at least one assignment granting a DataSteward profile). */
export function userManagerActive(): boolean {
  return (state.profile?.projects ?? []).some((p) => (p.accessProfiles ?? []).length > 0)
}

export function levelOf(project: UserProject | null): AccessLevel {
  const profiles = project?.accessProfiles ?? []
  if (project?.superUser || profiles.includes('Super User')) return 'Super User'
  if (profiles.includes('Admin')) return 'Admin'
  if (profiles.includes('Config')) return 'Config'
  if (profiles.includes('Viewer')) return 'Viewer'
  return 'None'
}

/** The current access level (see the file comment for the fallback). */
export function accessLevel(): AccessLevel {
  if (!userManagerActive()) {
    return state.profile?.casdoorAdmin ? 'Super User' : 'Viewer'
  }
  return levelOf(state.selected)
}

export function canView(): boolean {
  return accessLevel() !== 'None'
}

/** May edit: Admin or Super User on the selected project, and a Casdoor admin role (which the API checks). */
export function canEdit(): boolean {
  const level = accessLevel()
  return !!state.profile?.casdoorAdmin && (level === 'Admin' || level === 'Super User')
}

export function selectProject(project: UserProject) {
  state.selected = project
  writeStored(project.id)
}

/** Star a project as the default (saved on the server). */
export async function setDefaultProject(project: UserProject): Promise<void> {
  await api.post('/me/defaultProject', null, { params: { userProjectId: project.id } })
  for (const p of state.profile?.projects ?? []) p.default = p.id === project.id
}

// ---------------------------------------------------------------- user administration (admins)

export interface UmUser {
  name: string
  userId?: string
  displayName?: string
  firstName?: string
  lastName?: string
  email?: string
  phone?: string
  enabled?: boolean
  /** Write-only: a new user's password, or a reset. */
  password?: string
}

export interface ApplicationPolicy {
  id: string
  name: string
  description?: string
}

export interface UserDetail {
  user: UmUser
  projects: UserProject[]
  regionId: string | null
  applicationPolicyId: string | null
}

export function userLabel(u: UmUser): string {
  const full = `${u.firstName ?? ''} ${u.lastName ?? ''}`.trim()
  return u.displayName || full || u.name
}

/** Casdoor users; with an organisation, only those with an assignment there. */
export async function getUsers(search?: string, organisationId?: string): Promise<UmUser[]> {
  const params: Record<string, string> = {}
  if (search) params.search = search
  if (organisationId) params.organisationId = organisationId
  return (await api.get('/user/users', { params })).data
}

export async function getUser(name: string): Promise<UserDetail> {
  return (await api.get('/user/user', { params: { name } })).data
}

export async function createUser(user: UmUser): Promise<UmUser> {
  return (await api.post('/user/create', user)).data
}

export async function updateUser(user: UmUser): Promise<UmUser> {
  return (await api.post('/user/update', user)).data
}

export async function saveAssignments(body: {
  name: string
  projects?: { id?: string; organisationId: string; projectId: string; default: boolean }[]
  regionId?: string
  applicationPolicyId?: string
}): Promise<{ userId: string; projects: UserProject[]; regionId: string | null; applicationPolicyId: string | null }> {
  return (await api.post('/user/assignments', body)).data
}

export async function getApplicationPolicies(): Promise<ApplicationPolicy[]> {
  return (await api.get('/user/applicationPolicies')).data
}

/** Casdoor user id → display name, for project leads. */
export async function getUserLabels(ids: string[]): Promise<Record<string, string>> {
  const clean = ids.filter((i) => !!i)
  if (clean.length === 0) return {}
  const params = new URLSearchParams()
  for (const id of clean) params.append('ids', id)
  return (await api.get(`/user/labels?${params.toString()}`)).data
}

/** Users assigned to a project ("Authority to share"). */
export async function getUsersAssignedToProject(uuid: string): Promise<UserProject[]> {
  return (await api.get('/project/usersAssigned', { params: { uuid } })).data
}

export async function getProjectApplicationPolicy(uuid: string): Promise<string | null> {
  return (await api.get('/project/applicationPolicy', { params: { uuid } })).data.applicationPolicyId ?? null
}

export async function setProjectApplicationPolicy(projectUuid: string, applicationPolicyId: string | null): Promise<void> {
  await api.post('/project/applicationPolicy', { projectUuid, applicationPolicyId: applicationPolicyId ?? '' })
}
