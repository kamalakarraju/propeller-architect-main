const STORAGE_KEY = 'corp-learning-session';
export const SESSION_TIMEOUT_MS = 30 * 60 * 1000;

export function getSession() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || 'null');
  } catch {
    return null;
  }
}

export function setSession(session) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...session, lastActivity: Date.now() }));
}

export function clearSession() {
  localStorage.removeItem(STORAGE_KEY);
}

export function touchSession() {
  const session = getSession();
  if (session) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...session, lastActivity: Date.now() }));
  }
}

export function checkSessionExpiry() {
  const session = getSession();
  if (!session?.lastActivity) return false;
  if (Date.now() - session.lastActivity > SESSION_TIMEOUT_MS) {
    clearSession();
    if (!window.location.hash.includes('/login')) {
      window.location.replace(`${window.location.pathname}${window.location.search}#/login`);
    }
    return true;
  }
  return false;
}

export function authHeaders(path) {
  const session = getSession();
  const headers = {};
  if (session?.role && !path.startsWith('/api/v1/ingest')) {
    headers['X-User-Role'] = session.role;
  }
  if (session?.accessToken && !path.startsWith('/api/v1/ingest') && !path.startsWith('/api/v1/oauth')) {
    headers.Authorization = `Bearer ${session.accessToken}`;
  }
  if (path.startsWith('/api/v1/ingest') && session?.ingestApiKey) {
    headers['X-API-Key'] = session.ingestApiKey;
  }
  return headers;
}

export async function api(path, options = {}) {
  if (checkSessionExpiry()) {
    throw new Error('Session expired — please sign in again');
  }
  touchSession();
  const headers = { ...(options.headers || {}), ...authHeaders(path) };
  if (options.body && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  const res = await fetch(path, { ...options, headers });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || `HTTP ${res.status}`);
  }
  const ct = res.headers.get('content-type') || '';
  if (ct.includes('application/json')) return res.json();
  if (ct.includes('pdf')) return res.blob();
  return res.text();
}

export async function oauthLogin(username, password) {
  const res = await fetch('/api/v1/oauth/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      grant_type: 'password',
      username,
      password,
      client_id: 'corp-learning-spa',
    }),
  });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || 'Login failed');
  }
  return res.json();
}

export const apiGet = (path) => api(path);
export const apiPost = (path, body) => api(path, { method: 'POST', body: JSON.stringify(body) });
export const apiPut = (path, body) => api(path, { method: 'PUT', body: JSON.stringify(body) });
export const apiPatch = (path, body) => api(path, { method: 'PATCH', body: JSON.stringify(body) });

export async function uploadCsv(path, type, file) {
  if (checkSessionExpiry()) throw new Error('Session expired — please sign in again');
  touchSession();
  const form = new FormData();
  form.append('type', type);
  form.append('file', file);
  const headers = authHeaders(path);
  const res = await fetch(path, { method: 'POST', headers, body: form });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || `HTTP ${res.status}`);
  }
  return res.json();
}
