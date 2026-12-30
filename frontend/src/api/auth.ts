import { ApiError, USE_MOCKS, getCsrfToken, http, resetCsrfToken } from './http'
import type { Me } from './types'

/**
 * Session API. Sign-in uses Spring Security's form login (POST /login,
 * fields `email` and `password`), which then redirects to /api/me.
 */
export const authApi = {
  async me(): Promise<Me | null> {
    try {
      return await http.get<Me>('/api/me')
    } catch (error) {
      if (error instanceof ApiError && (error.status === 401 || error.status === 403)) return null
      throw error
    }
  },

  async login(email: string, password: string): Promise<Me> {
    if (USE_MOCKS) {
      const { mockLogin } = await import('./mock/handlers')
      return mockLogin(email, password)
    }
    const token = await getCsrfToken(true)
    const form = new URLSearchParams({ email, password })
    if (token) form.append(token.parameter, token.token)

    let response: Response
    try {
      response = await fetch('/login', {
        method: 'POST',
        body: form,
        credentials: 'same-origin',
        headers: { Accept: 'application/json' },
      })
    } catch {
      throw new ApiError(0, 'NETWORK_ERROR', 'The server cannot be reached. Check that the backend is running.')
    } finally {
      resetCsrfToken()
    }

    const landedOn = new URL(response.url).pathname
    if (!response.ok || landedOn === '/login') {
      throw new ApiError(401, 'BAD_CREDENTIALS', 'Wrong email or password, or the account is not active.')
    }
    if (landedOn === '/api/me' && (response.headers.get('content-type') ?? '').includes('json')) {
      return (await response.json()) as Me
    }
    const me = await authApi.me()
    if (!me) throw new ApiError(401, 'BAD_CREDENTIALS', 'Sign-in failed. Please retry.')
    return me
  },

  async logout(): Promise<void> {
    if (USE_MOCKS) {
      const { mockLogout } = await import('./mock/handlers')
      return mockLogout()
    }
    const token = await getCsrfToken()
    const form = new URLSearchParams()
    if (token) form.append(token.parameter, token.token)
    try {
      await fetch('/logout', { method: 'POST', body: form, credentials: 'same-origin' })
    } finally {
      resetCsrfToken()
    }
  },
}
