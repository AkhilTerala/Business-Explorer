import { useState } from 'react'
import { Link } from 'react-router-dom'
import { LockKeyhole, Send } from 'lucide-react'
import { AccountError, accountRequest, type Versioned } from '../../api/identity'
import type { Managed } from '../../api/management'
import type { ManagedBusiness } from '../../api/businesses'
import { Failure, useWorkspace } from '../businesses/Workspace'
import { useListingCopy } from './copy'
import { useBusinessCopy } from '../businesses/copy'

export function ListingFailure({ error, reload }: { error: unknown; reload: () => void }) {
  const c = useListingCopy()
  const messages: Record<string, string> = {
    INCOMPLETE_TERMS: c.complete, UNSAFE_TERMS: c.unsafe, DEADLINE_PASSED: c.expired,
    VERIFICATION_REQUIRED: c.verify, INSPECTION_REQUIRED: c.inspect,
  }
  const message = error instanceof AccountError && messages[error.code]
  return message ? <p role="alert">{message}</p> : <Failure error={error} reload={reload}/>
}

export function Submission({ data, reload }: { data: Versioned<Managed>; reload: () => void }) {
  const { session } = useWorkspace()
  const c = useListingCopy()
  const b = useBusinessCopy()
  const item = data.value
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()

  async function act(attach: boolean) {
    if (busy) return
    setBusy(true)
    setError(undefined)
    try {
      const path = 'opportunities/' + item.id
      if (attach) {
        const business = 'businesses/' + item.businessId
        const { value } = await accountRequest<ManagedBusiness>(business + '/management')
        const body = new FormData()
        body.set('kind', 'SAMPLE_FRANCHISE')
        const sample = 'EB SAMPLE FRANCHISE\n' + value.id + '\n' + value.version + '\n'
        body.set('file', new Blob([sample], { type: 'text/plain' }), 'authority.txt')
        const file = await accountRequest<{ id: string }>(business + '/evidence', 'POST', session, body)
        await accountRequest(path + '/management', 'PATCH', session,
          { details: { ...item.details, authorizationEvidenceId: file.value.id } }, data.etag)
      } else {
        await accountRequest(path + '/submit', 'POST', session, undefined, data.etag)
      }
      reload()
    } catch (reason) {
      setError(reason)
      setBusy(false)
    }
  }

  if (item.status === 'PENDING') return <><p role="status">{c.submitted}</p>
    <button className="outline" onClick={reload}>{b.reload}</button></>
  if (item.businessStatus !== 'VERIFIED') return item.status === 'DRAFT' ? <p>{c.verify}</p> : null
  if (item.status === 'PUBLISHED') return <p><Link to={'/opportunities/' + item.id}>{c.live}</Link></p>
  if (item.status !== 'DRAFT') return null
  return <>
    {item.type === 'FRANCHISE' && <section className="demo">
      <b><LockKeyhole size={16}/>{c.evidence}</b>
      {item.details.authorizationEvidenceId ? <p role="status">{c.attached}</p> : <p>{c.evidenceHint}</p>}
      <button className="outline" disabled={busy} onClick={() => act(true)}>{c.attach}</button>
    </section>}
    <p>{c.rules}</p>
    {!!error && <ListingFailure error={error} reload={reload}/>}
    <button className="primary" disabled={busy} onClick={() => act(false)}><Send size={16}/>{c.submit}</button>
  </>
}
