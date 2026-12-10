/* Chart.js helpers + small UI snippets shared by dashboard-style pages. */
(function () {
  'use strict';
  if (window.Chart) {
    Chart.defaults.font.family = "'Inter', system-ui, sans-serif";
    Chart.defaults.font.size = 12;
    Chart.defaults.color = '#6b778c';
  }
  const C = { inst: {} };
  C.colors = {
    priority: { P1: '#D92D20', P2: '#F79009', P3: '#2E90FA', P4: '#98A2B3' },
    status: { NEW: '#7A5AF8', ASSIGNED: '#2E90FA', ACKNOWLEDGED: '#06AED4', IN_PROGRESS: '#F79009', RESOLVED: '#12B76A', CLOSED: '#98A2B3' },
    category: ['#2563EB', '#0E9384', '#7A5AF8', '#F79009', '#D92D20'],
    blue: '#2563EB', green: '#12B76A', grid: '#eef1f6'
  };
  const legend = { position: 'bottom', labels: { usePointStyle: true, boxWidth: 8 } };

  C.make = function (id, cfg) {
    if (C.inst[id]) C.inst[id].destroy();
    const el = document.getElementById(id);
    if (!el || !window.Chart) return;
    C.inst[id] = new Chart(el, cfg);
  };
  C.doughnut = (id, labels, values, colors) => C.make(id, {
    type: 'doughnut',
    data: { labels, datasets: [{ data: values, backgroundColor: colors, borderWidth: 2, borderColor: '#fff' }] },
    options: { maintainAspectRatio: false, cutout: '64%', plugins: { legend } }
  });
  C.bar = (id, labels, datasets, opt) => {
    opt = opt || {};
    const val = { beginAtZero: true, ticks: { precision: 0 }, grid: { color: C.colors.grid } };
    const cat = { grid: { display: false } };
    C.make(id, {
      type: 'bar',
      data: { labels, datasets: datasets.map(d => Object.assign({ borderRadius: 5, maxBarThickness: 28 }, d)) },
      options: {
        maintainAspectRatio: false, indexAxis: opt.horizontal ? 'y' : 'x',
        plugins: { legend: Object.assign({}, legend, { display: datasets.length > 1 }) },
        scales: opt.horizontal ? { x: val, y: cat } : { x: cat, y: val }
      }
    });
  };
  C.line = (id, labels, datasets) => C.make(id, {
    type: 'line',
    data: { labels, datasets: datasets.map(d => Object.assign({ tension: 0.3, pointRadius: 3, borderWidth: 2 }, d)) },
    options: {
      maintainAspectRatio: false, interaction: { mode: 'index', intersect: false },
      plugins: { legend },
      scales: { x: { grid: { display: false } }, y: { beginAtZero: true, ticks: { precision: 0 }, grid: { color: C.colors.grid } } }
    }
  });
  OP.charts = C;

  /** KPI card (Bootstrap column). */
  OP.kpi = (label, value, icon, cls) => `<div class="col-6 col-md-4 col-xl-2"><div class="op-card op-kpi">
    <div class="ico ${cls}"><i class="fa-solid ${icon}"></i></div><div><div class="val">${OP.esc(value)}</div><div class="lbl">${OP.esc(label)}</div></div></div></div>`;

  /** SLA state badge plus a live countdown to the active deadline of an open incident. */
  OP.slaCell = function (i) {
    if (!['NEW', 'ASSIGNED', 'ACKNOWLEDGED', 'IN_PROGRESS'].includes(i.status)) return OP.badge.sla(i.slaState);
    const phase = i.respondedAt ? 'Resolve' : 'Respond';
    const due = i.respondedAt ? i.resolutionDueAt : i.responseDueAt;
    if (!due) return OP.badge.sla('NO_POLICY');
    return `${OP.badge.sla(i.slaState)}<div class="small text-muted mt-1">${phase}: <span class="sla-clock" data-due="${OP.esc(due)}"></span></div>`;
  };

  /** Whether the signed-in user may act on an incident (mirrors the backend rule; the backend enforces it anyway). */
  OP.canAct = function (i, u) {
    if (u.role === 'ADMIN') return true;
    if (u.role !== 'ENGINEER') return false;
    if (i.assignedEngineerId) return i.assignedEngineerId === u.id;
    return !!i.assignedTeamId && i.assignedTeamId === u.teamId;
  };
})();
