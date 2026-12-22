import type { ReceiptActions } from './Tracking'
import { useState } from 'react'
import { CheckCircle2 } from 'lucide-react'
import type { Application, OutcomeState } from '../../api/applications'
import { accountRequest } from '../../api/identity'
import { useLabels } from '../../locales/labels'
import { useSession } from '../identity/SessionContext'
import { Failure } from '../businesses/Workspace'

const en = {
  heading: 'Outcome confirmation', confirm: 'Confirm outcome', pending: 'Awaiting confirmation from the other party.',
  confirmed: 'Both parties confirmed', help: 'Confirm only once the work or arrangement has started. Leave this blank if you are unsure.',
  JOB: 'I confirm that work started.', PARTNERSHIP: 'I confirm that the partnership began.',
  FRANCHISE: 'I confirm that the franchise arrangement began.', sample: 'Demo only. Use fictional outcomes.',
}
const te: typeof en = {
  heading: 'ఫలిత నిర్ధారణ', confirm: 'ఫలితాన్ని నిర్ధారించండి', pending: 'అవతలి పక్షం నిర్ధారణ కోసం వేచి ఉన్నాం.',
  confirmed: 'ఇరుపక్షాలూ నిర్ధారించాయి', help: 'పని లేదా ఒప్పందం అమలులోకి వచ్చాకే నిర్ధారించండి. సందేహం ఉంటే ఖాళీగా ఉంచండి.',
  JOB: 'పని మొదలైందని నిర్ధారిస్తున్నాను.', PARTNERSHIP: 'భాగస్వామ్యం మొదలైందని నిర్ధారిస్తున్నాను.',
  FRANCHISE: 'ఫ్రాంచైజీ ఒప్పందం అమలులోకి వచ్చిందని నిర్ధారిస్తున్నాను.', sample: 'డెమో కోసం కల్పిత ఫలితాలనే వాడండి.',
}

export function Outcome({ item, outcome, reload, recover }: ReceiptActions & {
  item: Application; outcome: OutcomeState
}) {
  const { lang, t, date } = useLabels()
  const c = lang === 'te' ? te : en
  const { session } = useSession()
  const [confirmed, set] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()

  async function submit() {
    if (!session || busy || !confirmed) return
    setBusy(true)
    try {
      await accountRequest('applications/' + item.id + '/outcome-confirmations/me', 'PUT', session, { confirmed: true })
      reload()
    } catch (err) {
      if (!recover(err)) {
        setError(err)
        setBusy(false)
      }
    }
  }

  return <section className="contact">
    <h2><CheckCircle2 size={18}/>{c.heading}</h2>
    {outcome.bothConfirmed && outcome.confirmedAt ?
      <p className="note" role="status">{c.confirmed} · {date(outcome.confirmedAt)}</p>
      : outcome.ownConfirmed ? <p role="status">{c.pending}</p>
      : error ? <Failure error={error} reload={reload}/> :
        <>
          <p>{c.help}</p>
          {session?.deliveryMode === 'LOCAL' && <p className="demo">{c.sample}</p>}
          <label className="agree"><input type="checkbox" checked={confirmed} disabled={busy}
            onChange={e => set(e.target.checked)}/>{c[item.type]}</label>
          <button className="primary apply" disabled={!confirmed || busy} onClick={submit}>
            {busy ? t.loading : c.confirm}</button>
        </>}
  </section>
}
