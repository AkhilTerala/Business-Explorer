import { useApplications } from '../applications/copy'
import { Closure } from './Closure'
import { useState } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { ChevronRight, Pencil, Plus } from 'lucide-react'
import { amount, type Managed } from '../../api/management'
import type { ManagedBusiness } from '../../api/businesses'
import { useLabels } from '../../locales/labels'
import { Badge } from '../../components/ListingCard'
import { Collection, Resource, useWorkspace } from '../businesses/Workspace'
import { useListingCopy } from './copy'
import { Submission } from './Submission'
import { Editor } from './Editor'
import './listings.css'

export function ListingRow({ item, to }: { item: Managed; to: string }) {
  const c = useListingCopy()
  const { date, t } = useLabels()
  return <Link className="businessRow" to={to}>
    <Badge type={item.type}/>
    <span className="rowTitle">{item.title}<small>{item.businessName} · {t.closes} {date(item.expiresAt)}</small></span>
    <span className={'badge standing ' + item.status}>{c[item.status]}</span><ChevronRight size={19}/>
  </Link>
}

export function OwnerListings({ business }: { business: ManagedBusiness }) {
  const c = useListingCopy()
  return <section className="panel directory">
    <div className="row"><h2>{c.listings}</h2>
      {business.status !== 'SUSPENDED' && <Link to={'/owner/' + business.id + '/new'} className="primary">
        <Plus size={17}/>{c.create}</Link>}</div>
    <Collection<Managed> path={'businesses/' + business.id + '/opportunities'} empty={c.empty}>{item =>
      <ListingRow key={item.id} item={item} to={'/owner/listings/' + item.id}/>}
    </Collection>
  </section>
}

export function Preview({ item }: { item: Managed }) {
  const { t, area, date, range } = useLabels()
  const c = useListingCopy()
  const { places } = useWorkspace()
  const place = places.find(p => p.id === item.localityId)
  const money = amount(item)
  const unit = item.type === 'JOB' && item.details.payPeriod ? ' / ' + t[item.details.payPeriod] : ''
  return <article className="panel listingPreview">
    <div className="row"><Badge type={item.type}/><span className={'badge standing ' + item.status}>{c[item.status]}</span></div>
    <h1 lang={item.contentLanguage}>{item.title}</h1>
    <small>{item.businessName} · {place && area(place)} · {item.contentLanguage === 'en' ? 'English' : 'తెలుగు'}</small>
    <h2>{item.type === 'JOB' ? t.pay : item.type === 'PARTNERSHIP' ? t.capital : t.investment}</h2>
    <strong>{money ? range(money) + unit : c.missing}</strong>
    <p lang={item.contentLanguage}>{item.description}</p>
    <dl>
      {item.type === 'JOB' ? <>
        <dt>{t.employment}</dt><dd>{item.details.employmentType ? t[item.details.employmentType] : c.missing}</dd>
        <dt>{t.period}</dt><dd>{item.details.payPeriod ? t[item.details.payPeriod] : c.missing}</dd>
        <dt>{t.hours}</dt><dd>{item.details.workHours || c.missing}</dd>
        <dt>{t.skills}</dt><dd>{item.details.skills?.join(' · ') || c.missing}</dd>
      </> : item.type === 'PARTNERSHIP' ? <>
        <dt>{t.work}</dt><dd>{item.details.role || c.missing}</dd>
        <dt>{t.ownership}</dt><dd>{item.details.ownershipTerms || c.missing}</dd>
        <dt>{t.profits}</dt><dd>{item.details.profitTerms || c.missing}</dd>
      </> : <><dt>{t.authorization}</dt><dd>{item.details.authorizationSummary || c.missing}</dd></>}
      <dt>{t.closes}</dt><dd>{date(item.expiresAt)}</dd>
    </dl>
  </article>
}

export function ManageListing() {
  const applications = useApplications()
  const { id } = useParams()
  const c = useListingCopy()
  const { state } = useLocation()
  const [editing, setEditing] = useState(false)
  const [saved, setSaved] = useState<boolean>(!!state?.saved)
  return <Resource<Managed> path={'opportunities/' + id + '/management'}>{(data, reload) => {
    const item = data.value
    if (editing) return <Editor existing={data} name={item.businessName} businessId={item.businessId} place={item.localityId}
      cancel={() => setEditing(false)} reload={() => { setEditing(false); setSaved(true); reload() }}/>
    return <div className="businessGrid">
      <Preview item={item}/>
      <section className="panel businessAction">
        <h2>{c.preview}</h2>
        {item.status === 'DRAFT' && item.feedback && <div className="demo"><b>{c.returned}</b>{item.feedback}</div>}
        {item.status === 'DRAFT' && saved && <p className="note" role="status">{c.saved}</p>}
        {item.businessStatus === 'SUSPENDED' ? <p>{c.suspended}</p> : item.status === 'DRAFT' &&
          <button className="primary" onClick={() => setEditing(true)}><Pencil size={16}/>{c.edit}</button>}
        <Submission data={data} reload={reload}/>
        {item.publishedAt && <Link className="outline" to={'/owner/listings/' + item.id + '/applicants'}>{applications.queue}</Link>}
        <Closure data={data} reload={reload}/>
        <div className="row"><Link to={'/owner/' + item.businessId}>{c.listings}</Link></div>
      </section>
    </div>
  }}</Resource>
}
