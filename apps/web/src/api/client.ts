import { useEffect, useState } from 'react'

export type Language = 'en' | 'te'
export type Locality = { id: string; nameEn: string; nameTe: string }
export type Business = { id: string; name: string; category: string; verified: true; sample: boolean }
export type Profile = { business: Business; locality: Locality; description: string; opportunitiesUrl: string }
export type Money = { minPaise: number; maxPaise: number }
export type Employment = 'PART_TIME' | 'FULL_TIME' | 'DAILY_WAGE'
export type Period = 'MONTH' | 'DAY' | 'WEEK' | 'HOUR'
export type Page<T> = { items: T[]; nextCursor: string | null }
export type LocalityCount = { localityId: string; count: number }
export type SearchPage = Page<Listing> & { total: number; localityCounts: LocalityCount[] }
export type Listing = {
  id: string
  title: string
  description: string
  business: Business
  locality: Locality
  contentLanguage: Language
  publishedAt: string
  expiresAt: string
} & (
  | { type: 'JOB'; details: { employmentType: Employment; pay: Money; payPeriod: Period; workHours: string; skills: string[] } }
  | { type: 'PARTNERSHIP'; details: { role: string; capital: Money; ownershipTerms: string; profitTerms: string } }
  | { type: 'FRANCHISE'; details: { investment: Money; authorizationSummary: string } }
)

type Result<T> = { data: T; error?: never } | { data?: never; error: number } | { data?: never; error?: never }

// Key every response by its full URL so changing filters can't flash stale results.
export function useRead<T>(path: string) {
  const [attempt, retry] = useState(0)
  const [result, set] = useState<{ path: string; value: Result<T> }>()
  useEffect(() => {
    const controller = new AbortController()
    const timeout = setTimeout(() => controller.abort('timeout'), 12000)
    let active = true
    fetch('/api/v1' + path, { signal: controller.signal, cache: 'no-store' })
      .then(async response => {
        const value = response.ok ? { data: await response.json() as T } : { error: response.status }
        if (active) set({ path, value })
      })
      .catch(() => { if (active) set({ path, value: { error: 503 } }) })
      .finally(() => clearTimeout(timeout))
    return () => { active = false; clearTimeout(timeout); controller.abort() }
  }, [path, attempt])
  const value: Result<T> = result?.path === path ? result.value : {}
  return { ...value, retry: () => { set(undefined); retry(n => n + 1) } }
}
