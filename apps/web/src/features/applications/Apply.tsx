import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Send } from 'lucide-react'
import type { Listing } from '../../api/client'
import { AccountError, accountRequest, type Versioned } from '../../api/identity'
import type { Application, Candidate, Preview } from '../../api/applications'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { Failure, Resource } from '../businesses/Workspace'
import { useApplications } from './copy'

export function Applicant({ candidate }: { candidate: Candidate }) {
  const c = useApplications()
  const { t } = useLabels()
  return <dl className="candidate">
    <dt>{c.name}</dt><dd>{candidate.displayName || c.none}</dd>
    <dt>{t.skills}</dt><dd>{candidate.skills.join(' · ') || c.none}</dd>
  </dl>
}

export function Apply({ item }: { item: Listing }) {
  const { session } = useSession()
  const { pathname, search } = useLocation()
  const c = useApplications()
  if (!session) return null
  if (!session.user) return <Link className="primary apply" to="/sign-in" state={{ from: pathname + search, intent: 'apply' }}>
    {item.type === 'JOB' ? c.guest : c.guestInterest}</Link>
  return <Resource<Preview> key={session.user.id + item.id} path={'opportunities/' + item.id + '/application-preview'}>
    {(data, reload) => <Review item={item} data={data} reload={reload}/>}
  </Resource>
}

function Review({ item, data, reload }: { item: Listing; data: Versioned<Preview>; reload: () => void }) {
  const { session } = useSession()
  const { t } = useLabels()
  const c = useApplications()
  const { pathname, search, state } = useLocation()
  const navigate = useNavigate()
  const [open, setOpen] = useState(state?.intent === 'apply')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [checkingRequired, setCheckingRequired] = useState(false)
  const { candidate, owner, existingId } = data.value
  if (owner) return <><p>{c.own}</p><Link className="outline" to={'/owner/listings/' + item.id + '/applicants'}>{c.queue}</Link></>
  if (existingId) return <Link className="primary apply" to={'/applications/' + existingId}>{c.track}</Link>
  async function submit() {
    if (!session || busy) return
    setBusy(true)
    const path = 'opportunities/' + item.id
    try {
      const result = await accountRequest<Application>(path + '/applications','POST',session,{},data.etag)
      navigate('/applications/' + result.value.id, { state: { sent: true } })
    } catch (err) {
      if (!(err instanceof AccountError) || err.status === 408 || err.status >= 500 || err.code === 'APPLICATION_EXISTS') {
        // A timeout may follow a successful commit. Look up the receipt before allowing another attempt.
        const check = await accountRequest<Preview>(path + '/application-preview').catch(() => null)
        if (check?.value.existingId) {
          navigate('/applications/' + check.value.existingId)
          return
        }
        setCheckingRequired(true)
      } else setError(err)
    } finally { setBusy(false) }
  }
  if (!open) return <button className="primary apply" onClick={() => setOpen(true)}><Send size={17}/>
    {item.type === 'JOB' ? c.apply : c.express}</button>
  return <section className="reviewApplication">
    <h2>{c.review}</h2><b>{item.title} · {item.business.name}</b><p>{c.shared}</p>
    <Applicant candidate={candidate}/>
    <Link to="/profile" state={{ from: pathname + search }}>{c.edit}</Link>
    <p className="note">{item.type === 'JOB' ? t.safety : t.intro}</p>
    {error instanceof AccountError && error.code === 'OPPORTUNITY_UNAVAILABLE' ? <p role="alert">{c.lost}</p>
      : checkingRequired || (error instanceof AccountError && error.status === 412) ?
        <div role="alert">{checkingRequired ? c.pending : c.changed}
          <button className="outline" onClick={reload}>{c.check}</button></div>
      : error ? <Failure error={error} reload={reload}/> : <>
        <button className="primary apply" disabled={busy} onClick={submit}>{busy ? t.loading : c.confirm}</button>
        <button type="button" disabled={busy} onClick={() => setOpen(false)}>{c.cancel}</button>
      </>}
  </section>
}
