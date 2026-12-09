// Casdoor authentication service (OIDC authorization-code flow).
// Replaces the legacy Keycloak-JS adapter used by DSM/UM.
//
// The OIDC client config (endpoint/clientId/organization/application) is fetched from
// the backend's public `/public/system/auth-config`, which reads the same config-DB `auth`
// row (app_id=datasteward) that CasdoorAuthenticatorValve uses — so there is no separate
// static casdoor.json to keep in sync with the config DB. Note: this must be `/public/...`,
// not `/api/...` — CasdoorAuthenticatorValve treats every `/api/*` path as protected
// regardless of web.xml, and this call happens before we hold a token.
//
// The authorization-code/refresh-token exchange itself goes through the backend's
// `/public/system/auth-token`, not Casdoor's token endpoint directly: this Casdoor
// application is a confidential client (it has a real client-secret), and that secret
// must never reach the browser. The backend holds the secret (same config-DB `auth` row)
// and does the actual Casdoor token-endpoint call server-side.

import { getAppBasePath } from './routes'

let accessToken: string | null = null
let refreshToken: string | null = null
let tokenExpiry = 0
let refreshTimer: ReturnType<typeof setTimeout> | null = null
let authenticated = false

window.__casdoorReady = false

function getCallbackUrl(): string {
  return `${window.location.origin}${getAppBasePath()}callback`
}

interface CasdoorConfig {
  endpoint: string
  clientId: string
  organization: string
  application: string
  authorizePath?: string
  logoutPath?: string
}

let config: CasdoorConfig | null = null

async function loadConfig(): Promise<CasdoorConfig | null> {
  if (config) return config
  try {
    const response = await fetch(`${getAppBasePath()}public/system/auth-config`)
    if (!response.ok) throw new Error(`auth-config request failed: ${response.status}`)
    config = await response.json()
    return config
  } catch (e) {
    console.error('Failed to load Casdoor auth config from /public/system/auth-config:', e)
    return null
  }
}

function generateState(): string {
  return Math.random().toString(36).substring(2) + Date.now().toString(36)
}

function isTokenValid(): boolean {
  return !!accessToken && Date.now() < tokenExpiry
}

function getTokenPayload(): any {
  if (!accessToken) return null
  try {
    const parts = accessToken.split('.')
    if (parts.length !== 3) return null
    return JSON.parse(atob(parts[1]))
  } catch {
    return null
  }
}

async function login(): Promise<boolean> {
  const cfg = await loadConfig()
  if (!cfg) {
    console.error('No Casdoor configuration found')
    return false
  }

  // After a logout Casdoor returns to the callback without a code: go to the start page after the next login, not there.
  const onCallback = window.location.pathname.endsWith('/callback')
  sessionStorage.setItem('casdoor_return_path',
    onCallback ? getAppBasePath() : window.location.pathname + window.location.search)

  const redirectUri = getCallbackUrl()
  const state = generateState()
  sessionStorage.setItem('casdoor_state', state)

  const params = new URLSearchParams({
    response_type: 'code',
    client_id: cfg.clientId,
    redirect_uri: redirectUri,
    scope: 'openid profile email',
    state,
    organization: cfg.organization || 'built-in',
  })

  const authorizePath = cfg.authorizePath || '/login/oauth/authorize'
  window.location.href = `${cfg.endpoint}${authorizePath}?${params.toString()}`
  return false
}

