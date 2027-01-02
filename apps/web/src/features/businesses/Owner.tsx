import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { ArrowRight, BadgeCheck, ChevronRight, History, LockKeyhole, Pencil, Plus, RefreshCw, Store } from 'lucide-react'
import { submitSample, type ManagedBusiness, type Review } from '../../api/businesses'
import { accountRequest, type Versioned } from '../../api/identity'
import { useSession } from '../identity/SessionContext'
import { useLabels } from '../../locales/labels'
import { Collection, Failure, Place, Resource, Status, useWorkspace } from './Workspace'
import { OwnerListings } from '../opportunities/OwnerListings'
import { useBusinessCopy } from './copy'

export function Businesses() {
  const b = useBusinessCopy()
  return <>
    <div className="businessIntro">
      <h1>{b.mine}</h1><p>{b.introduction}</p>
      <Link to="/owner/new" className="primary"><Plus size={19}/>{b.add}</Link>
    </div>
    <section className="panel directory">
      <Collection<ManagedBusiness> path="me/businesses" empty={b.empty}>{item =>
        <Link key={item.id} to={'/owner/' + item.id} className="businessRow">
          <span className="logo authMark"><Store/></span>
          <span className="rowTitle">{item.profile.name}<Place fields={item.profile}/></span>
          <Status item={item}/><ChevronRight size={20}/>
        </Link>}
      </Collection>
    </section>
  </>
}

export function BusinessForm({ existing, cancel, reload }: {
  existing?: Versioned<ManagedBusiness>; cancel?: () => void; reload?: () => void
}) {
  const { session, places } = useWorkspace()
  const { refresh } = useSession()
  const { area, t } = useLabels()
  const b = useBusinessCopy()
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const p = existing?.value.profile
  type Field = keyof typeof b.required
  const [invalid, setInvalid] = useState<Field>()

  function fieldProps(name: Field, hint?: string) {
    return {
      name, required: true,
      'aria-invalid': invalid === name || undefined,
      'aria-describedby': invalid === name ? ('business-error ' + (hint ?? '')).trim() : hint,
      onChange: () => { if (invalid === name) setInvalid(undefined) },
    }
  }

  function fieldError(name: Field) {
    return invalid === name && <p role="alert" id="business-error">{b.required[name]}</p>
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const data = Object.fromEntries(Array.from(form.entries(), ([key, value]) => [key, String(value).trim()]))
    setError(undefined)
    for (const name of ['name', 'category', 'localityId', 'description'] as const) {
      if (!data[name]) {
        setInvalid(name)
        const field = event.currentTarget.elements.namedItem(name)
        if (field instanceof HTMLElement) field.focus()
        return
      }
    }
    setInvalid(undefined)
    setBusy(true)
    try {
      if (existing) {
        await accountRequest('businesses/' + existing.value.id + '/management', 'PATCH', session, data, existing.etag)
        reload?.()
      } else {
        const result = await accountRequest<ManagedBusiness>('businesses', 'POST', session, data)
        navigate('/owner/' + result.value.id, { replace: true })
        refresh()
      }
    } catch (reason) {
      setError(reason)
      setBusy(false)
    }
  }

  return <form className="panel businessForm" noValidate onSubmit={save}>
    {existing?.value.status === 'VERIFIED' ? <Status item={existing.value}/> :
      <span className="badge JOB"><LockKeyhole size={14}/>{b.private}</span>}
    <h1>{existing ? b.edit : b.add}</h1>
    {session.deliveryMode === 'LOCAL' && <p className="note">{b.sample}</p>}
    <h2>{b.fields}</h2>
    <label className="field">{b.name}
      <input {...fieldProps('name')} defaultValue={p?.name} maxLength={100}/>
    </label>
    {fieldError('name')}
    <div className="formPair">
      <div>
        <label className="field">{b.category}
          <input {...fieldProps('category')} defaultValue={p?.category} placeholder={b.example} maxLength={60}/>
        </label>
        {fieldError('category')}
      </div>
      <div>
        <label className="field">{b.place}
          <select {...fieldProps('localityId')} defaultValue={p?.localityId ?? ''}>
            <option value="" disabled>{b.select}</option>
            {places.map(place => <option key={place.id} value={place.id}>{area(place)}</option>)}
          </select>
        </label>
        {fieldError('localityId')}
      </div>
    </div>
    <label className="field">{b.description}
      <textarea {...fieldProps('description', 'descHint')} defaultValue={p?.description} rows={4} maxLength={600}/>
    </label>
    {fieldError('description')}
    <small id="descHint">{b.descHint}</small>
    {existing?.value.status === 'VERIFIED' && <div className="demo">{b.warning}</div>}
    {!!error && <Failure error={error} reload={reload ?? (() => navigate('/owner'))}/>}
    <div className="row">
      <button className="primary" disabled={busy}>{busy ? t.loading : existing ? b.save : b.create}<ArrowRight size={17}/></button>
      {cancel ? <button type="button" disabled={busy} onClick={cancel}>{b.cancel}</button> : <Link to="/owner">{b.cancel}</Link>}
    </div>
  </form>
}

