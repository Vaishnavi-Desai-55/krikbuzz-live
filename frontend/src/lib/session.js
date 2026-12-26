const KEY = 'kb.session';

export function readSession() {
  try {
    const s = JSON.parse(localStorage.getItem(KEY));
    if (!s?.token || !s?.user) return null;
    const exp = tokenExpiry(s.token);
    return exp && exp <= Date.now() ? null : s;
  } catch {
    return null;
  }
}

export function writeSession(session) {
  localStorage.setItem(KEY, JSON.stringify(session));
}

export function clearSession() {
  localStorage.removeItem(KEY);
}

/** Expiry in ms since epoch, read from the JWT payload (not a security check; the server verifies). */
export function tokenExpiry(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(payload)).exp * 1000;
  } catch {
    return null;
  }
}
