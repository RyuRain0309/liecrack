// 받침에 따라 조사를 고른다. 한글이 아니면 둘 다 표기.
function batchim(word: string): boolean | null {
  const code = word.charCodeAt(word.length - 1)
  if (Number.isNaN(code) || code < 0xac00 || code > 0xd7a3) return null
  return (code - 0xac00) % 28 !== 0
}

function pick(word: string, withBatchim: string, without: string): string {
  const b = batchim(word)
  if (b === null) return `${word}${withBatchim}(${without})`
  return word + (b ? withBatchim : without)
}

export const iGa = (w: string) => pick(w, '이', '가')
export const eulReul = (w: string) => pick(w, '을', '를')
export const eunNeun = (w: string) => pick(w, '은', '는')
export const gwaWa = (w: string) => pick(w, '과', '와')
export const ida = (w: string) => pick(w, '이다', '다')
export const ieotda = (w: string) => pick(w, '이었다', '였다')
