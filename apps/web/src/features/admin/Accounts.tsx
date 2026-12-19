import { useState, type FormEvent } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { ChevronRight, Search } from 'lucide-react'
import { accountRequest, type Versioned } from '../../api/identity'
import { useLabels } from '../../locales/labels'
import { useCopy } from '../identity/copy'
import { Collection, Failure, Resource, useWorkspace } from '../businesses/Workspace'
import { useAccessCopy } from './accessCopy'

type Account = { id: string; status: 'ACTIVE' | 'SUSPENDED'; owner: boolean; createdAt: string; version: number }
type Label = keyof ReturnType<typeof useAccessCopy>
type Event = {
  id: string; requestId: string; actorId: string; subjectId: string; occurredAt: string
  action: Label; fromStatus: Label; toStatus: Label; reasonCode: Label | null
}

const idPattern = '[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}'

function Lookup({ label, name }: { label: string; name: string }) {
  const { t } = useLabels()
  const c = useAccessCopy()
  const [params, setParams] = useSearchParams()
  function submit(value: string) {
    if (value) params.set(name, value)
    else params.delete(name)
    setParams(params)
  }
  return <form className="lookup" key={params.toString()} onSubmit={e => {
    e.preventDefault()
    submit(String(new FormData(e.currentTarget).get('identifier')))
  }}>
    <label className="field">{label}<input name="identifier" defaultValue={params.get(name) || ''} pattern={idPattern}
      placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx" maxLength={36}/></label>
    <button className="outline"><Search size={16}/>{t.search}</button>
    {params.has(name) && <button type="button" onClick={() => submit('')}>{c.clear}</button>}
  </form>
}

export function Accounts() {
  const c = useAccessCopy()
  const { c: roles } = useCopy()
  const { date } = useLabels()
  const [params, setParams] = useSearchParams()
  const status = params.get('status') === 'SUSPENDED' ? 'SUSPENDED' : 'ACTIVE'
  const id = params.get('accountId')
  const path = 'admin/accounts?status=' + status + (id ? '&accountId=' + encodeURIComponent(id) : '')
  return <section className="panel">
    <h1>{c.directory}</h1><p>{c.scope}</p>
    <label className="field">{c.status}<select value={status} onChange={e => {
      params.set('status', e.target.value)
      setParams(params)
    }}>
      <option value="ACTIVE">{c.ACTIVE}</option><option value="SUSPENDED">{c.SUSPENDED}</option>
    </select></label>
    <Lookup label={c.id} name="accountId"/>
    <Collection<Account> key={path} path={path} empty={c.empty}>{a =>
      <Link className="businessRow" to={'/review/accounts/' + a.id} key={a.id}>
        <span className="rowTitle">{a.owner ? roles.OWNER : roles.SEEKER}<small>{a.id}</small></span>
        <small>{c.joined} · {date(a.createdAt)}</small><ChevronRight size={18}/>
      </Link>}
    </Collection>
  </section>
}

export function AccountPage() {
  const { id } = useParams()
  const c = useAccessCopy()
  const [saved, setSaved] = useState(false)
  return <Resource<Account> path={'admin/accounts/' + id}>{(result, reload) => <>
    <Link to={'/review/accounts?status=' + result.value.status}>← {c.directory}</Link>
    <div className="businessGrid caseGrid">
      <AccountForm record={result} reload={() => { setSaved(false); reload() }} done={() => { setSaved(true); reload() }}/>
      <section className="panel">
        {saved && <p role="status">{c.saved}</p>}
        <History subject={result.value.id}/>
      </section>
    </div>
  </>}</Resource>
}

function AccountForm({ record, reload, done }: { record: Versioned<Account>; reload: () => void; done: () => void }) {
  const c = useAccessCopy()
  const { date } = useLabels()
  const { c: roles } = useCopy()
  const { session } = useWorkspace()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const entry = record.value
  const active = entry.status === 'ACTIVE'
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (busy) return
    const reason = new FormData(e.currentTarget).get('reason')
    setBusy(true)
    try {
      await accountRequest('admin/accounts/' + entry.id + '/status-changes', 'POST', session,
        { status: active ? 'SUSPENDED' : 'ACTIVE', reason }, record.etag)
      done()
    } catch (e) { setBusy(false); setError(e) }
  }
  return <form className="panel" onSubmit={submit}>
    <span className={'badge standing ' + (active ? 'VERIFIED' : entry.status)}>{c[entry.status]}</span>
    <h1>{entry.owner ? roles.OWNER : roles.SEEKER}</h1>
    <b>{entry.id}</b><small>{c.joined} · {date(entry.createdAt)}</small>
    <p className="note">{active ? c.warning : c.restoreHint}</p>
    <label className="field">{c.reason}<select name="reason" required defaultValue="">
      <option disabled value="">—</option>
      {active ? (['FRAUD','HARASSMENT','SPAM'] as const).map(k => <option key={k} value={k}>{c[k]}</option>) :
        <option value="REVIEW_CLEARED">{c.REVIEW_CLEARED}</option>}
    </select></label>
    <label className="reviewCheck"><input type="checkbox" required/>{c.confirm}</label>
    {!!error && <Failure error={error} reload={reload}/>}
    <button className={active ? 'outline' : 'primary'} disabled={busy}>{active ? c.suspend : c.restore}</button>
  </form>
}

export function AuditPage() {
  const c = useAccessCopy()
  return <section className="panel">
    <h1>{c.audit}</h1><Lookup name="requestId" label={c.reference}/><History/>
  </section>
}

function History({ subject }: { subject?: string }) {
  const [params] = useSearchParams()
  const c = useAccessCopy()
  const { lang } = useLabels()
  const request = params.get('requestId')
  const path = 'admin/audit-events' + (subject ? '?subjectId=' + subject : request ? '?requestId=' + encodeURIComponent(request) : '')
  return <>
    {subject && <h2>{c.audit}</h2>}
    <Collection<Event> key={path} path={path} empty={c.none}>{e =>
      <article className="historyItem" key={e.id}>
        <b>{c[e.action]}</b>
        <small>{new Date(e.occurredAt).toLocaleString(lang + '-IN', { timeZone: 'Asia/Kolkata' })} IST</small>
        <p>{c[e.fromStatus]} → {c[e.toStatus]}{e.reasonCode && ' · ' + c[e.reasonCode]}</p>
        <details>
          <summary>{c.reference} · {e.requestId.slice(0,8)}</summary>
          <small>{c.reference} · {e.requestId}</small><small>{c.reviewer} · {e.actorId}</small>
          <small>{c.subject} · {e.subjectId}</small>
        </details>
      </article>}
    </Collection>
  </>
}
