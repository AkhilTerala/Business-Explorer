import type { Language } from './client'

export type User = {
  id: string
  displayName: string | null
  language: Language
  roles: ('SEEKER' | 'OWNER' | 'ADMIN')[]
}
export type Session = {
  csrfToken: string
  user: User | null
  deliveryMode: 'LOCAL' | 'UNAVAILABLE' | 'SMS'
}
export type Profile = Omit<User, 'roles'> & {
  localityId: string | null
  skills: string[]
  interests: string[]
  experience: string | null
  investmentBudgetPaise: number | null
  version: number
}
export type Challenge = { challengeId: string; expiresAt: string }
export type Versioned<T> = { value: T; etag: string | null }

export class AccountError extends Error {
  constructor(public status: number, public code: string) { super(code) }
}

// Keep the CSRF token in memory. The browser alone handles the HttpOnly session cookie.
export async function accountRequest<T>(path: string, method = 'GET', session?: Session,
  body?: object, etag?: string | null): Promise<Versioned<T>> {
  const headers = new Headers()
  if (session) headers.set('X-CSRF-Token', session.csrfToken)
  if (etag) headers.set('If-Match', etag)
  if (body && !(body instanceof FormData)) headers.set('Content-Type', 'application/json')
  const response = await fetch('/api/v1/' + path, {
    method, headers, body: body instanceof FormData ? body : body && JSON.stringify(body), credentials: 'same-origin',
    signal: AbortSignal.timeout(12000), cache: 'no-store',
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}))
    throw new AccountError(response.status, problem.code)
  }
  return { value: response.status === 204 ? undefined : await response.json(), etag: response.headers.get('ETag') }
}
