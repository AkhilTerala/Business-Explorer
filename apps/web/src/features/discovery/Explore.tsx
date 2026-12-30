import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ArrowDownWideNarrow, BriefcaseBusiness, ChevronDown, FlaskConical, Handshake, LayoutGrid, MapPin, Search, SearchX, Store } from 'lucide-react'
import { useRead, type Locality, type Page, type SearchPage } from '../../api/client'
import { ListingCard } from '../../components/ListingCard'
import { useLabels } from '../../locales/labels'
import { ActiveFilters, baseParams, Filters } from './Filters'
import { AreaChoices } from './AreaChoices'

const categories = [['all', LayoutGrid], ['JOB', BriefcaseBusiness], ['PARTNERSHIP', Handshake], ['FRANCHISE', Store]] as const

export function ReadState({ error, retry }: { error?: number; retry: () => void }) {
  const { t } = useLabels()
  if (!error) return <div className="state" role="status">{t.loading}</div>
  return <div className="state" role="alert">
    <p>{error === 404 ? t.notFound : error === 422 ? t.invalid : error === 400 ? t.expired : t.failed}</p>
    {error >= 500 ? <button className="outline" onClick={retry}>{t.retry}</button> : <Link to="/">{t.reset}</Link>}
  </div>
}

export function useSearchPage(query: string, cursor?: string) {
  const params = new URLSearchParams(query)
  params.set('limit', '6')
  if (cursor) params.set('cursor', cursor)
  return useRead<SearchPage>('/opportunities?' + params)
}

export function Feed({ query, cursor, profile = false, returnTo }: { query: string; cursor?: string; profile?: boolean; returnTo?: string }) {
  const result = useSearchPage(query, cursor)
  if (!result.data) return <ReadState {...result}/>
  return <Cards query={query} data={result.data} profile={profile} returnTo={returnTo}/>
}

export function Cards({ query, data, profile, returnTo }: { query: string; data: SearchPage; profile?: boolean; returnTo?: string }) {
  const { t } = useLabels()
  const [more, showMore] = useState(false)
  const { items, nextCursor } = data
  if (!items.length) return <div className="state" role="status">
    <SearchX size={35}/><h3>{profile ? t.noListings : t.empty}</h3>
    {!profile && <><p>{t.emptyHint}</p><Link to="/">{t.reset}</Link></>}
  </div>
  return <>
    {items.map(item => <ListingCard item={item} key={item.id} returnTo={returnTo}/>)}
    {nextCursor && (more ? <Feed query={query} cursor={nextCursor} profile={profile} returnTo={returnTo}/>
      : <button className="outline more" onClick={() => showMore(true)}>{t.more}<ChevronDown size={17}/></button>)}
  </>
}

export function Explore() {
  const { t, area } = useLabels()
  const [params, setParams] = useSearchParams()
  const places = useRead<Page<Locality>>('/localities')
  const query = params.toString()
  const result = useSearchPage(query)
  const areas = params.getAll('localityId')
  const active = params.get('type') || 'all'
  const keywords = params.get('q') ?? ''
  const searchBox = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (searchBox.current) searchBox.current.value = keywords
  }, [keywords])
  function search(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = new FormData(e.currentTarget)
    const next = new URLSearchParams(params)
    for (const key of ['q','localityId']) {
      // The disabled multiple-area summary has no form value. Keep the selected IDs.
      if (!form.has(key)) continue
      const value = String(form.get(key) ?? '').trim()
      if (value) next.set(key, value)
      else next.delete(key)
    }
    if (!next.has('q')) next.delete('sort')
    setParams(next)
  }
  return <>
    <section className="hero">
      <div className="wrap">
        <h1>{t.heading} <em>{t.nearby}.</em></h1>
        <p>{t.subtitle}</p>
        <form className="search" role="search" onSubmit={search}>
          <label><Search size={21}/><input type="search" name="q" maxLength={100} aria-label={t.placeholder}
            placeholder={t.placeholder} ref={searchBox} defaultValue={keywords}/></label>
          <label className="place"><MapPin size={20}/>
            <select name="localityId" onChange={e => e.currentTarget.form?.requestSubmit()}
              disabled={!places.data} aria-label={t.location}
              value={areas.length > 1 ? 'multiple' : areas[0] ?? ''}>
              <option value="">{t.allAreas}</option>
              {areas.length > 1 && <option value="multiple" disabled>{areas.length} {t.areas}</option>}
              {places.data?.items.map(l => <option key={l.id} value={l.id}>{area(l)}</option>)}
            </select><ChevronDown size={16}/>
          </label>
          <button className="primary">{t.search}</button>
        </form>
        {places.error && <ReadState {...places}/>}
      </div>
    </section>
    <section className="wrap explore">
      <div className="tools">
        <div className="categories" role="group" aria-label={t.types}>
          {categories.map(([type, Icon]) => <button key={type} aria-pressed={active === type} onClick={() => {
            if (active === type) return
            const next = baseParams(params)
            if (type !== 'all') next.set('type', type)
            setParams(next)
          }}><Icon size={18}/>{t[type]}</button>)}
        </div>
        <Filters/>
      </div>
      {places.data && <AreaChoices places={places.data.items} counts={result.data?.localityCounts}/>}
      {result.data && <ActiveFilters/>}
      <div className="results">
        <h2 aria-live="polite" aria-atomic="true">{query ? t.results : t.latest}{result.data && <span className="total"> ({result.data.total})</span>}</h2>
        {query && <Link to="/">{t.reset}</Link>}
        <span className="sample"><FlaskConical size={14}/>{t.samples}</span>
        {params.get('q')?.trim() ? <label className="sort">
          <ArrowDownWideNarrow size={17}/>
          <select aria-label={t.sortBy} value={params.get('sort') ?? 'NEWEST'} onChange={e => {
            const next = new URLSearchParams(params)
            if (e.currentTarget.value === 'NEWEST') next.delete('sort')
            else next.set('sort', e.currentTarget.value)
            setParams(next)
          }}>
            <option value="NEWEST">{t.newest}</option>
            <option value="RELEVANCE">{t.bestMatch}</option>
          </select>
        </label> : <span className="sort"><ArrowDownWideNarrow size={17}/>{t.newest}</span>}
      </div>
      <div className="grid">
        {result.data ? <Cards key={query} query={query} data={result.data}/> : <ReadState {...result}/>}
      </div>
    </section>
  </>
}
