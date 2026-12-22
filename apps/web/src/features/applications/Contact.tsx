import type { ReceiptActions } from './Tracking'
import { useCallback, useEffect, useState } from 'react'
import { LockKeyhole, Phone } from 'lucide-react'
import type { Consent, Detail } from '../../api/applications'
import { accountRequest, AccountError, type Versioned } from '../../api/identity'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { Resource } from '../businesses/Workspace'

const en = {
  title: 'Phone sharing', on: 'Sharing is on for this application.', off: 'Phone sharing is off.',
  blocked: 'Contact access is blocked. You can still revoke an existing permission.',
  review: 'Review phone sharing', revoke: 'Stop sharing', allow: 'Share my phone number', cancel: 'Cancel',
  recipient: 'Business', phone: 'Your number',
  purpose: 'Only this business can request your number through EB to discuss this application. Sharing is optional.',
  warning: 'Stopping sharing blocks future requests. It cannot erase a number someone already copied.',
  agree: 'I agree to share my number for this application.', reveal: 'Show phone number', hide: 'Hide number',
  failed: 'Couldn’t verify sharing. Reload the latest permission before trying again.', refresh: 'Reload permission',
  denied: 'This number is no longer available. Refresh to check the current permission.',
  private: 'For this application only. This view closes automatically after 30 seconds.',
}
const te: typeof en = {
  title: 'ఫోన్ నంబర్ పంచుకోవడం', on: 'ఈ దరఖాస్తు కోసం నంబర్ పంచుకుంటున్నారు.', off: 'ఫోన్ నంబర్ పంచుకోవడం ఆఫ్‌లో ఉంది.',
  blocked: 'ప్రస్తుతం నంబర్ చూడలేరు. ముందుగా ఇచ్చిన అనుమతిని రద్దు చేయవచ్చు.',
  review: 'ఫోన్ అనుమతిని పరిశీలించండి', revoke: 'పంచుకోవడం ఆపండి', allow: 'నా ఫోన్ నంబర్ పంచుకోండి', cancel: 'రద్దు చేయండి',
  recipient: 'వ్యాపారం', phone: 'మీ ఫోన్ నంబర్',
  purpose: 'ఈ దరఖాస్తు గురించి మాట్లాడటానికి ఈ వ్యాపారం మాత్రమే ఈబీ ద్వారా మీ నంబర్ అడగవచ్చు. పంచుకోవడం మీ ఇష్టం.',
  warning: 'అనుమతి రద్దు చేస్తే ఇకపై నంబర్ చూడలేరు. ఇప్పటికే కాపీ చేసిన నంబర్‌ను తొలగించలేరు.',
  agree: 'ఈ దరఖాస్తు కోసం నా నంబర్ పంచుకోవడానికి అంగీకరిస్తున్నాను.', reveal: 'ఫోన్ నంబర్ చూపండి', hide: 'నంబర్ దాచండి',
  failed: 'అనుమతి నిర్ధారించలేకపోయాం. మళ్లీ ప్రయత్నించే ముందు తాజా స్థితి చూడండి.', refresh: 'అనుమతిని మళ్లీ చూడండి',
  denied: 'నంబర్ అందుబాటులో లేదు. తాజా అనుమతి చూడండి.',
  private: 'ఈ దరఖాస్తు కోసం మాత్రమే. 30 సెకన్ల తర్వాత నంబర్ కనిపించదు.',
}
function useContact() { return useLabels().lang === 'te' ? te : en }

