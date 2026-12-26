export const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '');
export const WS_BASE = (import.meta.env.VITE_WS_BASE_URL || `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}`).replace(/\/$/, '');
export const MATCH_ID = import.meta.env.VITE_MATCH_ID || 'demo';
export const MATCH_OVERS = Number(import.meta.env.VITE_MATCH_OVERS) || 20;
