import { useLive } from '../../context/LiveContext';
import { ballLabel, ballTone } from '../../lib/format';

export default function OverTicker() {
  const { balls } = useLive();
  const last = balls[balls.length - 1];
  if (!last) return null;
  const inOver = balls.filter((b) => b.game === last.game && b.innings === last.innings && b.over === last.over);
  const runs = inOver.reduce((sum, b) => sum + b.runs, 0);

  return (
    <section className="card ticker" aria-label={`Over ${last.over}`}>
      <div className="ticker-head">
        <span className="eyebrow">Over {last.over}</span>
        <span className="num ticker-runs">{runs} runs</span>
      </div>
      <ol className="chips">
        {inOver.map((b) => (
          <li key={b.seq} className={`chip chip-${ballTone(b)}`} title={`${b.deliveryType}, ${b.runs} run(s)`}>{ballLabel(b)}</li>
        ))}
      </ol>
    </section>
  );
}
