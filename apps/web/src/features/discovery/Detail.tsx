import { ReportButton } from '../admin/Reports'
import { ArrowLeft, ArrowUpRight, MapPin, ShieldCheck } from 'lucide-react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { type Business, type Listing, type Profile, useRead } from '../../api/client'
import { Badge, BrandIcon, Terms } from '../../components/ListingCard'
import { useLabels } from '../../locales/labels'
import { Apply } from '../applications/Apply'
import { SaveAction } from './Saved'
import { Feed, ReadState } from './Explore'

function Back() {
  const { search } = useLocation()
  const { t } = useLabels()
  return <Link className="back" to={'/' + search}><ArrowLeft size={18}/>{t.back}</Link>
}

function Trust({ business }: { business: Business }) {
  const { t } = useLabels()
  return <details><summary><ShieldCheck size={18}/>{business.sample ? t.sample : t.verified}</summary>
    <p>{business.sample ? t.simulated : t.trust}</p>
  </details>
}

export function Detail() {
  const { id } = useParams()
  const { search } = useLocation()
  const result = useRead<Listing>('/opportunities/' + encodeURIComponent(id!))
  const { t, area, date } = useLabels()
  const item = result.data
  if (!item) return <div className="wrap"><Back/><ReadState {...result}/></div>
  const { business, contentLanguage } = item
  return <div className="wrap">
    <Back/>
    <div className="detail">
      <article className="panel">
        <div className="row"><Badge type={item.type}/>{item.type === 'JOB' && t[item.details.employmentType]}</div>
        <h1 lang={contentLanguage}>{item.title}</h1>
        <div className="meta"><MapPin size={16}/>{area(item.locality)} · {t.city}</div>
        <Terms item={item}/>
        <hr/>
        <h2>{t.about}</h2>
        <p lang={contentLanguage}>{item.description}</p>
        <dl>
          {item.type === 'JOB' && <>
            <dt>{t.hours}</dt><dd lang={contentLanguage}>{item.details.workHours}</dd>
            <dt>{t.skills}</dt><dd lang={contentLanguage}>{item.details.skills.join(' · ')}</dd>
          </>}
          {item.type === 'PARTNERSHIP' && <>
            <dt>{t.work}</dt><dd lang={contentLanguage}>{item.details.role}</dd>
            <dt>{t.ownership}</dt><dd lang={contentLanguage}>{item.details.ownershipTerms}</dd>
            <dt>{t.profits}</dt><dd lang={contentLanguage}>{item.details.profitTerms}</dd>
          </>}
          {item.type === 'FRANCHISE' && <>
            <dt>{t.authorization}</dt><dd lang={contentLanguage}>{item.details.authorizationSummary}</dd>
          </>}
          <dt>{t.original}</dt><dd>{contentLanguage === 'te' ? 'తెలుగు' : 'English'}</dd>
          <dt>{t.posted}</dt><dd>{date(item.publishedAt)}</dd>
          <dt>{t.closes}</dt><dd>{date(item.expiresAt)}</dd>
        </dl>
        <p className="note">{item.type === 'JOB' ? t.safety : t.intro}</p>
        <ReportButton id={item.id} title={item.title}/>
      </article>
      <aside className="panel">
        <BrandIcon business={business}/>
        <h2>{business.name}</h2>
        <Trust business={business}/>
        <Apply item={item}/>
        <SaveAction id={item.id}/>
        <Link className="outline" to={'/businesses/' + business.id + search}>{t.profile}<ArrowUpRight size={17}/></Link>
      </aside>
    </div>
  </div>
}

export function BusinessPage() {
  const { id } = useParams()
  const { t, area } = useLabels()
  const result = useRead<Profile>('/businesses/' + encodeURIComponent(id!))
  const profile = result.data
  if (!profile) return <div className="wrap"><Back/><ReadState {...result}/></div>
  const { business, locality, description } = profile
  return <div className="wrap">
    <Back/>
    <section className="panel">
      <BrandIcon business={business}/><h1>{business.name}</h1>
      <div className="meta"><MapPin size={16}/>{area(locality)} · {business.category}</div>
      <p>{description}</p><Trust business={business}/>
      <ReportButton business id={business.id} title={business.name}/>
    </section>
    <h2 className="results">{t.listings}</h2>
    <div className="grid"><Feed profile key={business.id} query={'businessId=' + business.id}/></div>
  </div>
}
