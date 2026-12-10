(async function () {
  'use strict';
  const user = await OP.initPage();
  const C = OP.charts;
  if (user.role === 'ADMIN') {
    const b = OP.$('#btnNew'); b.classList.remove('d-none');
    b.addEventListener('click', () => OP.incidentActions.create(load));
  }
  OP.$('#btnRefresh').addEventListener('click', load);

  async function load() {
    try {
      const [sum, trends, prio, status, cat, teams, health, act] = await Promise.all([
        OP.get('/api/dashboard/summary'), OP.get('/api/dashboard/incident-trends', { days: 14 }),
        OP.get('/api/dashboard/priority-distribution'), OP.get('/api/dashboard/status-distribution'),
        OP.get('/api/dashboard/category-distribution'), OP.get('/api/dashboard/team-workload'),
        OP.get('/api/dashboard/service-health'), OP.get('/api/dashboard/recent-activity')]);

      OP.$('#kpis').innerHTML =
        OP.kpi('Total incidents', OP.fmt.num(sum.totalIncidents), 'fa-layer-group', 'ico-blue') +
        OP.kpi('Open incidents', OP.fmt.num(sum.openIncidents), 'fa-folder-open', 'ico-amber') +
        OP.kpi('Critical (P1) open', OP.fmt.num(sum.criticalIncidents), 'fa-fire', 'ico-red') +
        OP.kpi('Resolved incidents', OP.fmt.num(sum.resolvedIncidents), 'fa-circle-check', 'ico-green') +
        OP.kpi('SLA breaches', OP.fmt.num(sum.slaBreaches), 'fa-hourglass-end', 'ico-purple') +
        OP.kpi('Active IT services', OP.fmt.num(sum.activeServices), 'fa-server', 'ico-slate');

      C.line('chTrend', trends.map(t => t.date.slice(5)), [
        { label: 'Created', data: trends.map(t => t.created), borderColor: C.colors.blue, backgroundColor: C.colors.blue },
        { label: 'Resolved', data: trends.map(t => t.resolved), borderColor: C.colors.green, backgroundColor: C.colors.green }]);
      C.doughnut('chPriority', prio.map(p => p.label + ' ' + ({ P1: 'Critical', P2: 'High', P3: 'Medium', P4: 'Low' })[p.label]), prio.map(p => p.value), prio.map(p => C.colors.priority[p.label]));
      C.bar('chStatus', status.map(s => OP.title(s.label)), [{ label: 'Incidents', data: status.map(s => s.value), backgroundColor: status.map(s => C.colors.status[s.label]) }]);
      C.bar('chCategory', cat.map(c => OP.title(c.label)), [{ label: 'Incidents', data: cat.map(c => c.value), backgroundColor: C.colors.category }]);
      C.bar('chTeams', teams.map(t => t.team), [
        { label: 'Open incidents', data: teams.map(t => t.openIncidents), backgroundColor: C.colors.blue },
        { label: 'Capacity', data: teams.map(t => t.capacity), backgroundColor: '#d5dbe7' }], { horizontal: true });

      OP.$('#healthBody').innerHTML = health.length ? health.map(s => {
        const cls = s.availabilityPct < 97 ? 'bad' : s.availabilityPct < 99.5 ? 'warn' : 'ok';
        return `<tr><td class="fw-semibold">${OP.esc(s.name)}</td><td>${OP.badge.category(s.category)}</td><td>${OP.badge.health(s.healthStatus)}</td>
          <td><div class="d-flex align-items-center gap-2"><div class="op-progress flex-grow-1"><span class="${cls}" style="width:${Math.max(0, Math.min(100, s.availabilityPct))}%"></span></div><span class="small">${OP.fmt.pct(s.availabilityPct)}</span></div></td>
          <td>${s.activeAlerts ? `<span class="op-badge b-warning">${s.activeAlerts}</span>` : '<span class="text-muted">0</span>'}</td>
          <td class="text-muted small">${OP.fmt.ago(s.lastCheckAt)}</td></tr>`;
      }).join('') : `<tr><td colspan="6">${OP.empty('No services registered')}</td></tr>`;

      const tone = (a) => /BREACH|ESCALAT/.test(a) ? 'bad' : /PRIORITY|REOPEN|REASSIGN/.test(a) ? 'warn' : /RESOLUTION|ROOT/.test(a) ? 'ok' : '';
      OP.$('#activity').innerHTML = act.length ? act.map(a => `<li class="${tone(a.action)}"><span class="pt"></span>
        <div><a href="incident-detail.html?id=${a.incidentId}" class="fw-semibold">${OP.esc(a.incidentRef)}</a> <span class="text-muted">${OP.esc(OP.title(a.action))}</span></div>
        ${a.description ? `<div class="small">${OP.esc(a.description)}</div>` : ''}
        <div class="small text-muted">${OP.esc(a.actorName)} &middot; ${OP.fmt.ago(a.createdAt)}</div></li>`).join('') : OP.empty('No activity yet');
    } catch (e) { OP.toast(OP.errorText(e), 'danger', 'Could not load dashboard'); }
  }

  OP.realtime.on('dashboard', OP.debounce(load, 800));
  setInterval(load, 60000);
  load();
})();
