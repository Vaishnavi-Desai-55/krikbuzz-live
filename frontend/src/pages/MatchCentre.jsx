import { Link } from 'react-router-dom';
import { Bot, MessageCircle, Target, Trophy } from 'lucide-react';
import { useLive } from '../context/LiveContext';
import { useAuth } from '../context/AuthContext';
import * as api from '../api/matches';
import { useEffect, useState } from 'react';
import Scoreboard, { ScoreboardSkeleton } from '../components/match/Scoreboard';
import OverTicker from '../components/match/OverTicker';
import PitchVisualizer from '../components/match/PitchVisualizer';
import Commentary from '../components/match/Commentary';
import BallFeed from '../components/match/BallFeed';
import SummaryCard from '../components/match/SummaryCard';
import AdminPanel from '../components/match/AdminPanel';
import { ErrorState, Skeleton } from '../components/ui';

const TILES = [
  { to: '/predictions', icon: Target, title: 'Predictions', text: 'Call the runs in an over before it starts.' },
  { to: '/leaderboard', icon: Trophy, title: 'Leaderboard', text: 'See who is reading the game best.' },
  { to: '/chat', icon: MessageCircle, title: 'Fan chat', text: 'Talk cricket with fans live.' },
  { to: '/ask', icon: Bot, title: 'Ask the match', text: 'Questions answered from match data.' },
];

function LoadError({ error, retry }) {
  const [hint, setHint] = useState('');
  useEffect(() => {
    api.health().then(() => setHint('The server is up but the match data failed to load.'), () => setHint('The backend does not answer. Start it and try again.'));
  }, []);
  return <ErrorState title="Match centre unavailable" message={`${error?.message || 'Unknown error'} ${hint}`} onRetry={retry} />;
}

export default function MatchCentre() {
  const { load, error, retry, match } = useLive();
  const { isAdmin } = useAuth();

  if (load === 'error') return <LoadError error={error} retry={retry} />;
  if (load !== 'ready' || !match) {
    return (
      <div className="centre-grid" aria-busy="true">
        <div className="stack"><ScoreboardSkeleton /><Skeleton h={300} r={16} /></div>
        <div className="stack"><Skeleton h={200} r={16} /><Skeleton h={320} r={16} /></div>
      </div>
    );
  }

  return (
    <>
      <section className="hero">
        <p className="eyebrow">Live match centre</p>
        <h1>{match.teamA} <span className="hero-vs">vs</span> {match.teamB}</h1>
        <p className="hero-sub">Match centre · Live scores, commentary and fan tools</p>
      </section>

      <Scoreboard />
      <div className="centre-grid">
        <div className="stack">
          <OverTicker />
          <PitchVisualizer />
          <SummaryCard />
        </div>
        <div className="stack">
          <Commentary />
          <BallFeed />
          {isAdmin && <AdminPanel />}
        </div>
      </div>

      <nav className="tiles" aria-label="Explore">
        {TILES.map(({ to, icon: Icon, title, text }) => (
          <Link key={to} to={to} className="tile">
            <Icon size={22} /><h3>{title}</h3><p>{text}</p>
          </Link>
        ))}
      </nav>
    </>
  );
}
