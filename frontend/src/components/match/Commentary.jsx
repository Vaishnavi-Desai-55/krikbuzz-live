import { Mic } from 'lucide-react';
import { useLive } from '../../context/LiveContext';
import { EmptyState } from '../ui';

export default function Commentary() {
  const { balls, commentary } = useLive();
  const lines = balls.filter((b) => commentary[b.seq]).slice(-6).reverse();

  return (
    <section className="card" aria-label="Live commentary">
      <div className="card-head"><h3 className="card-title"><Mic size={18} />Live commentary</h3></div>
      {lines.length === 0 ? (
        <EmptyState icon={Mic} title="Commentary on the way">Lines appear a moment after each ball. The score never waits for them.</EmptyState>
      ) : (
        <ul className="comm">
          {lines.map((b, i) => (
            <li key={b.seq} className={i === 0 ? 'comm-latest' : ''}>
              <span className="num comm-over">{b.over}.{b.ball}</span>
              <p>{commentary[b.seq].text}</p>
              {commentary[b.seq].source === 'AI' && <span className="badge badge-ai">AI</span>}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
