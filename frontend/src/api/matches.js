import { request } from './client';

const m = (id) => `/api/matches/${encodeURIComponent(id)}`;

export const health = () => request('/api/health');
export const getMatch = (id) => request(m(id));
export const getBalls = (id, since) => request(`${m(id)}/balls?since=${since}`);
export const getSummaries = (id) => request(`${m(id)}/summaries`);
export const getLeaderboard = (id) => request(`${m(id)}/leaderboard`);
export const getChat = (id) => request(`${m(id)}/chat`);
export const sendChat = (id, text) => request(`${m(id)}/chat`, { method: 'POST', body: { text }, auth: true });
export const askMatch = (id, question) => request(`${m(id)}/ask`, { method: 'POST', body: { question }, auth: true });
export const predict = (id, body) => request(`${m(id)}/predictions`, { method: 'POST', body, auth: true });
export const simulate = (id) => request(`${m(id)}/simulate`, { method: 'POST', auth: true });
