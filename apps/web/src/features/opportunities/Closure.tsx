import { useState, type FormEvent } from 'react'
import { accountRequest, type Versioned } from '../../api/identity'
import type { Managed } from '../../api/management'
import { useLabels } from '../../locales/labels'
import { Failure, useWorkspace } from '../businesses/Workspace'
import { useBusinessCopy } from '../businesses/copy'
import { useListingCopy } from './copy'

export function Closure({ data, reload, moderator = false }: {
  data: Versioned<Managed>; reload: () => void; moderator?: boolean
}) {
  const item = data.value
  const [open, setOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const { session } = useWorkspace()
  const c = useListingCopy()
  const { date } = useLabels()
  const b = useBusinessCopy()

  async function close(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const reason = String(new FormData(event.currentTarget).get('reason')).trim()
    if (!reason) return setError(c.reasonRequired)
    setBusy(true)
    setError(undefined)
    try {
      const path = (moderator ? 'admin/' : '') + 'opportunities/' + item.id + '/close'
      await accountRequest<Managed>(path, 'POST', session, { reason }, data.etag)
      reload()
    } catch (e) {
      setError(e)
      setBusy(false)
    }
  }

  if (item.status === 'CLOSED') return <section className="closure">
    <h2 role="status">{c.closed}</h2>
    <small>{item.closedAt && date(item.closedAt)}</small><p>{item.closureReason}</p>
  </section>
  if (item.status === 'EXPIRED') return <p className="note">{c.elapsed}</p>
  if (item.status !== 'PUBLISHED' || (!moderator && item.businessStatus === 'SUSPENDED')) return null
  if (!open) return <div className="closure">
    <button className="outline" onClick={() => setOpen(true)}>{c.close}</button>
  </div>
  return <form className="closure" onSubmit={close}>
    <h2>{c.close}</h2><p>{c.consequence}</p>
    <label className="field">{c.closeReason}<textarea name="reason" required maxLength={500} rows={3}/></label>
    {typeof error === 'string' ? <p role="alert">{error}</p> : !!error && <Failure error={error} reload={reload}/>}
    <div className="row">
      <button className="primary" disabled={busy}>{c.confirm}</button>
      <button type="button" disabled={busy} onClick={() => { setOpen(false); setError(undefined) }}>{b.cancel}</button>
    </div>
  </form>
}
