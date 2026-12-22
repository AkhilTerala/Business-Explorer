import { useEffect, useState, type ReactNode } from 'react'
import { Link, Navigate, Outlet, useLocation, useOutletContext } from 'react-router-dom'
import { ArrowLeft, MapPin } from 'lucide-react'
import { useRead, type Locality, type Page } from '../../api/client'
import { accountRequest, AccountError, type Session, type Versioned } from '../../api/identity'
import type { Fields, ManagedBusiness, Review } from '../../api/businesses'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { useCopy } from '../identity/copy'
import { useAdminCopy } from '../admin/copy'
import { useBusinessCopy } from './copy'
import './businesses.css'

type Context = { session: Session; places: Locality[] }
export function useWorkspace() { return useOutletContext<Context>() }

export function Workspace() {
  const { session, refresh, failed } = useSession()
  const { t } = useLabels()
  const { c } = useCopy()
  const b = useBusinessCopy()
  const places = useRead<Page<Locality>>('/localities')
  const { pathname } = useLocation()
  const review = pathname.startsWith('/review')
  const admin = useAdminCopy()
  const dashboard = review && pathname !== '/review/dashboard' && !/^\/review\/[a-f0-9-]{36}$/.test(pathname)
  const home = dashboard ? '/review/dashboard' : review ? '/review' : '/owner'
  if (failed || places.error) return <div role="alert" className="state">{b.error}
    <button onClick={() => { refresh(); places.retry() }}>{t.retry}</button></div>
  if (!session || !places.data) return <div role="status" className="state">{t.loading}</div>
  if (!session.user) return <Navigate replace to="/sign-in" state={{ from: pathname }}/>
  const top = pathname === home || pathname === '/review/dashboard'
  return <div className="wrap account businessSpace" key={session.user.id + pathname}>
    <Link className="back" to={top ? '/profile' : home}><ArrowLeft size={18}/>{top ? c.profile : dashboard ? admin.title : review ? b.queue : b.mine}</Link>
    {review && !session.user.roles.includes('ADMIN') ? <p role="alert">{b.unavailable}</p> :
      <Outlet context={{ session, places: places.data.items } satisfies Context}/>}
  </div>
}

export function Resource<T>({ path, children, retryMessage }: {
  retryMessage?: string
  path: string; children: (result: Versioned<T>, reload: () => void) => ReactNode
}) {
  const { refresh } = useSession()
  const { t } = useLabels()
  const b = useBusinessCopy()
  const [result, setResult] = useState<Versioned<T>>()
  const [error, setError] = useState<number>()
  const [attempt, setAttempt] = useState(0)
  function reload() {
    setError(undefined)
    setResult(undefined)
    setAttempt(n => n + 1)
  }
  useEffect(() => {
    let active = true
    accountRequest<T>(path).then(r => { if (active) setResult(r) }).catch(reason => {
      if (!active) return
      if (reason instanceof AccountError && reason.status === 401) refresh()
      else setError(reason instanceof AccountError ? reason.status : 503)
    })
    return () => { active = false }
  }, [path, attempt, refresh])
  if (error) return <p role="alert">{[403,404].includes(error) ? b.unavailable : retryMessage ?? b.error}
    <button onClick={reload}>{t.retry}</button></p>
  return result ? children(result, reload) : <p role="status">{t.loading}</p>
}

export function Collection<T>({ path, empty, children }: {
  path: string; empty: string; children: (row: T) => ReactNode
}) {
  const b = useBusinessCopy()
  const [cursor, setCursor] = useState<string | null>(null)
  const url = path + (cursor ? (path.includes('?') ? '&' : '?') + 'cursor=' + cursor : '')
  return <Resource<Page<T>> path={url} key={url}>{({ value }) => <>
    {value.items.length ? value.items.map(children) : <p>{empty}</p>}
    {(cursor || value.nextCursor) && <div className="row">
      {cursor && <button className="outline" onClick={() => setCursor(null)}>{b.first}</button>}
      {value.nextCursor && <button className="outline" onClick={() => setCursor(value.nextCursor)}>{b.more}</button>}
    </div>}
  </>}</Resource>
}

export function Failure({ error, reload }: { error: unknown; reload: () => void }) {
  const b = useBusinessCopy()
  const { refresh } = useSession()
  const status = error instanceof AccountError ? error.status : 0
  const invalid = status === 400 || status === 422
  return <div role="alert">{invalid ? b.invalid : [409,412,428].includes(status) ? b.conflict :
    [401,403,404].includes(status) ? b.unavailable : b.failure}
    {!invalid && <button onClick={status === 401 || status === 403 ? refresh : reload} type="button">{b.reload}</button>}
  </div>
}

export function Status({ item }: { item: ManagedBusiness | Review }) {
  const b = useBusinessCopy()
  const draft = 'pendingRequestId' in item && !item.pendingRequestId
  const states = { PENDING: draft ? b.draft : b.pending, VERIFIED: b.verified, SUSPENDED: b.suspended,
    APPROVED: b.approved, REJECTED: b.rejected }
  return <span className={'badge standing ' + item.status}>{states[item.status]}</span>
}

export function Place({ fields }: { fields: Fields }) {
  const { area } = useLabels()
  const { places } = useWorkspace()
  const locality = places.find(l => l.id === fields.localityId)
  return <span className="meta"><MapPin size={16}/>{locality && area(locality)} · {fields.category}</span>
}
