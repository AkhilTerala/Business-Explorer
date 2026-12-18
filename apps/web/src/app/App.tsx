import { useEffect, useState } from 'react'
import { Link, Route, Routes, useLocation } from 'react-router-dom'
import { ChevronDown, Globe2, MapPin } from 'lucide-react'
import type { Language } from '../api/client'
import { Locale, useLabels } from '../locales/labels'
import { Explore } from '../features/discovery/Explore'
import { Detail, BusinessPage } from '../features/discovery/Detail'

function Header({ change }: { change: (language: Language) => void }) {
  const { lang, t } = useLabels()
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
    </div>
  </header>
}

export default function App() {
  const [lang, change] = useState<Language>(() => localStorage.getItem('eb.lang') === 'te' ? 'te' : 'en')
  const { pathname } = useLocation()
  useEffect(() => { localStorage.setItem('eb.lang', lang); document.documentElement.lang = lang }, [lang])
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])
  return <Locale.Provider value={lang}>
    <Header change={change}/>
    <main>
      <Routes>
        <Route path="/" element={<Explore/>}/>
        <Route path="/opportunities/:id" element={<Detail/>}/>
        <Route path="/businesses/:id" element={<BusinessPage/>}/>
        <Route path="*" element={<Link className="wrap back" to="/">← Explore Business</Link>}/>
      </Routes>
    </main>
  </Locale.Provider>
}
