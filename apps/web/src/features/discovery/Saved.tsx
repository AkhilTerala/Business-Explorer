import { useState } from 'react'
import { Bookmark, BookmarkCheck, ArrowLeft } from 'lucide-react'
import { Link, Navigate, Outlet, useLocation } from 'react-router-dom'
import type { Listing, Page } from '../../api/client'
import { accountRequest } from '../../api/identity'
import { ListingCard } from '../../components/ListingCard'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { Collection, Failure, Resource } from '../businesses/Workspace'

type SavedItem = { opportunityId: string; savedAt: string; listing: Listing | null }
const path = 'me/saved-opportunities'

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

function Toggle({ id, saved, reload }: { id: string; saved: boolean; reload: () => void }) {
  const { session } = useSession()
  const { t } = useLabels()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  async function change() {
    if (busy || !session?.user) return
    setBusy(true)
    try {
      await accountRequest(path + '/' + id, saved ? 'DELETE' : 'PUT', session)
      reload()
    } catch (err) { setError(err); setBusy(false) }
  }
  return <>
    <button className="outline" disabled={busy} onClick={change}>
      {saved ? <BookmarkCheck size={18}/> : <Bookmark size={18}/>}
      {busy ? t.loading : saved ? t.unsave : t.save}
    </button>
    {!!error && <Failure error={error} reload={reload}/>}
  </>
}

export function Saved() {
  const { t } = useLabels()
  const [revision, refresh] = useState(0)
  return <>
    <Link className="back" to="/"><ArrowLeft size={18}/>{t.back}</Link>
    <h1>{t.saved}</h1>
    <div className="grid savedGrid">
      <Collection<SavedItem> key={revision} path={path} empty={t.noSaved}>{row =>
        <div className="savedItem" key={row.opportunityId}>
          {row.listing ? <ListingCard item={row.listing}/> : <div className="panel">{t.gone}</div>}
          <Toggle id={row.opportunityId} saved reload={() => refresh(n => n + 1)}/>
        </div>}
      </Collection>
    </div>
  </>
}
