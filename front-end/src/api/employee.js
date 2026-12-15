import http from './http'

/** GET /service-employee/employee/{id} -> EmployeeDTO */
export function getEmployee(id) {
  return http.get(`/service-employee/employee/${id}`)
}

/** GET /service-employee/employee/port -> active port (8071 / 8072) */
export function getEmployeePort() {
  return http.get('/service-employee/employee/port')
}
