(async function () {
  'use strict';
  const user = await OP.initPage();
  const isAdmin = user.role === 'ADMIN';
  let rules = [];

  try {
    const s = await OP.get('/api/settings');
    OP.$('#sys').innerHTML = [
      ['Version', s.applicationVersion], ['Duplicate window', s.duplicateWindowMinutes + ' min'], ['SLA check interval', s.slaCheckIntervalSeconds + ' s'],
      ['Escalation interval', s.escalationIntervalMinutes + ' min'], ['Max escalation level', s.maxEscalationLevel],
      ['Alert simulation', s.simulationEnabled ? 'On (every ' + s.simulationIntervalSeconds + ' s)' : 'Off'], ['Session length', s.jwtExpirationMinutes + ' min']
    ].map(([k, v]) => `<dt>${OP.esc(k)}</dt><dd>${OP.esc(v)}</dd>`).join('');
  } catch (e) { OP.$('#sys').innerHTML = `<dd class="text-danger">${OP.esc(OP.errorText(e))}</dd>`; }

  if (!isAdmin) { OP.$('#rulesWrap').classList.add('d-none'); return; }
  OP.$('#btnRule').classList.remove('d-none');
  OP.$('#btnRule').addEventListener('click', () => form(null));

  async function load() {
    try {
      rules = await OP.get('/api/classification-rules');
      OP.$('#rulesBody').innerHTML = rules.length ? rules.map(r => `<tr><td>${r.ruleOrder}</td><td class="fw-semibold">${OP.esc(r.name)}</td>
        <td>${r.minSeverity ? OP.badge.severity(r.minSeverity) : '<span class="text-muted">any</span>'}</td><td>${r.minCriticality ? OP.badge.severity(r.minCriticality) : '<span class="text-muted">any</span>'}</td>
        <td>${r.customerImpactRequired ? 'Required' : '<span class="text-muted">-</span>'}</td><td>${r.minAffectedServices}</td><td>${OP.badge.priority(r.resultingPriority)}</td><td>${OP.badge.active(r.active)}</td>
        <td class="text-end"><div class="d-flex gap-1 justify-content-end"><button class="btn btn-sm btn-outline-secondary" data-edit="${r.id}"><i class="fa-solid fa-pen"></i></button>
        <button class="btn btn-sm btn-outline-danger" data-del="${r.id}"><i class="fa-solid fa-trash"></i></button></div></td></tr>`).join('')
        : `<tr><td colspan="9">${OP.empty('No rules - the scoring model decides every priority')}</td></tr>`;
      OP.$$('[data-edit]').forEach(b => b.addEventListener('click', () => form(rules.find(r => String(r.id) === b.dataset.edit))));
      OP.$$('[data-del]').forEach(b => b.addEventListener('click', async () => {
        const r = rules.find(x => String(x.id) === b.dataset.del);
        if (!(await OP.confirm({ title: 'Delete rule', message: `Delete the rule "${r.name}"?`, confirmText: 'Delete', danger: true }))) return;
        try { await OP.del('/api/classification-rules/' + r.id); OP.toast('Rule deleted.', 'success'); load(); } catch (e) { OP.toast(OP.errorText(e), 'danger'); }
      }));
    } catch (e) { OP.$('#rulesBody').innerHTML = `<tr><td colspan="9" class="text-danger">${OP.esc(OP.errorText(e))}</td></tr>`; }
  }

  async function form(r) {
    const ok = await OP.dialog({
      title: r ? 'Edit rule' : 'Add classification rule', size: 'modal-lg', submitText: r ? 'Save' : 'Add rule',
      html: `<div class="row g-3">
        <div class="col-md-9"><label class="form-label">Rule name *</label><input class="form-control" name="name" maxlength="150" required value="${OP.esc(r ? r.name : '')}"></div>
        <div class="col-md-3"><label class="form-label">Order *</label><input type="number" min="1" max="10000" class="form-control" name="ruleOrder" required value="${r ? r.ruleOrder : 100}"></div>
        <div class="col-md-4"><label class="form-label">Minimum severity</label><select class="form-select" name="minSeverity">${OP.enumOptions(OP.enums.severity, r ? r.minSeverity : '', 'Any')}</select></div>
        <div class="col-md-4"><label class="form-label">Minimum service criticality</label><select class="form-select" name="minCriticality">${OP.enumOptions(OP.enums.criticality, r ? r.minCriticality : '', 'Any')}</select></div>
        <div class="col-md-4"><label class="form-label">Minimum services affected</label><input type="number" min="1" max="50" class="form-control" name="minAffectedServices" value="${r ? r.minAffectedServices : 1}"></div>
        <div class="col-md-4"><label class="form-label">Resulting priority *</label><select class="form-select" name="resultingPriority" required>${OP.enumOptions(OP.enums.priority, r ? r.resultingPriority : 'P2')}</select></div>
        <div class="col-md-4 d-flex align-items-end"><div class="form-check"><input type="checkbox" class="form-check-input" id="rc" name="customerImpactRequired" ${r && r.customerImpactRequired ? 'checked' : ''}><label class="form-check-label" for="rc">Requires customer impact</label></div></div>
        <div class="col-md-4 d-flex align-items-end"><div class="form-check form-switch"><input type="checkbox" class="form-check-input" id="ra" name="active" ${!r || r.active ? 'checked' : ''}><label class="form-check-label" for="ra">Active</label></div></div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        if (r) await OP.put('/api/classification-rules/' + r.id, d); else await OP.post('/api/classification-rules', d);
        OP.toast('Rule saved. It applies to new incidents.', 'success');
      }
    });
    if (ok) load();
  }
  load();
})();
