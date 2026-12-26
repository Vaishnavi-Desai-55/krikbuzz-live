import { useCallback, useEffect, useState } from 'react';
import { RefreshCw, Trophy } from 'lucide-react';
import * as api from '../api/matches';
import { useAuth } from '../context/AuthContext';
import { useLive } from '../context/LiveContext';
import { Button, EmptyState, ErrorState, PageHeader, Skeleton } from '../components/ui';

export default function Leaderboard() {
  const { matchId, overTick } = useLive();
  const { user } = useAuth();
  const [state, setState] = useState({ status: 'loading', rows: [], error: null });
  const [spinning, setSpinning] = useState(false);

  const fetchRows = useCallback(
    (initial) => {
      if (initial) setState((s) => ({ ...s, status: 'loading' }));
      return api.getLeaderboard(matchId).then(
        (d) => setState({ status: 'ready', rows: d.leaderboard, error: null }),
        (error) => setState((s) => (s.rows.length ? s : { status: 'error', rows: [], error })),
      );
    },
    [matchId],
  );

  useEffect(() => { fetchRows(true); }, [fetchRows]);
  useEffect(() => { if (overTick) fetchRows(false); }, [overTick, fetchRows]); // an over was just scored
  useEffect(() => {
    const t = setInterval(() => fetchRows(false), 30000);
    return () => clearInterval(t);
  }, [fetchRows]);

  async function refresh() {
    setSpinning(true);
    await fetchRows(false);
    setSpinning(false);
  }

  const top = state.rows.slice(0, 3);
  const rest = state.rows.slice(3);
  const podium = [top[1], top[0], top[2]]; // second, first, third

  return (
    <>
      <PageHeader eyebrow="Leaderboard" title="Who is reading the game">
        <Button size="sm" onClick={refresh} loading={spinning}><RefreshCw size={15} />Refresh</Button>
      </PageHeader>

      {state.status === 'loading' && <div className="stack"><Skeleton h={190} r={16} /><Skeleton h={64} r={14} /><Skeleton h={64} r={14} /></div>}
      {state.status === 'error' && <ErrorState message={state.error?.message} onRetry={() => fetchRows(true)} />}
      {state.status === 'ready' && state.rows.length === 0 && (
        <section className="card"><EmptyState icon={Trophy} title="No predictions scored yet">Make a prediction and the ranking starts as soon as an over is scored.</EmptyState></section>
      )}
      {state.status === 'ready' && state.rows.length > 0 && (
        <>
          <section className="podium" aria-label="Top three">
            {podium.map((row, i) => row && (
              <div key={row.userId} className={`pod pod-${row.rank} ${user?.id === row.userId ? 'me' : ''}`}>
                <span className="pod-rank num">{row.rank}</span>
                <span className="avatar pod-avatar" aria-hidden="true">{row.name.slice(0, 1).toUpperCase()}</span>
                <strong className="pod-name">{row.name}</strong>
                <span className="pod-points num">{row.points}<small> pts</small></span>
              </div>
            ))}
          </section>
          {rest.length > 0 && (
            <ol className="rows" start={4}>
              {rest.map((row) => (
                <li key={row.userId} className={`row ${user?.id === row.userId ? 'me' : ''}`}>
                  <span className="num row-rank">{row.rank}</span>
                  <span className="avatar" aria-hidden="true">{row.name.slice(0, 1).toUpperCase()}</span>
                  <strong>{row.name}{user?.id === row.userId && <span className="badge badge-ai">You</span>}</strong>
                  <span className="num row-points">{row.points} pts</span>
                </li>
              ))}
            </ol>
          )}
        </>
      )}
    </>
  );
}
