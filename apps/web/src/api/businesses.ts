import { accountRequest, type Session } from './identity'

export type Fields = { name: string; category: string; localityId: string; description: string }
export type ManagedBusiness = {
  id: string
  profile: Fields
  status: 'PENDING' | 'REJECTED' | 'VERIFIED' | 'SUSPENDED'
  suspensionReason: string | null
  pendingRequestId: string | null
  version: number
  sample: boolean
  createdAt: string
}
export type Review = {
  id: string
  businessId: string
  profile: Fields
  submittedAt: string
  decidedAt: string | null
  status: 'PENDING' | 'APPROVED' | 'REJECTED'
  reason: string | null
  version: number
}
export type ReviewDetail = { request: Review; evidenceId: string }

export async function submitSample(business: ManagedBusiness, session: Session, etag: string | null) {
  const path = 'businesses/' + business.id
  const form = new FormData()
  const sample = 'EB SAMPLE REGISTRATION\n' + business.id + '\n' + business.version + '\n'
  form.set('kind', 'SAMPLE_REGISTRATION')
  form.set('file', new Blob([sample], { type: 'text/plain' }), 'sample.txt')
  const receipt = await accountRequest<{ id: string }>(path + '/evidence', 'POST', session, form)
  return accountRequest<Review>(path + '/verification-requests', 'POST', session,
    { evidenceIds: [receipt.value.id] }, etag)
}
