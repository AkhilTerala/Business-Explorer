import { useState, type FormEvent } from 'react'
import { Flag, ArrowLeft } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { AccountError, accountRequest } from '../../api/identity'
import { useLabels } from '../../locales/labels'
import { Collection } from '../businesses/Workspace'
import { useBusinessCopy } from '../businesses/copy'
import { useSession } from '../identity/SessionContext'
import { useCopy } from '../identity/copy'
import { useReportCopy } from './reportCopy'

const reasons = ['DEPOSIT','MISLEADING','ABUSE','OTHER'] as const
export type Receipt = {
  id: string; targetType: 'OPPORTUNITY' | 'BUSINESS'; targetName: string; targetId: string
  reason: typeof reasons[number]; createdAt: string; status: 'OPEN' | 'RESOLVED'
  disposition: 'SUBSTANTIATED' | 'DISMISSED' | null
}

export function ReportButton({ id, title, business = false }: { id: string; title: string; business?: boolean }) {
  const { session, failed, refresh } = useSession()
  const { pathname, search, state } = useLocation()
  const { t } = useLabels()
  const c = useReportCopy()
  if (failed) return <button onClick={refresh}>{t.retry}</button>
  if (!session) return null
  if (!session.user) return <Link className="textButton" to="/sign-in" state={{ from: pathname + search, intent: 'report' }}>
    <Flag size={16}/>{c.signIn}</Link>
  return <Form key={session.user.id + id} targetId={id} title={title} business={business} initial={state?.intent === 'report'}/>
}

function Form({ targetId, business, title, initial }: { targetId: string; business: boolean; title: string; initial: boolean }) {
  const { session } = useSession()
  const [open, setOpen] = useState(initial)
  const [sent, setSent] = useState<Receipt>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const c = useReportCopy()
  const b = useBusinessCopy()
  async function send(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy || !session?.user) return
    setBusy(true)
    setError('')
    const form = new FormData(event.currentTarget)
    try {
      const response = await accountRequest<Receipt>('reports', 'POST', session, {
        targetType: business ? 'BUSINESS' : 'OPPORTUNITY', targetId,
        reason: form.get('category'), description: String(form.get('description')).trim(),
      })
      setSent(response.value)
    } catch (e) {
      setError(e instanceof AccountError ? e.code : 'FAILED')
    } finally { setBusy(false) }
  }
  if (sent) return <div className="note"><p role="status">{c.sent} · {sent.id.slice(0,8)}</p><Link to="/reports">{c.mine}</Link></div>
  if (!open) return <button className="textButton" onClick={() => setOpen(true)}><Flag size={16}/>{c.report}</button>
  return <form className="account reportForm" onSubmit={send}>
    <h2>{c.report}</h2><b>{title}</b><p>{c.privacy}</p>
    <label className="field">{c.choose}<select name="category" required defaultValue="">
      <option value="" disabled>—</option>{reasons.map(key => <option key={key} value={key}>{c[key]}</option>)}
    </select></label>
    <label className="field">{c.description}<textarea name="description" rows={3} maxLength={1000}/></label>
    {error && <p role="alert">{error === 'REPORT_OPEN' ? c.duplicate : error === 'UNAVAILABLE' ? b.unavailable :
      error === 'VALIDATION_ERROR' ? b.invalid : c.uncertain} <Link to="/reports">{c.mine}</Link></p>}
    <div className="row"><button className="primary" disabled={busy}>{c.send}</button>
      <button type="button" disabled={busy} onClick={() => { setOpen(false); setError('') }}>{b.cancel}</button></div>
  </form>
}

export function Reports({ staff = false }: { staff?: boolean }) {
  const c = useReportCopy()
  const { c: identity } = useCopy()
  const [status, setStatus] = useState('OPEN')
  return <div className="account">
    {!staff && <Link className="back" to="/profile"><ArrowLeft size={16}/>{identity.profile}</Link>}
    <section className="panel directory">
      <h1>{staff ? c.queue : c.mine}</h1>
      {staff && <label className="field">{c.status}<select value={status} onChange={e => setStatus(e.target.value)}>
        <option value="OPEN">{c.OPEN}</option><option value="RESOLVED">{c.RESOLVED}</option>
      </select></label>}
      <ReportRows key={status} staff={staff} path={staff ? 'admin/reports?status=' + status : 'me/reports'}/>
    </section>
  </div>
}

export function ReportRows({ path, staff = true }: { path: string; staff?: boolean }) {
  const { date } = useLabels()
  const c = useReportCopy()
  return <Collection<Receipt> path={path} empty={c.empty}>{r => {
    const row = <><span className="rowTitle">{r.targetName}
      <small>{c[r.reason]} · {date(r.createdAt)} · {r.id.slice(0,8)}</small></span>
      <span>{r.disposition ? c[r.disposition] : c.OPEN}</span></>
    return staff ? <Link className="businessRow" to={'/review/reports/' + r.id} key={r.id}>{row}</Link> :
      <div className="businessRow" key={r.id}>{row}</div>
  }}</Collection>
}
