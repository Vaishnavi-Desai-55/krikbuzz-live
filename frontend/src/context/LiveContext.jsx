import { createContext, useCallback, useContext, useEffect, useMemo, useReducer, useRef } from 'react';
import { MATCH_ID } from '../config';
import * as api from '../api/matches';
import { createLiveSocket } from '../lib/liveSocket';

const LiveContext = createContext(null);
export const useLive = () => useContext(LiveContext);

const MAX_BALLS = 120;
const initial = {
  load: 'loading', // loading | ready | error
  error: null,
  status: 'connecting', // connecting | live | reconnecting | offline
  match: null,
  balls: [],
  commentary: {}, // ballSeq -> { text, source }
  chat: [],
  summaries: [],
  anim: null, // the latest live ball, used to trigger the pitch animation
  overTick: 0, // increments whenever an over (or innings) has just been scored
};

function reducer(state, action) {
  switch (action.type) {
    case 'loaded':
      return { ...state, load: 'ready', error: null, ...action.data };
    case 'failed':
      return { ...state, load: 'error', error: action.error };
    case 'retry':
      return { ...state, load: 'loading', error: null };
    case 'status':
      return { ...state, status: action.status };
    case 'match':
      return { ...state, match: action.match };
    case 'balls': {
      const known = new Set(state.balls.map((b) => b.seq));
      const fresh = action.balls.filter((b) => !known.has(b.seq));
      if (!fresh.length) return state;
      const commentary = { ...state.commentary };
      fresh.forEach((b) => {
        if (b.commentary && !commentary[b.seq]) commentary[b.seq] = { text: b.commentary };
      });
      return {
        ...state,
        balls: [...state.balls, ...fresh].sort((a, b) => a.seq - b.seq).slice(-MAX_BALLS),
        commentary,
        anim: action.animate ? fresh[fresh.length - 1] : state.anim,
        overTick: action.boundary ? state.overTick + 1 : state.overTick,
      };
    }
    case 'commentary':
      return { ...state, commentary: { ...state.commentary, [action.seq]: { text: action.text, source: action.source } } };
    case 'chat': {
      if (state.chat.some((m) => m.id === action.message.id)) return state;
      return { ...state, chat: [...state.chat, action.message].slice(-200) };
    }
    case 'summary':
      return { ...state, summaries: [action.text, ...state.summaries].slice(0, 10) };
    default:
      return state;
  }
}

/** A ball that completes an over, or that ends an innings, triggers prediction scoring on the server. */
const isBoundary = (b) =>
  (b.legal && b.ball === 6) || b.score.wickets >= 10 || (b.score.target != null && b.score.runs >= b.score.target);

export function LiveProvider({ children }) {
  const [state, dispatch] = useReducer(reducer, initial);
  const lastSeq = useRef(0);
  const buffer = useRef([]);
  const flushTimer = useRef(null);
  const resyncTimer = useRef(null);
  const loaded = useRef(false);
  const [attempt, retry] = useReducer((n) => n + 1, 0);

  const resyncMatch = useCallback(() => {
    clearTimeout(resyncTimer.current);
    resyncTimer.current = setTimeout(() => {
      api.getMatch(MATCH_ID).then((match) => dispatch({ type: 'match', match })).catch(() => {});
    }, 400);
  }, []);

  const flush = useCallback(() => {
    flushTimer.current = null;
    const batch = buffer.current.splice(0);
    if (!batch.length) return;
    lastSeq.current = batch[batch.length - 1].seq;
    // Animate only live arrivals, not a burst of replayed balls after a reconnect.
    dispatch({
      type: 'balls',
      balls: batch,
      animate: loaded.current && batch.length <= 2,
      boundary: batch.some(isBoundary),
    });
    if (batch.some(isBoundary)) resyncMatch();
  }, [resyncMatch]);

  const onMessage = useCallback(
    (msg) => {
      switch (msg.type) {
        case 'ball':
          if (msg.seq <= lastSeq.current || buffer.current.some((b) => b.seq === msg.seq)) return; // duplicate
          buffer.current.push(msg);
          if (!flushTimer.current) flushTimer.current = setTimeout(flush, 60);
          break;
        case 'commentary':
          dispatch({ type: 'commentary', seq: msg.ballSeq, text: msg.text, source: msg.source });
          break;
        case 'chat':
          dispatch({ type: 'chat', message: msg });
          break;
        case 'summary':
          dispatch({ type: 'summary', text: msg.text });
          break;
        default:
      }
    },
    [flush],
  );

  useEffect(() => {
    let cancelled = false;
    let socket = null;
    loaded.current = false;
    lastSeq.current = 0;
    buffer.current = [];
    dispatch({ type: 'retry' });

    (async () => {
      try {
        const match = await api.getMatch(MATCH_ID);
        const since = Math.max(0, match.lastSeq - 60);
        const [{ balls }, chat, summaries] = await Promise.all([
          api.getBalls(MATCH_ID, since),
          api.getChat(MATCH_ID).catch(() => []),
          api.getSummaries(MATCH_ID).catch(() => []),
        ]);
        if (cancelled) return;
        lastSeq.current = balls.length ? balls[balls.length - 1].seq : since;
        const commentary = {};
        balls.forEach((b) => b.commentary && (commentary[b.seq] = { text: b.commentary }));
        dispatch({ type: 'loaded', data: { match, balls, commentary, chat, summaries } });
        loaded.current = true;
        socket = createLiveSocket({
          matchId: MATCH_ID,
          getSince: () => lastSeq.current,
          onMessage,
          onStatus: (status) => !cancelled && dispatch({ type: 'status', status }),
        });
      } catch (error) {
        if (!cancelled) dispatch({ type: 'failed', error });
      }
    })();

    return () => {
      cancelled = true;
      socket?.close();
      clearTimeout(flushTimer.current);
      clearTimeout(resyncTimer.current);
      flushTimer.current = null;
    };
  }, [attempt, onMessage]);

  const addChat = useCallback((message) => dispatch({ type: 'chat', message }), []);
  const value = useMemo(() => ({ ...state, retry, resyncMatch, addChat, matchId: MATCH_ID }), [state, resyncMatch, addChat]);
  return <LiveContext.Provider value={value}>{children}</LiveContext.Provider>;
}

/** Current over state for predictions: the last fetched match state, advanced by newer live balls. */
export function overState(match, latest) {
  if (!match) return null;
  if (!latest || latest.seq <= match.lastSeq) {
    return { game: match.game, innings: match.innings, over: match.currentOver, started: match.currentOverStarted };
  }
  const done = latest.legal && latest.ball === 6;
  return { game: latest.game, innings: latest.innings, over: done ? latest.over + 1 : latest.over, started: !done };
}
