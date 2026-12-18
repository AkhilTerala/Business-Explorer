import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react'
import { accountRequest, type Session } from '../../api/identity'
import type { Language } from '../../api/client'

type SessionState = {
  session: Session | null
  failed: boolean
  refresh: () => void
  accept: (next: Session) => void
  signedOut: () => void
}
const Context = createContext<SessionState | null>(null)

export function useSession() {
  const state = useContext(Context)
  if (!state) throw new Error('SessionProvider is missing')
  return state
}

export function SessionProvider({ change, children }: { change: (lang: Language) => void; children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null)
  const [failed, setFailed] = useState(false)
  const channel = useRef<BroadcastChannel | null>(null)
  const sequence = useRef(0)
  const refresh = useCallback(async () => {
    const current = ++sequence.current
    setFailed(false)
    setSession(null)
    try {
      const { value } = await accountRequest<Session>('session')
      if (sequence.current !== current) return
      setSession(value)
      if (value.user?.displayName) change(value.user.language)
    } catch {
      if (sequence.current === current) setFailed(true)
    }
  }, [change])

  useEffect(() => {
    void refresh()
    if ('BroadcastChannel' in window) {
      channel.current = new BroadcastChannel('eb.session')
      channel.current.onmessage = refresh
    }
    function restored(event: PageTransitionEvent) { if (event.persisted) void refresh() }
    window.addEventListener('pageshow', restored)
    return () => { channel.current?.close(); window.removeEventListener('pageshow', restored) }
  }, [refresh])

  function accept(next: Session) {
    sequence.current++
    const changed = session?.user?.id !== next.user?.id
    setSession(next)
    if (next.user?.displayName) change(next.user.language)
    if (changed) channel.current?.postMessage('changed')
  }

  async function signedOut() {
    await refresh()
    channel.current?.postMessage('changed')
  }

  return <Context.Provider value={{ session, failed, refresh, accept, signedOut }}>{children}</Context.Provider>
}
