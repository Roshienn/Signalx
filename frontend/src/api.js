const JWT_PATTERN = /^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/

export function normalizeJwtToken(value) {
  const token = typeof value === 'string' ? value.trim() : ''

  if (!token) {
    throw new Error('Paste a short-lived JWT to connect to the Gateway.')
  }

  if (!JWT_PATTERN.test(token)) {
    throw new Error('JWT format is invalid. Paste only the three-part ASCII token without quotes or hidden characters.')
  }

  return token
}

export async function apiRequest(path, token, options = {}) {
  const safeToken = normalizeJwtToken(token)
  const headers = new Headers(options.headers)
  headers.set('Authorization', `Bearer ${safeToken}`)

  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  let response
  try {
    response = await fetch(`/api${path}`, {
      ...options,
      headers,
    })
  } catch (requestError) {
    if (requestError instanceof TypeError) {
      throw new Error('Could not reach the API Gateway. Check that it is running and try again.')
    }
    throw requestError
  }

  const responseText = await response.text()
  let responseBody = null

  if (responseText) {
    try {
      responseBody = JSON.parse(responseText)
    } catch {
      responseBody = { message: responseText }
    }
  }

  if (!response.ok) {
    if (response.status === 401) {
      throw new Error('Authentication failed (HTTP 401). The JWT may be invalid or expired; generate a fresh token and reconnect.')
    }
    if (response.status === 403) {
      throw new Error('The Gateway denied this request (HTTP 403). Check the Gateway access configuration.')
    }

    const message = responseBody?.message || responseBody?.error || `Request failed with HTTP ${response.status}.`
    throw new Error(message)
  }

  return responseBody
}