async function handleCallback(): Promise<boolean> {
  const cfg = await loadConfig()
  if (!cfg) return false

  const urlParams = new URLSearchParams(window.location.search)
  const code = urlParams.get('code')
  const state = urlParams.get('state')

  if (!code) {
    console.error('No authorization code in callback')
    return false
  }

  const savedState = sessionStorage.getItem('casdoor_state')
  if (state && savedState && state !== savedState) {
    console.error('CSRF state mismatch')
    return false
  }
  sessionStorage.removeItem('casdoor_state')

  try {
    const redirectUri = getCallbackUrl()
    const tokenResponse = await fetch(`${getAppBasePath()}public/system/auth-token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        grantType: 'authorization_code',
        code,
        redirectUri,
      }),
    })

    if (!tokenResponse.ok) {
      throw new Error(`Token exchange failed: ${tokenResponse.status}`)
    }

    const tokens = await tokenResponse.json()
    accessToken = tokens.access_token
    refreshToken = tokens.refresh_token
    tokenExpiry = Date.now() + tokens.expires_in * 1000
    authenticated = true

    localStorage.setItem('casdoor_access_token', tokens.access_token)
    localStorage.setItem('casdoor_refresh_token', tokens.refresh_token)
    localStorage.setItem('casdoor_token_expiry', tokenExpiry.toString())

    const returnPath = sessionStorage.getItem('casdoor_return_path') || getAppBasePath()
    sessionStorage.removeItem('casdoor_return_path')
    window.location.href = returnPath
    return true
  } catch (e) {
    console.error('Token exchange failed:', e)
    return false
  }
}

function clearTokens(): void {
  if (refreshTimer) clearTimeout(refreshTimer)
  accessToken = null
  refreshToken = null
  authenticated = false
  localStorage.removeItem('casdoor_access_token')
  localStorage.removeItem('casdoor_refresh_token')
  localStorage.removeItem('casdoor_token_expiry')
  sessionStorage.clear()
}

async function refreshAccessToken(): Promise<boolean> {
  if (!refreshToken) return false

  try {
    const response = await fetch(`${getAppBasePath()}public/system/auth-token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        grantType: 'refresh_token',
        refreshToken,
      }),
    })

    if (!response.ok) throw new Error('Token refresh failed')

    const tokens = await response.json()
    accessToken = tokens.access_token
    refreshToken = tokens.refresh_token || refreshToken
    tokenExpiry = Date.now() + tokens.expires_in * 1000

    localStorage.setItem('casdoor_access_token', tokens.access_token)
    localStorage.setItem('casdoor_refresh_token', refreshToken!)
    localStorage.setItem('casdoor_token_expiry', tokenExpiry.toString())
    return true
  } catch (e) {
    console.error('Token refresh failed:', e)
    // Not LogOut(): Casdoor no longer accepts this token, so it would answer with an error instead of redirecting.
    clearTokens()
    await login()
    return false
  }
}

function beginRefreshCycle(): void {
  if (refreshTimer) clearTimeout(refreshTimer)
  const delay = Math.max(tokenExpiry - Date.now() - 30000, 5000)
  refreshTimer = setTimeout(async () => {
    if (await refreshAccessToken()) beginRefreshCycle()
  }, delay)
}

// A token can look valid here (its stored expiry is in the future) and still be refused by the API: Casdoor was
// reset or rebuilt (new signing certificate), the session was ended elsewhere, or the token was saved by an older
// sign-in. Without this the app kept sending that token from localStorage and every call failed with 401 until the
// stored expiry passed (Opera GX, 2026-12-07). One recovery runs at a time; concurrent 401s share it.
let recovery: Promise<boolean> | null = null
const RELOGIN_KEY = 'casdoor_relogin_at'

