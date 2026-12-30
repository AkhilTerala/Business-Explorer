import { useNotifications } from './Notifications'
import { ReportButton } from '../admin/Reports'
import { Outcome } from './Outcome'
import { Contact } from './Contact'
import { useState } from 'react'
import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom'
import { ArrowLeft, Bell, ChevronRight, Clock3, RefreshCw } from 'lucide-react'
import { AccountError, accountRequest, type Versioned } from '../../api/identity'
import { states, type Application, type Detail, type Status, type Update } from '../../api/applications'
import type { Managed } from '../../api/management'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { Collection, Failure, Resource } from '../businesses/Workspace'
import { useCopy } from '../identity/copy'
import { useApplications } from './copy'
import { Applicant } from './Apply'
import './tracking.css'

function Back({ to, label }: { to: string; label: string }) {
  return <Link className="back" to={to}><ArrowLeft size={18}/>{label}</Link>
}

function Stamp({ time }: { time: string }) {
  const { lang } = useLabels()
  return <time dateTime={time}>{new Date(time).toLocaleString(lang + '-IN', {
    dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Kolkata',
  })}</time>
}

function Stage({ status }: { status: Status }) {
  const c = useApplications()
  return <span className={'badge standing ' + status}>{c[status]}</span>
}

export function Pipeline() {
  const c = useApplications()
  const { c: identity } = useCopy()
  const { id } = useParams()
  return <div className="account businessSpace tracking">
    <Back to={id ? '/owner/listings/' + id : '/profile'} label={id ? c.detailsListing : identity.profile}/>
    <section className="panel directory">
      {id ? <Resource<Managed> path={'opportunities/' + id + '/management'}>{({ value }) => <>
        <h1>{c.inbox}</h1><h2>{value.title}</h2><p>{value.businessName}</p>
        <Entries listing={id}/>
      </>}</Resource> : <>
        <h1>{c.mine}</h1>
        <Link to="/updates"><Bell size={17}/>{c.updates}</Link>
        <Entries/>
      </>}
    </section>
  </div>
}

function Entries({ listing }: { listing?: string }) {
  const c = useApplications()
  const { date } = useLabels()
  const [params, set] = useSearchParams()
  const status = states.find(s => s === params.get('status')) || ''
  const path = (listing ? 'opportunities/' + listing : 'me') + '/applications' + (status ? '?status=' + status : '')
  return <>
    <label className="field">{c.filter}
      <select value={status} onChange={e => set(e.target.value ? { status: e.target.value } : {})}>
        <option value="">{c.all}</option>
        {states.map(s => <option key={s} value={s}>{c[s]}</option>)}
      </select>
    </label>
    <Collection<Application> key={path} path={path} empty={c.empty}>{item =>
      <Link key={item.id} className="businessRow" to={'/applications/' + item.id} state={{ filter: status }}>
        <span className="rowTitle">
          {listing ? item.candidate.displayName || c.identity + ' · ' + item.id.slice(0,6) : item.title}
          <small>{listing ? item.candidate.skills.join(' · ') || c.none : item.businessName} · {date(item.submittedAt)}</small>
        </span>
        <Stage status={item.status}/><ChevronRight size={18}/>
      </Link>}
    </Collection>
  </>
}

export type ReceiptActions = {
  reload: () => void
  recover: (error: unknown) => boolean
}

export function Receipt() {
  const { id } = useParams()
  const c = useApplications()
  const [notice, setNotice] = useState<'interrupted' | 'stale'>()
  return <Resource<Detail> path={'applications/' + id} retryMessage={notice && c.unknown}>
    {(data, reload) => {
      // Replace stale controls with a fresh read. Never replay an uncertain write.
      function recover(error: unknown) {
        const status = error instanceof AccountError ? error.status : 0
        if (status && status < 500 && status !== 408 && status !== 412) return false
        setNotice(status === 412 ? 'stale' : 'interrupted')
        reload()
        return true
      }
      return <ReceiptBody data={data} notice={notice && c[notice]} recover={recover}
        reload={() => { setNotice(undefined); reload() }}/>
    }}
  </Resource>
}

