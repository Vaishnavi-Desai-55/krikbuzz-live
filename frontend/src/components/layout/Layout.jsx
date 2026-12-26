import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { Bot, LogIn, LogOut, MessageCircle, Radio, Target, Trophy } from 'lucide-react';
import Logo from '../brand/Logo';
import ConnectionBadge from '../match/ConnectionBadge';
import { useAuth } from '../../context/AuthContext';

const LINKS = [
  { to: '/', label: 'Match', icon: Radio, end: true },
  { to: '/predictions', label: 'Predict', icon: Target },
  { to: '/leaderboard', label: 'Ranks', icon: Trophy },
  { to: '/chat', label: 'Chat', icon: MessageCircle },
  { to: '/ask', label: 'Ask AI', icon: Bot },
];

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  return (
    <>
      <a className="skip-link" href="#main">Skip to content</a>
      <header className="topbar">
        <div className="topbar-inner">
          <NavLink to="/" aria-label="Krikbuzz Live home"><Logo /></NavLink>
          <nav className="nav-desktop" aria-label="Main">
            {LINKS.map(({ to, label, icon: Icon, end }) => (
              <NavLink key={to} to={to} end={end} className="nav-link">
                <Icon size={16} />{label === 'Ranks' ? 'Leaderboard' : label}
              </NavLink>
            ))}
          </nav>
          <div className="topbar-actions">
            <span className="hide-sm"><ConnectionBadge /></span>
            {user ? (
              <>
                <span className="user-chip" title={user.email}>
                  <span className="avatar" aria-hidden="true">{user.name.slice(0, 1).toUpperCase()}</span>
                  <span className="hide-sm">{user.name}</span>
                  {user.role === 'ADMIN' && <span className="badge badge-ai">Admin</span>}
                </span>
                <button className="btn btn-sm" onClick={() => { logout(); navigate('/'); }} aria-label="Log out">
                  <LogOut size={15} /><span className="hide-sm">Log out</span>
                </button>
              </>
            ) : (
              <NavLink to="/login" className="btn btn-sm btn-primary"><LogIn size={15} />Log in</NavLink>
            )}
          </div>
        </div>
      </header>

      <main id="main" className="main"><Outlet /></main>

      <nav className="tabbar" aria-label="Main">
        {LINKS.map(({ to, label, icon: Icon, end }) => (
          <NavLink key={to} to={to} end={end} className="tab">
            <Icon size={20} /><span>{label}</span>
          </NavLink>
        ))}
      </nav>
    </>
  );
}
