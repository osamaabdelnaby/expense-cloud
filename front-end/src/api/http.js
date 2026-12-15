import axios from 'axios'
import router from '../router'
import { clearSession, getToken } from '../utils/session'

/**
 * Shared Axios instance. All traffic goes to the API Gateway; the gateway in turn
 * load-balances to the downstream services. The gateway is the single origin for
 * every request — relative paths must always carry their `/service-*` prefix so
 * the gateway can route them (see api/assistant.js, api/claim.js, ...).
 */
export const GATEWAY_BASE_URL = 'http://localhost:7000'

const http = axios.create({
  baseURL: GATEWAY_BASE_URL,
  timeout: 15000
})

// Inject Authorization: Bearer <token> on every outgoing request.
http.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// Unwrap the unified Result<T> envelope ({ code, msg, data }); on 401 send the
// user back to the login screen.
http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) {
        return body.data
      }
      return Promise.reject(new Error(body.msg || 'Request failed'))
    }
    return body
  },
  (error) => {
    if (error.response && error.response.status === 401) {
      clearSession()
      if (router.currentRoute.value.path !== '/login') {
        router.push('/login')
      }
      return Promise.reject(new Error('Session expired, please sign in again'))
    }
    const message =
      (error.response && error.response.data && error.response.data.msg) ||
      error.message ||
      'Network error'
    return Promise.reject(new Error(message))
  }
)

export default http
