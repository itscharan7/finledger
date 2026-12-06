import axios from 'axios'

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'

const client = axios.create({ baseURL })

// Attach the JWT to every outgoing request, if we have one.
client.interceptors.request.use((config) => {
  const token = localStorage.getItem('finledger_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// If the backend says the token is no longer valid, clear it and go to login.
client.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    // Spring Security answers an expired/invalid JWT with a bare 403 (empty body),
    // while a genuine "not your account" denial comes back as 403 WITH a JSON
    // message from the backend's exception handler. Only the first means the session is dead.
    const emptyForbidden = status === 403 && !error.response?.data?.message
    if (status === 401 || emptyForbidden) {
      localStorage.removeItem('finledger_token')
      localStorage.removeItem('finledger_user')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  },
)

// Generates a fresh idempotency key for a new money-moving request.
// Not auto-injected: the caller decides when a request is "new" vs "retried".
export function newIdempotencyKey() {
  return `web-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}

export default client
