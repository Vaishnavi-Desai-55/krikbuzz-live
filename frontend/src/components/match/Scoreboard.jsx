import { Crosshair, Swords } from 'lucide-react';
import { useLive } from '../../context/LiveContext';
import { Skeleton } from '../ui';
import ConnectionBadge from './ConnectionBadge';

export function ScoreboardSkeleton() {
  return (
    <section className="card scoreboard" aria-busy="true">
      <Skeleton h={18} w={160} />
      <div style={{ height: 24 }} />
      <Skeleton h={84} w="60%" r={14} />
      <div style={{ height: 24 }} />
      <Skeleton h={56} />
    </section>
  );
}

function TeamBadge({ name, side }) {
  const words = String(name || '').trim().split(/\s+/);
  const initials = words.length > 1 ? words.map(w => w[0]).join('').slice(0, 3) : (words[0] || '?').slice(0, 3);
  return <span className={`team-emblem emblem-${side}`} aria-hidden="true"><span>{initials.toUpperCase()}</span></span>;
}

export default function Scoreboard() {
  const { match, balls } = useLive();
  const last = balls[balls.length - 1];
  const score = last ? last.score : match.score;
  const innings = last ? last.innings : match.innings;
  const batting = innings === 1 ? match.teamA : match.teamB;
  const bowling = innings === 1 ? match.teamB : match.teamA;
  const need = score.target != null ? Math.max(score.target - score.runs, 0) : null;
  const summary = `${batting} ${score.runs} for ${score.wickets} after ${score.overs} overs`;

  return (
    <section className="card scoreboard" aria-label="Scoreboard">
      <div className="card-head">
        <span className="badge">Innings {innings}</span>
        <ConnectionBadge />
      </div>

      <div className="teams">
        <div className="team team-batting">
          <TeamBadge name={batting} side="a" />
          <span className="eyebrow">Batting</span>
          <h2>{batting}</h2>
        </div>
        <span className="vs">vs</span>
        <div className="team team-bowling">
          <TeamBadge name={bowling} side="b" />
          <span className="eyebrow">Bowling</span>
          <h2>{bowling}</h2>
        </div>
      </div>

      <div className="score-row">
        <div className="score-main num" key={`${score.runs}-${score.wickets}`}>
          {score.runs}<span className="slash">/</span>{score.wickets}
        </div>
        <dl className="score-meta">
          <div><dt>Overs</dt><dd className="num">{score.overs}</dd></div>
          <div><dt>Run rate</dt><dd className="num">{score.runRate.toFixed(2)}</dd></div>
          {score.target != null && <div><dt>Target</dt><dd className="num">{score.target}</dd></div>}
        </dl>
      </div>

      {need != null && (
        <p className="chase">{need === 0 ? 'Target reached' : <>Need <strong className="num">{need}</strong> more runs to win</>}</p>
      )}

      {last ? (
        <div className="players">
          <div className="player"><span className="player-portrait" aria-hidden="true" /><div><span className="eyebrow">Batter, last ball</span><strong>{last.batter}</strong></div></div>
          <div className="player"><span className="player-portrait bowler-portrait" aria-hidden="true" /><div><span className="eyebrow">Bowler, last ball</span><strong>{last.bowler}</strong></div></div>
        </div>
      ) : (
        <p className="muted-note">Waiting for the first delivery.</p>
      )}
      <p className="sr-only" aria-live="polite">{summary}</p>
    </section>
  );
}