export function OwnerDetail() {
  const { id } = useParams()
  const b = useBusinessCopy()
  const [saved, setSaved] = useState(false)
  return <Resource<ManagedBusiness> path={'businesses/' + id + '/management'}>{(result, reload) =>
    <OwnerProfile record={result} saved={saved ? b.saved : ''} reload={(changed = false) => {
      setSaved(changed)
      reload()
    }}/>
  }</Resource>
}

function OwnerProfile({ record, saved, reload }: {
  record: Versioned<ManagedBusiness>; saved: string; reload: (changed?: boolean) => void
}) {
  const b = useBusinessCopy()
  const { session } = useWorkspace()
  const { date, t } = useLabels()
  const [editing, setEditing] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const business = record.value
  const { profile, status, pendingRequestId } = business
  const locked = status === 'SUSPENDED' || !!pendingRequestId

  async function send() {
    if (busy) return
    setBusy(true)
    setError(undefined)
    try {
      await submitSample(business, session, record.etag)
      reload()
    } catch (reason) {
      setError(reason)
      setBusy(false)
    }
  }

  if (editing) return <BusinessForm existing={record} cancel={() => setEditing(false)} reload={() => reload(true)}/>
  return <>
    <div className="businessGrid">
      <section className="panel">
        <Status item={business}/>
        <h1>{profile.name}</h1><Place fields={profile}/>
        <p>{profile.description}</p>
        {saved && <p role="status"><BadgeCheck size={18}/>{saved}</p>}
        <div className="row">
          {!locked && <button disabled={busy} className="outline" onClick={() => setEditing(true)}><Pencil size={16}/>{b.edit}</button>}
          <button disabled={busy} className="textButton" onClick={() => reload()}><RefreshCw size={16}/>{b.reload}</button>
        </div>
      </section>
      <section className="panel businessAction">
        {status === 'VERIFIED' ? <>
          <h2><BadgeCheck/>{b.published}</h2><p>{b.sample}</p>
          <Link className="primary" to={'/businesses/' + business.id}>{b.public}<ArrowRight size={18}/></Link>
        </> : status === 'SUSPENDED' ? <><p>{b.locked}</p><p>{business.suspensionReason}</p></> : pendingRequestId ? <>
          <h2><History/>{b.pending}</h2><p role="status">{b.submitted}</p><small>{pendingRequestId}</small>
        </> : <>
          <h2><LockKeyhole size={21}/>{b.evidence}</h2>
          <p>{b.purpose}</p><small>{b.restrict}</small>
          {!!error && <Failure error={error} reload={() => reload()}/>}
          <button className="primary" disabled={busy} onClick={send}>
            {busy ? t.loading : status === 'REJECTED' ? b.resubmit : b.submit}<ArrowRight size={17}/>
          </button>
        </>}
      </section>
    </div>
    <OwnerListings business={business}/>
    <section className="panel directory">
      <h2>{b.history}</h2>
      <Collection<Review> path={'businesses/' + business.id + '/verification-requests'} empty={b.emptyHistory}>{item =>
        <article className="historyItem" key={item.id}>
          <Status item={item}/> <small>{item.profile.name} · {date(item.decidedAt ?? item.submittedAt)}</small>
          {item.reason && <p>{item.reason}</p>}
        </article>}
      </Collection>
    </section>
  </>
}
