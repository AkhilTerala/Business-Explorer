import { Closure } from './Closure'
import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { accountRequest, AccountError, type Versioned } from '../../api/identity'
import type { Managed } from '../../api/management'
import { Collection, Resource, useWorkspace } from '../businesses/Workspace'
import { ListingRow, Preview } from './Listings'
import { ListingFailure } from './Submission'
import { useListingCopy } from './copy'

const queue = 'admin/opportunities'

export function ModerationQueue() {
  const c = useListingCopy()
  const [status, setStatus] = useState('PENDING')
  return <section className="panel directory">
    <h1>{c.queue}</h1>
    <label className="field">{c.queueFilter}
      <select value={status} onChange={e => setStatus(e.target.value)}>
        <option value="PENDING">{c.PENDING}</option>
        <option value="PUBLISHED">{c.PUBLISHED}</option>
      </select>
    </label>
    <Collection<Managed> key={status} path={queue + '?status=' + status}
      empty={status === 'PENDING' ? c.emptyQueue : c.listingsEmpty}>{item =>
      <ListingRow item={item} key={item.id} to={'/review/listings/' + item.id}/>}
    </Collection>
  </section>
}

export function Moderation() {
  const { id } = useParams()
  return <Resource<Managed> path={queue + '/' + id}>{(data, reload) =>
    <Review data={data} reload={reload}/>}</Resource>
}

function Review({ data, reload }: { data: Versioned<Managed>; reload: () => void }) {
  const c = useListingCopy()
  const { session } = useWorkspace()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [sample, setSample] = useState('')
  const [result, setResult] = useState<Versioned<Managed>>()
  const item = result?.value ?? data.value
  const file = item.type === 'FRANCHISE' && item.details.authorizationEvidenceId

  async function inspect() {
    setBusy(true)
    setError(undefined)
    try {
      const response = await fetch('/api/v1/admin/evidence/' + file + '/content',
        { cache: 'no-store', signal: AbortSignal.timeout(12000) })
      if (!response.ok) throw new AccountError(response.status, 'EVIDENCE_UNAVAILABLE')
      setSample(await response.text())
    } catch (e) { setError(e) } finally { setBusy(false) }
  }

  async function decide(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = new FormData(event.currentTarget, (event.nativeEvent as SubmitEvent).submitter)
    const decision = body.get('decision')
    if (!decision || busy) return
    setBusy(true)
    setError(undefined)
    try {
      const response = await accountRequest<Managed>(queue + '/' + item.id + '/decision', 'POST',
        session, { decision, reason: String(body.get('reason')).trim() }, data.etag)
      setResult(response)
      setSample('')
    } catch (e) { setError(e) } finally { setBusy(false) }
  }

  return <div className="businessGrid">
    <Preview item={item}/>
    <section className="panel businessAction">
      {item.status === 'PENDING' ? <>
        <h2>{c.decision}</h2><p>{c.rules}</p>
        {item.businessStatus !== 'VERIFIED' && <p className="demo">{c.verify}</p>}
        {file && (sample ? <pre>{sample}</pre> : <button className="outline" disabled={busy} onClick={inspect}>{c.inspect}</button>)}
        <form onSubmit={decide}>
          <label className="field">{c.reason}<textarea rows={3} name="reason" required maxLength={500}/></label>
          <div className="row">
            <button className="primary" name="decision" value="PUBLISH"
              disabled={busy || (!!file && !sample) || item.businessStatus !== 'VERIFIED'}>{c.publish}</button>
            <button className="outline" name="decision" value="RETURN" disabled={busy}>{c.returnDraft}</button>
          </div>
        </form>
        {!!error && <ListingFailure error={error} reload={reload}/>}
      </> : <>{result && <h2 role="status">{c.recorded}</h2>}<p>{item.feedback}</p>
        {item.status === 'PUBLISHED' && item.businessStatus === 'VERIFIED' && <Link to={'/opportunities/' + item.id}>{c.live}</Link>}</>}
      <Closure data={result ?? data} reload={reload} moderator/>
      <div className="row"><Link to="/review/listings">{c.queue}</Link></div>
    </section>
  </div>
}
