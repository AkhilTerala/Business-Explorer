import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, Check, ChevronRight, FileCheck2, LockKeyhole } from 'lucide-react'
import type { Review, ReviewDetail } from '../../api/businesses'
import { accountRequest, AccountError, type Versioned } from '../../api/identity'
import { useLabels } from '../../locales/labels'
import { Collection, Failure, Place, Resource, Status, useWorkspace } from './Workspace'
import { useBusinessCopy } from './copy'

const queue = 'admin/verification-requests'

export function ReviewQueue() {
  const b = useBusinessCopy()
  const [status, setStatus] = useState('PENDING')
  const { date } = useLabels()
  return <section className="panel directory">
    <h1>{b.queue}</h1>
    <label className="field">{b.status}
      <select value={status} onChange={e => setStatus(e.target.value)}>
        <option value="PENDING">{b.pending}</option>
        <option value="APPROVED">{b.approved}</option>
        <option value="REJECTED">{b.rejected}</option>
      </select>
    </label>
    <Collection<Review> key={status} path={queue + '?status=' + status} empty={b.queueEmpty}>{item =>
      <Link key={item.id} className="businessRow" to={'/review/' + item.id}>
        <span className="logo authMark"><FileCheck2/></span>
        <span className="rowTitle">{item.profile.name}<Place fields={item.profile}/></span>
        <small>{date(item.submittedAt)}</small><ChevronRight size={20}/>
      </Link>}
    </Collection>
  </section>
}

export function ReviewPage() {
  const { id } = useParams()
  return <Resource<ReviewDetail> path={queue + '/' + id}>{(data, reload) =>
    <ReviewPanel data={data} reload={reload}/>
  }</Resource>
}

function ReviewPanel({ data, reload }: { data: Versioned<ReviewDetail>; reload: () => void }) {
  const { session } = useWorkspace()
  const { date } = useLabels()
  const b = useBusinessCopy()
  const [sample, setSample] = useState('')
  const [error, setError] = useState<unknown>()
  const [busy, setBusy] = useState(false)
  const [recorded, setRecorded] = useState<Review>()
  const review = recorded ?? data.value.request

  async function inspect() {
    setBusy(true)
    setError(undefined)
    try {
      const response = await fetch('/api/v1/admin/evidence/' + data.value.evidenceId + '/content',
        { cache: 'no-store', signal: AbortSignal.timeout(12000) })
      if (!response.ok) throw new AccountError(response.status, 'EVIDENCE_UNAVAILABLE')
      setSample(await response.text())
    } catch (reason) {
      setError(reason)
    } finally {
      setBusy(false)
    }
  }

  async function decide(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget, (event.nativeEvent as SubmitEvent).submitter)
    const decision = form.get('decision')
    if (busy || !sample || !decision) return
    setBusy(true)
    setError(undefined)
    try {
      const result = await accountRequest<ReviewDetail>(queue + '/' + review.id + '/decision', 'POST',
        session, { decision, reason: String(form.get('reason')).trim() }, data.etag)
      setSample('')
      setRecorded(result.value.request)
    } catch (reason) {
      setError(reason)
    } finally {
      setBusy(false)
    }
  }

  return <div className="businessGrid">
    <section className="panel">
      <Status item={review}/><h1>{review.profile.name}</h1><Place fields={review.profile}/>
      <p>{review.profile.description}</p>
      <p>{b.sent} · {date(review.submittedAt)}</p>
      <small>{b.id} · {review.businessId}</small>
    </section>
    <section className="panel businessAction">
      {review.status !== 'PENDING' ? <>
        <h2 role="status"><Check/>{b.recorded}</h2>
        <p>{review.reason}</p>
        <Link to="/review"><ArrowLeft size={17}/>{b.queue}</Link>
      </> : <>
        <h2><LockKeyhole size={20}/>{b.evidence}</h2>
        <p>{b.reviewerNote}</p>
        {!sample ? <button className="outline" onClick={inspect} disabled={busy}>{b.view}</button> : <>
          <pre aria-label={b.inspected}>{sample}</pre>
          <form onSubmit={decide}>
            <h2>{b.decision}</h2>
            <label className="field">{b.reason}
              <textarea required rows={3} name="reason" maxLength={500}/>
            </label>
            <div className="row">
              <button name="decision" value="APPROVE" disabled={busy} className="primary"><Check size={17}/>{b.approve}</button>
              <button name="decision" value="REJECT" disabled={busy} className="outline">{b.reject}</button>
            </div>
          </form>
        </>}
        {!!error && <Failure error={error} reload={reload}/>}
      </>}
    </section>
  </div>
}
