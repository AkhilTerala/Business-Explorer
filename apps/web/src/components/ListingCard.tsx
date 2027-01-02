import { Link, useLocation } from 'react-router-dom'
import { ArrowRight, BookOpen, BriefcaseBusiness, Coffee, Croissant, Flower2, Handshake, Leaf, MapPin, Scissors, Store, WashingMachine, Wrench, Clock3 } from 'lucide-react'
import type { Business, Listing } from '../api/client'
import { useLabels } from '../locales/labels'

const icons = { JOB: BriefcaseBusiness, PARTNERSHIP: Handshake, FRANCHISE: Store }
const brands: Record<string, [typeof Coffee, string]> = {
  'Café': [Coffee, 'coffee'], Florist: [Flower2, 'flower'], Bakery: [Croissant, 'bread'],
  Workshop: [Wrench, 'auto'], Laundry: [WashingMachine, 'laundry'], Retail: [Leaf, 'leaf'],
  Tailoring: [Scissors, 'flower'], Bookshop: [BookOpen, 'coffee'],
}

export function BrandIcon({ business }: { business: Business }) {
  const [Icon, color] = brands[business.category] ?? [Store, 'leaf']
  return <span className={'logo ' + color}><Icon size={27} strokeWidth={1.8}/></span>
}

export function Badge({ type }: { type: Listing['type'] }) {
  const { t } = useLabels()
  const Icon = icons[type]
  return <span className={'badge ' + type}><Icon size={14}/>{type === 'JOB' ? t.job : type === 'PARTNERSHIP' ? t.partnership : t.franchise}</span>
}

export function Terms({ item }: { item: Listing }) {
  const { t, range } = useLabels()
  if (item.type === 'JOB') return <div className="money">
    <strong>{range(item.details.pay)}</strong> / {t[item.details.payPeriod]}
  </div>
  if (item.type === 'PARTNERSHIP' && !item.details.capital.maxPaise)
    return <div className="money"><strong>{t.free}</strong></div>
  return <div className="money">
    <strong>{range(item.type === 'PARTNERSHIP' ? item.details.capital : item.details.investment)}</strong>
    {' '}{item.type === 'PARTNERSHIP' ? t.capital : t.investment}
  </div>
}

export function ListingCard({ item, returnTo, detailSearch }: { item: Listing; returnTo?: string; detailSearch?: string }) {
  const { t, area, age } = useLabels()
  const { search } = useLocation()
  return <article className="card" data-sample={item.business.sample}>
    <div className="row"><BrandIcon business={item.business}/>
      <div className="who"><b>{item.business.name}</b>
        <span><MapPin size={14}/>{area(item.locality)}</span>
      </div>
      <Badge type={item.type}/>
    </div>
    <h3 lang={item.contentLanguage}>{item.title}</h3>
    <Terms item={item}/>
    <div className="cardFoot">
      <span><Clock3 size={15}/>{item.type === 'JOB' ? t[item.details.employmentType] + ' · ' : ''}{age(item.publishedAt)}</span>
      <Link to={'/opportunities/' + item.id + (detailSearch ?? search)} state={returnTo ? { listingReturn: returnTo } : undefined}
        aria-label={t.details + ' · ' + item.title}>{t.details}<ArrowRight size={16}/></Link>
    </div>
  </article>
}
