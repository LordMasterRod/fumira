export class ApiError extends Error {
  constructor(message, status) { super(message); this.status = status }
}

async function request(method, url, body) {
  const opts = { method, headers: { 'X-Requested-With': 'fumira' }, credentials: 'same-origin' }
  if (body instanceof FormData) opts.body = body
  else if (body !== undefined) {
    opts.headers['Content-Type'] = 'application/json'
    opts.body = JSON.stringify(body)
  }
  let res
  try {
    res = await fetch('/api' + url, opts)
  } catch {
    throw new ApiError('Connexion impossible. Vérifiez votre réseau, puis réessayez.', 0)
  }
  const text = await res.text()
  let data = null
  try { data = text ? JSON.parse(text) : null } catch { /* réponse non JSON */ }
  if (!res.ok) throw new ApiError(data?.message || 'Le serveur ne répond pas. Réessayez dans un instant.', res.status)
  return data
}

export const api = {
  get: (u) => request('GET', u),
  post: (u, b) => request('POST', u, b),
  put: (u, b) => request('PUT', u, b),
  del: (u) => request('DELETE', u),
}
