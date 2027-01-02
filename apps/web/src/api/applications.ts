import type { Listing, Page } from './client'

export const states = ['SUBMITTED','SHORTLISTED','ACCEPTED','REJECTED','WITHDRAWN'] as const
export type Status = typeof states[number]
export type ApplicationPage = Page<Application> & { total: number; statusCounts: Record<Status, number> }
export type Candidate = { displayName: string | null; skills: string[] }
export type Preview = { candidate: Candidate; owner: boolean; existingId: string | null }
export type Application = {
  id: string
  opportunityId: string
  businessId: string
  businessName: string
  type: Listing['type']
  title: string
  candidate: Candidate
  submittedAt: string
  status: Status
  version: number
}
export type OutcomeState = { ownConfirmed: boolean; bothConfirmed: boolean; confirmedAt: string | null }
export type Detail = {
  application: Application
  applicant: boolean
  verified: boolean
  contactGranted: boolean
  contactAvailable: boolean
  outcome: OutcomeState | null
  history: { status: Status; recordedAt: string }[]
}
export type Update = {
  id: string
  applicationId: string
  title: string
  status: Status
  createdAt: string
  readAt: string | null
}
export type Consent = {
  granted: boolean
  eligible: boolean
  businessName: string
  noticeVersion: string
  phone: string | null
  changedAt: string | null
}
