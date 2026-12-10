/* OpsPilot front-end core: session, fetch wrapper, formatting, badges, toasts, dialogs. Plain ES6, no build step. */
(function (global) {
  'use strict';
  const TOKEN_KEY = 'opspilot.token';
  const USER_KEY = 'opspilot.user';
  const OP = {};

  // ---------------------------------------------------------------- session (token only; all data lives in the backend)
  OP.token = () => { try { return localStorage.getItem(TOKEN_KEY); } catch (e) { return null; } };
  OP.user = () => { try { return JSON.parse(localStorage.getItem(USER_KEY)); } catch (e) { return null; } };
  OP.setSession = (token, user) => { localStorage.setItem(TOKEN_KEY, token); localStorage.setItem(USER_KEY, JSON.stringify(user)); };
  OP.clearSession = () => { try { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(USER_KEY); } catch (e) { /* ignore */ } };
  OP.home = (u) => ((u || OP.user() || {}).role === 'ENGINEER' ? 'engineer.html' : 'index.html');

  // ---------------------------------------------------------------- fetch wrapper
  class ApiError extends Error {
    constructor(status, message, fieldErrors) { super(message); this.status = status; this.fieldErrors = fieldErrors || null; }
  }
  OP.ApiError = ApiError;

  OP.api = async function (path, opts) {
    opts = opts || {};
    let url = path;
    if (opts.query) {
      const p = new URLSearchParams();
      Object.entries(opts.query).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') p.append(k, v); });
      const qs = p.toString();
      if (qs) url += (url.includes('?') ? '&' : '?') + qs;
    }
    const headers = { Accept: 'application/json' };
    if (OP.token()) headers.Authorization = 'Bearer ' + OP.token();
    let body;
    if (opts.body !== undefined) { headers['Content-Type'] = 'application/json'; body = JSON.stringify(opts.body); }
    let res;
    try { res = await fetch(url, { method: opts.method || 'GET', headers, body }); }
    catch (e) { throw new ApiError(0, 'Cannot reach the server. Please check your connection.'); }
    if (res.ok && opts.raw) return res;
    if (res.status === 204) return null;
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (e) { /* not json */ }
    if (!res.ok) {
      if (res.status === 401 && !opts.noRedirect) { OP.clearSession(); location.href = 'login.html?expired=1'; }
      throw new ApiError(res.status, (data && data.message) || res.statusText || 'Request failed', data && data.fieldErrors);
    }
    return data;
  };
  OP.get = (p, query) => OP.api(p, { query });
  OP.post = (p, body) => OP.api(p, { method: 'POST', body: body === undefined ? {} : body });
  OP.put = (p, body) => OP.api(p, { method: 'PUT', body });
  OP.patch = (p, body) => OP.api(p, { method: 'PATCH', body: body === undefined ? {} : body });
  OP.del = (p) => OP.api(p, { method: 'DELETE' });

  OP.errorText = (e) => {
    if (!e) return 'Unexpected error';
    let m = e.message || 'Unexpected error';
    if (e.fieldErrors && e.fieldErrors.length) m += ': ' + e.fieldErrors.map(f => f.field + ' - ' + f.message).join('; ');
    return m;
  };

  // ---------------------------------------------------------------- helpers
  OP.esc = (s) => String(s === undefined || s === null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  OP.$ = (sel, root) => (root || document).querySelector(sel);
  OP.$$ = (sel, root) => Array.from((root || document).querySelectorAll(sel));
  OP.debounce = (fn, ms) => { let t; return function () { const a = arguments; clearTimeout(t); t = setTimeout(() => fn.apply(null, a), ms || 300); }; };
  OP.param = (name) => new URLSearchParams(location.search).get(name);
  OP.title = (s) => (s || '').replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
  OP.initials = (name) => (name || '?').split(/\s+/).filter(Boolean).slice(0, 2).map(w => w[0].toUpperCase()).join('');

  OP.toDate = (v) => {
    if (v === null || v === undefined) return null;
    if (typeof v === 'number') return new Date(v < 1e11 ? v * 1000 : v);   // tolerate epoch seconds
    const d = new Date(v);
    return isNaN(d) ? null : d;
  };
  OP.fmt = {
    dt: (v) => { const d = OP.toDate(v); return d ? d.toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' }) : '-'; },
    date: (v) => { const d = OP.toDate(v); return d ? d.toLocaleDateString(undefined, { dateStyle: 'medium' }) : '-'; },
    ago: (v) => {
      const d = OP.toDate(v); if (!d) return '-';
      const s = Math.round((Date.now() - d.getTime()) / 1000);
      if (s < 45) return 'just now';
      if (s < 3600) return Math.round(s / 60) + ' min ago';
      if (s < 86400) return Math.round(s / 3600) + ' h ago';
      return Math.round(s / 86400) + ' d ago';
    },
    /** 3725 -> "1h 2m"; negative values -> "overdue 1h 2m" */
    duration: (sec) => {
      if (sec === null || sec === undefined) return '-';
      const neg = sec < 0; let s = Math.abs(Math.round(sec));
      const d = Math.floor(s / 86400); s -= d * 86400;
      const h = Math.floor(s / 3600); s -= h * 3600;
      const m = Math.floor(s / 60); s -= m * 60;
      const parts = [];
      if (d) parts.push(d + 'd'); if (h) parts.push(h + 'h'); if (m || (!d && !h)) parts.push(m + 'm');
      if (!d && !h && m < 5) parts.push(s + 's');
      return (neg ? 'overdue ' : '') + parts.join(' ');
    },
    minutes: (m) => { if (m === null || m === undefined) return '-'; if (m < 60) return m + ' min'; const h = Math.floor(m / 60), r = Math.round(m % 60); return h + 'h' + (r ? ' ' + r + 'm' : ''); },
    num: (n) => (n === null || n === undefined ? '-' : Number(n).toLocaleString()),
    pct: (n) => (n === null || n === undefined ? '-' : Number(n).toFixed(2).replace(/\.?0+$/, '') + '%')
  };

  // ---------------------------------------------------------------- badges
  const badge = (cls, text, icon) => `<span class="op-badge ${cls}">${icon ? `<i class="fa-solid ${icon}"></i>` : ''}${OP.esc(text)}</span>`;
  OP.badge = {
    priority: (p) => p ? badge('b-' + p.toLowerCase(), p) : '',
    status: (s) => s ? badge('b-' + s.toLowerCase(), OP.title(s)) : '',
    severity: (s) => s ? badge(s === 'CRITICAL' ? 'b-down' : 'b-' + s.toLowerCase(), OP.title(s)) : '',
    health: (h) => h ? `<span class="op-badge b-${h.toLowerCase()}"><span class="hdot ${h}"></span>${OP.title(h)}</span>` : '',
    sla: (s) => s ? badge('b-' + s.toLowerCase(), OP.title(s)) : '',
    role: (r) => r ? badge('b-' + r.toLowerCase(), OP.title(r)) : '',
    active: (a) => a ? badge('b-healthy', 'Active') : badge('b-neutral', 'Inactive'),
    category: (c) => c ? badge('b-neutral', OP.title(c)) : ''
  };

  // ---------------------------------------------------------------- toasts
  OP.toast = function (message, type, title, onClick) {
    let wrap = document.querySelector('.op-toast-wrap');
    if (!wrap) { wrap = document.createElement('div'); wrap.className = 'op-toast-wrap'; document.body.appendChild(wrap); }
    const el = document.createElement('div');
    el.className = 'op-toast ' + (type || 'info');
    el.innerHTML = (title ? `<div class="t">${OP.esc(title)}</div>` : '') + `<div class="small">${OP.esc(message)}</div>`;
    if (onClick) { el.style.cursor = 'pointer'; el.addEventListener('click', () => { onClick(); el.remove(); }); }
    wrap.appendChild(el);
    setTimeout(() => el.remove(), type === 'danger' ? 8000 : 5500);
  };

  // ---------------------------------------------------------------- dialogs
  /** Generic modal form. onSubmit(el) may throw; the error is shown inside the dialog. Resolves true if submitted. */
  OP.dialog = function (o) {
    return new Promise((resolve) => {
      const el = document.createElement('div');
      el.className = 'modal fade';
      el.tabIndex = -1;
      el.innerHTML = `<div class="modal-dialog ${o.size || ''} modal-dialog-scrollable"><form class="modal-content" novalidate>
        <div class="modal-header"><h5 class="modal-title">${OP.esc(o.title)}</h5><button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button></div>
        <div class="modal-body">${o.html || ''}<div class="alert alert-danger op-form-error d-none mt-3 mb-0"></div></div>
        <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">${o.hideSubmit ? 'Close' : 'Cancel'}</button>
        ${o.hideSubmit ? '' : `<button type="submit" class="btn ${o.submitClass || 'btn-primary'}">${OP.esc(o.submitText || 'Save')}</button>`}</div></form></div>`;
      document.body.appendChild(el);
      const modal = new bootstrap.Modal(el);
      let done = false;
      const form = el.querySelector('form');
      form.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const err = el.querySelector('.op-form-error');
        err.classList.add('d-none');
        if (!form.checkValidity()) { form.classList.add('was-validated'); return; }
        const btn = form.querySelector('[type=submit]');
        if (btn) btn.disabled = true;
        try { if (o.onSubmit) await o.onSubmit(el); done = true; modal.hide(); }
        catch (e) { err.textContent = OP.errorText(e); err.classList.remove('d-none'); }
        finally { if (btn) btn.disabled = false; }
      });
      el.addEventListener('hidden.bs.modal', () => { modal.dispose(); el.remove(); resolve(done); });
      modal.show();
      if (o.onOpen) o.onOpen(el);
    });
  };

  /** Confirmation dialog -> Promise<boolean>. */
  OP.confirm = function (o) {
    return new Promise((resolve) => {
      let ok = false;
      OP.dialog({
        title: o.title || 'Please confirm',
        html: `<p class="mb-0">${OP.esc(o.message || 'Are you sure?')}</p>`,
        submitText: o.confirmText || 'Confirm',
        submitClass: o.danger ? 'btn-danger' : 'btn-primary',
        onSubmit: async () => { ok = true; }
      }).then(() => resolve(ok));
    });
  };

  /** Reads all named inputs of a container into an object (''/unset -> null, number inputs -> Number, checkbox -> bool). */
  OP.formData = function (root) {
    const out = {};
    OP.$$('[name]', root).forEach((f) => {
      if (f.type === 'checkbox') out[f.name] = f.checked;
      else if (f.type === 'number') out[f.name] = f.value === '' ? null : Number(f.value);
      else out[f.name] = f.value === '' ? null : f.value;
    });
    return out;
  };

  /** Options helper: [{value,label}] -> <option> html */
  OP.options = (items, selected, blank) => (blank !== undefined ? `<option value="">${OP.esc(blank)}</option>` : '') +
    items.map(i => `<option value="${OP.esc(i.value)}"${String(i.value) === String(selected) ? ' selected' : ''}>${OP.esc(i.label)}</option>`).join('');

  OP.enums = {
    priority: ['P1', 'P2', 'P3', 'P4'],
    status: ['NEW', 'ASSIGNED', 'ACKNOWLEDGED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'],
    severity: ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'],
    category: ['DATABASE', 'API', 'NETWORK', 'APPLICATION', 'SECURITY'],
    criticality: ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'],
    role: ['ADMIN', 'ENGINEER', 'VIEWER']
  };
  OP.enumOptions = (list, selected, blank) => OP.options(list.map(v => ({ value: v, label: OP.title(v) })), selected, blank);

  OP.empty = (text, icon) => `<div class="op-empty"><i class="fa-regular ${icon || 'fa-folder-open'}"></i>${OP.esc(text || 'Nothing to show')}</div>`;
  OP.spinner = () => '<div class="op-spinner"><div class="spinner-border spinner-border-sm me-2"></div>Loading...</div>';

  /** Renders a Bootstrap pager into `el`. p = {page,totalPages,totalElements,size}. */
  OP.renderPager = function (el, p, onPage) {
    if (!p || p.totalElements === 0) { el.innerHTML = ''; return; }
    const from = p.page * p.size + 1, to = Math.min((p.page + 1) * p.size, p.totalElements);
    const pages = [];
    const start = Math.max(0, Math.min(p.page - 2, p.totalPages - 5)), end = Math.min(p.totalPages, start + 5);
    for (let i = start; i < end; i++) pages.push(`<li class="page-item ${i === p.page ? 'active' : ''}"><a class="page-link" href="#" data-p="${i}">${i + 1}</a></li>`);
    el.innerHTML = `<div class="d-flex flex-wrap justify-content-between align-items-center gap-2 px-3 py-2 border-top">
      <span class="text-muted small">Showing ${from}-${to} of ${p.totalElements}</span>
      <ul class="pagination pagination-sm mb-0">
        <li class="page-item ${p.page === 0 ? 'disabled' : ''}"><a class="page-link" href="#" data-p="${p.page - 1}">&laquo;</a></li>${pages.join('')}
        <li class="page-item ${p.page >= p.totalPages - 1 ? 'disabled' : ''}"><a class="page-link" href="#" data-p="${p.page + 1}">&raquo;</a></li></ul></div>`;
    OP.$$('a[data-p]', el).forEach(a => a.addEventListener('click', (e) => {
      e.preventDefault();
      const n = Number(a.dataset.p);
      if (n >= 0 && n < p.totalPages && n !== p.page) onPage(n);
    }));
  };

  /** Makes <th class="sortable" data-sort="field"> clickable. state = {sort, dir}. */
  OP.sortable = function (table, state, onChange) {
    const paint = () => OP.$$('th.sortable', table).forEach(th => {
      const active = th.dataset.sort === state.sort;
      th.classList.toggle('sorted', active);
      th.querySelector('i').className = 'fa-solid ' + (active ? (state.dir === 'asc' ? 'fa-arrow-up' : 'fa-arrow-down') : 'fa-sort');
    });
    OP.$$('th.sortable', table).forEach(th => {
      th.insertAdjacentHTML('beforeend', '<i class="fa-solid fa-sort"></i>');
      th.addEventListener('click', () => {
        if (state.sort === th.dataset.sort) state.dir = state.dir === 'asc' ? 'desc' : 'asc';
        else { state.sort = th.dataset.sort; state.dir = 'asc'; }
        paint(); onChange();
      });
    });
    paint();
  };

  /** Live SLA countdowns: elements with data-due="ISO" are refreshed every second. */
  OP.startClocks = function () {
    const tick = () => OP.$$('[data-due]').forEach(el => {
      const d = OP.toDate(el.dataset.due); if (!d) return;
      const sec = Math.round((d.getTime() - Date.now()) / 1000);
      el.textContent = OP.fmt.duration(sec);
      el.classList.toggle('over', sec < 0);
    });
    tick(); setInterval(tick, 1000);
  };

  OP.realtime = { handlers: { incidents: [], dashboard: [] }, on(topic, fn) { this.handlers[topic].push(fn); } };

  global.OP = OP;
})(window);
