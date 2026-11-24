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

api.interceptors.response.use(
  (response) => response,
  (error) => Promise.reject(error),
)
