import { useRef, useState, type FormEvent } from 'react'
import { SlidersHorizontal, X } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import { useLabels } from '../../locales/labels'

export function baseParams(params: URLSearchParams) {
  const next = new URLSearchParams()
  for (const key of ['q', 'localityId', 'sort']) {
    for (const value of params.getAll(key)) if (value) next.append(key, value)
  }
  return next
}

export function Filters() {
  const [params, setParams] = useSearchParams()
  const [type, setType] = useState(params.get('type') ?? '')
  const [error, setError] = useState('')
  const dialog = useRef<HTMLDialogElement>(null)
  const { t } = useLabels()
  const job = type === 'JOB'
  const suffix = job ? 'PayPaise' : 'InvestmentPaise'
  const count = [...params.keys()].filter(k => !['q','localityId','type','sort'].includes(k)).length
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    const low = form.get('min'), high = form.get('max')
    if (low && high && Number(low) > Number(high)) return setError(t.lower)
    if (job && (low || high) && !form.get('payPeriod')) return setError(t.choosePeriod)
    const next = baseParams(params)
    for (const key of ['type', 'employmentType', 'payPeriod', 'contentLanguage']) {
      const value = form.get(key)
      if (value) next.set(key, String(value))
    }
    if (low) next.set('min' + suffix, String(Math.round(Number(low) * 100)))
    if (high) next.set('max' + suffix, String(Math.round(Number(high) * 100)))
    dialog.current?.close()
    setParams(next)
  }
  return <>
    <button className="outline" onClick={() => dialog.current?.showModal()}><SlidersHorizontal size={17}/>{t.filters}{count ? ' (' + count + ')' : ''}</button>
    <dialog ref={dialog} aria-labelledby="filters-heading" onClose={() => {
      setError(''); setType(params.get('type') ?? ''); dialog.current?.querySelector('form')?.reset()
    }}>
      <form onSubmit={submit} onChange={() => setError('')}>
        <div className="row"><h2 id="filters-heading">{t.filters}</h2>
          <button className="icon" type="button" aria-label={t.close} onClick={() => dialog.current?.close()}><X/></button>
        </div>
        <label>{t.types}
          <select name="type" value={type} onChange={e => setType(e.target.value)}>
            <option value="">{t.all}</option>
            {(['JOB','PARTNERSHIP','FRANCHISE'] as const).map(k => <option key={k} value={k}>{t[k]}</option>)}
          </select>
        </label>
        <label>{t.original}
          <select name="contentLanguage" defaultValue={params.get('contentLanguage') ?? ''}>
            <option value="">{t.any}</option><option value="en">English</option><option value="te">తెలుగు</option>
          </select>
        </label>
        {job && <>
          <label>{t.employment}<select name="employmentType" defaultValue={params.get('employmentType') ?? ''}>
            <option value="">{t.any}</option>
            {(['FULL_TIME','PART_TIME','DAILY_WAGE'] as const).map(k => <option key={k} value={k}>{t[k]}</option>)}
          </select></label>
          <label>{t.period}<select name="payPeriod" defaultValue={params.get('payPeriod') ?? ''}>
            <option value="">{t.any}</option>
            {(['MONTH','WEEK','DAY','HOUR'] as const).map(k => <option key={k} value={k}>{t[k]}</option>)}
          </select></label>
        </>}
        {type && <fieldset key={type}>
          <legend>{job ? t.pay : type === 'PARTNERSHIP' ? t.capital : t.investment}</legend>
          <div className="row">{(['min','max'] as const).map(k => {
            const original = type === params.get('type') && params.get(k + suffix)
            return <label key={k}>{t[k]}
              <input type="number" name={k} min={0} max={90071992547409} step="0.01" inputMode="decimal"
                defaultValue={original ? Number(original) / 100 : ''}/>
            </label>
          })}</div>
        </fieldset>}
        {error && <div role="alert">{error}</div>}
        <div className="row">
          <button type="button" className="textButton" onClick={() => { dialog.current?.close(); setParams(baseParams(params)) }}>{t.reset}</button>
          <button className="primary">{t.apply}</button>
        </div>
      </form>
    </dialog>
  </>
}

export function ActiveFilters() {
  const [params, setParams] = useSearchParams()
  const { t, lang } = useLabels()
  const filters: { label: string; fields: string[] }[] = []
  const language = params.get('contentLanguage')
  if (language) filters.push({ label: language === 'te' ? 'తెలుగు' : 'English', fields: ['contentLanguage'] })
  for (const key of ['FULL_TIME', 'PART_TIME', 'DAILY_WAGE'] as const) {
    if (params.get('employmentType') === key) filters.push({ label: t[key], fields: ['employmentType'] })
  }
  const period = (['MONTH', 'WEEK', 'DAY', 'HOUR'] as const).find(key => key === params.get('payPeriod'))
  const job = params.get('type') === 'JOB'
  const suffix = job ? 'PayPaise' : 'InvestmentPaise'
  const amounts = ['min' + suffix, 'max' + suffix]
  const format = new Intl.NumberFormat(lang + '-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 0 })
  if (period || amounts.some(key => params.has(key))) {
    const parts = [job ? t.pay : params.get('type') === 'PARTNERSHIP' ? t.capital : t.investment]
    amounts.forEach((key, i) => {
      if (params.has(key)) parts.push((i ? '≤ ' : '≥ ') + format.format(Number(params.get(key)) / 100))
    })
    if (period) parts.push('/ ' + t[period])
    filters.push({ label: parts.join(' '), fields: ['payPeriod', ...amounts] })
  }
  if (!filters.length) return null
  return <div className="activeFilters">
    {filters.map(({ label, fields }) => <button key={fields[0]} aria-label={t.removeFilter + ' · ' + label}
      onClick={() => {
        const next = new URLSearchParams(params)
        fields.forEach(key => next.delete(key))
        setParams(next)
      }}>{label}<X size={16} aria-hidden="true"/></button>)}
  </div>
}
