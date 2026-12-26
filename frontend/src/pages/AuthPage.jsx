import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, Radio, Target, Trophy } from 'lucide-react';
import Logo from '../components/brand/Logo';
import { useAuth } from '../context/AuthContext';
import { Alert, Button } from '../components/ui';

export default function AuthPage({ mode }) {
  const signupMode = mode === 'signup';
  const { user, login, signup } = useAuth();
  const navigate = useNavigate();
  const from = useLocation().state?.from || '/';
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [show, setShow] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [touched, setTouched] = useState(false);

  if (user) return <Navigate to={from} replace />;

  const problems = {};
  if (signupMode && !form.name.trim()) problems.name = 'Enter your name';
  if (!/^\S+@\S+\.\S+$/.test(form.email)) problems.email = 'Enter a valid email address';
  if (signupMode && (form.password.length < 8 || form.password.length > 72)) problems.password = 'Use 8 to 72 characters';
  if (!signupMode && !form.password) problems.password = 'Enter your password';

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  async function submit(e) {
    e.preventDefault();
    setTouched(true);
    setError(null);
    if (Object.keys(problems).length) return;
    setBusy(true);
    try {
      if (signupMode) await signup({ name: form.name.trim(), email: form.email.trim(), password: form.password });
      else await login({ email: form.email.trim(), password: form.password });
      navigate(from, { replace: true });
    } catch (err) {
      setError(err.status === 409 ? 'That email is already registered. Try logging in.' : err.message);
    } finally {
      setBusy(false);
    }
  }

  const err = (k) => touched && problems[k];

  return (
    <div className="auth">
      <aside className="auth-side">
        <Link to="/"><Logo size={40} /></Link>
        <h2>Every ball. Every fan. One screen.</h2>
        <ul>
          <li><Radio size={18} />Live scores in under a second</li>
          <li><Target size={18} />Predict overs, earn points</li>
          <li><Trophy size={18} />Climb the leaderboard</li>
        </ul>
      </aside>
      <main className="auth-main">
        <form className="auth-card" onSubmit={submit} noValidate>
          <div className="auth-logo-mobile"><Link to="/"><Logo /></Link></div>
          <h1>{signupMode ? 'Create your account' : 'Welcome back'}</h1>
          <p className="muted-note">{signupMode ? 'Join the match centre as a fan.' : 'Log in to predict, chat and ask the match.'}</p>
          {error && <Alert tone="error">{error}</Alert>}

          {signupMode && (
            <div className="field">
              <label htmlFor="name">Name</label>
              <input id="name" className="input" value={form.name} onChange={set('name')} maxLength={60} autoComplete="name" aria-invalid={!!err('name')} aria-describedby="name-err" />
              <span id="name-err" className="field-error">{err('name')}</span>
            </div>
          )}
          <div className="field">
            <label htmlFor="email">Email</label>
            <input id="email" type="email" className="input" value={form.email} onChange={set('email')} autoComplete="email" aria-invalid={!!err('email')} aria-describedby="email-err" />
            <span id="email-err" className="field-error">{err('email')}</span>
          </div>
          <div className="field">
            <label htmlFor="password">Password</label>
            <div className="pw">
              <input id="password" type={show ? 'text' : 'password'} className="input" value={form.password} onChange={set('password')} maxLength={72} autoComplete={signupMode ? 'new-password' : 'current-password'} aria-invalid={!!err('password')} aria-describedby="pw-err" />
              <button type="button" className="pw-toggle" onClick={() => setShow((s) => !s)} aria-label={show ? 'Hide password' : 'Show password'}>{show ? <EyeOff size={18} /> : <Eye size={18} />}</button>
            </div>
            <span id="pw-err" className="field-error">{err('password')}</span>
          </div>
          <Button variant="primary" block type="submit" loading={busy}>{signupMode ? 'Create account' : 'Log in'}</Button>
          <p className="auth-switch">
            {signupMode ? <>Already a fan? <Link to="/login" className="link">Log in</Link></> : <>New here? <Link to="/signup" className="link">Create an account</Link></>}
          </p>
        </form>
      </main>
    </div>
  );
}
