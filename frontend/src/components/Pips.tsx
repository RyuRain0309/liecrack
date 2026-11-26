/** 칸 표시(신뢰도, 난이도): 앞에서부터 value칸을 채운다. 읽어 줄 글은 부르는 쪽에서 따로 둔다. */
export function Pips({ value, max }: { value: number; max: number }) {
  return (
    <span className="pips" aria-hidden="true">
      {Array.from({ length: max }, (_, i) => (
        <span key={i} className={i < value ? 'pip on' : 'pip'} />
      ))}
    </span>
  )
}
