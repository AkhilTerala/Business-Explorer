import type { Language, Employment, Listing, Money, Page, Period } from './client'
import type { ManagedBusiness } from './businesses'

export type Category = Listing['type']
export const listingStatuses = ['DRAFT', 'PENDING', 'PUBLISHED', 'CLOSED', 'EXPIRED'] as const
export type ListingStatus = typeof listingStatuses[number]
export type OwnerListingPage = Page<Managed> & { total: number; statusCounts: Record<ListingStatus, number> }
export type Managed = {
  id: string
  businessId: string
  businessName: string
  businessStatus: ManagedBusiness['status']
  title: string
  description: string
  contentLanguage: Language
  localityId: string
  submittedAt: string | null
  feedback: string | null
  publishedAt: string | null
  closedAt: string | null
  closureReason: string | null
  createdAt: string
  expiresAt: string
  status: ListingStatus
  version: number
} & (
  | { type: 'JOB'; details: { employmentType: Employment | null; pay: Money | null; payPeriod: Period | null;
    workHours: string | null; skills: string[] | null } }
  | { type: 'PARTNERSHIP'; details: { role: string | null; capital: Money | null;
    ownershipTerms: string | null; profitTerms: string | null } }
  | { type: 'FRANCHISE'; details: { investment: Money | null; authorizationSummary: string | null; authorizationEvidenceId: string | null } }
)

export function amount(item: Managed) {
  return item.type === 'JOB' ? item.details.pay :
    item.type === 'PARTNERSHIP' ? item.details.capital : item.details.investment
}

// Parse the decimal string directly to avoid rounding a fractional rupee in floating point.
export function paise(text: string) {
  if (!/^\d+(\.\d{1,2})?$/.test(text)) return NaN
  const [whole, part = ''] = text.split('.')
  const value = Number(whole + part.padEnd(2, '0'))
  return Number.isSafeInteger(value) ? value : NaN
}

export function rupees(value?: number) {
  if (value == null) return ''
  const digits = String(value).padStart(3, '0')
  return digits.slice(0, -2) + '.' + digits.slice(-2)
}
