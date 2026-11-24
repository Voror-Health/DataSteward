// Known top-level Vue route segments. Used by both the Casdoor auth service and
// the axios client to strip the SPA route portion from the URL when computing the
// deployed app base path (e.g. "/vhp-datasteward/"). Keep in sync with router/index.ts.
export const KNOWN_ROUTES: string[] = [
  'home',
  'organisations',
  'regions',
  'services',
  'dsas',
  'dsa',
  'dpas',
  'dpa',
  'cohorts',
  'cohort',
  'dataSets',
  'dataSet',
  'projects',
  'project',
  'audit',
  'mySharingOverview',
  'unauthorised',
  'subscribers',
  'users',
  'applications',
  'delegations',
  'callback',
]

export function getAppBasePath(): string {
  const path = window.location.pathname

  let routeIndex = -1
  for (const route of KNOWN_ROUTES) {
    const idx = path.indexOf('/' + route)
    if (idx > 0 && (routeIndex === -1 || idx < routeIndex)) {
      routeIndex = idx
    }
  }

  if (routeIndex > 0) {
    const base = path.substring(0, routeIndex)
    return base === '/' ? '/' : base + '/'
  }

  const parts = path.split('/').filter((p) => p)
  if (parts.length > 0 && !KNOWN_ROUTES.includes(parts[0])) {
    return '/' + parts[0] + '/'
  }

  return '/'
}
