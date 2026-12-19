import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { accountRequest, type Versioned } from '../../api/identity'
import type { ManagedBusiness } from '../../api/businesses'
import type { Managed } from '../../api/management'
import { useLabels } from '../../locales/labels'
import { Failure, Resource, Status, Place, useWorkspace } from '../businesses/Workspace'
import { Preview } from '../opportunities/Listings'
import { useListingCopy } from '../opportunities/copy'
import { useReportCopy } from './reportCopy'
import { ReportRows, type Receipt } from './Reports'

type Case = {
  report: Receipt; description: string; businessId: string; resolution: string | null
  action: 'SUSPEND_BUSINESS' | 'CLOSE_LISTING' | 'NONE' | null; auditReference: string | null; resolvedAt: string | null
}

export function ReportCase() {
  const { id } = useParams()
  const c = useReportCopy()
  const { date } = useLabels()
  return <Resource<Case> path={'admin/reports/' + id}>{(record, reload) => {
    const item = record.value
    const r = item.report
    return <>
      <Link to="/review/reports">← {c.queue}</Link>
      <h1>{c.title}</h1>
      <Resource<ManagedBusiness> path={'admin/businesses/' + item.businessId}>{business => {
        function review(listing?: Versioned<Managed>) {
          return <div className="businessGrid caseGrid">
            <div>
              <section className="panel">
                <span className="badge standing">{c[r.reason]}</span>
                <h2>{r.targetName}</h2><small>{date(r.createdAt)} · {r.id.slice(0,8)}</small>
                <p className="privateNote">{item.description}</p>
                {r.disposition ? <>
                  <h2 role="status">{c.RESOLVED} · {c[r.disposition]}</h2>
                  <p>{item.action && c[item.action]} · {item.resolvedAt && date(item.resolvedAt)}</p>
                  <p>{item.resolution}</p><Link to={'/review/audit?requestId=' + item.auditReference}>{c.audit} · {item.auditReference}</Link>
                </> : <Decision record={record} business={business} listing={listing} reload={reload}/>}
              </section>
              {!r.disposition && <section className="panel directory">
                <h2>{c.prior}</h2>
                <ReportRows path={'admin/reports?status=RESOLVED&targetId=' + r.targetId}/>
              </section>}
            </div>
            <div>
              {listing && <Preview item={listing.value}/>}
              <section className="panel"><Status item={business.value}/><h2>{business.value.profile.name}</h2>
                <Place fields={business.value.profile}/><p>{business.value.profile.description}</p>
                <p>{business.value.suspensionReason || listing?.value.closureReason}</p>
              </section>
            </div>
          </div>
        }
        return r.targetType === 'BUSINESS' ? review() :
          <Resource<Managed> path={'admin/opportunities/' + r.targetId}>{listing => review(listing)}</Resource>
      }}</Resource>
    </>
  }}</Resource>
}

function Decision({ record, business, listing, reload }: {
  record: Versioned<Case>; business: Versioned<ManagedBusiness>; listing?: Versioned<Managed>; reload: () => void
}) {
  const c = useReportCopy()
  const l = useListingCopy()
  const { session } = useWorkspace()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [disposition, setDisposition] = useState('')
  const [action, setAction] = useState('NONE')

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (busy) return
    const data = new FormData(e.currentTarget)
    const targetTag = action === 'SUSPEND_BUSINESS' ? business.etag : listing?.etag
    const enforcement = action === 'NONE' ? {} : { targetTag, ownerReason: data.get('ownerReason') }
    setBusy(true)
    try {
      await accountRequest('admin/reports/' + record.value.report.id + '/resolve', 'POST', session,
        { disposition, action, reason: data.get('reason'), ...enforcement }, record.etag)
      reload()
    } catch (e) { setError(e); setBusy(false) }
  }
  return <form onSubmit={submit}>
    <label className="field">{c.verdict}<select required value={disposition} onChange={e => {
      setDisposition(e.target.value); setAction('NONE'); setError(undefined)
    }}>
      <option disabled value="">—</option><option value="DISMISSED">{c.DISMISSED}</option>
      <option value="SUBSTANTIATED">{c.SUBSTANTIATED}</option>
    </select></label>
    <label className="field">{c.reason}<textarea name="reason" required maxLength={500}/></label>
    {disposition === 'SUBSTANTIATED' && <label className="field">{c.action}
      <select value={action} onChange={e => setAction(e.target.value)}>
        <option value="NONE">{c.NONE}</option>
        {listing?.value.status === 'PUBLISHED' && <option value="CLOSE_LISTING">{c.CLOSE_LISTING}</option>}
        {business.value.status === 'VERIFIED' && <option value="SUSPEND_BUSINESS">{c.SUSPEND_BUSINESS}</option>}
      </select></label>}
    {action !== 'NONE' && <div key={action}>
      <p className="demo">{action === 'SUSPEND_BUSINESS' ? business.value.profile.name + ' · ' + c.suspend : l.consequence}</p>
      <label className="field">{l.reason}<textarea name="ownerReason" required maxLength={500}/></label>
      <small>{c.tip}</small>
    </div>}
    <label className="reviewCheck"><input type="checkbox" key={action + disposition} required/>{c.confirm}</label>
    {!!error && <Failure error={error} reload={reload}/>}
    <button className="primary" disabled={busy}>{c.submit}</button>
  </form>
}
