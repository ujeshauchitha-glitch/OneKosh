// OneKosh app: every screen renders live data from the OneKosh backend.
import { api, apiBase, setApiBase } from './api.js';

const $ = (s, r = document) => r.querySelector(s);
const app = $('#app');
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const inr = (x) => x == null ? '' : '₹' + Math.round(x).toLocaleString('en-IN');
const dshort = (iso) => iso ? new Date(iso + 'T00:00').toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }) : '';
const dlong = (iso) => iso ? new Date(iso + 'T00:00').toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }) : '';
const DEMO_TODAY = '2026-12-17';
let today = localStorage.getItem('onekosh_today') || DEMO_TODAY;
let S = null; // last /api/state

// ------------------------------------------------------------------ icons
const P = {
  home: '<path d="M4,11 L12,4.5 L20,11 V20 H4 Z"/><path d="M10,20 V15 H14 V20"/>',
  assets: '<rect x="4" y="5" width="16" height="11" rx="1.5"/><path d="M2,19 H22"/>',
  payments: '<path d="M4,12 A8,8 0 0 1 18.5,7.5 M20,12 A8,8 0 0 1 5.5,16.5"/><path d="M19,3.5 V7.8 H14.7 M5,20.5 V16.2 H9.3"/>',
  vault: '<rect x="4" y="10" width="16" height="10" rx="2"/><path d="M8,10 V7 A4,4 0 0 1 16,7 V10"/><circle cx="12" cy="15" r="1.4" fill="currentColor"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="M20,20 L16,16"/>',
  arrow: '<path d="M5,12 H19 M13,6 L19,12 L13,18"/>',
  back: '<path d="M15,5 L8,12 L15,19"/>',
  cal: '<rect x="4" y="5" width="16" height="15" rx="2"/><path d="M4,10 H20 M9,3 V7 M15,3 V7"/>',
  plus: '<path d="M12,5 V19 M5,12 H19"/>',
  chev: '<path d="M9,5 L16,12 L9,19"/>',
  bolt: '<path d="M13,2.5 L5,13.5 H11 L10,21.5 L19,9.5 H13 Z"/>',
  wifi: '<path d="M3,9.5 C8,5 16,5 21,9.5 M6,12.8 C9.5,9.8 14.5,9.8 18,12.8 M9,16 C10.8,14.6 13.2,14.6 15,16"/><circle cx="12" cy="19" r="1.2"/>',
  music: '<path d="M9,18 V5.5 L19,3.5 V16"/><circle cx="6.5" cy="18" r="2.5"/><circle cx="16.5" cy="16" r="2.5"/>',
  play: '<rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="M10,9 L15,12 L10,15 Z"/>',
  phone: '<rect x="7" y="2.5" width="10" height="19" rx="2.2"/><path d="M10.5,18.5 H13.5"/>',
  flame: '<path d="M12,21 C8,21 6,18 6,15 C6,11 10,9 10,5 C13,7 14,9 14,11 C15,10 15.5,9 15.5,8 C17.5,10 18,12.5 18,15 C18,18 16,21 12,21 Z"/>',
  car: '<path d="M3,15 L5,9.5 C5.6,8 6.5,7 8.2,7 H15.8 C17.5,7 18.4,8 19,9.5 L21,15 V18 H3 Z"/><circle cx="7.5" cy="18" r="2"/><circle cx="16.5" cy="18" r="2"/>',
  shield: '<path d="M12,3 L20,6 V11.5 C20,16 16.5,19.5 12,21 C7.5,19.5 4,16 4,11.5 V6 Z"/><path d="M9,12 L11,14 L15,10"/>',
  cloud: '<path d="M7,18 H17.5 C19.7,18 21,16.4 21,14.5 C21,12.6 19.6,11.1 17.8,11 C17.3,8 15,6 12,6 C9.2,6 7,7.9 6.4,10.5 C4.4,10.8 3,12.4 3,14.3 C3,16.3 4.7,18 7,18 Z"/>',
  tag: '<path d="M3,12 V4 H11 L21,14 L13,22 Z"/><circle cx="7.5" cy="8.5" r="1.5"/>',
  gift: '<rect x="3" y="8" width="18" height="5" rx="1"/><path d="M5,13 V21 H19 V13 M12,8 V21 M12,8 C10,4 6,5 7.5,8 M12,8 C14,4 18,5 16.5,8"/>',
  wrench: '<path d="M14.5,5.5 A4.5,4.5 0 0 0 19,12 L20.5,13.5 L13.5,20.5 L4,11 L11,4 L12.5,5.5 A4.5,4.5 0 0 0 14.5,5.5 Z"/>',
  gear: '<circle cx="12" cy="12" r="3"/><path d="M12,2 V5 M12,19 V22 M2,12 H5 M19,12 H22 M4.9,4.9 L7,7 M17,17 L19.1,19.1 M4.9,19.1 L7,17 M17,7 L19.1,4.9"/>',
  lock: '<rect x="4" y="10" width="16" height="10" rx="2"/><path d="M8,10 V7 A4,4 0 0 1 16,7 V10"/>',
  box: '<path d="M3,7 L12,3 L21,7 V17 L12,21 L3,17 Z"/><path d="M3,7 L12,11 L21,7 M12,11 V21"/>',
  washer: '<rect x="4" y="3" width="16" height="18" rx="2"/><path d="M4,7 H20"/><circle cx="12" cy="14" r="4.2"/>',
  laptop: '<rect x="5" y="5" width="14" height="10" rx="1.2"/><path d="M2,19 H22 L20,15 H4 Z"/>',
  fridge: '<rect x="6" y="2.5" width="12" height="19" rx="2"/><path d="M6,10 H18 M9,5.5 V8 M9,12.5 V16"/>',
  tv: '<rect x="3" y="5" width="18" height="12" rx="1.5"/><path d="M9,21 H15 M12,17 V21"/>',
  fan: '<circle cx="12" cy="12" r="2"/><path d="M12,10 C12,5 14,3 16,4 C17,6 14,9 12,10 M14,12.5 C18.5,14.5 19.5,17 18,18.5 C16,18.5 14.5,15 14,12.5 M10,12.5 C6,15 3.5,14.5 3.5,12.5 C4.5,10.5 8,11 10,12.5"/>',
  drop: '<path d="M12,3 C12,3 5,11 5,15 A7,7 0 0 0 19,15 C19,11 12,3 12,3 Z"/>',
  ac: '<rect x="2.5" y="6" width="19" height="8" rx="2"/><path d="M6,11 H18 M8,17 C8,19 6,19 6,21 M12,17 V21 M16,17 C16,19 18,19 18,21"/>',
};
const icon = (k, size = 20, color = 'currentColor', sw = 1.8) =>
  `<svg width="${size}" height="${size}" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="${color}" stroke-width="${sw}" stroke-linecap="round" stroke-linejoin="round">${P[k] || P.box}</svg>`;
const CAT_ICON = { washing_machine: 'washer', laptop: 'laptop', refrigerator: 'fridge', smartphone: 'phone', television: 'tv', car: 'car',
  ceiling_fan: 'fan', water_purifier: 'drop', air_conditioner: 'ac', kettle: 'flame', pressure_cooker: 'flame', electric_iron: 'bolt',
  mixer_grinder: 'bolt', scooter: 'car' };
const SERVICE_ICON = { internet: 'wifi', electricity: 'bolt', music: 'music', video: 'play', mobile: 'phone', gas: 'flame', loan: 'car',
  insurance: 'shield', cloud: 'cloud' };
