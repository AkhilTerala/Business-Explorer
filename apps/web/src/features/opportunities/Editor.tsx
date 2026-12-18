import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Save } from 'lucide-react'
import { accountRequest, AccountError, type Versioned } from '../../api/identity'
import type { ManagedBusiness } from '../../api/businesses'
import { amount, paise, rupees, type Category, type Managed } from '../../api/management'
import { useLabels } from '../../locales/labels'
import { Badge } from '../../components/ListingCard'
import { Failure, Resource, useWorkspace } from '../businesses/Workspace'
import { useBusinessCopy } from '../businesses/copy'
import { useListingCopy } from './copy'

function indiaDay(value: Date) {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Kolkata' }).format(value)
}

export function NewListing() {
  const { id } = useParams()
  const c = useListingCopy()
  return <Resource<ManagedBusiness> path={'businesses/' + id + '/management'}>{({ value }) =>
    value.status === 'SUSPENDED' ? <p role="alert">{c.suspended}</p> :
      <Editor businessId={value.id} name={value.profile.name} place={value.profile.localityId}/>
  }</Resource>
}

export function Editor({ businessId, name, place, existing, cancel, reload }: {
  businessId: string; name: string; place: string; existing?: Versioned<Managed>
  cancel?: () => void; reload?: () => void
}) {
  const { t, lang, area } = useLabels()
  const c = useListingCopy()
  const b = useBusinessCopy()
  const { session, places } = useWorkspace()
  const navigate = useNavigate()
  const item = existing?.value
  const [type, setType] = useState<Category>(item?.type ?? 'JOB')
  const [error, setError] = useState<unknown>()
  const [saving, setSaving] = useState(false)
  const terms = item && amount(item)
  const job = item?.type === 'JOB' ? item.details : undefined
  const partner = item?.type === 'PARTNERSHIP' ? item.details : undefined
  const franchise = item?.type === 'FRANCHISE' ? item.details : undefined

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving) return
    const data = new FormData(event.currentTarget)
    const text = (field: string) => String(data.get(field) ?? '').trim()
    const field = (key: string) => text(key) || null
    const skills = text('skills').split(',').map(s => s.trim()).filter(Boolean)
    if (!text('title') || !text('description') || skills.length > 20 || skills.some(s => s.length > 50))
      return setError(c.invalid)
    const minPaise = paise(text('minimum')), maxPaise = paise(text('maximum'))
    const range = !text('minimum') && !text('maximum') ? null : { minPaise, maxPaise }
    if (range && (!Number.isSafeInteger(minPaise) || !Number.isSafeInteger(maxPaise) ||
      minPaise > maxPaise || type === 'JOB' && !minPaise)) return setError(c.money)
    const details = type === 'JOB' ? {
      employmentType: field('employmentType'), pay: range, payPeriod: field('payPeriod'), workHours: field('workHours'), skills,
    } : type === 'PARTNERSHIP' ? {
      role: field('role'), capital: range, ownershipTerms: field('ownershipTerms'), profitTerms: field('profitTerms'),
    } : { investment: range, authorizationSummary: field('authorizationSummary') }
    const expiry = new Date(text('date') + 'T23:59:59+05:30')
    if (!(expiry.getTime() > Date.now())) return setError(c.invalid)
    const body = { type, title: text('title'), description: text('description'), localityId: text('localityId'),
      contentLanguage: text('language'), expiresAt: expiry.toISOString(), details }
    setSaving(true)
    setError(undefined)
    try {
      if (existing) {
        await accountRequest('opportunities/' + existing.value.id + '/management', 'PATCH', session, body, existing.etag)
        reload?.()
      } else {
        const created = await accountRequest<Managed>('businesses/' + businessId + '/opportunities', 'POST', session, body)
        navigate('/owner/listings/' + created.value.id, { replace: true, state: { saved: true } })
      }
    } catch (e) {
      setError(e instanceof AccountError && [400,422].includes(e.status) ? c.invalid : e)
      setSaving(false)
    }
  }

  return <form className="panel businessForm listingEditor" onSubmit={save}>
    <small>{name}</small><h1>{item ? c.edit : c.create}</h1>
    <p className="note">{c.note}</p>
    {item ? <Badge type={item.type}/> : <fieldset className="typeChoice">
      <legend>{t.types}</legend>
      {(['JOB','PARTNERSHIP','FRANCHISE'] as const).map(kind =>
        <label key={kind}><input type="radio" name="type" checked={type === kind} onChange={() => setType(kind)}/>
          <Badge type={kind}/></label>)}
      <small>{c.types}</small>
    </fieldset>}
    <label className="field">{c.title}<input required name="title" maxLength={120} defaultValue={item?.title}/></label>
    <label className="field">{t.about}
      <textarea required name="description" rows={4} maxLength={2000} defaultValue={item?.description}/>
    </label>
    <div className="formPair">
      <label className="field">{t.location}<select required name="localityId" defaultValue={place}>
        {places.map(p => <option key={p.id} value={p.id}>{area(p)}</option>)}</select></label>
      <label className="field">{t.original}<select name="language" defaultValue={item?.contentLanguage ?? lang}>
        <option value="en">English</option><option value="te">తెలుగు</option></select></label>
    </div>
    <label className="field">{c.date}<input name="date" type="date" min={indiaDay(new Date())} required
      defaultValue={item ? indiaDay(new Date(item.expiresAt)) : indiaDay(new Date(Date.now() + 30 * 86400000))}/></label>
    <small>{c.deadline}</small>
    <section key={type}>
      <h2>{c.terms}</h2>
      {type === 'JOB' && <div className="formPair">
        <label className="field">{t.employment}<select name="employmentType" defaultValue={job?.employmentType ?? ''}>
          <option value="">—</option>
          {(['FULL_TIME','PART_TIME','DAILY_WAGE'] as const).map(v => <option value={v} key={v}>{t[v]}</option>)}
        </select></label>
        <label className="field">{t.period}<select name="payPeriod" defaultValue={job?.payPeriod ?? ''}>
          <option value="">—</option>
          {(['HOUR','DAY','WEEK','MONTH'] as const).map(v => <option value={v} key={v}>{t[v]}</option>)}
        </select></label>
      </div>}
      <fieldset>
        <legend>{type === 'JOB' ? t.pay : type === 'PARTNERSHIP' ? t.capital : t.investment}</legend>
        <div className="formPair">
          <label className="field">{t.min}<input name="minimum" inputMode="decimal" defaultValue={rupees(terms?.minPaise)}/></label>
          <label className="field">{t.max}<input name="maximum" inputMode="decimal" defaultValue={rupees(terms?.maxPaise)}/></label>
        </div><small>{c.range}</small>
      </fieldset>
      {type === 'JOB' ? <>
        <label className="field">{t.hours}<input name="workHours" maxLength={160} defaultValue={job?.workHours ?? ''}/></label>
        <label className="field">{t.skills}<input name="skills" defaultValue={job?.skills?.join(', ')}/></label><small>{c.comma}</small>
      </> : type === 'PARTNERSHIP' ? <>
        <label className="field">{t.work}<input name="role" maxLength={160} defaultValue={partner?.role ?? ''}/></label>
        <label className="field">{t.ownership}<input name="ownershipTerms" maxLength={500} defaultValue={partner?.ownershipTerms ?? ''}/></label>
        <label className="field">{t.profits}<input name="profitTerms" maxLength={500} defaultValue={partner?.profitTerms ?? ''}/></label>
      </> : <label className="field">{t.authorization}
        <input name="authorizationSummary" maxLength={500} defaultValue={franchise?.authorizationSummary ?? ''}/></label>}
    </section>
    {typeof error === 'string' ? <p role="alert">{error}</p> : !!error &&
      <Failure error={error} reload={reload ?? (() => navigate('/owner/' + businessId))}/>}
    <div className="row">
      <button className="primary" disabled={saving}><Save size={16}/>{saving ? t.loading : c.save}</button>
      {cancel ? <button type="button" disabled={saving} onClick={cancel}>{b.cancel}</button> :
        <Link to={'/owner/' + businessId}>{b.cancel}</Link>}
    </div>
  </form>
}
