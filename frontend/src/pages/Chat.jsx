import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { MessageCircle, Send } from 'lucide-react';
import * as api from '../api/matches';
import { useAuth } from '../context/AuthContext';
import { useLive } from '../context/LiveContext';
import { formatTime } from '../lib/format';
import { Alert, Button, EmptyState, PageHeader } from '../components/ui';

const MAX = 300;

function describeError(e) {
  if (e.status === 422) return 'That message was blocked by moderation. Please keep the chat friendly.';
  if (e.status === 429) return 'You are sending messages too fast. Wait a few seconds and try again.';
  if (e.status === 503) return 'Moderation is unavailable right now. Please try again shortly.';
  return e.message;
}

export default function Chat() {
  const { chat, matchId, addChat, load } = useLive();
  const { user } = useAuth();
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const mineIds = useRef(new Set());
  const endRef = useRef(null);

  useEffect(() => { endRef.current?.scrollIntoView({ block: 'end' }); }, [chat.length]);

  async function send(e) {
    e.preventDefault();
    const value = text.trim();
    if (!value) return;
    setBusy(true);
    setError(null);
    try {
      const msg = await api.sendChat(matchId, value);
      mineIds.current.add(msg.id);
      addChat(msg);
      setText('');
    } catch (err) {
      setError(describeError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <PageHeader eyebrow="Fan chat" title="Talk cricket live" />
      <section className="card chat">
        <div className="chat-log" role="log" aria-live="polite" aria-label="Chat messages" tabIndex={0}>
          {load === 'ready' && chat.length === 0 ? (
            <EmptyState icon={MessageCircle} title="No messages yet">Be the first to say something about the match.</EmptyState>
          ) : (
            chat.map((m) => (
              <article key={m.id} className={`msg ${mineIds.current.has(m.id) ? 'msg-mine' : ''}`}>
                <header><strong>{m.username}</strong><time dateTime={m.timestamp}>{formatTime(m.timestamp)}</time></header>
                <p>{m.text}</p>
              </article>
            ))
          )}
          <div ref={endRef} />
        </div>

        {user ? (
          <form className="composer" onSubmit={send}>
            {error && <Alert tone="error">{error}</Alert>}
            <div className="composer-row">
              <label htmlFor="chat-text" className="sr-only">Message</label>
              <input id="chat-text" className="input" value={text} maxLength={MAX} autoComplete="off" placeholder="What a shot!" onChange={(e) => setText(e.target.value)} />
              <Button variant="primary" type="submit" loading={busy} disabled={!text.trim()} aria-label="Send message"><Send size={16} /><span className="hide-sm">Send</span></Button>
            </div>
            <small className="count">{text.length}/{MAX}. Messages are checked by AI moderation; 5 per 10 seconds.</small>
          </form>
        ) : (
          <div className="composer"><Alert>You can read the chat as a guest. <Link to="/login" state={{ from: '/chat' }} className="link">Log in</Link> or <Link to="/signup" className="link">sign up</Link> to join in.</Alert></div>
        )}
      </section>
    </>
  );
}