const TINT = [['#E4E8F2', '#24386B'], ['#F5E6C8', '#7A5418'], ['#DDE8E2', '#2F5D50'], ['#F4DEDA', '#8E2A2B']];
const tint = (s) => TINT[[...String(s)].reduce((a, c) => a + c.charCodeAt(0), 0) % TINT.length];
const LANG_FONT = (t) => /[஀-௿]/.test(t) ? 'தமிழ்' : /[઀-૿]/.test(t) ? 'ગુજરાતી' : /[ऀ-ॿ]/.test(t) ? (/[ळ]|आहे|तुम|झाले|देय|मधून/.test(t) ? 'मराठी' : 'हिन्दी') : 'EN';
const dots = '<span class="dot d1"></span><span class="dot d2"></span><span class="dot d3"></span><span class="dot d4"></span>';
const orn = (t, right = '') => `<div class="orn"><span class="ln"></span><svg width="14" height="14" viewBox="0 0 16 16" aria-hidden="true"><path d="M8,1 L10,6 L15,8 L10,10 L8,15 L6,10 L1,8 L6,6 Z" fill="#B4453A"/></svg><h2 class="h2">${t}</h2><svg width="14" height="14" viewBox="0 0 16 16" aria-hidden="true"><path d="M8,1 L10,6 L15,8 L10,10 L8,15 L6,10 L1,8 L6,6 Z" fill="#B4453A"/></svg><span class="ln r"></span>${right}</div>`;
const pillFor = (d) => d < 0 ? `<span class="pill grey">Expired</span>` : d <= 7 ? `<span class="pill red">${d} day${d === 1 ? '' : 's'} left</span>` : d <= 30 ? `<span class="pill gold">${d} days left</span>` : `<span class="pill green">Till ${dshort(addDays(today, d))}</span>`;
function addDays(iso, n) { const d = new Date(iso + 'T00:00'); d.setDate(d.getDate() + n); return d.toISOString().slice(0, 10); }

function toast(msg) { const t = $('#toast'); t.textContent = msg; t.hidden = false; clearTimeout(toast._t); toast._t = setTimeout(() => (t.hidden = true), 2600); }
function sheet(html) { const s = $('#sheet'); s.innerHTML = `<div class="panel" role="dialog" aria-modal="true">${html}</div>`; s.hidden = false; }
function closeSheet() { $('#sheet').hidden = true; $('#sheet').innerHTML = ''; }
$('#sheet').addEventListener('click', (e) => { if (e.target.id === 'sheet') closeSheet(); });

// ------------------------------------------------------------------ hero + nav
const dateChip = () => `<button class="datechip" data-act="date" aria-label="Change the demo date">${icon('cal', 14)} ${dshort(today)}</button>`;
const tabHero = (img, hindi, title, back = false) => `<div class="hero tab"><img src="./art/${img}.webp" alt="" width="1170" height="780">${back ? `<button class="backbtn" data-act="back" aria-label="Back">${icon('back', 18)}</button>` : ''}<div class="band"><span>${hindi}</span><b>✦</b><span>${title}</span></div>${dateChip()}</div>`;

function renderNav(route) {
  const t = (k, label) => `<button class="tab ${route === k ? 'on' : ''}" data-go="${k}" ${route === k ? 'aria-current="page"' : ''}>${icon(k, 26)}${label}</button>`;
  $('#nav').innerHTML = `<div class="body"></div><img class="art" src="./art/nav-bar.webp" alt="">
    <div class="tabs">${t('home', 'Home')}${t('assets', 'Assets')}<button class="tab addlbl ${route === 'add' ? 'on' : ''}" data-go="add" tabindex="-1" aria-hidden="true">Add</button>${t('payments', 'Payments')}${t('vault', 'Vault')}</div>
    <button class="plus ${route === 'add' ? 'on' : ''}" data-go="add" aria-label="Add and sources">${icon('plus', 26, '#FBEACB', 2.6)}</button>`;
}

// ------------------------------------------------------------------ data
async function loadState() { S = await api(`/api/state?today=${today}`); return S; }

// ------------------------------------------------------------------ screens
const screens = {};

screens.home = async () => {
  const s = await loadState();
  const qs = s.questions;
  const urgent = s.alerts.slice(0, 5);
  const firstName = 'Anil';
  return `
  <div class="hero home"><img src="./art/home.webp" alt="A family and a repair technician look at a phone together, surrounded by household appliances and tools, in Indian folk-art style." width="1170" height="1599">
    <div class="band"><span class="brand">OneKosh</span><span class="tag"><b>✦</b> Buy · Track · Repair <b>✦</b></span></div>
    <form data-form="search" role="search"><label class="sr" for="q">Ask OneKosh anything, in any language</label>${icon('search', 16, '#8E2A2B', 2.4)}<input id="q" name="q" type="search" placeholder="Ask about your things…" autocomplete="off"><button aria-label="Search">${icon('arrow', 13, '#FFF8EA', 3)}</button></form>
    ${dateChip()}</div>
  <div class="wrap">
    <div class="chips">${['Mere laptop ki warranty?', 'அடுத்த மாத கட்டணங்கள்', 'khana order coupon', 'माझे बिल कधी आहे?', 'મારું વીજળી બિલ'].map((q) => `<button class="chip" data-q="${esc(q)}">${esc(q)}</button>`).join('')}</div>
    <p class="small muted" style="margin:-8px 0 0;text-align:center">Ask in any of 22 Indian languages · powered by Param 2</p>
    <div class="between"><div><div style="font:400 26px/1.1 var(--serif)">नमस्ते, ${firstName}</div><div class="small muted">${s.counts.kept} messages understood · ${s.counts.items} things tracked · nothing typed</div></div>
      <button class="btn ghost sm" data-go="privacy" aria-label="Privacy and settings">${icon('lock', 16)}</button></div>
    ${qs.length ? `${orn('Needs your OK')}${qs.slice(0, 2).map(questionCard).join('')}${qs.length > 2 ? `<button class="btn ghost sm" data-go="assets">${qs.length - 2} more question${qs.length > 3 ? 's' : ''}</button>` : ''}` : ''}
    ${urgent.length ? `${orn('For you today')}<div style="display:flex;flex-direction:column;gap:8px">${urgent.map(alertRow).join('')}</div>${s.alerts.length > 5 ? `<button class="btn ghost sm" data-go="automations">All ${s.alerts.length} alerts and automations</button>` : ''}` : ''}
    ${orn('Quick Access')}
    <div class="qa">
      ${[['assets', 'shield', 'Warranties'], ['payments', 'payments', 'Autopay'], ['coupons', 'gift', 'Coupons'], ['repair', 'wrench', 'Repair'], ['automations', 'gear', 'Automations'], ['vault', 'vault', 'My Vault']]
        .map(([g, ic, l]) => `<button data-go="${g}">${dots}${icon(ic, 30, '#8E2A2B', 1.6)}<span>${l}</span></button>`).join('')}
    </div>
    <div class="card">${dots}
      <div class="between"><span style="font-weight:600;font-size:16px">Due this week</span><span class="num" style="font-size:18px;font-weight:700">${inr(s.totals.this_week)}</span></div>
      ${s.this_week.length ? s.this_week.map((r) => payRow(r, true)).join('') : '<p class="muted">Nothing due in the next 7 days.</p>'}
      <button class="btn ghost full sm" style="margin-top:6px" data-go="payments">All payments · ${inr(s.totals.monthly)} a month</button>
    </div>
    ${orn('Recently found', '<button class="btn ghost sm" data-go="vault">See all</button>')}
    <div class="list">${s.recent.slice(0, 5).map(msgRow).join('')}</div>
    <div class="kolam"></div>
    <p class="small muted" style="text-align:center;margin:0">Only masked text reaches Param 2. Nothing is shared without your consent.</p>
  </div>`;
};

