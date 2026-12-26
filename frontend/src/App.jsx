import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { LiveProvider } from './context/LiveContext';
import { ToastProvider } from './context/ToastContext';
import Layout from './components/layout/Layout';
import RequireAuth from './components/RequireAuth';
import MatchCentre from './pages/MatchCentre';
import Predictions from './pages/Predictions';
import Leaderboard from './pages/Leaderboard';
import Chat from './pages/Chat';
import Ask from './pages/Ask';
import AuthPage from './pages/AuthPage';
import NotFound from './pages/NotFound';

export default function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <LiveProvider>
            <Routes>
              <Route path="/login" element={<AuthPage mode="login" />} />
              <Route path="/signup" element={<AuthPage mode="signup" />} />
              <Route element={<Layout />}>
                <Route index element={<MatchCentre />} />
                <Route path="predictions" element={<RequireAuth><Predictions /></RequireAuth>} />
                <Route path="leaderboard" element={<Leaderboard />} />
                <Route path="chat" element={<Chat />} />
                <Route path="ask" element={<RequireAuth><Ask /></RequireAuth>} />
                <Route path="*" element={<NotFound />} />
              </Route>
            </Routes>
          </LiveProvider>
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
