(async function () {
  'use strict';
  const user = await OP.initPage();
  const isAdmin = user.role === 'ADMIN';
  let policies = [];
  if (isAdmin) { OP.$('#btnNew').classList.remove('d-none'); OP.$('#btnNew').addEventListener('click', () => form(null)); OP.$('#thActions').textContent = 'Actions'; }
  OP.$('#btnRefresh').addEventListener('click', load);

  async function load() {
    try {
      const [pol, stats, risk] = await Promise.all([OP.get('/api/sla'), OP.get('/api/sla/stats'),
        OP.get('/api/incidents', { openOnly: true, size: 100, sort: 'priority', dir: 'asc' })]);
      policies = pol;
      OP.$('#kpis').innerHTML =
        OP.kpi('SLA compliance', OP.fmt.pct(stats.compliancePct), 'fa-shield-halved', stats.compliancePct >= 90 ? 'ico-green' : 'ico-amber') +
        OP.kpi('Incidents tracked', stats.totalIncidents, 'fa-layer-group', 'ico-blue') +
        OP.kpi('Breached', stats.breachedIncidents, 'fa-hourglass-end', 'ico-red') +
        OP.kpi('Response breaches', stats.responseBreaches, 'fa-stopwatch', 'ico-purple') +
        OP.kpi('Resolution breaches', stats.resolutionBreaches, 'fa-clock', 'ico-purple') +
        OP.kpi('At risk now', stats.atRiskIncidents, 'fa-triangle-exclamation', 'ico-amber');
      OP.$('#policyBody').innerHTML = pol.map(p => `<tr><td>${OP.badge.priority(p.priority)} <span class="text-muted small ms-1">${OP.esc(p.priorityLabel)}</span></td>
        <td>${OP.fmt.minutes(p.responseMinutes)}</td><td>${OP.fmt.minutes(p.resolutionMinutes)}</td><td>${OP.badge.active(p.active)}</td>
        <td class="text-end">${isAdmin ? `<button class="btn btn-sm btn-outline-secondary" data-edit="${p.id}"><i class="fa-solid fa-pen me-1"></i>Edit</button>` : ''}</td></tr>`).join('')
        || `<tr><td colspan="5">${OP.empty('No policies defined')}</td></tr>`;
      OP.$$('[data-edit]').forEach(b => b.addEventListener('click', () => form(policies.find(p => String(p.id) === b.dataset.edit))));
      OP.$('#statBody').innerHTML = stats.byPriority.map(s => {
        const cls = s.compliancePct >= 95 ? 'ok' : s.compliancePct >= 80 ? 'warn' : 'bad';
        return `<tr><td>${OP.badge.priority(s.priority)}</td><td>${s.total}</td><td>${s.breached}</td>
          <td><div class="d-flex align-items-center gap-2"><div class="op-progress flex-grow-1"><span class="${cls}" style="width:${s.compliancePct}%"></span></div><span class="small">${OP.fmt.pct(s.compliancePct)}</span></div></td></tr>`;
      }).join('');
      const attention = risk.content.filter(i => ['AT_RISK', 'BREACHED'].includes(i.slaState));
      OP.$('#riskBody').innerHTML = attention.length ? attention.map(i => `<tr><td><a class="fw-semibold" href="incident-detail.html?id=${i.id}">${OP.esc(i.refNo)}</a><div>${OP.esc(i.title)}</div></td>
        <td>${OP.badge.priority(i.priority)}</td><td>${OP.badge.status(i.status)}</td><td>${OP.slaCell(i)}</td>
        <td>${OP.esc(i.assignedTeamName || 'Unassigned')}</td><td>${i.escalationLevel ? `<span class="op-badge b-breached">Level ${i.escalationLevel}</span>` : '<span class="text-muted">-</span>'}</td></tr>`).join('')
        : `<tr><td colspan="6">${OP.empty('No open incident is at risk or breached', 'fa-face-smile')}</td></tr>`;
    } catch (e) { OP.toast(OP.errorText(e), 'danger', 'Could not load SLA data'); }
  }

  async function form(p) {
    const free = OP.enums.priority.filter(x => !policies.some(q => q.priority === x));
    if (!p && !free.length) { OP.toast('All priorities already have a policy. Edit an existing one.', 'info'); return; }
    const ok = await OP.dialog({
      title: p ? `Edit ${p.priority} policy` : 'Add SLA policy',
      html: `<div class="alert alert-info small py-2">Demonstration values - configure them to match your own agreements.</div><div class="row g-3">
        <div class="col-12"><label class="form-label">Priority</label><select class="form-select" name="priority" ${p ? 'disabled' : ''}>${OP.enumOptions(p ? [p.priority] : free, p ? p.priority : free[0])}</select></div>
        <div class="col-md-6"><label class="form-label">Response target (minutes) *</label><input type="number" min="1" class="form-control" name="responseMinutes" required value="${p ? p.responseMinutes : ''}"></div>
        <div class="col-md-6"><label class="form-label">Resolution target (minutes) *</label><input type="number" min="2" class="form-control" name="resolutionMinutes" required value="${p ? p.resolutionMinutes : ''}"></div>
        <div class="col-12"><div class="form-check form-switch"><input type="checkbox" class="form-check-input" id="pa" name="active" ${!p || p.active ? 'checked' : ''}><label class="form-check-label" for="pa">Policy active</label></div></div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        const body = { priority: p ? p.priority : d.priority, responseMinutes: d.responseMinutes, resolutionMinutes: d.resolutionMinutes, active: d.active };
        if (p) await OP.put('/api/sla/' + p.id, body); else await OP.post('/api/sla', body);
        OP.toast('SLA policy saved.', 'success');
      }
    });
    if (ok) load();
  }
  OP.realtime.on('incidents', OP.debounce(load, 1000));
  setInterval(load, 60000);
  load();
})();