function questionCard(q) {
  return `<div class="card q">${dots}<div class="kick">${q.kind === 'item' ? 'What did you buy?' : 'New pattern found'} · confidence ${Math.round(q.confidence * 100)}%</div>
    <div style="font-weight:600;font-size:16px;margin-top:2px">${esc(q.title)}</div><div class="small muted">${esc(q.body)}</div>
    <div class="opts">${q.options.map((o) => `<button class="btn sm ${o.v === 'none' || o.v === 'no' || o.v === 'other' ? 'ghost' : ''}" data-answer="${esc(q.id)}" data-v="${esc(o.v)}">${esc(o.label)}</button>`).join('')}</div></div>`;
}

function alertRow(a) {
  const go = a.kind === 'item' ? `data-go="item/${a.ref}"` : a.kind === 'coupon' ? 'data-go="coupons"' : a.kind === 'recurring' || a.kind === 'trial' || a.kind === 'service' ? 'data-go="payments"' : a.kind === 'msg' ? `data-msg="${a.ref}"` : '';
  return `<button class="alert ${a.severity}" ${go}><span class="bar"></span><span class="grow"><span class="code">${a.code}</span><br><b>${esc(a.title)}</b><br><span class="small muted">${esc(a.body)}</span></span></button>`;
}

function payRow(r, compact = false) {
  const [bg, fg] = tint(r.merchant);
  const nd = Math.round((new Date(r.next_date) - new Date(today)) / 864e5);
  return `<div class="li" style="padding:10px 0;${compact ? '' : 'padding:12px 14px;'}"><span class="ic" style="background:${bg}">${icon(SERVICE_ICON[r.service] || 'payments', 20, fg)}</span>
    <span class="grow"><span class="t">${esc(r.merchant)}</span><br><span class="s">${r.every === 'year' ? 'Yearly · ' : ''}${nd === 0 ? 'today' : dshort(r.next_date)}${r.is_bill ? ' · bill' : r.is_emi ? ' · EMI' : ''}${r.price_rise ? ' · price up' : ''}</span></span>
    <span style="text-align:right"><span class="num" style="font-weight:600">${inr(r.amount)}</span>${compact ? '' : `<br><span class="pill ${r.kind === 'confirmed' ? 'green' : 'gold'}">${r.kind === 'confirmed' ? 'Confirmed' : 'Inferred'}</span>`}</span></div>`;
}

const TYPE_LABEL = { purchase: 'Purchase', subscription: 'Subscription', emi: 'EMI', bill: 'Bill', refund: 'Refund', autopay_failed: 'Autopay failed', trial_started: 'Free trial', renewal_notice: 'Renewal', warranty_registered: 'Warranty', order_shipped: 'Delivery', coupon: 'Coupon', giftcard_used: 'Gift card', other: 'Other' };
function msgRow(m) {
  const lang = LANG_FONT(m.text);
  return `<button class="li" data-msg="${m.id}"><span class="ic" style="background:#F5E6C8">${icon(m.source === 'email' ? 'box' : m.source === 'notif' ? 'phone' : 'tag', 18, '#7A5418')}</span>
    <span class="grow"><span class="t">${esc(m.subject || (m.merchant ? m.merchant : TYPE_LABEL[m.type]))}</span><br><span class="s">${TYPE_LABEL[m.type] || m.type} · ${m.source.toUpperCase()} · ${dshort(m.ts.slice(0, 10))}${m.amount ? ' · ' + inr(m.amount) : ''}</span></span><span class="lang">${lang}</span></button>`;
}

screens.assets = async (arg) => {
  const s = await loadState();
  const f = arg || 'all';
  const items = s.items.filter((i) => f === 'all' || (f === 'soon' && i.days_left >= 0 && i.days_left <= 30) || (f === 'active' && i.days_left > 30) || (f === 'expired' && i.days_left < 0));
  const c = (k, l, n) => `<button class="chip ${f === k ? 'on' : ''}" data-go="assets/${k}">${l} ${n}</button>`;
  const total = s.items.reduce((a, i) => a + (i.price || 0), 0);
  return `${tabHero('assets', 'संपत्ति', 'Assets')}<div class="wrap">
    <div class="stat3"><div><b>${s.items.length}</b><span class="small muted">things found</span></div><div><b>${s.items.filter((i) => i.days_left >= 0).length}</b><span class="small muted">under warranty</span></div><div><b>${total >= 100000 ? '₹' + (total / 100000).toFixed(1) + 'L' : inr(total)}</b><span class="small muted">tracked value</span></div></div>
    <div class="chips">${c('all', 'All', s.items.length)}${c('soon', 'Ending soon', s.items.filter((i) => i.days_left >= 0 && i.days_left <= 30).length)}${c('active', 'Active', s.items.filter((i) => i.days_left > 30).length)}${c('expired', 'Expired', s.items.filter((i) => i.days_left < 0).length)}</div>
    ${s.questions.filter((q) => q.kind === 'item').map(questionCard).join('')}
    <div style="display:flex;flex-direction:column;gap:10px">${items.map(itemCard).join('') || '<p class="muted">Nothing here.</p>'}</div>
    <button class="btn ghost full" data-go="add">${icon('plus', 16)} Add something by hand</button>
  </div>`;
};

function itemCard(it) {
  const [bg, fg] = tint(it.category);
  return `<button class="card plain" style="text-align:left;display:flex;flex-direction:column;gap:10px;width:100%" data-go="item/${it.id}">
    <span class="row"><span class="ic" style="background:${bg};box-shadow:inset 0 0 0 3px ${bg},inset 0 0 0 4px ${fg}">${icon(CAT_ICON[it.category] || 'box', 22, fg, 1.6)}</span>
    <span class="grow"><b style="font-size:15.5px">${esc(it.category_name)}</b> <span class="small muted">${esc(it.category_hi)}</span><br><span class="s small muted">${esc(it.name)}${it.price ? ' · ' + inr(it.price) : ''}</span></span>${pillFor(it.days_left)}</span>
    ${it.days_left >= 0 && it.days_left <= 30 ? `<span class="row" style="padding:8px 12px;border-radius:12px;background:#FBF2DF;border:1px solid #E9D6A9"><b class="num" style="font-size:28px;color:${it.days_left <= 7 ? '#B23A25' : '#7A5418'};line-height:1">${it.days_left}</b><span class="small"><b>days left</b> to claim · claim pack ready</span></span>` : ''}
    ${it.return_by && new Date(it.return_by) >= new Date(today) ? `<span class="pill red">Return by ${dshort(it.return_by)}</span>` : ''}
    <span class="between small muted" style="border-top:1px dashed var(--line);padding-top:8px"><span>Bought ${dlong(it.bought)} · ${esc(it.store)}</span><span>${it.warranty_typical ? 'typical warranty' : it.sources.length + ' source' + (it.sources.length > 1 ? 's' : '')}</span></span></button>`;
}

