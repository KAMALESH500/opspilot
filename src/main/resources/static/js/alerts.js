(async function () {
  'use strict';
  const user = await OP.initPage();
  const state = { page: 0, size: 10 };
  const canWrite = user.role !== 'VIEWER';

  OP.$('#fCategory').innerHTML = OP.enumOptions(OP.enums.category, '', 'All categories');
  OP.$('#fSeverity').innerHTML = OP.enumOptions(OP.enums.severity, '', 'All severities');
  let services = [];
  try { services = await OP.get('/api/services'); } catch (e) { OP.toast(OP.errorText(e), 'danger'); }
  OP.$('#fService').innerHTML = OP.options(services.map(s => ({ value: s.id, label: s.name })), '', 'All services');

  const reload = () => { state.page = 0; load(); };
  ['fService', 'fCategory', 'fSeverity', 'fFrom', 'fTo'].forEach(id => OP.$('#' + id).addEventListener('change', reload));
  OP.$('#fSearch').addEventListener('input', OP.debounce(reload, 350));
  OP.$('#fClear').addEventListener('click', () => { ['fSearch', 'fService', 'fCategory', 'fSeverity', 'fFrom', 'fTo'].forEach(id => { OP.$('#' + id).value = ''; }); reload(); });

  async function load() {
    const body = OP.$('#body');
    try {
      const res = await OP.get('/api/alerts', { page: state.page, size: state.size, search: OP.$('#fSearch').value.trim(), serviceId: OP.$('#fService').value,
        category: OP.$('#fCategory').value, severity: OP.$('#fSeverity').value, from: OP.$('#fFrom').value, to: OP.$('#fTo').value });
      body.innerHTML = res.content.length ? res.content.map(a => `<tr><td class="small text-muted">${OP.fmt.dt(a.occurredAt)}</td><td><code>${OP.esc(a.externalId)}</code></td>
        <td>${OP.esc(a.serviceName)}</td><td>${OP.badge.category(a.category)}</td><td>${OP.badge.severity(a.severity)}</td><td>${OP.esc(a.description)}</td>
        <td class="small text-muted">${OP.esc(a.sourceSystem)}</td>
        <td>${a.incidentId ? `<a href="incident-detail.html?id=${a.incidentId}">${OP.esc(a.incidentRef)}</a>` : '<span class="text-muted">-</span>'}</td></tr>`).join('')
        : `<tr><td colspan="8">${OP.empty('No alerts match your filters', 'fa-bell-slash')}</td></tr>`;
      OP.renderPager(OP.$('#pager'), res, (p) => { state.page = p; load(); });
    } catch (e) { body.innerHTML = `<tr><td colspan="8" class="text-danger p-4">${OP.esc(OP.errorText(e))}</td></tr>`; }
  }

  function showResults(results) {
    OP.$('#simResult').innerHTML = results.map(r => `<div class="d-flex align-items-center gap-2 mb-1">
      ${r.duplicate ? '<span class="op-badge b-warning"><i class="fa-solid fa-link"></i>Correlated</span>' : '<span class="op-badge b-success"><i class="fa-solid fa-plus"></i>New incident</span>'}
      <span>${OP.esc(r.message)}</span>${r.incidentId ? `<a href="incident-detail.html?id=${r.incidentId}" class="small">Open ${OP.esc(r.incidentRef)}</a>` : ''}</div>`).join('');
  }

  if (canWrite) {
    OP.$('#simWrap').classList.remove('d-none');
    OP.$('#btnCustom').classList.remove('d-none');
    try {
      const sc = await OP.get('/api/alerts/scenarios');
      OP.$('#simScenario').innerHTML = '<option value="RANDOM">Random scenario</option>' + sc.map(s => `<option value="${OP.esc(s.code)}">${OP.esc(s.label)} - ${OP.esc(s.serviceName)} (${s.severity})</option>`).join('');
    } catch (e) { OP.toast(OP.errorText(e), 'danger'); }
    OP.$('#simRun').addEventListener('click', async () => {
      const btn = OP.$('#simRun'); btn.disabled = true;
      try {
        const res = await OP.post('/api/alerts/simulate', { scenario: OP.$('#simScenario').value, count: Number(OP.$('#simCount').value) || 1 });
        showResults(res); load();
      } catch (e) { OP.toast(OP.errorText(e), 'danger'); } finally { btn.disabled = false; }
    });
    OP.$('#btnCustom').addEventListener('click', () => OP.dialog({
      title: 'Send custom alert', submitText: 'Send alert', size: 'modal-lg',
      html: `<div class="row g-3">
        <div class="col-md-6"><label class="form-label">Service *</label><select class="form-select" name="serviceName" required>${OP.options(services.filter(s => s.active).map(s => ({ value: s.name, label: s.name })), '', 'Select service...')}</select></div>
        <div class="col-md-3"><label class="form-label">Category *</label><select class="form-select" name="category" required>${OP.enumOptions(OP.enums.category, 'API')}</select></div>
        <div class="col-md-3"><label class="form-label">Severity *</label><select class="form-select" name="severity" required>${OP.enumOptions(OP.enums.severity, 'HIGH')}</select></div>
        <div class="col-12"><label class="form-label">Description *</label><input class="form-control" name="description" maxlength="1000" required placeholder="e.g. Payment API unavailable"></div>
        <div class="col-md-6"><label class="form-label">Source system *</label><input class="form-control" name="sourceSystem" maxlength="100" value="Manual entry" required></div>
        <div class="col-md-3"><label class="form-label">Metadata key</label><input class="form-control" name="mk" maxlength="50" placeholder="host"></div>
        <div class="col-md-3"><label class="form-label">Metadata value</label><input class="form-control" name="mv" maxlength="200" placeholder="node-3"></div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        const body = { serviceName: d.serviceName, category: d.category, severity: d.severity, description: d.description, sourceSystem: d.sourceSystem };
        if (d.mk && d.mv) body.metadata = { [d.mk]: d.mv };
        const r = await OP.post('/api/alerts', body);
        showResults([r]);
        OP.toast(r.message, r.duplicate ? 'warning' : 'success', 'Alert processed');
        load();
      }
    }));
  }

  OP.realtime.on('incidents', OP.debounce(load, 800));
  load();
})();
