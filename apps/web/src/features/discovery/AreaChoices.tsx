import { Check } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import type { Locality, LocalityCount } from '../../api/client'
import { useLabels } from '../../locales/labels'

type Props = { places: Locality[]; counts?: LocalityCount[] }

export function AreaChoices({ places, counts }: Props) {
  const { t, area } = useLabels()
  const [params, setParams] = useSearchParams()
  const selected = params.getAll('localityId')
  const matches = new Map(counts?.map(row => [row.localityId, row.count]))
  function toggle(id?: string) {
    const next = new URLSearchParams(params)
    next.delete('localityId')
    if (id) {
      for (const value of selected) if (value !== id) next.append('localityId', value)
      if (!selected.includes(id)) next.append('localityId', id)
    }
    setParams(next)
  }
  if (places.length < 2) return null
  return <div className="areas" role="group" aria-label={t.chooseAreas}>
    <span>{t.chooseAreas}</span>
    <button aria-pressed={!selected.length} onClick={() => toggle()}>
      {t.allAreas}<span>{counts?.reduce((sum, row) => sum + row.count, 0) ?? '…'}</span>
    </button>
    {places.map(place => {
      const active = selected.includes(place.id)
      return <button key={place.id} aria-pressed={active} onClick={() => toggle(place.id)}>
        {active && <Check size={16} aria-hidden="true"/>}
        {area(place)}<span>{matches.get(place.id) ?? '…'}</span>
      </button>
    })}
  </div>
}
