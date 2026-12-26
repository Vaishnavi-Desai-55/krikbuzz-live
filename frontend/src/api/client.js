import { API_BASE } from '../config';
import { readSession } from '../lib/session';

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

/** Thin fetch wrapper: JSON in and out, Bearer token when `auth` is true, errors as ApiError. */
export async function request(path, { method = 'GET', body, auth = false, signal } = {}) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (auth) {
    const session = readSession();
    if (session) headers.Authorization = `Bearer ${session.token}`;
  }
  let res;
  try {
    res = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    });
  } catch (e) {
    if (e.name === 'AbortError') throw e;
    throw new ApiError(0, 'Cannot reach the Krikbuzz server. Check that the backend is running.');
  }
  let data = null;
  try {
    data = await res.json();
  } catch {
    // empty or non-JSON body
  }
  if (!res.ok) {
    if (res.status === 401 && auth) window.dispatchEvent(new Event('kb:unauthorized'));
    throw new ApiError(res.status, data?.message || `Request failed (${res.status})`);
  }
  return data;
}
