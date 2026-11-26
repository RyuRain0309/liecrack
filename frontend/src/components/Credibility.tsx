import { Pips } from './Pips'

/** 신뢰도: 칸이 비면 헛짚은 횟수다. 0이 되면 수사에서 빠진다. */
export function Credibility({ value, max }: { value: number; max: number }) {
  return (
    <span className="credibility" aria-label={`신뢰도 ${value}/${max}`}>
      <span className="credibility-label">신뢰도</span>
      <Pips value={value} max={max} />
      <span className="credibility-count">
        {value}/{max}
      </span>
    </span>
  )
}
