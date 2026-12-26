import { Sparkles } from 'lucide-react';
import { useLive } from '../../context/LiveContext';

export default function SummaryCard() {
  const { summaries } = useLive();
  if (!summaries.length) return null;
  return (
    <section className="card" aria-label="Innings summary">
      <div className="card-head"><h3 className="card-title"><Sparkles size={18} />Innings summary</h3></div>
      <p className="summary-text">{summaries[0]}</p>
    </section>
  );
}
