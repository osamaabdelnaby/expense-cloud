import http from './http'

/**
 * Resolves a relative attachment path to a full gateway URL.
 */
export function resolveAttachmentUrl(path) {
  if (!path) return ''
  if (path.startsWith('http')) return path
  // Strip leading slash if present to avoid double slashes
  const cleanPath = path.startsWith('/') ? path.substring(1) : path
  return `http://localhost:7000/${cleanPath}`
}

/** POST /service-claim/claim/submit -> ClaimVO */
export function submitClaim(payload) {
  return http.post('/service-claim/claim/submit', payload)
}

/** GET /service-claim/claim/list/{empId} -> ClaimVO[] */
export function listClaims(empId) {
  return http.get(`/service-claim/claim/list/${empId}`)
}

/** GET /service-claim/claim/list -> ClaimVO[] (all claims; manager visibility). */
export function listAllClaims() {
  return http.get('/service-claim/claim/list')
}

/** POST /service-claim/claim/cancel/{claimId} -> ClaimVO */
export function cancelClaim(claimId) {
  return http.post(`/service-claim/claim/cancel/${claimId}`)
}

/** POST /service-claim/claim/approve/{claimId} -> ClaimVO (PENDING only). */
export function approveClaim(claimId) {
  return http.post(`/service-claim/claim/approve/${claimId}`)
}

/** POST /service-claim/claim/reject/{claimId}?reason= -> ClaimVO (PENDING only). */
export function rejectClaim(claimId, reason) {
  return http.post(`/service-claim/claim/reject/${claimId}`, null, {
    params: { reason }
  })
}

/**
 * PUT /service-claim/claim/{claimId} -> ClaimVO (PENDING only).
 * Updates the editable fields: category, amount, description.
 */
export function updateClaim(claimId, payload) {
  return http.put(`/service-claim/claim/${claimId}`, payload)
}

/**
 * GET /service-claim/claim/degrade/{fail} -> Result<String>
 * Sentinel fault-injection resource (blockHandler = flow limit, fallback = fault).
 * `fail=true` forces the fallback path; `fail=false` returns the healthy payload.
 */
export function degradeClaim(fail) {
  return http.get(`/service-claim/claim/degrade/${fail}`)
}

/** POST /service-claim/claim/upload -> String (file URL) */
export function uploadFile(file) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post('/service-claim/claim/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}
