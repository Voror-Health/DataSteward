import CasdoorService from './casdoor'
import { canEdit, state } from './userManager'

/** Roles the API accepts for DataSteward writes (@RequiresAdmin in AdminRoles.java). Keep the two lists in sync. */
export const ADMIN_ROLES = ['vhp_ui_admin', 'datasteward_admin']

/**
 * Whether to show edit / add / delete controls. Once the User Manager profile is loaded (main.ts loads it before
 * mounting) this is the role selector's rule: Admin or Super User on the selected project, plus a Casdoor admin role
 * (see services/userManager.ts). Before that, the token's roles claim; when the token carries none, the controls are
 * shown and the API decides (403 for non-admins).
 */
export function isDataStewardAdmin(): boolean {
  if (state.loaded) return canEdit()
  const roles = CasdoorService.GetRoles()
  return roles === null || roles.some((r) => ADMIN_ROLES.includes(r))
}

/** Holds a Casdoor admin role (what the API's @RequiresAdmin checks), whatever project is selected. */
export function hasCasdoorAdminRole(): boolean {
  if (state.loaded) return !!state.profile?.casdoorAdmin
  const roles = CasdoorService.GetRoles()
  return roles === null || roles.some((r) => ADMIN_ROLES.includes(r))
}

/** Toast text for a failed write: a 403 means the user is not an admin. */
export function writeErrorDetail(err: any, what: string): string {
  return err?.response?.status === 403 ? `Only DataSteward admins can change ${what}.` : 'The change was not saved.'
}
