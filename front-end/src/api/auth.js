import http from './http'

/** POST /service-employee/auth/login -> LoginVO { token, employee } */
export function login(payload) {
  return http.post('/service-employee/auth/login', payload)
}
