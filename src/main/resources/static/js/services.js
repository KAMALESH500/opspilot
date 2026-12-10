(async function () {
  'use strict';
  const user = await OP.initPage();
  const isAdmin = user.role === 'ADMIN';
  let list = [];
  if (isAdmin) { const b = OP.$('#btnNew'); b.classList.remove('d-none'); b.addEventListener('click', () => form(null)); }
  OP.$('#btnRefresh').addEventListener('click', load);

  async function load() {
    try {
      list = await OP.get('/api/services');
      OP.$('#grid').innerHTML = list.length ? list.map(s => {
        const cls = s.availabilityPct < 97 ? 'bad' : s.availabilityPct < 99.5 ? 'warn' : 'ok';
        return `<div class="col-md-6 col-xl-4"><div class="op-card op-service-card">
          <div class="d-flex justify-content-between align-items-start mb-2"><div><div class="fw-semibold fs-6">${OP.esc(s.name)}</div><div class="small text-muted">${OP.esc(s.description || '')}</div></div>${OP.badge.health(s.healthStatus)}</div>
          <div class="d-flex flex-wrap gap-1 mb-3">${OP.badge.category(s.category)}<span class="op-badge b-${s.criticality === 'CRITICAL' ? 'down' : s.criticality.toLowerCase()}">${OP.title(s.criticality)} criticality</span>
            ${s.customerFacing ? '<span class="op-badge b-neutral">Customer-facing</span>' : ''}${s.active ? '' : '<span class="op-badge b-neutral">Inactive</span>'}</div>
          <div class="d-flex justify-content-between small mb-1"><span class="text-muted">Availability</span><strong>${OP.fmt.pct(s.availabilityPct)}</strong></div>
          <div class="op-progress mb-3"><span class="${cls}" style="width:${Math.max(0, Math.min(100, s.availabilityPct))}%"></span></div>
          <div class="d-flex justify-content-between small"><span class="text-muted">Active alerts</span><strong>${s.activeAlerts}</strong></div>
          <div class="d-flex justify-content-between small"><span class="text-muted">Open incidents</span><strong>${s.openIncidents}</strong></div>
          <div class="d-flex justify-content-between small mb-2"><span class="text-muted">Last health check</span><span>${OP.fmt.ago(s.lastCheckAt)}</span></div>
          <div class="d-flex justify-content-between align-items-center"><a href="incidents.html?search=${encodeURIComponent(s.name)}" class="small">View incidents</a>
          ${isAdmin ? `<button class="btn btn-sm btn-outline-secondary" data-edit="${s.id}"><i class="fa-solid fa-pen me-1"></i>Edit</button>` : ''}</div></div></div>`;
      }).join('') : `<div class="col-12">${OP.empty('No services registered', 'fa-server')}</div>`;
      OP.$$('[data-edit]').forEach(b => b.addEventListener('click', () => form(list.find(s => String(s.id) === b.dataset.edit))));
    } catch (e) { OP.$('#grid').innerHTML = `<div class="col-12 text-danger">${OP.esc(OP.errorText(e))}</div>`; }
  }

  async function form(s) {
    const ok = await OP.dialog({
      title: s ? 'Edit service' : 'Register service', submitText: s ? 'Save' : 'Register',
      html: `<div class="row g-3">
        <div class="col-12"><label class="form-label">Name *</label><input class="form-control" name="name" maxlength="120" required value="${OP.esc(s ? s.name : '')}"></div>
        <div class="col-12"><label class="form-label">Description</label><input class="form-control" name="description" maxlength="500" value="${OP.esc(s ? s.description || '' : '')}"></div>
        <div class="col-md-6"><label class="form-label">Category *</label><select class="form-select" name="category" required>${OP.enumOptions(OP.enums.category, s ? s.category : 'API')}</select></div>
        <div class="col-md-6"><label class="form-label">Business criticality *</label><select class="form-select" name="criticality" required>${OP.enumOptions(OP.enums.criticality, s ? s.criticality : 'MEDIUM')}</select></div>
        <div class="col-6"><div class="form-check"><input type="checkbox" class="form-check-input" id="cf" name="customerFacing" ${s && s.customerFacing ? 'checked' : ''}><label class="form-check-label" for="cf">Customer-facing</label></div></div>
        <div class="col-6"><div class="form-check"><input type="checkbox" class="form-check-input" id="ac" name="active" ${!s || s.active ? 'checked' : ''}><label class="form-check-label" for="ac">Active (monitored)</label></div></div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        if (s) await OP.put('/api/services/' + s.id, d); else await OP.post('/api/services', d);
        OP.toast('Service saved.', 'success');
      }
    });
    if (ok) load();
  }

  OP.realtime.on('dashboard', OP.debounce(load, 1000));
  setInterval(load, 30000);
  load();
})();
