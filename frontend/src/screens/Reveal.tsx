import { Face } from '../components/Face'
import { Pips } from '../components/Pips'
import { eulReul, iGa, ieotda } from '../josa'
import { HEADLINE } from '../ending'
import type { GameView, RevealView } from '../types'
import { personSprite } from '../world/look'

interface Props {
  view: GameView
  onNewGame: () => void
}


type Rebuttal = RevealView['rebuttals'][number]

/** 같은 이름(기회·수단·동기)의 반론을 이어진 순서대로 묶는다 */
function byLabel(rebuttals: Rebuttal[]): { label: string; items: Rebuttal[] }[] {
  const groups: { label: string; items: Rebuttal[] }[] = []
  for (const b of rebuttals) {
    const last = groups.at(-1)
    if (last && last.label === b.label) last.items.push(b)
    else groups.push({ label: b.label, items: [b] })
  }
  return groups
}

/**
 * 결과 화면: 맨 위 한 줄에 판정과 성적, 아래 세 칸에 진상(자백, 설명, 짚지 못한 거짓말) /
 * 최후의 반론(기회·수단·동기별 깨는 증거) / 실제로 일어난 일(시각, 한 사람, 장소).
 * PC에서는 스크롤 없이 한 화면에 들어온다.
 */
export function Reveal({ view, onNewGame }: Props) {
  const r = view.reveal!
  return (
    <main className="page report">
      <header className="verdict">
        <Face sprite={personSprite(r.culpritId)} />
        <div className="verdict-text">
          <h1>{HEADLINE[r.ending]}</h1>
          <p className="lead">
            범인은 {ieotda(r.culpritName)}.
            {r.ending === 'WRONG_CULPRIT' && r.accusedName && ` 당신은 ${eulReul(r.accusedName)} 몰아붙이다 신뢰를 잃었다.`}
            {r.ending === 'CREDIBILITY_LOST' && ' 헛짚기를 거듭해 신뢰를 잃었다.'}
          </p>
        </div>
        <dl className="score">
          <div>
            <dt>짚어 낸 모순</dt>
            <dd>
              <Pips value={r.brokenCount} max={r.contradictionCount} />
              {r.brokenCount}/{r.contradictionCount}
            </dd>
          </div>
          <div>
            <dt>남은 신뢰도</dt>
            <dd>
              <Pips value={view.credibility} max={view.maxCredibility} />
              {view.credibility}/{view.maxCredibility}
            </dd>
          </div>
          {r.retries > 0 && (
            <div>
              <dt>재도전</dt>
              <dd>{r.retries}번</dd>
            </div>
          )}
        </dl>
        <button className="btn primary" onClick={onNewGame}>
          새 사건
        </button>
      </header>

      <div className="report-cols">
        <section className="window report-col" aria-labelledby="truth-title">
          <h2 id="truth-title">진상</h2>
          {r.confession && (
            <figure className="confession">
              <blockquote>
                <p>{r.confession}</p>
              </blockquote>
              <figcaption>{r.culpritName}의 자백</figcaption>
            </figure>
          )}
          <p className="explanation">{r.explanation}</p>
          {r.missedLies.length > 0 && (
            <div className="proof missed">
              <h3>짚지 못한 거짓말 {r.missedLies.length}</h3>
              {r.missedLies.map((m, i) => (
                <div key={i} className="claim">
                  <p>
                    {/* 증언 제목은 보통 "이름: 내용"이라 이름이 없을 때만 앞에 붙인다 */}
                    {m.speakerName && !m.statementTitle.startsWith(m.speakerName) && (
                      <span className="muted">{m.speakerName} · </span>
                    )}
                    {m.statementTitle}
                  </p>
                  <p className="note-meta">깨는 단서: {m.evidenceTitles.join(' · ')}</p>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="window report-col" aria-labelledby="proof-title">
          <h2 id="proof-title">최후의 반론</h2>
          {byLabel(r.rebuttals).map((g) => (
            <div key={g.label} className="proof">
              <h3>{g.label}</h3>
              {g.items.map((b, i) => (
                <div key={i} className="claim">
                  <p>“{b.claim}”</p>
                  <p className="note-meta">깨는 증거: {b.titles.join(' · ')}</p>
                </div>
              ))}
            </div>
          ))}
        </section>

        <section className="window report-col" aria-labelledby="timeline-title">
          <h2 id="timeline-title">실제로 일어난 일</h2>
          <p className="note-meta legend">황갈색 시각은 {iGa(r.culpritName)} 움직인 때</p>
          <ol className="timeline">
            {r.timeline.map((t, i) => (
              <li key={i}>
                <span className={t.npcId === r.culpritId ? 'time culprit-time' : 'time'}>{t.time}</span>
                {t.npcId ? <Face sprite={personSprite(t.npcId)} size="tiny" /> : <span className="face-slot" />}
                <p>
                  {t.roomName && <span className="muted">{t.roomName} · </span>}
                  {t.event}
                </p>
              </li>
            ))}
          </ol>
        </section>
      </div>
    </main>
  )
}
