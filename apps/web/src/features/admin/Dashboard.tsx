import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, RefreshCw, ShieldCheck, History, Users } from 'lucide-react'
import { useLabels } from '../../locales/labels'
import { Resource, useWorkspace } from '../businesses/Workspace'
import { useBusinessCopy } from '../businesses/copy'
import { useListingCopy } from '../opportunities/copy'
import { useAdminCopy } from './copy'
import { useReportCopy } from './reportCopy'
import { useAccessCopy } from './accessCopy'
import './admin.css'

type Snapshot = {
  overview: { verifications: number; reviews: number; verified: number; seekers: number; openReports: number; oldestHours: number | null }
  activity: {
    reports: number; substantiated: number; live: number; businesses: number; applications: number; unanswered: number; medianMinutes: number | null
    jobs: number; partnerships: number; franchises: number; matchedIn30Days: number | null
  }
}

function currentMonth() {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit' }).format()
}

function Stat({ label, value }: { label: string; value: number | string }) {
  return <div><dt>{label}</dt><dd>{value}</dd></div>
}

export function Dashboard() {
  const { places, session } = useWorkspace()
  const { t, lang, area } = useLabels()
  const c = useAdminCopy()
  const b = useBusinessCopy()
  const r = useReportCopy()
  const access = useAccessCopy()
  const listings = useListingCopy()
  const [month, setMonth] = useState(currentMonth)
  const [locality, setLocality] = useState('')
  const [kind, setKind] = useState('')
  const [year, number] = month.split('-').map(Number)
  const query = new URLSearchParams({ from: month + '-01', to: new Date(Date.UTC(year, number, 1)).toISOString().slice(0,10) })
  if (locality) query.set('localityId', locality)
  if (kind) query.set('type', kind)
  const percent = (n: number, total: number) => new Intl.NumberFormat(lang + '-IN',
    { style: 'percent', maximumFractionDigits: 1 }).format(n / total)
  return <div className="operations">
    <div className="opsHeading">
      <h1>{c.title}</h1>
      {session.deliveryMode === 'LOCAL' && <small><ShieldCheck size={16}/>{c.sample}</small>}
    </div>
    <nav className="staffLinks" aria-label={c.title}>
      <Link className="outline" to="/review/accounts"><Users size={18}/>{access.directory}</Link>
      <Link className="outline" to="/review/audit"><History size={18}/>{access.audit}</Link>
    </nav>
    <div className="opsFilters">
      <label className="field">{c.month}<input type="month" min="2000-01" max={currentMonth()} value={month}
        onChange={e => { if (e.target.value && e.target.validity.valid && /^\d{4}-(0[1-9]|1[0-2])$/.test(e.target.value)) setMonth(e.target.value) }}/></label>
      <label className="field">{t.location}<select value={locality} onChange={e => setLocality(e.target.value)}>
        <option value="">{t.allAreas}</option>
        {places.map(p => <option key={p.id} value={p.id}>{area(p)}</option>)}
      </select></label>
      <label className="field">{t.types}<select value={kind} onChange={e => setKind(e.target.value)}>
        <option value="">{t.all}</option>
        {(['JOB','PARTNERSHIP','FRANCHISE'] as const).map(k => <option key={k} value={k}>{t[k]}</option>)}
      </select></label>
    </div>
    <Resource<Snapshot> key={query.toString()} path={'admin/metrics?' + query}>{({ value }, reload) => {
      const { overview: o, activity: a } = value
      const total = a.jobs + a.partnerships + a.franchises
      return <>
        <div className="opsGrid">
          <section className="outcomes">
            <h2>{c.confirmed}</h2><strong>{total}</strong>
            <div className="outcomeBar" aria-hidden="true">
              {[a.jobs,a.partnerships,a.franchises].map((count,i) => <i key={i} style={{ flex: count }}/>)}
            </div>
            <dl aria-label={c.breakdown}>
              <Stat label={t.JOB} value={a.jobs}/><Stat label={t.PARTNERSHIP} value={a.partnerships}/>
              <Stat label={t.FRANCHISE} value={a.franchises}/>
            </dl>
            <p>{c.hint}</p>
          </section>
          <section className="panel">
            <h2>{c.scope}</h2>
            <dl className="opsStats">
              <Stat label={c.applications} value={a.applications}/>
              <Stat label={c.unanswered} value={a.applications ? percent(a.unanswered,a.applications) : '—'}/>
              <Stat label={c.response} value={a.medianMinutes === null ? '—' : a.medianMinutes.toFixed(1) + ' ' + c.minutes}/>
              <Stat label={c.matched} value={!a.applications ? '—' : a.matchedIn30Days === null ? c.waiting : percent(a.matchedIn30Days,a.applications)}/>
            </dl>
            <small>{a.applications ? c.note : c.empty}</small>
          </section>
        </div>
        <section className="panel">
          <h2>{c.now}</h2>
          <dl className="opsStats supply">
            <Stat label={c.live} value={a.live}/><Stat label={c.active} value={a.businesses}/>
            <Stat label={c.verified} value={o.verified}/><Stat label={c.seekers} value={o.seekers}/>
          </dl>
          <small>{c.totals}</small>
        </section>
        <section className="panel">
          <h2>{c.pending}</h2><small>{c.global}</small>
          <Link className="opsLink" to="/review/reports">{r.queue}<b>{o.openReports}</b><ArrowUpRight size={20}/></Link>
          {o.oldestHours !== null && <small>{r.age} · {o.oldestHours}</small>}
          <Link className="opsLink" to="/review">{b.queue}<b>{o.verifications}</b><ArrowUpRight size={20}/></Link>
          <Link className="opsLink" to="/review/listings">{listings.queue}<b>{o.reviews}</b><ArrowUpRight size={20}/></Link>
        </section>
        <section className="panel">
          <h2>{r.trust}</h2>
          <dl className="opsStats trust">
            <Stat label={r.filed} value={a.reports}/><Stat label={r.upheld} value={a.substantiated}/>
            <Stat label={r.rate} value={a.live ? (100 * a.reports / a.live).toFixed(1) : '—'}/>
          </dl>
        </section>
        <button className="outline" onClick={reload}><RefreshCw size={16}/>{c.refresh}</button>
      </>
    }}</Resource>
  </div>
}
