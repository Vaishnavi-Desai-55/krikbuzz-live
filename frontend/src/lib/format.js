const time = new Intl.DateTimeFormat(undefined, { hour: '2-digit', minute: '2-digit' });

export const formatTime = (iso) => (iso ? time.format(new Date(iso)) : '');

/** Chip label for one delivery, taken from the backend payload. */
export function ballLabel(b) {
  if (b.wicket) return 'W';
  if (b.deliveryType === 'WIDE') return b.runs > 1 ? `${b.runs}wd` : 'Wd';
  if (b.deliveryType === 'NO_BALL') return `${b.runs}nb`;
  if (b.deliveryType === 'LEG_BYE') return `${b.runs}lb`;
  return b.runs === 0 ? '•' : String(b.runs);
}

export function ballTone(b) {
  if (b.wicket) return 'wicket';
  if (b.runsBatter === 6) return 'six';
  if (b.runsBatter === 4) return 'four';
  if (b.deliveryType !== 'NORMAL') return 'extra';
  return b.runs === 0 ? 'dot' : 'run';
}

export const humanType = (t) => ({ NORMAL: 'Normal', WIDE: 'Wide', NO_BALL: 'No ball', LEG_BYE: 'Leg bye' })[t] || t;
