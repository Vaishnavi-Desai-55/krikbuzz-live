import { Activity } from 'lucide-react';
import { useLive } from '../../context/LiveContext';
import { ballLabel, ballTone, humanType } from '../../lib/format';
import { EmptyState } from '../ui';

export default function BallFeed() {
  const { balls, commentary } = useLive();
  const recent = balls.slice(-30).reverse();

  return (
    <section className="card" aria-label="Ball by ball">
      <div className="card-head"><h3 className="card-title"><Activity size={18} />Ball by ball</h3></div>
      {recent.length === 0 ? (
        <EmptyState icon={Activity} title="No deliveries yet">Balls appear here as soon as they are bowled.</EmptyState>
      ) : (
        <ol className="feed">
          {recent.map((b) => (
            <li key={b.seq} className="feed-item">
              <span className={`chip chip-${ballTone(b)}`}>{ballLabel(b)}</span>
              <div className="feed-body">
                <p><span className="num feed-over">{b.over}.{b.ball}</span> {b.bowler} to {b.batter}
                  {b.deliveryType !== 'NORMAL' && <span className="feed-tag">{humanType(b.deliveryType)}</span>}
                  {b.wicket && <span className="feed-tag feed-tag-wicket">Wicket</span>}
                </p>
                {commentary[b.seq] && <p className="feed-comment">{commentary[b.seq].text}</p>}
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
