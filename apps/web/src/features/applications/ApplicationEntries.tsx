import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ChevronRight, RefreshCw, Search } from 'lucide-react'
import { states, type ApplicationPage, type Status } from '../../api/applications'
import { Badge } from '../../components/ListingCard'
import { useLabels } from '../../locales/labels'
import { Resource } from '../businesses/Workspace'
import { useBusinessCopy } from '../businesses/copy'
import { useApplications } from './copy'

const categories = ['JOB', 'PARTNERSHIP', 'FRANCHISE'] as const

export function ApplicationStage({ status }: { status: Status }) {
  const c = useApplications()
  return <span className={'badge standing ' + status}>{c[status]}</span>
}

export function ApplicationEntries({ listing }: { listing?: string }) {
  const c = useApplications()
  const b = useBusinessCopy()
  const { t, date } = useLabels()
  const [params, setParams] = useSearchParams()
  const [revision, refresh] = useState(0)
  const statusSelect = useRef<HTMLSelectElement>(null)
  const searchInput = useRef<HTMLInputElement>(null)
  const status = states.find(value => value === params.get('status')) ?? ''
  const type = listing ? '' : categories.find(value => value === params.get('type')) ?? ''
  const keywords = params.get('q')?.trim() ?? ''
  const [draft, setDraft] = useState(keywords)
  useEffect(() => { setDraft(keywords) }, [keywords])
  const cursor = params.get('cursor')
  const query = new URLSearchParams()
  if (status) query.set('status',status)
  if (type) query.set('type',type)
  if (keywords) query.set('q',keywords)
  if (cursor) query.set('cursor',cursor)
  const search = query.size ? '?' + query : ''
  const path = (listing ? 'opportunities/' + listing : 'me') + '/applications' + search
  const returnTo = (listing ? '/owner/listings/' + listing + '/applicants' : '/applications') + search

  function filter(name: 'status' | 'type' | 'q', value: string) {
    query.delete('cursor')
    if (value) query.set(name,value)
    else query.delete(name)
    setParams(query)
  }

  function searchApplications(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    filter('q',draft.trim())
  }

  function page(next: string | null) {
    if (next) query.set('cursor',next)
    else query.delete('cursor')
    setParams(query)
    statusSelect.current?.focus({ preventScroll: true })
  }

  function reset() {
    setDraft('')
    setParams({})
    searchInput.current?.focus()
  }

  return <div className="applicationEntries">
    <form className="applicationSearch" role="search" aria-label={listing ? c.searchApplicants : c.searchApplications} onSubmit={searchApplications}>
      <label htmlFor="application-keywords">{listing ? c.searchApplicants : c.searchApplications}</label>
      <div><input id="application-keywords" ref={searchInput} type="search" maxLength={100}
        placeholder={listing ? c.applicantSearchHint : c.applicationSearchHint}
        value={draft} onChange={event => setDraft(event.target.value)}/>
        <button className="primary" type="submit"><Search size={17}/>{t.search}</button></div>
    </form>
    <div className="applicationFilters">
      <label className="field">{c.filter}
        <select ref={statusSelect} value={status} onChange={event => filter('status',event.target.value)}>
          <option value="">{c.all}</option>
          {states.map(value => <option key={value} value={value}>{c[value]}</option>)}
        </select>
      </label>
      {!listing && <label className="field">{t.types}
        <select value={type} onChange={event => filter('type',event.target.value)}>
          <option value="">{t.all}</option>
          {categories.map(value => <option key={value} value={value}>{t[value]}</option>)}
        </select>
      </label>}
      <button className="outline" onClick={() => { page(null); refresh(value => value + 1) }}><RefreshCw size={16}/>{c.refresh}</button>
      {(status || type || keywords || cursor) && <button className="textButton" onClick={reset}>{t.reset}</button>}
    </div>
    <Resource<ApplicationPage> path={path} key={path + '/' + revision}>{({ value }) => <>
      <p className="applicationCountsHint">{c.statusCountsHint}</p>
      <div className="applicationCounts" role="group" aria-label={c.filter}>
        {states.map(valueStatus => <button key={valueStatus} aria-pressed={status === valueStatus} onClick={() => {
          filter('status',status === valueStatus ? '' : valueStatus)
          statusSelect.current?.focus()
        }}><span>{c[valueStatus]}</span><b>{value.statusCounts[valueStatus]}</b></button>)}
      </div>
      <p role="status">{c.matchingApplications} <b>{value.total}</b></p>
      {value.items.length ? value.items.map(item => <Link key={item.id} className="businessRow" to={'/applications/' + item.id}
        state={{ applicationReturn: returnTo }}>
        {!listing && <Badge type={item.type}/>}
        <span className="rowTitle">
          {listing ? item.candidate.displayName || c.identity + ' · ' + item.id.slice(0,6) : item.title}
          <small>{listing ? item.candidate.skills.join(' · ') || c.none : item.businessName} · {date(item.submittedAt)}</small>
        </span>
        <ApplicationStage status={item.status}/><ChevronRight size={18}/>
      </Link>) : <div className="state">
        <p>{cursor ? c.applicationPageEmpty : status || type || keywords ? c.noMatchingApplications : c.empty}</p>
        {(status || type || keywords || cursor) && <button className="outline" onClick={reset}>{t.reset}</button>}
        {!listing && <Link className="applicationExplore" to="/">{t.back}</Link>}
      </div>}
      {(cursor || value.nextCursor) && <nav className="applicationPages" aria-label={c.applicationPages}>
        {cursor && <button className="outline" onClick={() => page(null)}>{b.first}</button>}
        {value.nextCursor && <button className="outline" onClick={() => page(value.nextCursor)}>{b.more}</button>}
      </nav>}
    </>}</Resource>
  </div>
}
