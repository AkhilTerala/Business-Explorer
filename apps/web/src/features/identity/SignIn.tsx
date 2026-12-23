import { useEffect, useRef, useState, type FormEvent } from 'react'
import { ArrowLeft, ArrowRight, FlaskConical, Inbox, Smartphone } from 'lucide-react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { AccountError, accountRequest, type Challenge, type Session } from '../../api/identity'
import { useSession } from './SessionContext'
import { useCopy } from './copy'
import { useLabels } from '../../locales/labels'

export function useReturnLink() {
  const from: unknown = useLocation().state?.from
  return typeof from === 'string' && /^\/(?:\?|$|(?:opportunities|businesses)\/)/.test(from) ? from : '/'
}

export function SignIn() {
  const { session, refresh, failed } = useSession()
  const { t } = useLabels()
  const { c } = useCopy()
  const from = useReturnLink()
  const destination: unknown = useLocation().state?.from
  const intent = useLocation().state?.intent
  const resume = (intent === 'report' && from !== '/') || (intent === 'save' || intent === 'apply') && from.startsWith('/opportunities/')
  const personal = /^\/(saved|reports|updates|applications(?:\/[a-f0-9-]{36})?|owner\/listings\/[a-f0-9-]{36}\/applicants)(?:\?status=[A-Z]+)?$/
  const workspace = /^\/(owner|review)(?:\/(new|[a-f0-9-]{36}(?:\/new)?|listings(?:\/[a-f0-9-]{36})?))?$/
  const administration = /^\/review\/(dashboard|audit|(?:reports|accounts)(?:\/[a-f0-9-]{36})?)$/
  const afterLogin = resume ? from : typeof destination === 'string' &&
    (personal.test(destination) || workspace.test(destination) || administration.test(destination))
    ? destination : '/profile'
  return <div className="wrap account">
    <Link className="back" to={from}><ArrowLeft size={18}/>{t.back}</Link>
    <div className="loginGrid">
      <div className="cityArt" aria-hidden="true"/>
      <section className="panel login">
        {failed ? <div role="alert">{c.error} <button className="outline" onClick={refresh}>{t.retry}</button></div>
          : !session ? <p role="status">{t.loading}</p>
          : session.user ? <Navigate replace to={afterLogin} state={{ from, intent }}/>
          : session.deliveryMode === 'UNAVAILABLE' ? <p role="status">{c.disabled}</p>
          : <LoginForm session={session} key={session.csrfToken}/>}
      </section>
    </div>
  </div>
}

function LoginForm({ session }: { session: Session }) {
  const { c, message } = useCopy()
  const { t } = useLabels()
  const { accept, refresh } = useSession()
  const local = session.deliveryMode === 'LOCAL'
  const [number, setNumber] = useState('')
  const [challenge, setChallenge] = useState<Challenge>()
  const [code, setCode] = useState('')
  const [demo, setDemo] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<{ field: 'invalid' | 'wrong' } | { reason: unknown }>()
  const fieldError = error && 'field' in error
  const input = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (error && 'field' in error) input.current?.focus()
  }, [error])
  useEffect(() => {
    if (demo) input.current?.focus()
  }, [demo])
  const [restart, setRestart] = useState(false)
  const phone = local ? '+120255501' + number : number

  async function perform(action: 'send' | 'inbox' | 'verify') {
    if (busy) return
    setBusy(true)
    setError(undefined)
    try {
      if (action === 'send') {
        const receipt = await accountRequest<Challenge>('auth/otp/challenges', 'POST', session, { phone })
        setChallenge(receipt.value)
        setDemo('')
        setCode('')
      } else if (challenge && action === 'inbox') {
        const result = await accountRequest<{ code: string }>('local/inbox', 'POST', session, { challengeId: challenge.challengeId })
        setDemo(result.value.code)
      } else if (challenge) {
        const result = await accountRequest<Session>('auth/otp/verify', 'POST', session, { challengeId: challenge.challengeId, code })
        accept(result.value)
      }
    } catch (err) {
      setError(err instanceof AccountError && err.code === 'INVALID_CODE' ? { field: 'wrong' } : { reason: err })
      setRestart(err instanceof AccountError && [401, 403].includes(err.status))
    } finally { setBusy(false) }
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    if (challenge ? !/^\d{6}$/.test(code) : local ? !/^\d{2}$/.test(number) : !/^\+[1-9]\d{7,14}$/.test(number)) {
      setError({ field: 'invalid' })
      return
    }
    void perform(challenge ? 'verify' : 'send')
  }

  const fieldProps = {
    ref: input,
    'aria-invalid': fieldError || undefined,
    'aria-describedby': fieldError ? 'signin-error' : undefined,
  }
  return <form noValidate onSubmit={submit} aria-busy={busy} onChange={() => {
    if (fieldError) setError(undefined)
  }}>
    <span className="logo authMark"><Smartphone/></span>
    <h1>{challenge ? c.check : c.welcome}</h1>
    <p>{challenge ? c.sent + ' ' + phone + '. ' + c.expires : c.intro}</p>
    {!challenge ? <>
      {local && <div className="demo"><b><FlaskConical size={17}/>{c.local}</b>{c.demo}</div>}
      <label className="field">{local ? c.suffix : c.phone}
        <span className="phoneInput">
          {local && <span aria-hidden="true">+1 202 555 01</span>}
          <input {...fieldProps} type="tel" inputMode={local ? 'numeric' : 'tel'} autoComplete={local ? 'off' : 'tel'}
            placeholder={local ? '00' : '+91…'}
            value={number} maxLength={local ? 2 : 16} required
            onChange={e => setNumber(e.target.value.trim())}/>
        </span>
      </label>
    </> : <>
      {local && <div className="demo">
        {demo ? <><b><Inbox size={17}/>{c.inbox}<output>{demo}</output></b>{c.example}</>
          : <button className="textButton" type="button" disabled={busy} onClick={() => perform('inbox')}><Inbox size={17}/>{c.open}</button>}
      </div>}
      <label className="field">{c.code}
        <input {...fieldProps} className="code" key={challenge.challengeId} inputMode="numeric" autoComplete="one-time-code" autoFocus
          required maxLength={6} value={code} onChange={e => setCode(e.target.value.trim())}/>
      </label>
    </>}
    {error && <p role="alert" id="signin-error">{'field' in error ? c[error.field] : message(error.reason)}</p>}
    {restart ? <button type="button" className="primary" onClick={refresh}>{t.retry}</button>
      : <button className="primary" disabled={busy}>{busy ? t.loading : challenge ? c.verify : c.send}<ArrowRight size={18}/></button>}
    {challenge && <div className="row">
      <button className="textButton" type="button" disabled={busy} onClick={() => {
        setChallenge(undefined); setError(undefined); setRestart(false); setCode(''); setDemo('')
      }}>{c.edit}</button>
      <button className="textButton" type="button" disabled={busy} onClick={() => perform('send')}>{c.resend}</button>
    </div>}
  </form>
}
