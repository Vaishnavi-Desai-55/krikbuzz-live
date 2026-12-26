import { WS_BASE } from '../config';

/**
 * WebSocket with automatic reconnect. Every (re)connect asks the server for everything after
 * getSince(), so missed balls are replayed in order before live ones.
 */
export function createLiveSocket({ matchId, getSince, onMessage, onStatus }) {
  let ws = null;
  let closed = false;
  let attempt = 0;
  let timer = null;

  function connect() {
    if (closed) return;
    onStatus(attempt === 0 ? 'connecting' : 'reconnecting');
    ws = new WebSocket(`${WS_BASE}/ws?matchId=${encodeURIComponent(matchId)}&since=${getSince()}`);
    ws.onopen = () => {
      attempt = 0;
      onStatus('live');
    };
    ws.onmessage = (event) => {
      try {
        onMessage(JSON.parse(event.data));
      } catch {
        // ignore malformed frames
      }
    };
    ws.onclose = () => {
      if (closed) return;
      attempt += 1;
      onStatus(attempt > 3 ? 'offline' : 'reconnecting');
      timer = setTimeout(connect, Math.min(1000 * 2 ** (attempt - 1), 10000));
    };
    ws.onerror = () => ws.close();
  }

  connect();

  return {
    close() {
      closed = true;
      clearTimeout(timer);
      if (ws) {
        ws.onclose = null;
        ws.close();
      }
    },
  };
}
