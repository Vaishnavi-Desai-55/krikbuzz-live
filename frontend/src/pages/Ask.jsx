import { useEffect, useRef, useState } from 'react';
import { Bot, Send, Sparkles } from 'lucide-react';
import * as api from '../api/matches';
import { useLive } from '../context/LiveContext';
import { Button, PageHeader } from '../components/ui';

const SUGGESTIONS = ['Who is the top scorer?', 'What is the current score?', 'How many fours and sixes?', 'Who is the leading bowler?', 'What is the run rate?'];

function describeError(e) {
  if (e.status === 429) return 'You are asking too quickly. Please wait a moment.';
  if (e.status === 404) return 'This match could not be found.';
  return e.message;
}

export default function Ask() {
  const { matchId } = useLive();
  const [items, setItems] = useState([]);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const endRef = useRef(null);

  useEffect(() => { endRef.current?.scrollIntoView({ block: 'end', behavior: 'smooth' }); }, [items, busy]);

  async function ask(question) {
    const q = question.trim();
    if (!q || busy) return;
    setItems((x) => [...x, { role: 'user', text: q }]);
    setText('');
    setBusy(true);
    try {
      const { answer } = await api.askMatch(matchId, q);
      setItems((x) => [...x, { role: 'ai', text: answer }]);
    } catch (e) {
      setItems((x) => [...x, { role: 'error', text: describeError(e) }]);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <PageHeader eyebrow="AI assistant" title="Ask the match" />
      <section className="card ask">
        <div className="ask-log" role="log" aria-live="polite" aria-label="Conversation">
          {items.length === 0 && (
            <div className="ask-intro">
              <span className="ask-orb"><Bot size={26} /></span>
              <h2>Ask anything about this match</h2>
              <p>Answers are assembled from the match data the server has stored. If the data does not cover a question, the assistant says so instead of guessing.</p>
              <div className="suggest">
                {SUGGESTIONS.map((s) => <button key={s} className="suggest-chip" onClick={() => ask(s)}><Sparkles size={13} />{s}</button>)}
              </div>
            </div>
          )}
          {items.map((m, i) => (
            <div key={i} className={`bubble bubble-${m.role}`}>
              {m.role !== 'user' && <span className="bubble-icon"><Bot size={15} /></span>}
              <p>{m.text}</p>
            </div>
          ))}
          {busy && <div className="bubble bubble-ai" aria-label="Thinking"><span className="bubble-icon"><Bot size={15} /></span><span className="typing"><i /><i /><i /></span></div>}
          <div ref={endRef} />
        </div>
        <form className="composer" onSubmit={(e) => { e.preventDefault(); ask(text); }}>
          <div className="composer-row">
            <label htmlFor="ask-text" className="sr-only">Your question</label>
            <input id="ask-text" className="input" value={text} maxLength={300} placeholder="Ask about scores, players, overs…" autoComplete="off" onChange={(e) => setText(e.target.value)} />
            <Button variant="primary" type="submit" disabled={!text.trim() || busy} aria-label="Ask"><Send size={16} /><span className="hide-sm">Ask</span></Button>
          </div>
        </form>
      </section>
    </>
  );
}
