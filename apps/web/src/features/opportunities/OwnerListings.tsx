import { useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Plus, RefreshCw } from 'lucide-react'
import type { ManagedBusiness } from '../../api/businesses'
import { listingStatuses, type OwnerListingPage } from '../../api/management'
import { useLabels } from '../../locales/labels'
import { useBusinessCopy } from '../businesses/copy'
import { Resource } from '../businesses/Workspace'
import { ListingRow } from './Listings'
import { useListingCopy } from './copy'

const categories = ['JOB', 'PARTNERSHIP', 'FRANCHISE'] as const

export function OwnerListings({ business }: { business: ManagedBusiness }) {
  const c = useListingCopy()
  const b = useBusinessCopy()
  const { t } = useLabels()
  const [params, setParams] = useSearchParams()
  const [revision, refresh] = useState(0)
  const statusSelect = useRef<HTMLSelectElement>(null)
  const heading = useRef<HTMLHeadingElement>(null)
  const status = listingStatuses.find(value => value === params.get('status')) ?? ''
  const type = categories.find(value => value === params.get('type')) ?? ''
  const cursor = params.get('cursor')
  const query = new URLSearchParams()
  if (status) query.set('status', status)
  if (type) query.set('type', type)
  if (cursor) query.set('cursor', cursor)
  const search = query.size ? '?' + query : ''
  const path = 'businesses/' + business.id + '/opportunities' + search

  function filter(name: 'status' | 'type', value: string) {
    query.delete('cursor')
    if (value) query.set(name, value)
    else query.delete(name)
    setParams(query)
  }

  function page(next: string | null) {
    if (next) query.set('cursor', next)
    else query.delete('cursor')
    setParams(query)
    heading.current?.focus({ preventScroll: true })
  }

  return <section className="panel directory ownerListings" aria-labelledby="owner-listings-title">
    <div className="row"><h2 id="owner-listings-title" ref={heading} tabIndex={-1}>{c.listings}</h2>
      {business.status !== 'SUSPENDED' && <Link to={'/owner/' + business.id + '/new'} className="primary">
        <Plus size={17}/>{c.create}</Link>}
    </div>
    <div className="ownerListingFilters">
      <label className="field">{c.queueFilter}
        <select ref={statusSelect} value={status} onChange={e => filter('status', e.target.value)}>
          <option value="">{c.allStatuses}</option>
          {listingStatuses.map(value => <option key={value} value={value}>{c[value]}</option>)}
        </select>
      </label>
      <label className="field">{t.types}
        <select value={type} onChange={e => filter('type', e.target.value)}>
          <option value="">{t.all}</option>
          {categories.map(value => <option key={value} value={value}>{t[value]}</option>)}
        </select>
      </label>
      <button className="outline" onClick={() => { page(null); refresh(n => n + 1) }}>
        <RefreshCw size={16}/>{c.refreshListings}
      </button>
      {(status || type || cursor) && <button className="textButton" onClick={() => setParams({})}>{t.reset}</button>}
    </div>
    <Resource<OwnerListingPage> path={path} key={path + '/' + revision}>{({ value }) => <>
      <p className="ownerCountsHint">{c.countsHint}</p>
      <div className="ownerListingCounts" role="group" aria-label={c.queueFilter}>
        {listingStatuses.map(valueStatus => <button key={valueStatus} aria-pressed={status === valueStatus}
          onClick={() => {
            filter('status', status === valueStatus ? '' : valueStatus)
            statusSelect.current?.focus()
          }}>
          <span>{c[valueStatus]}</span><b>{value.statusCounts[valueStatus]}</b>
        </button>)}
      </div>
      <p className="ownerListingTotal" role="status">{c.matchingListings} <b>{value.total}</b></p>
      {value.items.length ? value.items.map(item => <ListingRow key={item.id} item={item}
        to={'/owner/listings/' + item.id + search}/>) : <div className="state">
        <p>{cursor ? c.emptyPage : status || type ? c.noMatches : c.empty}</p>
        {(cursor || status || type) && <button className="outline" onClick={() => setParams({})}>{t.reset}</button>}
      </div>}
      {(cursor || value.nextCursor) && <nav className="ownerListingPages" aria-label={c.pages}>
        {cursor && <button className="outline" onClick={() => page(null)}>{b.first}</button>}
        {value.nextCursor && <button className="outline" onClick={() => page(value.nextCursor)}>{b.more}</button>}
      </nav>}
    </>}</Resource>
  </section>
}
