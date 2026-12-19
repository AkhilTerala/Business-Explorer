import { Accounts, AccountPage, AuditPage } from '../features/admin/Accounts'
import { ReportCase } from '../features/admin/ReportCase'
import { Reports } from '../features/admin/Reports'
import { Dashboard } from '../features/admin/Dashboard'
import { useEffect, useState } from 'react'
import { Link, Route, Routes, useLocation } from 'react-router-dom'
import { ChevronDown, Globe2, MapPin, UserRound } from 'lucide-react'
import type { Language } from '../api/client'
import { Locale, useLabels } from '../locales/labels'
import { Pipeline, Receipt, Updates } from '../features/applications/Tracking'
import { PersonalPages, Saved } from '../features/discovery/Saved'
import { Explore } from '../features/discovery/Explore'
import { Detail, BusinessPage } from '../features/discovery/Detail'
import { SessionProvider, useSession } from '../features/identity/SessionContext'
import { SignIn } from '../features/identity/SignIn'
import { ProfilePage } from '../features/identity/ProfilePage'
import { useCopy } from '../features/identity/copy'
import '../features/identity/identity.css'
import { Moderation, ModerationQueue } from '../features/opportunities/Moderation'
import { NewListing } from '../features/opportunities/Editor'
import { ManageListing } from '../features/opportunities/Listings'
import { Workspace } from '../features/businesses/Workspace'
import { Businesses, BusinessForm, OwnerDetail } from '../features/businesses/Owner'
import { ReviewQueue, ReviewPage } from '../features/businesses/Reviewer'

function Header({ change }: { change: (language: Language) => void }) {
  const { lang, t } = useLabels()
  const { session } = useSession()
  const { c } = useCopy()
  const { pathname, search } = useLocation()
  const accountPage = ['/profile','/sign-in'].includes(pathname)
  return <header>
    <div className="wrap bar">
      <Link to="/" className="brand" aria-label="EB · Explore Business">
        <img src="/eb.svg" width="49" height="42" alt=""/>
        Explore Business
      </Link>
      <div className="city"><MapPin size={18}/>{t.city}</div>
      <label className="lang">
        <Globe2 size={18}/><span>{lang === 'en' ? 'English' : 'తెలుగు'}</span><ChevronDown size={15}/>
        <select aria-label={t.language} value={lang} onChange={e => change(e.target.value as Language)}>
          <option value="en">English</option><option value="te">తెలుగు</option>
        </select>
      </label>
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
  useEffect(() => { localStorage.setItem('eb.lang', lang); document.documentElement.lang = lang }, [lang])
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])
  return <Locale.Provider value={lang}>
    <SessionProvider change={change}>
      <Header change={change}/>
      <main>
        <Routes>
          <Route path="/sign-in" element={<SignIn/>}/>
          <Route path="/profile" element={<ProfilePage/>}/>
          <Route element={<PersonalPages/>}>
            <Route path="/applications" element={<Pipeline/>}/>
            <Route path="/applications/:id" element={<Receipt/>}/>
            <Route path="/updates" element={<Updates/>}/>
            <Route path="/owner/listings/:id/applicants" element={<Pipeline/>}/>
            <Route path="/reports" element={<Reports/>}/>
            <Route path="/saved" element={<Saved/>}/>
          </Route>
          <Route element={<Workspace/>}>
            <Route path="/owner" element={<Businesses/>}/>
            <Route path="/owner/new" element={<BusinessForm/>}/>
            <Route path="/owner/:id/new" element={<NewListing/>}/>
            <Route path="/owner/listings/:id" element={<ManageListing/>}/>
            <Route path="/owner/:id" element={<OwnerDetail/>}/>
            <Route path="/review/listings" element={<ModerationQueue/>}/>
            <Route path="/review/listings/:id" element={<Moderation/>}/>
            <Route path="/review/reports" element={<Reports staff/>}/>
            <Route path="/review/reports/:id" element={<ReportCase/>}/>
            <Route path="/review/accounts" element={<Accounts/>}/>
            <Route path="/review/accounts/:id" element={<AccountPage/>}/>
            <Route path="/review/audit" element={<AuditPage/>}/>
            <Route path="/review/dashboard" element={<Dashboard/>}/>
            <Route path="/review" element={<ReviewQueue/>}/>
            <Route path="/review/:id" element={<ReviewPage/>}/>
          </Route>
          <Route path="/" element={<Explore/>}/>
          <Route path="/opportunities/:id" element={<Detail/>}/>
          <Route path="/businesses/:id" element={<BusinessPage/>}/>
          <Route path="*" element={<Link className="wrap back" to="/">← Explore Business</Link>}/>
        </Routes>
      </main>
    </SessionProvider>
  </Locale.Provider>
}
