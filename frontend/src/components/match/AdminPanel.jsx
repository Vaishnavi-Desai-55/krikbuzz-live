import { useState } from 'react';
import { ShieldCheck } from 'lucide-react';
import * as api from '../../api/matches';
import { useLive } from '../../context/LiveContext';
import { useToast } from '../../context/ToastContext';
import { Button } from '../ui';

export default function AdminPanel() {
  const { matchId } = useLive();
  const toast = useToast();
  const [busy, setBusy] = useState(false);

  async function bowl() {
    setBusy(true);
    try {
      const b = await api.simulate(matchId);
      toast(`Bowled ball #${b.seq}: ${b.runs} run(s)${b.wicket ? ', wicket' : ''}`);
    } catch (e) {
      toast(e.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card admin" aria-label="Admin controls">
      <div className="card-head"><h3 className="card-title"><ShieldCheck size={18} />Admin</h3><span className="badge badge-ai">ADMIN only</span></div>
      <p className="muted-note">Bowl one extra delivery now, on top of the automatic simulator.</p>
      <Button variant="primary" loading={busy} onClick={bowl}>Bowl next ball</Button>
    </section>
  );
}
