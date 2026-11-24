/** 신뢰도: 칸이 비면 헛짚은 횟수다. 0이 되면 수사에서 빠진다. */
export function Credibility({ value, max }: { value: number; max: number }) {
  return (
    <span className="credibility" aria-label={`신뢰도 ${value}/${max}`}>
      <span className="credibility-label">신뢰도</span>
      <span className="pips" aria-hidden="true">
        {Array.from({ length: max }, (_, i) => (
          <span key={i} className={i < value ? 'pip on' : 'pip'} />
        ))}
      </span>
      <span className="credibility-count">
        {value}/{max}
      </span>
    </span>
  )
}
