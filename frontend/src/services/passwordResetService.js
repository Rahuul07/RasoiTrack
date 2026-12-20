const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'

async function sendRequest(endpoint, body) {
  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(body),
  })

  const data = await response.json().catch(() => ({}))

  if (!response.ok) {
    throw new Error(data.message || 'Something went wrong. Please try again.')
  }

  return data
}

export function requestPasswordReset(email) {
  return sendRequest('/api/auth/forgot-password', { email })
}

export function resetPassword(token, password) {
  return sendRequest('/api/auth/reset-password', {
    token,
    password,
  })
}