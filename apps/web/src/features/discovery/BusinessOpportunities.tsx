import { useEffect, useRef } from 'react'
import { ArrowRight, BriefcaseBusiness, Handshake, Store } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { useLabels } from '../../locales/labels'
import { Cards, ReadState, useSearchPage } from './Explore'
import './business-opportunities.css'

const types = ['JOB', 'PARTNERSHIP', 'FRANCHISE'] as const

export function BusinessOpportunities({ businessId }: { businessId: string }) {
  const { t } = useLabels()
  const { search, hash, key } = useLocation()
  const base = 'businessId=' + encodeURIComponent(businessId)
  const jobs = useSearchPage(base + '&type=JOB')
  const partnerships = useSearchPage(base + '&type=PARTNERSHIP')
  const franchises = useSearchPage(base + '&type=FRANCHISE')
  const groups = [
    { type: types[0], result: jobs, Icon: BriefcaseBusiness, hint: t.businessJobs, empty: t.noBusinessJobs, browse: t.browseJobs },
    { type: types[1], result: partnerships, Icon: Handshake, hint: t.businessPartnerships, empty: t.noBusinessPartnerships, browse: t.browsePartnerships },
    { type: types[2], result: franchises, Icon: Store, hint: t.businessFranchises, empty: t.noBusinessFranchises, browse: t.browseFranchises },
  ]
  const total = jobs.data && partnerships.data && franchises.data
    ? jobs.data.total + partnerships.data.total + franchises.data.total : undefined
  const settled = groups.every(({ result }) => result.data || result.error)
  const restored = useRef<string | undefined>(undefined)

  useEffect(() => {
    // Wait for section heights to settle before returning from a listing detail.
    if (!settled || restored.current === key || !types.some(type => hash === '#business-' + type)) return
    const heading = document.getElementById(hash.slice(1))
    if (heading) {
      heading.focus({ preventScroll: true })
      heading.scrollIntoView({ block: 'start' })
      restored.current = key
    }
  }, [hash, key, settled])

  return <div className="businessOpportunities">
    <p className="businessOpportunitiesTitle" aria-live="polite" aria-atomic="true">
      {t.listings}{total !== undefined && <span className="total"> ({total})</span>}
    </p>
    <nav className="businessCategoryNav" aria-label={t.businessTypes}>
      {groups.map(({ type, result, Icon }) => <a key={type} className="outline" href={'#business-' + type}>
        <Icon size={18} aria-hidden="true"/>{t[type]}
        {result.data && <span className="businessCount">{result.data.total}</span>}
      </a>)}
    </nav>
    {groups.map(({ type, result, Icon, hint, empty, browse }) => <section key={type}
      className="businessCategory" aria-labelledby={'business-' + type}>
      <h2 id={'business-' + type} tabIndex={-1}>
        <span className={'businessCategoryIcon ' + type}><Icon size={23} aria-hidden="true"/></span>
        {t[type]}{result.data && <span className="total"> ({result.data.total})</span>}
      </h2>
      <p className="businessCategoryHint">{hint}</p>
      {!result.data ? <ReadState {...result}/> : result.data.items.length ? <div className="grid">
        <Cards profile query={base + '&type=' + type} data={result.data}
          returnTo={'/businesses/' + businessId + search + '#business-' + type}/>
      </div> : <div className="businessCategoryEmpty" role="status">
        <p>{empty}</p><Link to={'/?type=' + type}>{browse}<ArrowRight size={17} aria-hidden="true"/></Link>
      </div>}
    </section>)}
  </div>
}