screens.item = async (id) => {
  const s = await loadState();
  const it = s.items.find((i) => i.id === id);
  if (!it) return `${tabHero('assets', 'संपत्ति', 'Assets', true)}<div class="wrap"><p>Item not found.</p></div>`;
  const msgs = await Promise.all(it.sources.map((m) => api(`/api/message/${m}?today=${today}`).catch(() => null)));
  const consents = await api('/api/consents');
  const given = consents.find((c) => c.item_id === it.id && !c.withdrawn_at);
  return `${tabHero('assets', 'संपत्ति', 'Assets', true)}<div class="wrap">
    <div class="card">${dots}<div class="between"><div><div class="kick">${esc(it.category_name)} · ${esc(it.category_hi)}</div><div style="font-size:18px;font-weight:600">${esc(it.name)}</div></div>${pillFor(it.days_left)}</div>
      <div class="small muted" style="margin-top:6px">Bought ${dlong(it.bought)} at ${esc(it.store)}${it.price ? ' for ' + inr(it.price) : ''}</div>
      <div style="margin-top:10px">Warranty: <b>${it.warranty_months} months</b>, until <b>${dlong(it.warranty_ends)}</b> ${it.warranty_typical ? '<span class="pill gold">typical, check your card</span>' : '<span class="pill green">from your invoice</span>'}</div>
      ${it.return_by ? `<div style="margin-top:6px">Return window: until <b>${dlong(it.return_by)}</b></div>` : ''}
      ${it.care.map((c) => `<div class="small" style="margin-top:6px">${icon('wrench', 14)} ${esc(c.task)} · next ${dshort(c.next_due)}</div>`).join('')}
    </div>
    <button class="btn full" data-go="repair/${it.id}">${icon('wrench', 16, '#FFF8EA')} Something wrong? Get help</button>
    <div class="card plain"><div class="kick">Claim pack</div><div class="small muted">Everything you need for a warranty claim, found automatically:</div>
      <ul style="margin:8px 0 0;padding-left:18px">${msgs.filter(Boolean).map((m) => `<li><button class="btn ghost sm" style="margin:3px 0" data-msg="${m.id}">${esc(m.subject || TYPE_LABEL[m.type])} · ${m.source}</button></li>`).join('')}<li class="small">Serial number: add from the sticker</li></ul></div>
    <div class="card plain"><div class="kick">Register with the brand</div>
      ${given ? `<p class="small">Shared with <b>${esc(given.party)}</b> on ${new Date(given.given_at * 1000).toLocaleDateString('en-IN')}: ${given.fields.join(', ')}. <button class="btn ghost sm" data-withdraw="${given.id}">Withdraw</button></p>`
        : `<p class="small muted">Share this purchase with ${esc(it.brand || 'the manufacturer')} so the warranty is on their records. You choose what goes.</p><button class="btn ghost sm" data-consent="${it.id}" data-party="${esc(it.brand || it.store)}">Review and share</button>`}</div>
    <details class="card plain"><summary class="kick">Why OneKosh thinks this</summary><p class="small">Param 2 matched the item text to <b>${esc(it.category_name)}</b> with similarity ${it.confidence}. Dates and warranty come from the lines shown in the sources above; the end date is plain arithmetic.</p></details>
  </div>`;
};

