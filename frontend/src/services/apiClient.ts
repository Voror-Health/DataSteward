import axios from 'axios'
import { getAppBasePath } from './routes'
import CasdoorService from './casdoor'

// Base URL resolves to "<appBase>api" so the SPA works whether served at the
// domain root or under a context path (e.g. /vhp-datasteward/).
export const api = axios.create({
  baseURL: getAppBasePath() + 'api',
})

// Attach the Casdoor bearer token to every request.
api.interceptors.request.use((config) => {
  const token = CasdoorService.GetAccessToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

// A 401 means the API refused the token (see recoverFromUnauthorized in casdoor.ts): refresh it and retry the
// request once; if it can't be refreshed, casdoor.ts sends the browser to sign in again.
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const config = error.config
    if (error.response?.status === 401 && config && !config._retriedAfter401) {
      config._retriedAfter401 = true
      if (await CasdoorService.recoverFromUnauthorized()) {
        return api.request(config)
      }
    }
    return Promise.reject(error)
  },
)
