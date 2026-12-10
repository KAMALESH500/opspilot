(async function () {
  'use strict';
  await OP.initPage();
  const C = OP.charts;
  OP.$('#fPriority').innerHTML = OP.enumOptions(OP.enums.priority, '', 'All priorities');
  OP.$('#fCategory').innerHTML = OP.enumOptions(OP.enums.category, '', 'All categories');
  const today = new Date(), back = new Date(Date.now() - 29 * 86400000);
  const iso = (d) => d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
  const reset = () => { OP.$('#fFrom').value = iso(back); OP.$('#fTo').value = iso(today); ['fPriority', 'fCategory', 'fService', 'fTeam'].forEach(i => { OP.$('#' + i).value = ''; }); };
  try {
    const [services, teams] = await Promise.all([OP.get('/api/services'), OP.get('/api/teams')]);
    OP.$('#fService').innerHTML = OP.options(services.map(s => ({ value: s.id, label: s.name })), '', 'All services');
    OP.$('#fTeam').innerHTML = OP.options(teams.map(t => ({ value: t.id, label: t.name })), '', 'All teams');
  } catch (e) { OP.toast(OP.errorText(e), 'danger'); }
  reset();

  const query = () => ({ from: OP.$('#fFrom').value, to: OP.$('#fTo').value, priority: OP.$('#fPriority').value, category: OP.$('#fCategory').value, serviceId: OP.$('#fService').value, teamId: OP.$('#fTeam').value });

  async function run() {
    try {
      const r = await OP.get('/api/reports/incidents', query());
      OP.$('#kpis').innerHTML =
        OP.kpi('Incidents in range', r.totalIncidents, 'fa-layer-group', 'ico-blue') +
        OP.kpi('Resolved / closed', r.resolvedIncidents, 'fa-circle-check', 'ico-green') +
        OP.kpi('Avg resolution time', OP.fmt.minutes(Math.round(r.avgResolutionMinutes)), 'fa-clock', 'ico-amber') +
        OP.kpi('SLA compliance', OP.fmt.pct(r.slaCompliancePct), 'fa-shield-halved', 'ico-purple') +
        OP.kpi('Services affected', r.topServices.length, 'fa-server', 'ico-slate') +
        OP.kpi('Recurring patterns', r.recurring.length, 'fa-repeat', 'ico-red');
      C.line('chDaily', r.daily.map(d => d.date.slice(5)), [
        { label: 'Created', data: r.daily.map(d => d.created), borderColor: C.colors.blue, backgroundColor: C.colors.blue },
        { label: 'Resolved', data: r.daily.map(d => d.resolved), borderColor: C.colors.green, backgroundColor: C.colors.green }]);
      C.doughnut('chPriority', r.priorityDistribution.map(p => p.label), r.priorityDistribution.map(p => p.value), r.priorityDistribution.map(p => C.colors.priority[p.label]));
      C.bar('chMonthly', r.monthly.map(m => m.label), [{ label: 'Incidents', data: r.monthly.map(m => m.value), backgroundColor: C.colors.blue }]);
      C.bar('chServices', r.topServices.map(s => s.label), [{ label: 'Incidents', data: r.topServices.map(s => s.value), backgroundColor: C.colors.category[1] }], { horizontal: true });
      OP.$('#teamBody').innerHTML = r.teamPerformance.length ? r.teamPerformance.map(t => `<tr><td class="fw-semibold">${OP.esc(t.team)}</td><td>${t.total}</td><td>${t.resolved}</td>
        <td>${t.resolved ? OP.fmt.minutes(Math.round(t.avgResolutionMinutes)) : '-'}</td><td>${t.slaBreaches}</td></tr>`).join('') : `<tr><td colspan="5">${OP.empty('No data for this range')}</td></tr>`;
      OP.$('#recurBody').innerHTML = r.recurring.length ? r.recurring.map(x => `<tr><td>${OP.esc(x.service)}</td><td>${OP.badge.category(x.category)}</td><td><span class="op-badge b-warning">${x.occurrences}</span></td></tr>`).join('')
        : `<tr><td colspan="3">${OP.empty('No recurring incidents')}</td></tr>`;
    } catch (e) { OP.toast(OP.errorText(e), 'danger', 'Report failed'); }
  }

  OP.$('#fRun').addEventListener('click', run);
  OP.$('#fClear').addEventListener('click', () => { reset(); run(); });
  OP.$$('[data-export]').forEach(a => a.addEventListener('click', async (e) => {
    e.preventDefault();
    try {
      const res = await OP.api('/api/reports/export', { query: Object.assign({ type: a.dataset.export }, query()), raw: true });
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url; link.download = `opspilot-${a.dataset.export}-${iso(new Date())}.csv`;
      document.body.appendChild(link); link.click(); link.remove(); URL.revokeObjectURL(url);
      OP.toast('CSV downloaded.', 'success');
    } catch (ex) { OP.toast(OP.errorText(ex), 'danger', 'Export failed'); }
  }));
  run();
})();
