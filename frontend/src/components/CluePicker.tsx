import type { Note } from '../types'

interface Props {
  id: string
  label: string
  notes: Note[]
  value: string
  onChange: (clueId: string) => void
  /** 고를 수 없게 할 단서 id */
  exclude?: string[]
  disabled?: boolean
}

/** 수첩의 단서 하나를 고른다. 물증과 증언을 나눠 보여 준다. */
export function CluePicker({ id, label, notes, value, onChange, exclude = [], disabled }: Props) {
  const usable = notes.filter((n) => !exclude.includes(n.clueId))
  const evidence = usable.filter((n) => n.kind === 'EVIDENCE')
  const testimony = usable.filter((n) => n.kind === 'TESTIMONY')
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <select id={id} value={value} disabled={disabled || usable.length === 0} onChange={(e) => onChange(e.target.value)}>
        <option value="">{usable.length === 0 ? '수첩에 고를 단서가 없다' : '단서 고르기'}</option>
        {evidence.length > 0 && (
          <optgroup label="물증">
            {evidence.map((n) => (
              <option key={n.clueId} value={n.clueId}>
                {n.title}
              </option>
            ))}
          </optgroup>
        )}
        {testimony.length > 0 && (
          <optgroup label="증언">
            {testimony.map((n) => (
              <option key={n.clueId} value={n.clueId}>
                {n.title}
              </option>
            ))}
          </optgroup>
        )}
      </select>
    </div>
  )
}