async function recoverFromUnauthorized(): Promise<boolean> {
  if (!recovery) {
    recovery = (async () => {
      if (refreshToken) {
        try {
          const response = await fetch(`${getAppBasePath()}public/system/auth-token`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ grantType: 'refresh_token', refreshToken }),
          })
          if (response.ok) {
            const tokens = await response.json()
            accessToken = tokens.access_token
            refreshToken = tokens.refresh_token || refreshToken
            tokenExpiry = Date.now() + tokens.expires_in * 1000
            localStorage.setItem('casdoor_access_token', tokens.access_token)
            localStorage.setItem('casdoor_refresh_token', refreshToken!)
            localStorage.setItem('casdoor_token_expiry', tokenExpiry.toString())
            beginRefreshCycle()
            return true
          }
        } catch (e) {
          console.error('Token refresh after 401 failed:', e)
        }
      }
      // Sign in again, but at most once a minute: if a fresh token is refused too (e.g. the API's Casdoor settings
      // are wrong), redirecting every time would loop between the app and Casdoor.
      const last = parseInt(localStorage.getItem(RELOGIN_KEY) || '0')
      if (Date.now() - last < 60000) return false
      localStorage.setItem(RELOGIN_KEY, Date.now().toString())
      clearTokens()
      await login()
      return false
    })().finally(() => {
      recovery = null
    })
  }
  return recovery
}

interface CallbackOneParam<T1 = void, T2 = void> {
  (param1: T1): T2
}

const CasdoorService = {
  init: async (onAuthenticatedCallback: CallbackOneParam<boolean>): Promise<void> => {
    const storedToken = localStorage.getItem('casdoor_access_token')
    const storedRefresh = localStorage.getItem('casdoor_refresh_token')
    const storedExpiry = localStorage.getItem('casdoor_token_expiry')

    if (storedToken && storedRefresh && storedExpiry) {
      accessToken = storedToken
      refreshToken = storedRefresh
      tokenExpiry = parseInt(storedExpiry)
      authenticated = true
    }

    const urlParams = new URLSearchParams(window.location.search)

    if (urlParams.get('code')) {
      const success = await handleCallback()
      if (success) {
        window.__casdoorReady = true
        beginRefreshCycle()
        onAuthenticatedCallback(true)
      } else {
        onAuthenticatedCallback(false)
      }
    } else if (!isTokenValid()) {
      await login()
    } else {
      window.__casdoorReady = true
      beginRefreshCycle()
      onAuthenticatedCallback(true)
    }
  },

  GetAccessToken: (): string | null => accessToken,
  /** After a 401 from the API: refresh the token (true: retry the request) or start a new sign-in (false). */
  recoverFromUnauthorized,
  GetRefreshToken: (): string | null => refreshToken,

  // Ends the Casdoor session and returns to its login page. Casdoor only redirects back when it is given the token
  // (which it then expires) and an address on the application's redirect list: the callback, which sends a browser
  // without a token to the login page. Anything else leaves the user on Casdoor's raw JSON answer.
  LogOut: (): void => {
    const token = accessToken
    clearTokens()

    loadConfig().then((cfg) => {
      if (cfg?.endpoint && token) {
        const params = new URLSearchParams({ id_token_hint: token, post_logout_redirect_uri: getCallbackUrl() })
        const logoutPath = cfg.logoutPath || '/api/logout'
        window.location.href = `${cfg.endpoint}${logoutPath}?${params.toString()}`
      } else {
        window.location.reload()
      }
    })
  },

  GetUserID: (): string | null => getTokenPayload()?.sub || null,
  GetUserName: (): string | null => getTokenPayload()?.preferred_username || getTokenPayload()?.username || getTokenPayload()?.name || null,
  GetOrgUuid: (): string | null => getTokenPayload()?.organisation_id || getTokenPayload()?.org || getTokenPayload()?.organisation_uuid || null,
  /**
   * Role names in the access token's `roles` claim (Casdoor puts role objects there; plain strings are accepted
   * too). Returns null when the token has no `roles` claim at all, so callers can tell "no roles" from "unknown".
   * Only for showing/hiding UI: the API enforces roles itself.
   */
  GetRoles: (): string[] | null => {
    const roles = getTokenPayload()?.roles
    if (!Array.isArray(roles)) return null
    return roles.map((r: any) => (typeof r === 'string' ? r : r?.name)).filter((n: any) => typeof n === 'string')
  },
  getTokenParsed: (): any => getTokenPayload(),
  isAuthenticated: (): boolean => authenticated && isTokenValid(),
}

export default CasdoorService
