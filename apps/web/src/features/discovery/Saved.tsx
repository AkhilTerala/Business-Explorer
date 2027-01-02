import { useRef, useState } from 'react'
import { Bookmark, BookmarkCheck, ArrowLeft, RefreshCw, SearchX } from 'lucide-react'
import { Link, Navigate, Outlet, useLocation, useSearchParams } from 'react-router-dom'
import type { Listing, Page } from '../../api/client'
import { accountRequest } from '../../api/identity'
import { ListingCard } from '../../components/ListingCard'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { Failure, Resource } from '../businesses/Workspace'
import { useBusinessCopy } from '../businesses/copy'
import './saved.css'

type SavedItem = { opportunityId: string; savedAt: string; listing: Listing | null }
type SavedPage = Page<SavedItem> & { total: number }
const path = 'me/saved-opportunities'
const categories = ['JOB', 'PARTNERSHIP', 'FRANCHISE'] as const
const availabilityOptions = ['ALL', 'AVAILABLE', 'UNAVAILABLE'] as const

export function PersonalPages() {
  const { session, refresh, failed } = useSession()
  const { pathname, search } = useLocation()
  const { t } = useLabels()
  if (failed) return <div className="state" role="alert">{t.failed} <button onClick={refresh}>{t.retry}</button></div>
  if (!session) return <div className="state" role="status">{t.loading}</div>
  if (!session.user) return <Navigate replace to="/sign-in" state={{ from: pathname + search }}/>
  return <div key={session.user.id + pathname} className="wrap personal"><Outlet/></div>
}

export function SaveAction({ id }: { id: string }) {
  const { session, failed, refresh } = useSession()
  const { pathname, search } = useLocation()
  const { t } = useLabels()
  if (failed) return <button className="outline" onClick={refresh}>{t.retry}</button>
  if (!session) return <p role="status">{t.loading}</p>
  if (!session.user) return <Link className="outline" to="/sign-in" state={{ from: pathname + search, intent: 'save' }}>
    <Bookmark size={17}/>{t.loginSave}</Link>
  return <div className="saveAction">
    <Resource<Page<SavedItem>> key={session.user.id + id} path={path + '?opportunityId=' + id}>
      {({ value }, reload) => <Toggle id={id} saved={!!value.items.length} reload={reload}/>}
    </Resource>
    <Link to="/saved">{t.saved}</Link>
  </div>
}

function Toggle({ id, saved, reload, title }: { id: string; saved: boolean; reload: () => void; title?: string }) {
  const { session } = useSession()
  const { t } = useLabels()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  async function change() {
    if (busy || !session?.user) return
    setBusy(true)
    setError(undefined)
    try {
      await accountRequest(path + '/' + id, saved ? 'DELETE' : 'PUT', session)
      reload()
    } catch (err) { setError(err); setBusy(false) }
  }
  return <>
    <button className="outline" disabled={busy} onClick={change} aria-label={title ? (saved ? t.unsave : t.save) + ' · ' + title : undefined}>
      {saved ? <BookmarkCheck size={18}/> : <Bookmark size={18}/>}
      {busy ? t.loading : saved ? t.unsave : t.save}
    </button>
    {!!error && <Failure error={error} reload={reload}/>}
  </>
}