export function Contact({ detail, reload, recover }: ReceiptActions & { detail: Detail }) {
  const c = useContact()
  const [open, setOpen] = useState(false)
  const path = 'applications/' + detail.application.id
  const eligible = detail.verified && !['REJECTED','WITHDRAWN'].includes(detail.application.status)
  const consent = path + '/contact-consent'
  const dismiss = useCallback(() => setOpen(false), [])
  useEffect(() => {
    function close() { setOpen(false) }
    function hidden() { if (document.hidden) close() }
    document.addEventListener('visibilitychange', hidden)
    window.addEventListener('pagehide', close)
    return () => {
      document.removeEventListener('visibilitychange', hidden)
      window.removeEventListener('pagehide', close)
    }
  }, [])
  return <section className="contact">
    <h2><LockKeyhole size={18}/>{c.title}</h2>
    <p>{detail.contactAvailable ? c.on : detail.contactGranted && detail.applicant ? c.blocked : c.off}</p>
    {detail.applicant ? (eligible || detail.contactGranted) && (
      open ? <Resource<Consent> path={consent}>{data =>
        <Permission data={data} path={consent} reload={reload} recover={recover} close={dismiss}/>}
      </Resource> : <button className="outline" onClick={() => setOpen(true)}>{c.review}</button>
    ) : detail.contactAvailable &&
      (open ? <Disclosure path={path + '/contact'} close={dismiss} reload={reload}/> :
        <button className="outline" onClick={() => setOpen(true)}><Phone size={16}/>{c.reveal}</button>)}
  </section>
}

function Permission({ data, path, reload, recover, close }: ReceiptActions & {
  data: Versioned<Consent>; path: string; close: () => void
}) {
  const c = useContact()
  const { t } = useLabels()
  const { session } = useSession()
  const [agreed, agree] = useState(false)
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const { phone, businessName, noticeVersion, granted, eligible } = data.value
  const supported = noticeVersion === 'phone-introduction-v1'

  async function change() {
    if (!session || busy || (!granted && (!supported || !agreed || !eligible))) return
    setBusy(true)
    try {
      if (granted) await accountRequest(path,'DELETE',session,undefined,data.etag)
      else await accountRequest(path,'PUT',session,{ granted: true, noticeVersion },data.etag)
      reload()
    } catch (err) {
      if (!recover(err)) {
        setFailed(true)
        setBusy(false)
      }
    }
  }
  if (failed || (!supported && !granted)) return <div role="alert">{c.failed}
    <button className="outline" onClick={reload}>{c.refresh}</button></div>
  if (!eligible && !granted) return <p>{c.off} <button onClick={reload}>{c.refresh}</button></p>
  return <div className="confirmAction">
    <b>{c.recipient} · {businessName}</b>
    {!granted && <><p>{c.phone} <b dir="ltr">{phone}</b></p><p>{c.purpose}</p></>}
    <p>{c.warning}</p>
    {!granted && <label className="agree">
      <input type="checkbox" checked={agreed} onChange={e => agree(e.target.checked)}/>{c.agree}</label>}
    <div className="row">
      <button className="primary" disabled={busy || (!granted && (!agreed || !phone))} onClick={change}>
        {busy ? t.loading : granted ? c.revoke : c.allow}</button>
      <button disabled={busy} onClick={close}>{c.cancel}</button>
    </div>
  </div>
}

function Disclosure({ path, reload, close }: { path: string; reload: () => void; close: () => void }) {
  const c = useContact()
  const { t } = useLabels()
  const [phone, setPhone] = useState('')
  const [failure, setFailure] = useState<unknown>()
  useEffect(() => {
    let active = true
    const timeout = window.setTimeout(close, 30000)
    accountRequest<{ phone: string }>(path).then(({ value }) => {
      if (active && !document.hidden) setPhone(value.phone)
    }).catch(err => { if (active) setFailure(err) })
    return () => { active = false; clearTimeout(timeout) }
  }, [path, close])
  if (failure) return <div role="alert">{failure instanceof AccountError ? c.denied : t.failed}
    <button onClick={reload}>{c.refresh}</button></div>
  return <div>{phone ? <><strong dir="ltr">{phone}</strong><p>{c.private}</p></> : <p role="status">{t.loading}</p>}
    <button className="outline" onClick={close}>{c.hide}</button></div>
}
