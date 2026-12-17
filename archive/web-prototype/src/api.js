// Where the OneKosh backend lives. In the Android app it's the laptop on the
// same Wi-Fi (set at build time, changeable in Privacy > Settings). In the
// browser, the backend serves this app itself, so the same origin is used.
const BUILD_DEFAULT = import.meta.env.VITE_API_BASE || '';
const isNative = () => !!(window.Capacitor && window.Capacitor.isNativePlatform && window.Capacitor.isNativePlatform());

export function apiBase() {
  const saved = localStorage.getItem('onekosh_api');
  if (saved != null && saved !== '') return saved.replace(/\/$/, '');
  if (isNative()) return BUILD_DEFAULT;
  return location.port === '5173' ? BUILD_DEFAULT : '';
}
export function setApiBase(url) { localStorage.setItem('onekosh_api', url || ''); }

export async function api(path, body, method) {
  const opts = { method: method || (body !== undefined && body !== null ? 'POST' : 'GET'), headers: {} };
  if (body !== undefined && body !== null) { opts.headers['Content-Type'] = 'application/json'; opts.body = JSON.stringify(body); }
  const ctl = new AbortController();
  // GET requests fail fast so an unreachable laptop shows the error instead of a long 'Loading…'
  const t = setTimeout(() => ctl.abort(), opts.method === 'GET' ? 10000 : 45000);
  let r;
  try { r = await fetch(apiBase() + path, { ...opts, signal: ctl.signal }); }
  catch (e) { throw new Error(e.name === 'AbortError' ? 'No answer from ' + (apiBase() || location.origin) + ' within 10 seconds.' : 'Network error: ' + e.message); }
  finally { clearTimeout(t); }
  if (!r.ok) { let m = r.statusText; try { m = (await r.json()).detail || m; } catch {} throw new Error(m); }
  return r.json();
}
