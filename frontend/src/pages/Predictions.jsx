import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Info, Lock, Target } from 'lucide-react';
import * as api from '../api/matches';
import { MATCH_OVERS } from '../config';
import { useAuth } from '../context/AuthContext';
import { overState, useLive } from '../context/LiveContext';
import { useToast } from '../context/ToastContext';
import { Alert, Button, ErrorState, PageHeader, Skeleton } from '../components/ui';

const BUCKETS = [
  { value: '0-5', hint: 'Quiet over' },
  { value: '6-10', hint: 'Steady scoring' },
  { value: '11+', hint: 'Fireworks' },
];
const storeKey = (userId) => `kb.predictions.${userId}`;

function loadMine(userId) {
  try {
    return JSON.parse(localStorage.getItem(storeKey(userId))) || {};
  } catch {
    return {};
  }
}

export default function Predictions() {
  const { user } = useAuth();
  const { load, error, retry, match, balls, matchId, resyncMatch } = useLive();
  const toast = useToast();
  const st = useMemo(() => overState(match, balls[balls.length - 1]), [match, balls]);

  const [mine, setMine] = useState(() => loadMine(user.id));
  const [innings, setInnings] = useState(null);
  const [over, setOver] = useState(null);
  const [bucket, setBucket] = useState('');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);

  const key = (i, o) => `${st?.game}|${i}|${o}`;
  const locked = (i, o) => i < st.innings || (i === st.innings && (o < st.over || (o === st.over && st.started)));

  // Default to the next over that is still open.
  const next = useMemo(() => {
    if (!st) return null;
    const o = st.started ? st.over + 1 : st.over;
    return o <= MATCH_OVERS ? { innings: st.innings, over: o } : { innings: st.innings + 1, over: 1 };
  }, [st]);

  useEffect(() => {
    if (st && innings == null && next) {
      setInnings(next.innings);
      setOver(next.over);
    }
  }, [st, next, innings]);

  // Drop a selection that has become locked while the user was choosing.
  useEffect(() => {
    if (st && innings != null && over != null && locked(innings, over)) setOver(null);
  });

  if (load === 'error') return <ErrorState message={error?.message} onRetry={retry} />;
  if (load !== 'ready' || !st) return <div className="stack"><Skeleton h={90} r={16} /><Skeleton h={320} r={16} /></div>;

  function remember(i, o, b) {
    const updated = { ...mine, [key(i, o)]: { bucket: b, innings: i, over: o, game: st.game } };
    setMine(updated);
    localStorage.setItem(storeKey(user.id), JSON.stringify(updated));
  }

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setMessage(null);
    try {
      const res = await api.predict(matchId, { innings, over, bucket });
      remember(res.innings, res.over, res.bucket);
      toast(`Prediction saved: innings ${res.innings}, over ${res.over}, ${res.bucket} runs`);
      setBucket('');
    } catch (err) {
      if (err.status === 409) {
        resyncMatch();
        if (/already/i.test(err.message)) remember(innings, over, null);
      }
      setMessage(err.status === 403 ? 'Admin accounts cannot submit predictions. Use a fan account.' : err.message);
    } finally {
      setBusy(false);
    }
  }

  const cell = (i, o) => {
    const m = mine[key(i, o)];
    if (m) return 'done';
    return locked(i, o) ? 'locked' : 'open';
  };
  const mineList = Object.values(mine).filter((p) => p.game === st.game).sort((a, b) => a.innings - b.innings || a.over - b.over);
  const selectedMine = over != null && mine[key(innings, over)];

  return (
    <>
      <PageHeader eyebrow="Predictions" title="Call the next over" />
      <div className="pred-grid">
        <div className="stack">
          <section className="card">
            <Alert icon={Info}>
              Pick the runs bucket for an over before its first ball. Exact bucket earns <strong>10 points</strong>, the neighbouring bucket <strong>3</strong>. Overs lock when they start, and each over can be predicted once.
            </Alert>
            <p className="pred-now">Now: <strong>innings {st.innings}, over {st.over}</strong> {st.started ? 'in play (locked)' : 'about to start'}</p>

            <div className="seg" role="tablist" aria-label="Innings">
              {[1, 2].map((i) => (
                <button key={i} role="tab" aria-selected={innings === i} className={innings === i ? 'on' : ''} onClick={() => { setInnings(i); setOver(null); setMessage(null); }}>Innings {i}</button>
              ))}
            </div>

            <div className="overs" role="group" aria-label={`Overs in innings ${innings}`}>
              {Array.from({ length: MATCH_OVERS }, (_, k) => k + 1).map((o) => {
                const state = cell(innings, o);
                return (
                  <button key={o} type="button" disabled={state !== 'open' && state !== 'done'}
                    className={`over over-${state} ${over === o ? 'sel' : ''}`}
                    aria-pressed={over === o}
                    aria-label={`Over ${o}, ${state === 'done' ? 'predicted' : state}`}
                    onClick={() => { setOver(o); setBucket(''); setMessage(null); }}>
                    <span className="num">{o}</span>
                    {state === 'locked' && <Lock size={11} />}
                    {state === 'done' && <Check size={12} />}
                  </button>
                );
              })}
            </div>
            <div className="legend"><span><i className="lg lg-open" />Open</span><span><i className="lg lg-done" />Predicted</span><span><i className="lg lg-locked" />Locked</span></div>
          </section>

          <form className="card" onSubmit={submit}>
            <div className="card-head"><h3 className="card-title"><Target size={18} />{over != null ? `Innings ${innings}, over ${over}` : 'Choose an over'}</h3></div>
            {over == null ? (
              <p className="muted-note">Select an open over above to make a prediction.</p>
            ) : selectedMine ? (
              <Alert tone="success" icon={Check}>You predicted this over{selectedMine.bucket ? `: ${selectedMine.bucket} runs` : ''}. Points show on the <Link to="/leaderboard" className="link">leaderboard</Link> once the over is scored.</Alert>
            ) : (
              <>
                <div className="buckets" role="radiogroup" aria-label="Runs in the over">
                  {BUCKETS.map((b) => (
                    <button key={b.value} type="button" role="radio" aria-checked={bucket === b.value} className={`bucket ${bucket === b.value ? 'on' : ''}`} onClick={() => setBucket(b.value)}>
                      <span className="num">{b.value}</span><small>{b.hint}</small>
                    </button>
                  ))}
                </div>
                <Button variant="primary" block loading={busy} disabled={!bucket} type="submit">Lock in prediction</Button>
              </>
            )}
            {message && <div style={{ marginTop: 14 }}><Alert tone="error">{message}</Alert></div>}
          </form>
        </div>

        <aside className="card">
          <div className="card-head"><h3 className="card-title">Your predictions</h3><span className="eyebrow">This game</span></div>
          {mineList.length === 0 ? (
            <p className="muted-note">Nothing yet. Predictions you make on this device appear here.</p>
          ) : (
            <ul className="mine">
              {mineList.map((p) => (
                <li key={`${p.innings}-${p.over}`}><span>Innings {p.innings}, over {p.over}</span><strong className="num">{p.bucket ?? 'predicted'}</strong></li>
              ))}
            </ul>
          )}
          <p className="muted-note small">The server does not list individual predictions, so this list only shows ones made in this browser. Your total points are on the leaderboard.</p>
        </aside>
      </div>
    </>
  );
}
