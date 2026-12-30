import type { ApiErrorBody } from './types'

export const USE_MOCKS = import.meta.env.VITE_USE_MOCKS === 'true'

export type HttpMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
export type Query = Record<string, string | number | boolean | null | undefined>

/** Error thrown by every API call. `status` 0 means the server could not be reached. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: { field: string; message: string }[]

  constructor(status: number, code: string, message: string, fieldErrors: { field: string; message: string }[] = []) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
  }

  fieldError(field: string): string | undefined {
    return this.fieldErrors.find((error) => error.field === field)?.message
  }
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error
  const message = error instanceof Error ? error.message : 'Unexpected error'
  return new ApiError(0, 'CLIENT_ERROR', message)
}

// ---------------------------------------------------------------- session hooks

type Listener = () => void
let onUnauthenticated: Listener = () => {}
let onForbidden: Listener = () => {}

/** Registered by main.ts: what to do when the session is gone or a 403 is received. */
export function setSessionListeners(unauthenticated: Listener, forbidden: Listener): void {
  onUnauthenticated = unauthenticated
  onForbidden = forbidden
}

// ---------------------------------------------------------------- CSRF

/*
 * Spring Security keeps CSRF protection on. Two ways to obtain the token:
 *  1. if the backend uses CookieCsrfTokenRepository, read the XSRF-TOKEN cookie;
 *  2. otherwise (default, session repository) read the hidden `_csrf` field of
 *     Spring's generated /login page.
 * The token changes after login and logout, so it is reset then.
 */
interface CsrfToken {
  header: string
  parameter: string
  token: string
}

let csrf: CsrfToken | null = null

function readCookie(name: string): string | null {
  const match = document.cookie.split('; ').find((cookie) => cookie.startsWith(`${name}=`))
  return match ? decodeURIComponent(match.slice(name.length + 1)) : null
}

export function resetCsrfToken(): void {
  csrf = null
}

export async function getCsrfToken(force = false): Promise<CsrfToken | null> {
  if (USE_MOCKS) return null
  const cookie = readCookie('XSRF-TOKEN')
  if (cookie) {
    csrf = { header: 'X-XSRF-TOKEN', parameter: '_csrf', token: cookie }
    return csrf
  }
  if (csrf && !force) return csrf
  try {
    const response = await fetch('/login', { credentials: 'same-origin', headers: { Accept: 'text/html' } })
    const html = await response.text()
    const match =
      html.match(/name="_csrf"[^>]*value="([^"]+)"/) ?? html.match(/value="([^"]+)"[^>]*name="_csrf"/)
    csrf = match ? { header: 'X-CSRF-TOKEN', parameter: '_csrf', token: match[1] } : null
  } catch {
    csrf = null
  }
  return csrf
}

// ---------------------------------------------------------------- requests

function buildUrl(path: string, query?: Query): string {
  if (!query) return path
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') params.append(key, String(value))
  }
  const text = params.toString()
  return text ? `${path}?${text}` : path
}

function errorFromBody(status: number, body: unknown): ApiError {
  if (body && typeof body === 'object' && 'message' in body) {
    const error = body as Partial<ApiErrorBody>
    return new ApiError(status, error.code ?? error.error ?? 'HTTP_ERROR', error.message ?? 'Request failed', error.fieldErrors ?? [])
  }
  const defaults: Record<number, string> = {
    400: 'The request is invalid.',
    401: 'Your session has expired. Please sign in again.',
    403: 'You are not authorised to perform this action.',
    404: 'The requested item does not exist.',
    409: 'The request conflicts with the current state of the data.',
    422: 'The request breaks a business rule.',
    503: 'The service is temporarily unavailable. Please retry.',
  }
  return new ApiError(status, `HTTP_${status}`, defaults[status] ?? `Request failed (HTTP ${status}).`)
}

async function send<T>(method: HttpMethod, path: string, body: unknown, query: Query | undefined, retried: boolean): Promise<T> {
  const headers: Record<string, string> = {
    Accept: 'application/json',
    // Makes Spring Security answer 401/403 instead of redirecting to its login page.
    'X-Requested-With': 'XMLHttpRequest',
  }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (method !== 'GET') {
    const token = await getCsrfToken()
    if (token) headers[token.header] = token.token
  }

  let response: Response
  try {
    response = await fetch(buildUrl(path, query), {
      method,
      headers,
      credentials: 'same-origin',
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'The server cannot be reached. Check that the backend is running, then retry.')
  }

  if (response.redirected && new URL(response.url).pathname === '/login') {
    onUnauthenticated()
    throw new ApiError(401, 'UNAUTHENTICATED', 'Your session has expired. Please sign in again.')
  }
  if (response.status === 204) return undefined as T

  const contentType = response.headers.get('content-type') ?? ''
  const payload: unknown = contentType.includes('json') ? await response.json() : await response.text()

  if (!response.ok) {
    if (response.status === 403 && method !== 'GET' && !retried) {
      // A stale CSRF token also gives 403: refresh it once and retry.
      await getCsrfToken(true)
      return send<T>(method, path, body, query, true)
    }
    if (response.status === 401) onUnauthenticated()
    if (response.status === 403) onForbidden()
    throw errorFromBody(response.status, payload)
  }
  if (!contentType.includes('json')) {
    throw new ApiError(response.status, 'UNEXPECTED_RESPONSE', 'Unexpected response from the server.')
  }
  return payload as T
}

export async function request<T>(method: HttpMethod, path: string, body?: unknown, query?: Query): Promise<T> {
  if (USE_MOCKS) {
    const { mockRequest } = await import('./mock/handlers')
    return mockRequest<T>(method, path, body, query)
  }
  return send<T>(method, path, body, query, false)
}

export const http = {
  get: <T>(path: string, query?: Query) => request<T>('GET', path, undefined, query),
  post: <T>(path: string, body?: unknown) => request<T>('POST', path, body ?? {}),
  put: <T>(path: string, body: unknown) => request<T>('PUT', path, body),
  patch: <T>(path: string, body: unknown) => request<T>('PATCH', path, body),
  delete: <T>(path: string) => request<T>('DELETE', path),
}