export function Saved() {
  const { t, date } = useLabels()
  const b = useBusinessCopy()
  const [params, setParams] = useSearchParams()
  const [revision, refresh] = useState(0)
  const [removed, setRemoved] = useState(false)
  const heading = useRef<HTMLHeadingElement>(null)
  const availability = availabilityOptions.find(value => value === params.get('availability')) ?? 'ALL'
  const type = availability === 'UNAVAILABLE' ? '' : categories.find(value => value === params.get('type')) ?? ''
  const cursor = params.get('cursor')
  const query = new URLSearchParams()
  if (availability !== 'ALL') query.set('availability', availability)
  if (type) query.set('type', type)
  if (cursor) query.set('cursor', cursor)
  const search = query.size ? '?' + query : ''
  const filtered = availability !== 'ALL' || !!type
  const availabilityLabels = { ALL: t.allSaved, AVAILABLE: t.availableSaved, UNAVAILABLE: t.unavailableSaved }

  function filter(name: 'availability' | 'type', value: string) {
    setRemoved(false)
    query.delete('cursor')
    if (value && value !== 'ALL') query.set(name, value)
    else query.delete(name)
    if (value === 'UNAVAILABLE') query.delete('type')
    setParams(query)
  }

  function page(next: string | null) {
    if (next) query.set('cursor', next)
    else query.delete('cursor')
    setParams(query)
    heading.current?.focus({ preventScroll: true })
  }

  function reload() {
    page(null)
    refresh(value => value + 1)
  }

  function reset() {
    setRemoved(false)
    setParams({})
    heading.current?.focus({ preventScroll: true })
  }

  return <>
    <Link className="back" to="/"><ArrowLeft size={18}/>{t.back}</Link>
    <h1 ref={heading} tabIndex={-1}>{t.saved}</h1>
    <p className="savedIntro">{t.savedIntro}</p>
    <div className="savedFilters">
      <label>{t.savedAvailability}
        <select value={availability} onChange={e => filter('availability', e.target.value)}>
          {availabilityOptions.map(value => <option key={value} value={value}>{availabilityLabels[value]}</option>)}
        </select>
      </label>
      <label>{t.types}
        <select value={type} disabled={availability === 'UNAVAILABLE'}
          aria-describedby={availability === 'UNAVAILABLE' ? 'saved-category-hint' : undefined}
          onChange={e => filter('type', e.target.value)}>
          <option value="">{t.all}</option>
          {categories.map(value => <option key={value} value={value}>{t[value]}</option>)}
        </select>
      </label>
      <button className="outline" onClick={() => { setRemoved(false); reload() }}><RefreshCw size={17}/>{t.refreshSaved}</button>
      {(filtered || cursor) && <button className="textButton" onClick={reset}>{t.reset}</button>}
    </div>
    {availability === 'UNAVAILABLE' && <p id="saved-category-hint" className="savedHint">{t.hiddenSavedHint}</p>}
    {removed && <p className="note" role="status">{t.savedRemoved}</p>}
    <Resource<SavedPage> path={path + search} key={search + '/' + revision}>{({ value }) => <>
      <p className="savedTotal" role="status">{t.savedMatches} <b>{value.total}</b></p>
      {value.items.length ? <div className="grid savedGrid">
        {value.items.map(row => <div className="savedItem" key={row.opportunityId}>
          {row.listing ? <ListingCard item={row.listing} returnTo={'/saved' + search} detailSearch=""/> :
            <div className="panel savedUnavailable"><Bookmark size={26} aria-hidden="true"/><p>{t.gone}</p></div>}
          <p className="savedDate">{t.savedOn} <time dateTime={row.savedAt}>{date(row.savedAt)}</time></p>
          <Toggle id={row.opportunityId} title={row.listing?.title} saved reload={() => { setRemoved(true); reload() }}/>
        </div>)}
      </div> : <div className="state savedEmpty">
        <SearchX size={32} aria-hidden="true"/><p>{cursor ? t.savedPageEmpty : filtered ? t.noSavedMatches : t.noSaved}</p>
        {(filtered || cursor) && <button className="outline" onClick={reset}>{t.reset}</button>}
        <Link to="/">{t.back}</Link>
      </div>}
      {(cursor || value.nextCursor) && <nav className="savedPages" aria-label={t.savedPages}>
        {cursor && <button className="outline" onClick={() => page(null)}>{b.first}</button>}
        {value.nextCursor && <button className="outline" onClick={() => page(value.nextCursor)}>{b.more}</button>}
      </nav>}
    </>}</Resource>
  </>
}
