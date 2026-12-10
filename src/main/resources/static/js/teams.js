(async function () {
  'use strict';
  const user = await OP.initPage();
  const isAdmin = user.role === 'ADMIN';
  let list = [];
  if (isAdmin) { const b = OP.$('#btnNew'); b.classList.remove('d-none'); b.addEventListener('click', () => form(null)); OP.$('#thActions').textContent = 'Actions'; }

  async function load() {
    try {
      list = await OP.get('/api/teams');
      OP.$('#body').innerHTML = list.length ? list.map(t => {
        const cls = t.loadPct >= 100 ? 'bad' : t.loadPct >= 70 ? 'warn' : 'ok';
        return `<tr><td class="fw-semibold">${OP.esc(t.name)}</td><td>${OP.badge.category(t.specialization)}</td>
          <td>${t.available ? '<span class="op-badge b-healthy">Available</span>' : '<span class="op-badge b-neutral">Unavailable</span>'}</td>
          <td>${t.members}</td><td>${t.openIncidents} <span class="text-muted">/ ${t.maxCapacity}</span></td>
          <td><div class="d-flex align-items-center gap-2"><div class="op-progress flex-grow-1"><span class="${cls}" style="width:${Math.min(100, t.loadPct)}%"></span></div><span class="small">${t.loadPct}%</span></div></td>
          <td class="text-end">${isAdmin ? `<button class="btn btn-sm btn-outline-secondary" data-edit="${t.id}"><i class="fa-solid fa-pen me-1"></i>Edit</button>` : ''}</td></tr>`;
      }).join('') : `<tr><td colspan="7">${OP.empty('No teams yet')}</td></tr>`;
      OP.$$('[data-edit]').forEach(b => b.addEventListener('click', () => form(list.find(t => String(t.id) === b.dataset.edit))));
    } catch (e) { OP.$('#body').innerHTML = `<tr><td colspan="7" class="text-danger p-4">${OP.esc(OP.errorText(e))}</td></tr>`; }
  }

  async function form(t) {
    const ok = await OP.dialog({
      title: t ? 'Edit team' : 'New team', submitText: t ? 'Save' : 'Create team',
      html: `<div class="row g-3">
        <div class="col-12"><label class="form-label">Team name *</label><input class="form-control" name="name" maxlength="100" required value="${OP.esc(t ? t.name : '')}"></div>
        <div class="col-md-6"><label class="form-label">Specialisation *</label><select class="form-select" name="specialization" required>${OP.enumOptions(OP.enums.category, t ? t.specialization : 'APPLICATION')}</select></div>
        <div class="col-md-6"><label class="form-label">Max concurrent incidents *</label><input type="number" class="form-control" name="maxCapacity" min="1" max="100" required value="${t ? t.maxCapacity : 10}"></div>
        <div class="col-12"><div class="form-check form-switch"><input type="checkbox" class="form-check-input" id="av" name="available" ${!t || t.available ? 'checked' : ''}><label class="form-check-label" for="av">Available for new assignments</label></div></div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        if (t) await OP.put('/api/teams/' + t.id, d); else await OP.post('/api/teams', d);
        OP.toast('Team saved.', 'success');
      }
    });
    if (ok) load();
  }
  OP.realtime.on('incidents', OP.debounce(load, 1000));
  load();
})();
