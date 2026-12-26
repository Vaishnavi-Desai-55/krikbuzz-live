import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as authApi from '../api/auth';
import { clearSession, readSession, tokenExpiry, writeSession } from '../lib/session';

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(readSession);

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  const finish = useCallback((data) => {
    writeSession(data);
    setSession(data);
    return data.user;
  }, []);

  const login = useCallback((body) => authApi.login(body).then(finish), [finish]);
  const signup = useCallback((body) => authApi.signup(body).then(finish), [finish]);

  // Sign out when the server rejects the token, or when it expires.
  useEffect(() => {
    window.addEventListener('kb:unauthorized', logout);
    return () => window.removeEventListener('kb:unauthorized', logout);
  }, [logout]);

  useEffect(() => {
    const exp = session && tokenExpiry(session.token);
    if (!exp) return undefined;
    const t = setTimeout(logout, Math.min(Math.max(exp - Date.now(), 0), 2 ** 31 - 1));
    return () => clearTimeout(t);
  }, [session, logout]);

  const value = useMemo(
    () => ({ user: session?.user ?? null, isAdmin: session?.user?.role === 'ADMIN', login, signup, logout }),
    [session, login, signup, logout],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
