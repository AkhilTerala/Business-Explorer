import { useAdminCopy } from '../admin/copy'
import { useReportCopy } from '../admin/reportCopy'
import { useAccessCopy } from '../admin/accessCopy'
import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { useApplications } from '../applications/copy'
import { Flag, LayoutDashboard, Bell, ClipboardList, Bookmark, ArrowLeft, ArrowRight, CheckCircle2, FlaskConical, LockKeyhole, LogOut, UserRound, Store, FileCheck2 } from 'lucide-react'
import { useRead, type Language, type Locality, type Page } from '../../api/client'
import { AccountError, accountRequest, type Profile, type Session, type User, type Versioned } from '../../api/identity'
import { useLabels } from '../../locales/labels'
import { useSession } from './SessionContext'
import { useReturnLink } from './SignIn'
import { useListingCopy } from '../opportunities/copy'
import { useBusinessCopy } from '../businesses/copy'
import { useCopy } from './copy'

export function ProfilePage() {
  const { session, refresh, failed } = useSession()
  const { c } = useCopy()
  const { t } = useLabels()
  const from = useReturnLink()
  if (failed) return <div role="alert" className="state">{c.error} <button onClick={refresh}>{t.retry}</button></div>
  if (!session) return <div className="state" role="status">{t.loading}</div>
  if (!session.user) return <Navigate to="/sign-in" state={{ from }} replace/>
  return <AccountPanel key={session.user.id} session={session} user={session.user}/>
}

function AccountPanel({ session, user }: { session: Session; user: User }) {
  const { t } = useLabels()
  const { c, message } = useCopy()
  const b = useBusinessCopy()
  const applications = useApplications()
  const listings = useListingCopy()
  const admin = useAdminCopy()
  const access = useAccessCopy()
  const reports = useReportCopy()
  const { refresh, signedOut } = useSession()
  const from = useReturnLink()
  const [profile, setProfile] = useState<Versioned<Profile>>()
  const [failed, setFailed] = useState(false)
  const [signOutError, setSignOutError] = useState('')
  const [leaving, setLeaving] = useState(false)
  const [reload, setReload] = useState(0)
  const localities = useRead<Page<Locality>>('/localities')
  useEffect(() => {
    let active = true
    setProfile(undefined)
    setFailed(false)
    accountRequest<Profile>('me').then(result => {
      if (!active) return
      if (result.value.id !== user.id) refresh()
      else setProfile(result)
    }).catch(error => {
      if (!active) return
      if (error instanceof AccountError && error.status === 401) refresh()
      else setFailed(true)
    })
    return () => { active = false }
  }, [user.id, reload, refresh])

  async function signOut() {
    setLeaving(true)
    try {
      await accountRequest('session', 'DELETE', session)
      signedOut()
    } catch (error) {
      if (error instanceof AccountError && [401,403].includes(error.status)) refresh()
      else setSignOutError(c.signoutFailed + ' ' + message(error))
      setLeaving(false)
    }
  }

  return <div className="wrap account">
    <Link className="back" to={from}><ArrowLeft size={18}/>{t.back}</Link>
    <div className="profileGrid">
      <aside className="panel">
        <span className="logo authMark"><UserRound/></span>
        <h2>{user.displayName || c.profile}</h2>
        <div className="roles">{user.roles.map(role => <span className="badge JOB" key={role}>{c[role]}</span>)}</div>
        <Link className="outline" to="/saved"><Bookmark size={17}/>{t.saved}</Link>
        <Link className="outline" to="/applications"><ClipboardList size={17}/>{applications.mine}</Link>
        <Link className="outline" to="/updates"><Bell size={17}/>{applications.updates}</Link>
        <Link className="outline" to="/reports"><Flag size={17}/>{reports.mine}</Link>
        <Link className="outline" to="/owner"><Store size={17}/>{b.mine}</Link>
        {user.roles.includes('ADMIN') && <Link className="outline" to="/review/dashboard"><LayoutDashboard size={17}/>{admin.title}</Link>}
        {user.roles.includes('ADMIN') && <Link className="outline" to="/review"><FileCheck2 size={17}/>{b.queue}</Link>}
        {user.roles.includes('ADMIN') && <Link className="outline" to="/review/listings"><FileCheck2 size={17}/>{listings.queue}</Link>}
        <small className="accountRef">{access.id} · {user.id}</small>
        <p className="privacy"><LockKeyhole size={17}/>{c.personal}</p>
        {session.deliveryMode === 'LOCAL' && <div className="demo"><b><FlaskConical size={16}/>{c.local}</b>{c.demo}</div>}
        <button className="outline" onClick={signOut} disabled={leaving}><LogOut size={17}/>{c.signOut}</button>
        {signOutError && <p role="alert">{signOutError}</p>}
      </aside>
      <section className="panel">
        {failed || localities.error ? <div role="alert">{c.error}
          <button className="outline" onClick={() => { localities.retry(); setReload(n => n + 1) }}>{t.retry}</button>
        </div> : profile && localities.data ?
          <ProfileForm initial={profile} places={localities.data.items} session={session} user={user}
            reload={() => setReload(n => n + 1)}/>
          : <p role="status">{t.loading}</p>}
      </section>
    </div>
  </div>
}

