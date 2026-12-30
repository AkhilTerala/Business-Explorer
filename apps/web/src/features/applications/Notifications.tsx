import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { Bell } from 'lucide-react'
import { AccountError, accountRequest } from '../../api/identity'
import { useSession } from '../identity/SessionContext'
import { useApplications } from './copy'
import './notifications.css'

type Summary = { unread: number }
type State = { unread?: number; failed: boolean; refresh: () => Promise<void> }
const Context = createContext<State | null>(null)

export function useNotifications() {
  const value = useContext(Context)
  if (!value) throw new Error('NotificationProvider is missing')
  return value
}

export function NotificationProvider({ children }: { children: ReactNode }) {
  const { session, refresh: refreshSession } = useSession()
  const actor = session?.user?.id
  const { pathname } = useLocation()
  const [snapshot, setSnapshot] = useState<{ actor: string; unread?: number; failed: boolean }>()
  const sequence = useRef(0)
  const refresh = useCallback(async () => {
    const request = ++sequence.current
    if (!actor) return
    try {
      const { value } = await accountRequest<Summary>('me/notifications/summary')
      if (request === sequence.current) setSnapshot({ actor, unread: value.unread, failed: false })
    } catch (error) {
      if (request !== sequence.current) return
      setSnapshot({ actor, failed: true })
      if (error instanceof AccountError && error.status === 401) refreshSession()
    }
  }, [actor, refreshSession])

  useEffect(() => {
    void refresh()
    return () => { sequence.current++ }
  }, [pathname, refresh])
  useEffect(() => {
    if (!actor) return
    const visible = () => { if (document.visibilityState === 'visible') void refresh() }
    const interval = window.setInterval(visible, 60000)
    document.addEventListener('visibilitychange', visible)
    window.addEventListener('online', visible)
    return () => {
      window.clearInterval(interval)
      document.removeEventListener('visibilitychange', visible)
      window.removeEventListener('online', visible)
    }
  }, [actor, refresh])
  const current = snapshot?.actor === actor ? snapshot : undefined
  return <Context.Provider value={{ unread: current?.unread, failed: current?.failed ?? false, refresh }}>
    {children}
  </Context.Provider>
}

export function NotificationBell() {
  const { session } = useSession()
  const { unread } = useNotifications()
  const c = useApplications()
  const { pathname } = useLocation()
  if (!session?.user) return null
  const label = c.notifications + (unread ? ' · ' + unread + ' ' + c.unreadLabel : '')
  return <Link to="/updates" className="notificationBell" aria-label={label} title={label}
    aria-current={pathname === '/updates' ? 'page' : undefined}>
    <Bell size={21} aria-hidden="true"/>
    {!!unread && <span aria-hidden="true">{unread > 99 ? '99+' : unread}</span>}
  </Link>
}
