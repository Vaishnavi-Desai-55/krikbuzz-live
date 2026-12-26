import { useEffect, useRef, useState } from 'react';
import { useLive } from '../../context/LiveContext';
import { humanType } from '../../lib/format';

const CX = 400;
const CY = 240;
const RX = 370;
const RY = 215;
const BAT = { x: 400, y: 326 };

/** Cosmetic shot direction, derived from the ball's seq so it is stable and never random. */
function shotPoint(seq, factor) {
  const a = (((seq * 47) % 300) + 30) * (Math.PI / 180);
  return { x: Math.round(CX + RX * Math.cos(a) * factor), y: Math.round(CY + RY * Math.sin(a) * factor) };
}

/** Describes the animation for one backend ball event. */
function describe(b) {
  if (b.wicket) return { path: `M400,150 L400,338`, label: 'WICKET', tone: 'wicket', dur: 0.6 };
  if (b.deliveryType === 'WIDE') return { path: 'M400,150 Q440,240 482,332', label: b.runs > 1 ? `WIDE +${b.runs}` : 'WIDE', tone: 'extra', dur: 0.7 };
  const label = b.runsBatter === 6 ? 'SIX' : b.runsBatter === 4 ? 'FOUR' : b.runs === 0 ? 'DOT' : `${b.runs} RUN${b.runs > 1 ? 'S' : ''}`;
  const prefix = b.deliveryType === 'NO_BALL' ? 'NO BALL · ' : b.deliveryType === 'LEG_BYE' ? 'LEG BYE · ' : '';
  const tone = b.runsBatter === 6 ? 'six' : b.runsBatter === 4 ? 'four' : 'run';
  if (b.runsBatter === 6) {
    const p = shotPoint(b.seq, 1.18);
    return { path: `M400,150 L${BAT.x},${BAT.y} L${p.x},${p.y}`, label, tone, dur: 1.9, big: true, end: p };
  }
  if (b.runsBatter === 4) {
    const p = shotPoint(b.seq, 0.98);
    return { path: `M400,150 L${BAT.x},${BAT.y} L${p.x},${p.y}`, label, tone, dur: 1.5, end: p };
  }
  if (b.runs === 0) return { path: `M400,150 L${BAT.x},${BAT.y}`, label: prefix + label, tone, dur: 0.6 };
  const p = shotPoint(b.seq, 0.18 + b.runs * 0.14);
  return { path: `M400,150 L${BAT.x},${BAT.y} L${p.x},${p.y}`, label: prefix + label, tone, dur: 1.1 };
}

export default function PitchVisualizer() {
  const { anim, balls } = useLive();
  const last = balls[balls.length - 1];
  const firstSeq = useRef(anim?.seq); // an event that was already there when this page opened is not replayed
  const [playing, setPlaying] = useState(null);

  useEffect(() => {
    if (anim && anim.seq !== firstSeq.current) setPlaying(anim);
  }, [anim]);

  const shown = playing || last;
  const d = playing ? describe(playing) : null;

  return (
    <section className="card pitch-card" aria-label="Match visualisation">
      <div className="card-head">
        <h3 className="card-title">Match visualisation</h3>
        <span className="eyebrow">Driven by live ball data</span>
      </div>
      <div className="pitch-wrap">
        <svg viewBox="0 0 800 480" role="img" className="pitch"
          aria-label={shown ? `${shown.bowler} bowling to ${shown.batter}` : 'Cricket field, waiting for a delivery'}>
          <defs>
            <radialGradient id="field" cx="50%" cy="50%" r="60%">
              <stop offset="0" stopColor="#14543a" /><stop offset="1" stopColor="#082219" />
            </radialGradient>
            <clipPath id="oval"><ellipse cx={CX} cy={CY} rx={RX} ry={RY} /></clipPath>
            <filter id="glow"><feGaussianBlur stdDeviation="4" result="b" /><feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge></filter>
          </defs>
          <rect width="800" height="480" fill="#06100c" />
          <ellipse cx={CX} cy={CY} rx={RX} ry={RY} fill="url(#field)" />
          <g clipPath="url(#oval)" opacity="0.5">
            {Array.from({ length: 7 }, (_, i) => <rect key={i} x={30 + i * 110} y="0" width="55" height="480" fill="#0e3a28" opacity="0.5" />)}
          </g>
          <ellipse cx={CX} cy={CY} rx={RX} ry={RY} fill="none" stroke="rgba(255,255,255,0.7)" strokeWidth="3" />
          <ellipse cx={CX} cy={CY} rx={RX * 0.55} ry={RY * 0.55} fill="none" stroke="rgba(255,255,255,0.16)" strokeWidth="1.5" strokeDasharray="6 8" />
          <rect x="383" y="120" width="34" height="240" rx="3" fill="#b79c68" opacity="0.8" />
          <path d="M376 150H424M376 330H424" stroke="rgba(255,255,255,0.8)" strokeWidth="2" />

          {/* The group is keyed by seq so every new ball restarts its animation. */}
          <g key={playing ? playing.seq : 'idle'}>
            {[392, 398, 404].map((x, i) => (
              <g key={x}>
                <rect x={x} y="132" width="4" height="16" rx="1" fill="#f1ede0" />
                <rect x={x} y="332" width="4" height="16" rx="1" fill="#f1ede0" className={d?.tone === 'wicket' ? `stump stump-${i}` : ''} />
              </g>
            ))}
            {d?.tone === 'wicket' && <ellipse cx="400" cy="340" rx="60" ry="30" className="flash" />}
            {d && (
              <>
                <path d={d.path} pathLength="1" className={`trail trail-${d.tone}`} style={{ animationDuration: `${d.dur}s` }} />
                {d.end && <circle cx={d.end.x} cy={d.end.y} r="10" className={`burst burst-${d.tone}`} style={{ animationDelay: `${d.dur * 0.85}s` }} />}
                <circle r={d.big ? 7 : 6} fill="#ff4b57" stroke="#fff" strokeWidth="1.5" filter="url(#glow)">
                  <animateMotion dur={`${d.dur}s`} path={d.path} fill="freeze" calcMode="spline" keyTimes="0;1" keySplines="0.3 0.1 0.6 1" />
                  {d.big && <animate attributeName="r" values="6;16;7" dur={`${d.dur}s`} fill="freeze" />}
                </circle>
              </>
            )}
          </g>

          <circle cx="400" cy="114" r="10" fill="#e9eeec" stroke="#10d98a" strokeWidth="3" />
          <circle cx="414" cy="326" r="10" fill="#10d98a" stroke="#06100c" strokeWidth="3" />
          {shown && (
            <>
              <text x="430" y="118" className="pitch-name">{shown.bowler}</text>
              <text x="432" y="330" className="pitch-name pitch-name-bat">{shown.batter}</text>
            </>
          )}
        </svg>

        {d && (
          <div key={playing.seq} className={`call call-${d.tone}`} aria-hidden="true">{d.label}</div>
        )}
        {!shown && <div className="pitch-idle">Waiting for the next delivery</div>}
      </div>
      <p className="pitch-caption">
        {shown ? <>Over {shown.over}, ball {shown.ball} · {humanType(shown.deliveryType)} · {shown.runs} run{shown.runs === 1 ? '' : 's'}{shown.wicket ? ' · Wicket' : ''}</> : 'Animations play when a live ball arrives.'}
      </p>
    </section>
  );
}