function ReceiptBody({ data, reload, recover, notice }: ReceiptActions & {
  data: Versioned<Detail>; notice?: string
}) {
  const { session } = useSession()
  const { state } = useLocation()
  const { application: item, applicant, verified, history } = data.value
  const { status } = item
  const c = useApplications()
  const { t } = useLabels()
  const [pending, setPending] = useState<Status>()
  const [error, setError] = useState<unknown>()
  const [busy, setBusy] = useState(false)
  const back = applicant ? '/applications' : '/owner/listings/' + item.opportunityId + '/applicants'
  const filter = states.find(s => s === state?.filter)
  const open = status === 'SUBMITTED' || status === 'SHORTLISTED'
  const actions: Partial<Record<Status, string>> = {
    SHORTLISTED: c.shortlist, ACCEPTED: c.accept, REJECTED: c.reject, WITHDRAWN: c.withdraw,
  }

  async function change() {
    if (!pending || !session || busy) return
    setBusy(true)
    try {
      await accountRequest('applications/' + item.id + '/status-changes','POST',session,{ to: pending },data.etag)
      reload()
    } catch (err) {
      if (!recover(err)) {
        setError(err)
        setBusy(false)
      }
    }
  }

  function action(next: Status) {
    return <button className={next === 'SHORTLISTED' || next === 'ACCEPTED' ? 'primary' : 'outline'}
      onClick={() => setPending(next)}>{actions[next]}</button>
  }

  return <div className="account businessSpace tracking">
    <Back to={back + (filter ? '?status=' + filter : '')} label={applicant ? c.mine : c.inbox}/>
    {notice && <p className="note" role="status">{notice}</p>}
    {!notice && state?.sent && applicant && status === 'SUBMITTED' &&
      <p className="received" role="status">{item.type === 'JOB' ? c.sent : c.received}</p>}
    <div className="businessGrid">
      <section className="panel">
        <Stage status={status}/><h1>{item.title}</h1><b>{item.businessName}</b>
        <h2>{c.identity}</h2><Applicant candidate={item.candidate}/>
        {error ? <Failure error={error} reload={reload}/> : open && (
          !applicant && !verified ? <p>{c.verified}</p> : pending ? <section className="confirmAction">
            <h2>{actions[pending]}</h2>
            <b>{item.candidate.displayName || c.identity + ' · ' + item.id.slice(0,6)} · {item.title}</b>
            {pending !== 'SHORTLISTED' && <p>{c.final}</p>}
            <div className="row"><button className="primary" disabled={busy} onClick={change}>
              {busy ? t.loading : c.decide}</button>
              <button disabled={busy} onClick={() => setPending(undefined)}>{c.cancel}</button></div>
          </section> : <div className="row">{applicant ? action('WITHDRAWN') :
            <>{action(status === 'SUBMITTED' ? 'SHORTLISTED' : 'ACCEPTED')}{action('REJECTED')}</>}</div>)}
        {data.value.outcome && <Outcome item={item} outcome={data.value.outcome} reload={reload} recover={recover}/>}
        <Contact detail={data.value} reload={reload} recover={recover}/>
        {applicant && <ReportButton id={item.opportunityId} title={item.title}/>}
      </section>
      <section className="panel businessAction">
        <h2><Clock3 size={19}/>{c.history}</h2>
        <ol>{history.map((event, i) => <li key={i}><b>{c[event.status]}</b><Stamp time={event.recordedAt}/></li>)}</ol>
        <button className="outline" disabled={busy} onClick={reload}><RefreshCw size={16}/>{c.refresh}</button>
      </section>
    </div>
  </div>
}

export function Updates() {
  const { c: identity } = useCopy()
  const c = useApplications()
  const { t } = useLabels()
  const { session } = useSession()
  const { unread, failed, refresh } = useNotifications()
  const [params, setParams] = useSearchParams()
  const unreadOnly = params.get('unread') === '1'
  const [revision, setRevision] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(false)
  const [marked, setMarked] = useState(false)
  function reload() {
    setRevision(n => n + 1)
    setError(false)
    setMarked(false)
    void refresh()
  }
  async function markAll() {
    if (!session || busy) return
    setBusy(true)
    setError(false)
    setMarked(false)
    try {
      await accountRequest('me/notifications/read', 'PUT', session)
      setMarked(true)
      setRevision(n => n + 1)
      await refresh()
    } catch { setError(true); void refresh() } finally { setBusy(false) }
  }
  return <div className="account businessSpace tracking">
    <Back to="/profile" label={identity.profile}/>
    <section className="panel">
      <h1>{c.updates}</h1>
      <p className="updateCount">{failed ? c.countUnavailable : unread === undefined ? t.loading : unread + ' ' + c.unreadLabel}</p>
      <div className="updateTools">
        <label className="field">{c.updateFilter}
          <select value={unreadOnly ? 'unread' : 'all'} disabled={busy}
            onChange={event => { setParams(event.target.value === 'unread' ? { unread: '1' } : {}); setMarked(false) }}>
            <option value="all">{c.allUpdates}</option><option value="unread">{c.unreadOnly}</option>
          </select>
        </label>
        <button className="outline" disabled={busy} onClick={reload}><RefreshCw size={16}/>{c.refresh}</button>
        <button className="outline" disabled={busy || !unread} onClick={markAll}>{busy ? t.loading : c.markAll}</button>
      </div>
      {error && <p role="alert">{c.readFailed}</p>}
      {marked && <p role="status">{c.allRead}</p>}
      <Collection<Update> key={String(unreadOnly) + revision}
        path={'me/notifications' + (unreadOnly ? '?unread=true' : '')} empty={unreadOnly ? c.noUnread : c.noUpdates}>
        {item => <Notice key={item.id} item={item} onRead={() => {
          void refresh()
          if (unreadOnly) setRevision(n => n + 1)
        }}/>}
      </Collection>
    </section>
  </div>
}

function Notice({ item, onRead }: { item: Update; onRead: () => void }) {
  const c = useApplications()
  const { session } = useSession()
  const { t } = useLabels()
  const [read, mark] = useState(!!item.readAt)
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  async function acknowledge() {
    if (!session || busy) return
    setBusy(true)
    setFailed(false)
    try {
      await accountRequest('me/notifications/' + item.id + '/read','PUT',session)
      mark(true)
      onRead()
    } catch { setFailed(true) } finally { setBusy(false) }
  }
  return <div className="historyItem" data-unread={!read}>
    <Link to={'/applications/' + item.applicationId}>{item.title} · {c[item.status]}</Link>
    <div className="row"><Stamp time={item.createdAt}/>
      {!read && <><span className="badge JOB">{c.unread}</span>
        <button className="outline" disabled={busy} onClick={acknowledge}>{c.read}</button></>}
    </div>
    {failed && <p role="alert">{t.failed}</p>}
  </div>
}