screens.payments = async () => {
  const s = await loadState();
  const groups = { loan: 'Loans and EMIs', utilities: 'Utilities', insurance: 'Insurance', subs: 'Subscriptions' };
  const g = (r) => r.is_emi ? 'loan' : r.service === 'insurance' ? 'insurance' : ['electricity', 'gas', 'internet', 'mobile'].includes(r.service) || r.is_bill ? 'utilities' : 'subs';
  const sums = {}; s.recurring.forEach((r) => { sums[g(r)] = (sums[g(r)] || 0) + r.monthly; });
  const colors = { loan: '#24386B', utilities: '#2F5D50', insurance: '#A87B2D', subs: '#B93A26' };
  const tot = s.totals.monthly || 1;
  const trials = s.trials.filter((t) => t.days_left >= 0);
  return `${tabHero('payments', 'भुगतान', 'Payments')}<div class="wrap">
    <div class="card">${dots}<div class="between"><div><div class="small muted">Every month</div><div class="num" style="font-size:32px;font-weight:700;line-height:1.1">${inr(s.totals.monthly)}</div><div class="small muted">across ${s.recurring.length} recurring payments · ${inr(s.totals.yearly)} a year</div></div>
      <div style="display:flex;flex-direction:column;gap:6px;align-items:flex-end"><span class="pill red">${inr(s.totals.this_week)} this week</span>${s.questions.filter((q) => q.kind === 'recurring').length ? `<span class="pill gold">${s.questions.filter((q) => q.kind === 'recurring').length} new found</span>` : ''}</div></div></div>
    ${s.questions.filter((q) => q.kind === 'recurring').map(questionCard).join('')}
    ${s.alerts.filter((a) => ['S3', 'S4', 'S5', 'S7', 'S6'].includes(a.code)).map(alertRow).join('')}
    <div class="card plain"><h2 class="h2">Where it goes</h2><div class="bar4" style="margin:10px 0" role="img" aria-label="Spending split">${Object.keys(groups).filter((k) => sums[k]).map((k) => `<span style="width:${(sums[k] / tot * 100).toFixed(1)}%;background:${colors[k]}"></span>`).join('')}</div>
      ${Object.keys(groups).filter((k) => sums[k]).map((k) => `<div class="between" style="padding:7px 0;border-bottom:1px dashed var(--line)"><span class="row"><span style="width:10px;height:10px;border-radius:3px;background:${colors[k]}"></span>${groups[k]}</span><span class="muted small">${Math.round(sums[k] / tot * 100)}%</span><b class="num">${inr(sums[k])}</b></div>`).join('')}</div>
    <div class="kolam"></div><h2 class="h2">Coming up</h2>
    <div class="list">${s.recurring.map((r) => payRow(r)).join('')}</div>
    ${trials.length ? `<h2 class="h2">Free trials</h2><div class="list">${trials.map((t) => `<div class="li"><span class="ic" style="background:#F6DCD5">${icon('music', 20, '#8E2A2B')}</span><span class="grow"><span class="t">${esc(t.merchant)}</span><br><span class="s">Trial ends ${dshort(t.ends)} · then ${inr(t.amount)}/month</span></span><span class="pill red">${t.days_left} days</span></div>`).join('')}</div>` : ''}
    ${s.emis.map((e) => `<div class="card plain"><div class="kick">EMI · ${esc(e.lender)}</div><div style="font-weight:600;font-size:16px">${esc(e.name)}</div>
      <div class="stat3" style="margin-top:10px"><div><b class="num">${inr(e.emi)}</b><span class="small muted">next ${dshort(e.next_date)}</span></div><div><b>${e.paid}/${e.tenure}</b><span class="small muted">EMIs paid</span></div><div><b class="num">${inr(e.interest_left)}</b><span class="small muted">interest left</span></div></div>
      <p class="small muted" style="margin:8px 0 0">Interest paid so far ${inr(e.interest_paid)} at ${e.rate}% on ${inr(e.principal)}.</p></div>`).join('')}
    ${s.no_cost_emi.map((n) => `<div class="card p2"><div class="kick">"No-cost" EMI check</div><div style="font-weight:600;font-size:16px;margin-top:4px">Your phone's no-cost EMI costs ${inr(n.extra)} more</div><div class="small" style="opacity:.85;margin-top:4px">${n.months} × ${inr(n.instalment)} + ${inr(n.fee)} fee = ${inr(n.months * n.instalment + n.fee)}, for a ${inr(n.price)} price (${n.pct}% extra).</div></div>`).join('')}
    <div id="coupons"></div>${couponsBlock(s)}
    <p class="small muted">OneKosh only keeps track. It can't pay, cancel or change anything. <b>Confirmed</b>: a receipt or statement says so. <b>Inferred</b>: it repeats on a pattern.</p>
  </div>`;
};

function couponsBlock(s) {
  const act = s.coupons.filter((c) => c.status === 'active');
  const old = s.coupons.filter((c) => c.status !== 'active');
  const row = (c) => `<div class="li"><span class="ic" style="background:${c.kind === 'gift_card' ? '#F5E6C8' : '#DDE8E2'}">${icon(c.kind === 'gift_card' ? 'gift' : 'tag', 20, c.kind === 'gift_card' ? '#7A5418' : '#2F5D50')}</span>
    <span class="grow"><span class="t">${inr(c.balance)} ${esc(c.merchant)}</span><br><span class="s">${c.kind.replace('_', ' ')}${c.balance !== c.value ? ` · was ${inr(c.value)}` : ''}${c.min_order ? ` · min ${inr(c.min_order)}` : ''} · ${c.status === 'active' ? 'till ' + dshort(c.valid_till) : c.status}</span></span>
    ${c.status === 'active' ? `<span style="display:flex;flex-direction:column;gap:4px;align-items:flex-end">${c.days_left <= 7 ? `<span class="pill red">${c.days_left}d</span>` : ''}${c.has_code ? `<button class="btn sm gold" data-code="${c.id}">Show code</button>` : ''}<button class="btn sm ghost" data-used="${c.id}">Used</button></span>` : `<span class="pill grey">${c.status}</span>`}</div>`;
  return `${orn('Coupons & gift cards')}<div class="card">${dots}<div class="between"><div><div class="num" style="font-size:26px;font-weight:700">${inr(s.totals.coupon_value)}</div><div class="small muted">in ${s.totals.coupon_count} gift cards and coupons, found in your messages</div></div>${icon('gift', 34, '#8E2A2B', 1.5)}</div></div>
    <div class="list">${act.map(row).join('') || '<p class="muted" style="padding:12px">No active coupons.</p>'}</div>
    ${old.length ? `<details><summary class="small muted">Expired or used (${old.length})</summary><div class="list" style="margin-top:8px">${old.map(row).join('')}</div></details>` : ''}
    <p class="small muted" style="margin:0">Codes are stored encrypted and hidden. Param 2 only ever sees <span class="code">[CODE]</span>.</p>`;
}

screens.coupons = async () => { const h = await screens.payments(); setTimeout(() => $('#coupons')?.scrollIntoView({ behavior: 'smooth' }), 60); return h; };

screens.vault = async (arg) => {
  const type = arg || '';
  const r = await api(`/api/messages?today=${today}${type ? '&type=' + type : ''}`);
  const chip = (k, l, n) => `<button class="chip ${type === k ? 'on' : ''}" data-go="vault/${k}">${l}${n != null ? ' ' + n : ''}</button>`;
  return `${tabHero('vault', 'तिजोरी', 'Vault')}<div class="wrap">
    <form data-form="search" class="row"><label class="sr" for="vq">Search your vault</label><input class="input" id="vq" name="q" type="search" placeholder="Search everything · खोजें · தேடு"><button class="btn" aria-label="Search">${icon('search', 18, '#FFF8EA')}</button></form>
    <div class="chips">${chip('', 'All', null)}${Object.entries(r.types).sort((a, b) => b[1] - a[1]).map(([k, n]) => chip(k, TYPE_LABEL[k] || k, n)).join('')}</div>
    ${r.duplicates.length ? r.duplicates.map((d) => `<div class="card p2"><div class="kick">Possible duplicate</div><div style="font-weight:600;margin-top:4px">The same invoice is saved twice</div><div class="small" style="opacity:.85">${esc(d.evidence)} · similarity ${d.score}</div><div class="row" style="margin-top:8px"><button class="btn sm gold" data-msg="${d.id}">See the copy</button></div></div>`).join('') : ''}
    <div class="list">${r.rows.slice(0, 80).map(msgRow).join('')}</div>
    <div class="card plain small"><b>Kept on your phone, never processed:</b> ${r.dropped.length} messages (${Object.entries(r.dropped.reduce((a, d) => (a[d.reason] = (a[d.reason] || 0) + 1, a), {})).map(([k, v]) => `${v} ${k === 'otp' ? 'OTPs' : 'personal chats'}`).join(', ')}).</div>
  </div>`;
};

screens.add = async () => {
  const s = await loadState();
  const src = s.sources;
  const sw = (k, l, n) => `<div class="li"><span class="grow"><span class="t">${l}</span><br><span class="s">${n} messages read</span></span><button class="switch ${src[k] ? 'on' : ''}" data-source="${k}" role="switch" aria-checked="${src[k]}" aria-label="${l}"></button></div>`;
  return `${tabHero('add', 'जोड़ें', 'Add')}<div class="wrap">
    <div class="card">${dots}<div class="kick">Automatic · nothing to type</div><div style="font-size:16px;font-weight:600">${s.counts.kept} messages understood · ${s.counts.items} things · ${s.counts.recurring} payments</div><div class="small muted">Demo feed for the fictional Kulkarni family. On a phone, the same pipeline reads real SMS and email with your permission.</div></div>
    <div class="list">${sw('sms', 'Bank and UPI SMS', s.counts.by_source.sms || 0)}${sw('notif', 'Payment app notifications', s.counts.by_source.notif || 0)}${sw('email', 'Order and invoice emails', s.counts.by_source.email || 0)}</div>
    ${orn('Try it live')}
    <form class="card plain" data-form="paste" style="display:flex;flex-direction:column;gap:8px"><label class="kick" for="paste">Paste any SMS or email, in any language</label>
      <textarea class="input" id="paste" name="text" placeholder="e.g. आपके खाते XX4821 से 17-12-26 को SHARMA ELECTRONICS पर ₹2,999 डेबिट हुए"></textarea>
      <button class="btn">Read it with Param 2</button><div id="pasteOut"></div></form>
    <form class="card plain" data-form="manual" style="display:flex;flex-direction:column;gap:8px"><label class="kick" for="mt">Or add something by hand: two words in any language</label>
      <input class="input" id="mt" name="text" placeholder="prestige cooker · पंखा · மிக்ஸி"><button class="btn ghost">Find the category</button><div id="manualOut"></div></form>
  </div>`;
};

screens.search = async (q) => {
  q = decodeURIComponent(q || '');
  let r;
  try { r = await api(`/api/search?q=${encodeURIComponent(q)}&today=${today}`); } catch (e) { return `${tabHero('vault', 'खोज', 'Search', true)}<div class="wrap"><div class="err">${esc(e.message)}</div></div>`; }
  const st = r.structured;
  let top = '';
  if (st?.type === 'payments') top = `<div class="card">${dots}<div class="kick">${st.rows.length} payments ${st.window.replace('_', ' ')}</div><div class="num" style="font-size:26px;font-weight:700">${inr(st.total)}</div>${st.rows.map((x) => payRow(x, true)).join('')}</div>`;
  if (st?.type === 'warranty' && st.item) { const it = st.item; top = `<button class="card" style="text-align:left;width:100%" data-go="item/${it.id}">${dots}<div class="kick">${esc(it.category_name)}</div><div style="font-size:17px;font-weight:600">${esc(it.name)}</div><div style="margin-top:6px">Warranty ends <b>${dlong(it.warranty_ends)}</b> ${pillFor(it.days_left)}</div></button>`; }
  if (st?.type === 'coupons') top = `<div class="card">${dots}<div class="kick">You have ${st.rows.length} active coupons and gift cards</div>${st.rows.slice(0, 4).map((c) => `<div class="between" style="padding:6px 0"><span>${esc(c.merchant)}</span><b>${inr(c.balance)}</b></div>`).join('')}<button class="btn ghost sm" data-go="coupons">Open coupons</button></div>`;
  if (st?.type === 'emi') top = st.rows.map((e) => `<div class="card">${dots}<div class="kick">EMI</div><b>${esc(e.name)}</b><div>${inr(e.emi)} on ${dshort(e.next_date)} · ${e.paid}/${e.tenure} paid</div></div>`).join('');
  if (st?.type === 'repair') top = `<button class="btn full" data-go="repair/?p=${encodeURIComponent(q)}">${icon('wrench', 16, '#FFF8EA')} Open the repair helper</button>`;
  const res = r.results.map((x) => {
    const o = x.obj;
    const meta = `<span class="pill grey">${x.kind}</span> <span class="small muted">similarity ${x.score}</span>`;
    if (x.kind === 'item') return `<button class="li" data-go="item/${o.id}"><span class="grow"><span class="t">${esc(o.category_name)} · ${esc(o.name)}</span><br><span class="s">Warranty till ${dlong(o.warranty_ends)}</span><br>${meta}</span></button>`;
    if (x.kind === 'recurring') return `<button class="li" data-go="payments"><span class="grow"><span class="t">${esc(o.merchant)} · ${inr(o.amount)}</span><br><span class="s">Next ${dshort(o.next_date)}</span><br>${meta}</span></button>`;
    if (x.kind === 'coupon') return `<button class="li" data-go="coupons"><span class="grow"><span class="t">${esc(o.merchant)} ${o.kind.replace('_', ' ')} · ${inr(o.balance)}</span><br><span class="s">Till ${dshort(o.valid_till)}</span><br>${meta}</span></button>`;
    return `<button class="li" data-msg="${o.id}"><span class="grow"><span class="t">${esc(o.subject || o.merchant || TYPE_LABEL[o.type])}</span><br>${x.answer_line ? `<span class="s" style="border-left:2px solid var(--gold);padding-left:6px;display:inline-block;margin:3px 0;color:var(--ink)">${esc(x.answer_line)}</span><br>` : ''}${meta} <span class="lang">${LANG_FONT(o.text)}</span></span></button>`;
  }).join('');
  return `${tabHero('vault', 'खोज', 'Search', true)}<div class="wrap">
    <form data-form="search" class="row"><input class="input" name="q" type="search" value="${esc(q)}" aria-label="Search"><button class="btn" aria-label="Search">${icon('search', 18, '#FFF8EA')}</button></form>
    <div class="row small"><span class="pill indigo">intent: ${r.intent}</span>${r.time !== 'none' ? `<span class="pill indigo">time: ${r.time.replace('_', ' ')}</span>` : ''}<span class="muted">matched by Param 2</span></div>
    ${top}${r.confident ? '' : '<div class="card plain small">No confident match. Try asking differently, or one of the example questions on Home.</div>'}
    <div class="list">${res}</div></div>`;
};

screens.repair = async (arg) => {
  const [id, qs] = (arg || '').split('?');
  const pre = qs && qs.startsWith('p=') ? decodeURIComponent(qs.slice(2)) : '';
  const s = await loadState();
  const it = s.items.find((i) => i.id === id);
  if (pre) setTimeout(() => { const f = $('form[data-form=repair]'); if (f) f.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true })); }, 120);
  return `${tabHero('assets', 'मरम्मत', 'Repair', true)}<div class="wrap">
    <form class="card" data-form="repair" data-item="${id || ''}" style="display:flex;flex-direction:column;gap:8px">${dots}
      <label class="kick" for="prob">${it ? `What's wrong with your ${esc(it.category_name.toLowerCase())}?` : 'Describe the problem, in any language'}</label>
      <textarea class="input" id="prob" name="problem" placeholder="mixer chalte chalte band ho jata hai · fridge thanda nahi kar raha · வாஷிங் மெஷின் தண்ணீர் வெளியேறவில்லை">${esc(pre)}</textarea>
      <button class="btn">Find the fix</button></form><div id="repairOut"></div></div>`;
};

screens.automations = async () => {
  const [a, rules, s] = await Promise.all([api(`/api/automations?today=${today}`), api('/api/rules'), loadState()]);
  const G = { warranty: 'Warranties', payments: 'Subscriptions and autopays', emi: 'EMIs', coupons: 'Coupons and gift cards' };
  return `${tabHero('payments', 'स्वचालन', 'Automations', true)}<div class="wrap">
    <div class="card">${dots}<div class="kick">Reminds and prepares. Never pays or cancels.</div><div class="small muted">Each automation runs on your messages for ${dlong(today)}. Change the date with the calendar chip to watch them fire.</div></div>
    ${s.alerts.length ? `<h2 class="h2">Firing today (${s.alerts.length})</h2><div style="display:flex;flex-direction:column;gap:8px">${s.alerts.map(alertRow).join('')}</div>` : ''}
    ${orn('Write your own rule')}
    <form class="card plain" data-form="rule" style="display:flex;flex-direction:column;gap:8px"><label class="small muted" for="rs">In any language, e.g. "500 se upar wale subscription ka price badhe to batao"</label>
      <input class="input" id="rs" name="sentence" placeholder="Remind me a week before any warranty over ₹10,000 ends"><button class="btn">Make the rule</button><div id="ruleOut"></div></form>
    ${rules.map((r) => `<div class="li" style="background:var(--card);border:1px solid var(--line);border-radius:14px"><span class="grow"><span class="t">${esc(r.label)}</span><br><span class="s">"${esc(r.sentence)}"</span></span><button class="btn ghost sm" data-delrule="${r.id}">Remove</button></div>`).join('')}
    ${Object.entries(G).map(([g, label]) => `<h2 class="h2">${label}</h2><div class="list">${a.rows.filter((r) => r.group === g).map((r) => `<div class="li"><span class="pill indigo">${r.code}</span><span class="grow"><span class="t">${esc(r.name)}</span><br><span class="s">${r.fired ? r.fired + ' result' + (r.fired > 1 ? 's' : '') : 'Nothing right now'}</span></span><button class="switch ${r.on ? 'on' : ''}" data-auto="${r.code}" role="switch" aria-checked="${r.on}" aria-label="${esc(r.name)}"></button></div>`).join('')}</div>`).join('')}
  </div>`;
};

screens.privacy = async () => {
  const [p, c] = await Promise.all([api('/api/privacy'), api('/api/consents')]);
  const user = p.model_calls.filter((m) => !m.purpose.startsWith('proto'));
  return `${tabHero('vault', 'गोपनीयता', 'Privacy', true)}<div class="wrap">
    <div class="card">${dots}<div class="kick">One AI model: ${esc(p.model)}</div><div class="small">Messages are filtered on the phone first (OTPs and personal chats never leave it), then balances, account numbers, PAN, Aadhaar, phone numbers, emails and coupon codes are masked. Only that masked text is turned into Param 2 embeddings.</div></div>
    <h2 class="h2">Consents</h2>${c.length ? `<div class="list">${c.map((x) => `<div class="li"><span class="grow"><span class="t">${esc(x.party)}</span><br><span class="s">${esc(x.purpose)} · ${x.fields.join(', ')}${x.withdrawn_at ? ' · withdrawn' : ''}</span></span>${x.withdrawn_at ? '' : `<button class="btn ghost sm" data-withdraw="${x.id}">Withdraw</button>`}</div>`).join('')}</div>` : '<p class="small muted">You haven\'t shared anything with a manufacturer.</p>'}
    <h2 class="h2">What left your phone</h2><div class="list">${p.sent_log.slice(0, 25).map((l) => `<div class="li"><span class="grow"><span class="s">${new Date(l.ts * 1000).toLocaleString('en-IN')} · ${l.purpose} · ${l.n} text${l.n > 1 ? 's' : ''}</span><br><span class="small code" style="letter-spacing:0">${esc(l.sample)}</span></span></div>`).join('') || '<p class="small muted" style="padding:12px">Nothing new since the cache was built.</p>'}</div>
    <h2 class="h2">Param 2 calls</h2><div class="list">${user.concat(p.model_calls.filter((m) => m.purpose.startsWith('proto'))).map((m) => `<div class="li"><span class="grow"><span class="t">${m.purpose}</span><br><span class="s">${m.texts} texts · ${m.cache_hits} from cache</span></span></div>`).join('')}</div>
    <h2 class="h2">Settings</h2>
    <form class="card plain" data-form="server" style="display:flex;flex-direction:column;gap:8px"><label class="kick" for="srv">Server address</label><input class="input" id="srv" name="url" value="${esc(apiBase())}" placeholder="http://192.168.1.5:8000"><button class="btn ghost">Save</button></form>
    <button class="btn ghost full" data-go="eval">How well it works (evaluation)</button>
    <button class="btn full" data-act="wipe">Delete everything I added</button>
  </div>`;
};

screens.eval = async () => {
  const e = await api('/api/eval');
  if (!e.ready) return `${tabHero('vault', 'मूल्यांकन', 'Evaluation', true)}<div class="wrap"><p>Run <span class="code">python -m eval.run_eval</span> on the server first.</p></div>`;
  return `${tabHero('vault', 'मूल्यांकन', 'Evaluation', true)}<div class="wrap">
    <div class="card">${dots}<div class="kick">Real numbers from the test script · ${esc(e.generated || '')}</div><div class="small muted">${esc(e.note || '')}</div></div>
    <div class="list">${e.rows.map((r) => `<div class="li"><span class="grow"><span class="t">${esc(r.job)}</span><br><span class="s">${esc(r.metric)} · n=${r.n}</span></span><span style="text-align:right"><b class="num">${r.param2}</b>${r.bm25 != null ? `<br><span class="small muted">keyword: ${r.bm25}</span>` : ''}</span></div>`).join('')}</div></div>`;
};

// ------------------------------------------------------------------ router
async function route() {
  const h = location.hash.replace(/^#\/?/, '') || 'home';
  const [name, ...rest] = h.split('/');
  const arg = rest.join('/');
  const r = screens[name] ? name : 'home';
  renderNav(['home', 'assets', 'payments', 'vault', 'add'].includes(r) ? r : r === 'item' || r === 'repair' ? 'assets' : r === 'coupons' || r === 'automations' ? 'payments' : 'vault');
  app.innerHTML = `<div class="loading">Loading…</div>`;
  try {
    app.innerHTML = await screens[r](arg);
  } catch (e) {
    app.innerHTML = `<div class="wrap" style="padding-top:40px"><div class="err"><b>Can't reach the OneKosh server.</b><br>${esc(e.message)}<br><br>Server: <span class="code">${esc(apiBase() || location.origin)}</span><br><br><span class="small">Check that the phone is on the <b>same Wi-Fi</b> as the laptop (not mobile data), the server is running on the laptop, and the address below matches the laptop's Wi-Fi IPv4 address from <span class="code">ipconfig</span>.</span></div>
      <form class="card plain" data-form="server" style="display:flex;flex-direction:column;gap:8px"><label class="kick" for="srv">Server address</label><input class="input" id="srv" name="url" value="${esc(apiBase())}"><button class="btn">Save and retry</button></form></div>`;
  }
  if (r !== 'coupons') window.scrollTo(0, 0);
}
const go = (to) => { if (location.hash === '#/' + to) route(); else location.hash = '#/' + to; };
window.addEventListener('hashchange', route);

// ------------------------------------------------------------------ events
document.addEventListener('click', async (e) => {
  const t = e.target.closest('[data-go],[data-q],[data-answer],[data-msg],[data-code],[data-used],[data-source],[data-auto],[data-delrule],[data-consent],[data-withdraw],[data-act],[data-pick],[data-saverule]');
  if (!t) return;
  const d = t.dataset;
  if (d.go != null) return go(d.go);
  if (d.q) return go('search/' + encodeURIComponent(d.q));
  if (d.answer) { await api('/api/answer', { key: d.answer, value: d.v }); toast(d.v === 'none' || d.v === 'no' ? 'Got it, ignored.' : 'Saved. OneKosh will track it.'); return route(); }
  if (d.msg) {
    const m = await api(`/api/message/${d.msg}?today=${today}`);
    return sheet(`<div class="kick">${TYPE_LABEL[m.type] || m.type} · ${m.source.toUpperCase()} · ${esc(m.sender.split('<')[0])} · ${dlong(m.ts.slice(0, 10))}</div>
      ${m.subject ? `<h3 style="margin:6px 0">${esc(m.subject)}</h3>` : ''}<pre style="white-space:pre-wrap;font:14px/1.5 var(--sans);background:var(--card);border:1px solid var(--line);border-radius:12px;padding:12px">${esc(m.text)}</pre>
      <p class="small muted">Shown as Param 2 saw it: masked. Message type <b>${m.type}</b>, similarity ${m.type_score}.</p><button class="btn full" data-act="close">Close</button>`);
  }
  if (d.code) { const r = await api(`/api/coupon/${d.code}/code`); return sheet(`<div class="kick">Your code</div><div class="code" style="font-size:26px;font-weight:700;margin:12px 0">${esc(r.code)}</div><button class="btn full" data-act="copy" data-text="${esc(r.code)}">Copy</button><button class="btn ghost full" style="margin-top:8px" data-act="close">Close</button>`); }
  if (d.used) { await api('/api/answer', { key: 'coupon:' + d.used.slice(1), value: 'used' }); toast('Marked as used'); return route(); }
  if (d.source) { const s = { ...S.sources, [d.source]: !S.sources[d.source] }; await api('/api/sources', s); return route(); }
  if (d.auto) { await api('/api/automations', { code: d.auto, on: !t.classList.contains('on') }); return route(); }
  if (d.delrule) { await fetchDelete(`/api/rules/${d.delrule}`); return route(); }
  if (d.withdraw) { await api(`/api/consents/${d.withdraw}/withdraw`, {}); toast('Consent withdrawn'); return route(); }
  if (d.consent) {
    return sheet(`<div class="kick">Share with ${esc(d.party)} to register the warranty</div><p class="small">Purpose: register this purchase in ${esc(d.party)}'s warranty system. Nothing else. You can withdraw any time.</p>
      <form data-form="consent" data-item="${d.consent}" data-party="${esc(d.party)}" style="display:flex;flex-direction:column;gap:8px">
      ${[['Name', 1], ['Phone number', 1], ['Invoice', 1], ['Address', 0], ['Email', 0]].map(([f, on]) => `<label class="row"><input type="checkbox" name="f" value="${f}" ${on ? 'checked' : ''} ${f === 'Invoice' ? 'disabled' : ''}> ${f}${f === 'Invoice' ? ' (required)' : on ? '' : ' (optional)'}</label>`).join('')}
      <button class="btn">I agree, share these</button><button type="button" class="btn ghost" data-act="close">Not now</button></form>`);
  }
  if (d.pick) { await api('/api/manual', JSON.parse(d.pick)); toast('Added. Warranty and care reminders set.'); return go('assets'); }
  if (d.saverule) { await api('/api/rules', JSON.parse(d.saverule)); toast('Rule saved'); return route(); }
  if (d.act === 'back') return history.back();
  if (d.act === 'close') return closeSheet();
  if (d.act === 'copy') { try { await navigator.clipboard.writeText(d.text); toast('Copied'); } catch { toast(d.text); } return; }
  if (d.act === 'wipe') { if (confirm('Delete your answers, rules, consents and pasted messages? The demo feed stays.')) { await api('/api/delete_everything', {}); toast('Deleted'); go('home'); } return; }
  if (d.act === 'date') {
    const days = Math.round((new Date(today) - new Date('2026-12-10')) / 864e5);
    return sheet(`<div class="kick">Demo date</div><div id="dval" style="font:400 26px var(--serif);color:var(--red)">${dlong(today)}</div>
      <input id="drange" type="range" min="0" max="52" value="${days}" aria-label="Demo date"><div class="between small muted"><span>10 Dec 2026</span><span>31 Jan 2027</span></div>
      <p class="small muted">Slide to move "today" and watch automations fire: return windows, trials, price rises, failed autopays, renewals.</p>
      <div class="row"><button class="btn ghost grow" data-act="dreset">Back to 17 Dec</button><button class="btn grow" data-act="dapply">Apply</button></div>`);
  }
  if (d.act === 'dreset' || d.act === 'dapply') {
    if (d.act === 'dreset') today = DEMO_TODAY; else today = addDays('2026-12-10', +$('#drange').value);
    localStorage.setItem('onekosh_today', today); closeSheet(); return route();
  }
});
document.addEventListener('input', (e) => { if (e.target.id === 'drange') $('#dval').textContent = dlong(addDays('2026-12-10', +e.target.value)); });

async function fetchDelete(path) { return api(path, null, 'DELETE'); }

document.addEventListener('submit', async (e) => {
  const f = e.target.closest('form[data-form]');
  if (!f) return;
  e.preventDefault();
  const kind = f.dataset.form;
  const v = Object.fromEntries(new FormData(f));
  const btn = f.querySelector('button:not([type=button])');
  if (btn) { btn.disabled = true; btn._t = btn.textContent; btn.textContent = 'Working…'; }
  try {
    if (kind === 'search') { if (v.q?.trim()) go('search/' + encodeURIComponent(v.q.trim())); return; }
    if (kind === 'server') { setApiBase(v.url.trim()); toast('Saved'); return route(); }
    if (kind === 'paste') {
      const r = await api('/api/paste', { text: v.text, today });
      const out = $('#pasteOut');
      if (r.dropped) out.innerHTML = `<div class="card plain small">Kept on the phone and not processed: <b>${r.dropped === 'otp' ? 'looks like an OTP' : 'not from a registered business sender'}</b>.</div>`;
      else out.innerHTML = `<div class="card p2"><div class="kick">Param 2 read it as</div><div style="font-weight:600;font-size:16px">${TYPE_LABEL[r.message.type]} · ${inr(r.message.amount)} · ${esc(r.message.merchant)}</div><div class="small" style="opacity:.85">similarity ${r.message.type_score} · masked text: ${esc(r.message.text.slice(0, 120))}</div></div>${r.questions.map(questionCard).join('')}`;
      return;
    }
    if (kind === 'manual') {
      const r = await api(`/api/suggest?text=${encodeURIComponent(v.text)}`);
      $('#manualOut').innerHTML = `<div class="small muted">Param 2 thinks it's one of these:</div><div class="row" style="flex-wrap:wrap;margin-top:6px">${r.map((c) => `<button type="button" class="btn sm ${c === r[0] ? '' : 'ghost'}" data-pick='${esc(JSON.stringify({ name: v.text, category: c.id, bought: today, score: c.score }))}'>${esc(c.name)} · ${esc(c.hi)} <span style="opacity:.7">${Math.round(c.score * 100)}%</span></button>`).join('')}</div><div class="small muted" style="margin-top:6px">Typical warranty fills in automatically.</div>`;
      return;
    }
    if (kind === 'repair') {
      const r = await api('/api/repair', { problem: v.problem, item_id: f.dataset.item || null, today });
      $('#repairOut').innerHTML = `<div style="display:flex;flex-direction:column;gap:12px">
        ${r.sections.map((x, i) => `<div class="card ${i ? 'plain' : ''}">${i ? '' : dots}<div class="kick">${i ? 'Also possible' : 'Most likely fix'} · ${esc(x.category.replace('_', ' '))} manual · similarity ${x.score}</div><div style="font-weight:600">${esc(x.title)}</div><div class="small">${esc(x.text)}</div></div>`).join('')}
        ${r.item ? `<div class="card plain"><div class="kick">${r.in_warranty ? 'Under warranty: use the brand\'s service' : 'Out of warranty: a trusted multi-brand shop'}</div><div class="small">${esc(r.item.name)} · warranty ${r.in_warranty ? 'until ' + dlong(r.item.warranty_ends) : 'ended ' + dlong(r.item.warranty_ends)}</div>
          ${r.centres.map((c) => `<div class="li" style="padding:8px 0"><span class="grow"><span class="t">${esc(c.name)}</span><br><span class="s">${esc(c.city)} · ${esc(c.phone)}</span></span></div>`).join('')}</div>
          <div class="card plain"><div class="kick">Ready-to-send complaint (copy it)</div><p class="small" style="white-space:pre-wrap">${esc(r.complaint)}</p><button type="button" class="btn sm" data-act="copy" data-text="${esc(r.complaint)}">Copy</button></div>` : ''}
        <p class="small muted">Sample service centres for the demo. General advice only: unplug before checking anything.</p></div>`;
      return;
    }
    if (kind === 'rule') {
      const r = await api('/api/rules/parse', { sentence: v.sentence });
      $('#ruleOut').innerHTML = `<div class="card p2"><div class="kick">Here's the rule I made · match ${r.score}</div><div style="font-weight:600;font-size:16px">${esc(r.label)}</div>${r.confident ? '' : '<div class="small" style="opacity:.85">Not sure about this one. Check it before saving.</div>'}
        <div class="row" style="margin-top:8px"><button type="button" class="btn sm gold" data-saverule='${esc(JSON.stringify({ sentence: r.sentence, template: r.template, params: r.params }))}'>Confirm</button></div></div>`;
      return;
    }
    if (kind === 'consent') {
      const fields = [...f.querySelectorAll('input[name=f]:checked')].map((x) => x.value);
      if (!fields.includes('Invoice')) fields.push('Invoice');
      await api('/api/consents', { item_id: f.dataset.item, party: f.dataset.party, fields, purpose: 'Warranty registration' });
      closeSheet(); toast('Shared. You can withdraw any time.'); return route();
    }
  } catch (err) {
    toast(err.message);
  } finally {
    if (btn) { btn.disabled = false; btn.textContent = btn._t; }
  }
});

route();
