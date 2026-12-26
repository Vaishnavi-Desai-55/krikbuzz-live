import { useLive } from '../../context/LiveContext';

const LABELS = {
  live: ['Live', 'badge-live'],
  connecting: ['Connecting', ''],
  reconnecting: ['Reconnecting', ''],
  offline: ['Offline, retrying', ''],
};

export default function ConnectionBadge() {
  const { status } = useLive();
  const [label, cls] = LABELS[status] || LABELS.connecting;
  return (
    <span className={`badge ${cls}`} role="status" aria-label={`Connection: ${label}`}>
      <i className={`dot ${status === 'live' ? 'pulse' : ''}`} />
      {label}
    </span>
  );
}
