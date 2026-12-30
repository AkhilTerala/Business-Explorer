import { NotificationProvider, NotificationBell } from '../features/applications/Notifications'
import { lazy, Suspense, useEffect, useRef, useState, type ComponentType } from 'react'
import { Link, Route, Routes, useLocation } from 'react-router-dom'
import { ChevronDown, Globe2, MapPin, UserRound } from 'lucide-react'
import type { Language } from '../api/client'
import { Locale, useLabels } from '../locales/labels'
import { Explore } from '../features/discovery/Explore'
import { SessionProvider, useSession } from '../features/identity/SessionContext'
import { useCopy } from '../features/identity/copy'
import '../features/identity/identity.css'

function LoadingPage() {
  const { t } = useLabels()
  return <div className="state" role="status">{t.loading}</div>
}

function ReloadPage() {
  const { t } = useLabels()
  return <div className="state" role="alert">
    <p>{t.failed}</p>
    <button className="outline" onClick={() => window.location.reload()}>{t.retry}</button>
  </div>
}

function deferred(load: () => Promise<ComponentType>) {
  return lazy(async () => {
    try {
      return { default: await load() }
    } catch {
      return { default: ReloadPage }
    }
  })
}

const Detail = deferred(async () => (await import('../features/discovery/Detail')).Detail)
const BusinessPage = deferred(async () => (await import('../features/discovery/Detail')).BusinessPage)
const AccountRoutes = deferred(async () => (await import('./AccountRoutes')).default)

function Header({ change }: { change: (language: Language) => void }) {
  const { lang, t } = useLabels()
  const { session } = useSession()
  const { c } = useCopy()
  const { pathname, search } = useLocation()
  const accountPage = ['/profile','/sign-in'].includes(pathname)
  return <header>
    <a className="skip" href="#main">{t.skip}</a>
    <div className="wrap bar">
      <Link to="/" className="brand" lang="en" aria-label="EB · Explore Business">
        <img src="/eb.svg" width="49" height="42" alt=""/>
        Explore Business
      </Link>
      <div className="city"><MapPin size={18}/>{t.city}</div>
      <label className="lang">
        <Globe2 size={18}/><span>{lang === 'en' ? 'English' : 'తెలుగు'}</span><ChevronDown size={15}/>
        <select aria-label={t.language} value={lang} onChange={e => change(e.target.value as Language)}>
          <option value="en" lang="en">English</option><option value="te" lang="te">తెలుగు</option>
        </select>
      </label>
      <NotificationBell/>
      {!accountPage && <Link className="accountButton" state={{ from: pathname + search }}
        to={session?.user ? '/profile' : '/sign-in'}>
        <UserRound size={17}/>{session?.user ? c.profile : c.signIn}
      </Link>}
    </div>
  </header>
}

export default function App() {
  const [lang, change] = useState<Language>(() => localStorage.getItem('eb.lang') === 'te' ? 'te' : 'en')
  const { pathname } = useLocation()
  const previousPath = useRef(pathname)
  const main = useRef<HTMLElement>(null)
  useEffect(() => { localStorage.setItem('eb.lang', lang); document.documentElement.lang = lang }, [lang])
  useEffect(() => {
    // Leave focus alone on the initial visit and when only search filters change.
    if (previousPath.current !== pathname) {
      previousPath.current = pathname
      main.current?.focus({ preventScroll: true })
      window.scrollTo(0, 0)
    }
  }, [pathname])
  return <Locale.Provider value={lang}>
    <SessionProvider change={change}>
      <NotificationProvider>
      <Header change={change}/>
      <main id="main" ref={main} tabIndex={-1}>
        <Suspense fallback={<LoadingPage/>}>
          <Routes>
            <Route path="/" element={<Explore/>}/>
            <Route path="/opportunities/:id" element={<Detail/>}/>
            <Route path="/businesses/:id" element={<BusinessPage/>}/>
            <Route path="*" element={<AccountRoutes/>}/>
          </Routes>
        </Suspense>
      </main>
      </NotificationProvider>
    </SessionProvider>
  </Locale.Provider>
}