function ProfileForm({ initial, places, session, user, reload }: {
  initial: Versioned<Profile>; places: Locality[]; session: Session; user: User; reload: () => void
}) {
  const { lang, area, t } = useLabels()
  const { c, message } = useCopy()
  const { accept, refresh } = useSession()
  const [record, setRecord] = useState(initial)
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)
  const [stale, setStale] = useState(false)
  const [error, setError] = useState('')
  type Field = 'displayName' | 'skills' | 'interests' | 'budget'
  const [invalid, setInvalid] = useState<Field>()
  const p = record.value

  function fieldProps(name: Field, hint?: string) {
    return {
      name,
      'aria-invalid': invalid === name || undefined,
      'aria-describedby': invalid === name ? 'profile-error' : hint,
    }
  }

  async function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (saving) return
    const fields = e.currentTarget.elements
    function rejectField(name: Field) {
      setInvalid(name)
      const input = fields.namedItem(name)
      if (input instanceof HTMLInputElement) input.focus()
    }
    const form = new FormData(e.currentTarget)
    const text = (key: string) => String(form.get(key) ?? '').trim()
    const tags = (key: string) => text(key).split(',').map(s => s.trim()).filter(Boolean)
    const displayName = text('displayName')
    const language = text('language') as Language
    const skills = tags('skills'), interests = tags('interests')
    if (!displayName) return rejectField('displayName')
    const tooMany = (list: string[]) => list.length > 20 || list.some(word => word.length > 50)
    if (tooMany(skills)) return rejectField('skills')
    if (tooMany(interests)) return rejectField('interests')
    const amount = fields.namedItem('budget')
    if (amount instanceof HTMLInputElement && !amount.validity.valid) return rejectField('budget')
    const budget = text('budget')
    const patch = {
      displayName, language, skills, interests, localityId: text('localityId') || null, experience: text('experience'),
      investmentBudgetPaise: budget === '' ? null : Math.round(Number(budget) * 100),
    }
    setError('')
    setSaving(true)
    try {
      const result = await accountRequest<Profile>('me', 'PATCH', session, patch, record.etag)
      setRecord(result)
      setSaved(true)
      accept({ ...session, user: { ...user, displayName, language } })
    } catch (err) {
      if (err instanceof AccountError && [401, 403].includes(err.status)) refresh()
      else {
        setStale(err instanceof AccountError && err.status === 412)
        setError(message(err))
      }
    } finally { setSaving(false) }
  }

  function issue(field: Field) {
    if (invalid !== field) return null
    const description = field === 'displayName' ? c.missing : field === 'budget' ? c.invalidBudget : c.tooMany
    return <p id="profile-error" role="alert">{description}</p>
  }

  return <form className="profileForm" noValidate onSubmit={save} onChange={() => {
    setSaved(false)
    setInvalid(undefined)
    if (!stale) setError('')
  }}>
    <h1>{user.displayName ? c.profile : c.finish}</h1>
    <fieldset disabled={saving} key={record.etag}>
      <legend>{c.about}</legend>
      <label className="field">{c.name}
        <input {...fieldProps('displayName')} autoComplete="off" defaultValue={p.displayName ?? ''} required maxLength={80}/>
      </label>
      {issue('displayName')}
      <div className="pair">
        <label className="field">{c.language}
          <select name="language" defaultValue={p.displayName ? p.language : lang}>
            <option value="en" lang="en">English</option><option value="te" lang="te">తెలుగు</option>
          </select>
        </label>
        <label className="field">{c.locality}
          <select name="localityId" defaultValue={p.localityId ?? ''}>
            <option value="">{c.any}</option>
            {places.map(l => <option value={l.id} key={l.id}>{area(l)}</option>)}
          </select>
        </label>
      </div>
      <h2>{c.prefs}</h2>
      <div className="pair">
        <label className="field">{c.skills}
          <input {...fieldProps('skills', 'tag-help')} placeholder={c.skillsHint} defaultValue={p.skills.join(', ')}/>
        </label>
        <label className="field">{c.interests}
          <input {...fieldProps('interests', 'tag-help')} placeholder={c.interestsHint} defaultValue={p.interests.join(', ')}/>
        </label>
      </div>
      {issue('skills')}
      {issue('interests')}
      <small id="tag-help">{c.tags}</small>
      <label className="field">{c.experience}
        <textarea name="experience" maxLength={500} rows={3} placeholder={c.expHint} defaultValue={p.experience ?? ''}/>
      </label>
      <label className="field">{c.budget}
        <input type="number" {...fieldProps('budget', 'budget-help')} min="0" step="0.01" max="90071992547409" inputMode="decimal"
          placeholder={c.optional}
          defaultValue={p.investmentBudgetPaise === null ? '' : p.investmentBudgetPaise / 100}/>
      </label>
      {issue('budget')}
      <small id="budget-help">{c.budgetHint}</small>
    </fieldset>
    {error && <p role="alert">{error}</p>}
    {saved && <p role="status"><CheckCircle2 size={18}/>{c.saved}</p>}
    <div className="row">
      {stale ? <button type="button" className="outline" onClick={reload}>{c.reload}</button>
        : <button disabled={saving} className="primary">{saving ? t.loading : c.save}</button>}
      <Link to={p.localityId ? '/?localityId=' + p.localityId : '/'}>{c.explore}<ArrowRight size={17}/></Link>
    </div>
  </form>
}
