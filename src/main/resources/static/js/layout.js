/* App shell: role-aware sidebar, top bar, notification bell and the WebSocket connection. Call OP.initPage() on every page. */
(function () {
  'use strict';
  const NAV = [
    { key: 'overview', label: 'Overview', icon: 'fa-gauge-high', href: (u) => OP.home(u) },
    { key: 'incidents', label: 'Incidents', icon: 'fa-triangle-exclamation', href: () => 'incidents.html' },
    { key: 'alerts', label: 'Alerts', icon: 'fa-bell', href: () => 'alerts.html' },
    { key: 'services', label: 'Services', icon: 'fa-server', href: () => 'services.html' },
    { key: 'teams', label: 'Teams', icon: 'fa-people-group', href: () => 'teams.html', roles: ['ADMIN', 'ENGINEER'] },
    { key: 'users', label: 'Users', icon: 'fa-users-gear', href: () => 'users.html', roles: ['ADMIN'] },
    { key: 'sla', label: 'SLA Management', icon: 'fa-stopwatch', href: () => 'sla.html' },
    { key: 'reports', label: 'Reports', icon: 'fa-chart-line', href: () => 'reports.html' },
    { key: 'audit', label: 'Audit Logs', icon: 'fa-clipboard-list', href: () => 'audit.html', roles: ['ADMIN'] },
    { key: 'settings', label: 'Settings', icon: 'fa-gear', href: () => 'settings.html' }
  ];
  const never = () => new Promise(() => { });

  OP.initPage = async function () {
    if (!OP.token()) { location.replace('login.html'); return never(); }
    let user;
    try { user = await OP.get('/api/auth/me'); }
    catch (e) { OP.clearSession(); location.replace('login.html?expired=1'); return never(); }
    OP.setSession(OP.token(), user);
    const roles = (document.body.dataset.roles || '').split(',').filter(Boolean);
    if (roles.length && !roles.includes(user.role)) { location.replace(OP.home(user)); return never(); }
    buildShell(user);
    connectSocket();
    refreshUnread();
    OP.startClocks();
    document.body.classList.remove('op-hidden');
    return user;
  };

  function buildShell(user) {
    const active = document.body.dataset.page;
    const title = document.body.dataset.title || 'OpsPilot';
    const content = document.getElementById('page-content');
    const frag = document.createDocumentFragment();
    while (content.firstChild) frag.appendChild(content.firstChild);
    content.remove();

    const nav = NAV.filter(n => !n.roles || n.roles.includes(user.role)).map(n =>
      `<a href="${n.href(user)}" class="${n.key === active ? 'active' : ''}"><i class="fa-solid ${n.icon}"></i>${n.label}</a>`).join('');

    const app = document.createElement('div');
    app.className = 'op-app';
    app.innerHTML = `
      <aside class="op-sidebar" id="op-sidebar">
        <div class="op-brand"><span class="logo"><i class="fa-solid fa-satellite-dish"></i></span>OpsPilot</div>
        <nav class="op-nav"><div class="op-nav-label">Workspace</div>${nav}</nav>
        <div class="op-side-foot">Incident &amp; IT operations platform<br>v1.0.0</div>
      </aside>
      <div class="op-main">
        <header class="op-topbar">
          <button class="op-iconbtn op-menu-toggle" id="op-menu" aria-label="Menu"><i class="fa-solid fa-bars"></i></button>
          <h1>${OP.esc(title)}</h1>
          <span class="op-live ms-3" id="op-live"><span class="dot"></span><span class="txt">Offline</span></span>
          <div class="ms-auto d-flex align-items-center gap-2">
            <div class="dropdown">
              <button class="op-iconbtn" id="op-bell" data-bs-toggle="dropdown" data-bs-auto-close="outside" aria-label="Notifications">
                <i class="fa-regular fa-bell"></i><span class="op-badge-dot d-none" id="op-bell-count">0</span></button>
              <div class="dropdown-menu dropdown-menu-end op-notif">
                <div class="d-flex justify-content-between align-items-center px-3 py-2 border-bottom"><strong>Notifications</strong><a href="#" id="op-read-all" class="small">Mark all read</a></div>
                <div id="op-notif-list" style="max-height:380px;overflow:auto"></div>
              </div>
            </div>
            <div class="dropdown">
              <button class="btn btn-light d-flex align-items-center gap-2 border-0" data-bs-toggle="dropdown">
                <span class="op-avatar">${OP.esc(OP.initials(user.fullName))}</span>
                <span class="d-none d-md-inline text-start lh-sm"><span class="d-block fw-semibold">${OP.esc(user.fullName)}</span><span class="small text-muted">${OP.title(user.role)}</span></span>
              </button>
              <ul class="dropdown-menu dropdown-menu-end">
                <li><a class="dropdown-item" href="profile.html"><i class="fa-regular fa-user me-2"></i>My profile</a></li>
                <li><a class="dropdown-item" href="settings.html"><i class="fa-solid fa-gear me-2"></i>Settings</a></li>
                <li><hr class="dropdown-divider"></li>
                <li><a class="dropdown-item" href="#" id="op-logout"><i class="fa-solid fa-arrow-right-from-bracket me-2"></i>Sign out</a></li>
              </ul>
            </div>
          </div>
        </header>
        <main class="op-content" id="op-content"></main>
      </div>`;
    document.body.prepend(app);
    document.getElementById('op-content').appendChild(frag);

    document.getElementById('op-menu').addEventListener('click', () => document.getElementById('op-sidebar').classList.toggle('open'));
    document.getElementById('op-content').addEventListener('click', () => document.getElementById('op-sidebar').classList.remove('open'));
    document.getElementById('op-logout').addEventListener('click', async (e) => {
      e.preventDefault();
      try { await OP.post('/api/auth/logout'); } catch (err) { /* token may already be invalid */ }
      OP.clearSession();
      location.href = 'login.html';
    });
    document.getElementById('op-bell').addEventListener('show.bs.dropdown', loadNotifications);
    document.getElementById('op-read-all').addEventListener('click', async (e) => {
      e.preventDefault();
      await OP.patch('/api/notifications/read-all');
      refreshUnread(); loadNotifications();
    });
  }

  async function refreshUnread() {
    try {
      const r = await OP.get('/api/notifications/unread-count');
      const b = document.getElementById('op-bell-count');
      b.textContent = r.count > 99 ? '99+' : r.count;
      b.classList.toggle('d-none', !r.count);
    } catch (e) { /* ignore */ }
  }

  async function loadNotifications() {
    const box = document.getElementById('op-notif-list');
    box.innerHTML = OP.spinner();
    try {
      const page = await OP.get('/api/notifications', { size: 10 });
      if (!page.content.length) { box.innerHTML = OP.empty('No notifications yet', 'fa-bell-slash'); return; }
      box.innerHTML = page.content.map(n => `
        <a class="op-notif-item ${n.read ? '' : 'unread'}" data-id="${n.id}" data-inc="${n.incidentId || ''}">
          <div class="d-flex justify-content-between"><strong class="small">${OP.esc(n.title)}</strong><span class="text-muted small">${OP.fmt.ago(n.createdAt)}</span></div>
          <div class="small text-muted">${OP.esc(n.message)}</div></a>`).join('');
      OP.$$('.op-notif-item', box).forEach(a => a.addEventListener('click', async () => {
        try { await OP.patch('/api/notifications/' + a.dataset.id + '/read'); } catch (e) { /* ignore */ }
        if (a.dataset.inc) location.href = 'incident-detail.html?id=' + a.dataset.inc;
        else { refreshUnread(); loadNotifications(); }
      }));
    } catch (e) { box.innerHTML = `<div class="p-3 text-danger small">${OP.esc(OP.errorText(e))}</div>`; }
  }

  function setLive(on) {
    const el = document.getElementById('op-live');
    if (!el) return;
    el.classList.toggle('on', on);
    el.querySelector('.txt').textContent = on ? 'Live' : 'Offline';
  }

  function connectSocket() {
    if (typeof StompJs === 'undefined') return;
    const proto = location.protocol === 'https:' ? 'wss' : 'ws';
    const client = new StompJs.Client({
      brokerURL: proto + '://' + location.host + '/ws',
      connectHeaders: { Authorization: 'Bearer ' + OP.token() },
      reconnectDelay: 5000, heartbeatIncoming: 10000, heartbeatOutgoing: 10000
    });
    const dispatch = (topic, body) => {
      let data = {}; try { data = JSON.parse(body); } catch (e) { /* ignore */ }
      OP.realtime.handlers[topic].forEach(fn => { try { fn(data); } catch (e) { console.error(e); } });
    };
    client.onConnect = () => {
      setLive(true);
      client.subscribe('/topic/incidents', (m) => dispatch('incidents', m.body));
      client.subscribe('/topic/dashboard', (m) => dispatch('dashboard', m.body));
      client.subscribe('/user/queue/notifications', (m) => {
        let n = {}; try { n = JSON.parse(m.body); } catch (e) { return; }
        const type = { CRITICAL: 'danger', WARNING: 'warning', SUCCESS: 'success' }[n.type] || 'info';
        OP.toast(n.message, type, n.title, n.incidentId ? () => { location.href = 'incident-detail.html?id=' + n.incidentId; } : null);
        refreshUnread();
      });
    };
    client.onWebSocketClose = () => setLive(false);
    client.activate();
  }
})();
