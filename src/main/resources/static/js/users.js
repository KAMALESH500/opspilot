(async function () {
  'use strict';
  const me = await OP.initPage();
  let users = [], teams = [];
  OP.$('#fRole').innerHTML = OP.enumOptions(OP.enums.role, '', 'All roles');
  OP.$('#btnNew').addEventListener('click', () => form(null));
  ['fSearch', 'fRole', 'fActive'].forEach(id => OP.$('#' + id).addEventListener(id === 'fSearch' ? 'input' : 'change', draw));

  async function load() {
    try { [users, teams] = await Promise.all([OP.get('/api/users'), OP.get('/api/teams')]); draw(); }
    catch (e) { OP.$('#body').innerHTML = `<tr><td colspan="7" class="text-danger p-4">${OP.esc(OP.errorText(e))}</td></tr>`; }
  }

  function draw() {
    const q = OP.$('#fSearch').value.trim().toLowerCase(), role = OP.$('#fRole').value, act = OP.$('#fActive').value;
    const list = users.filter(u => (!q || (u.fullName + ' ' + u.username + ' ' + u.email).toLowerCase().includes(q)) && (!role || u.role === role) && (!act || String(u.active) === act));
    OP.$('#body').innerHTML = list.length ? list.map(u => `<tr><td><div class="d-flex align-items-center gap-2"><span class="op-avatar">${OP.esc(OP.initials(u.fullName))}</span>
      <div><div class="fw-semibold">${OP.esc(u.fullName)}</div><div class="small text-muted">${OP.esc(u.email)}</div></div></div></td>
      <td><code>${OP.esc(u.username)}</code></td><td>${OP.badge.role(u.role)}</td><td>${OP.esc(u.teamName || '-')}</td><td>${OP.badge.active(u.active)}</td>
      <td class="small text-muted">${OP.fmt.date(u.createdAt)}</td>
      <td class="text-end"><div class="d-flex gap-1 justify-content-end"><button class="btn btn-sm btn-outline-secondary" data-edit="${u.id}"><i class="fa-solid fa-pen"></i></button>
      ${u.active && u.id !== me.id ? `<button class="btn btn-sm btn-outline-danger" data-off="${u.id}" title="Deactivate"><i class="fa-solid fa-user-slash"></i></button>` : ''}</div></td></tr>`).join('')
      : `<tr><td colspan="7">${OP.empty('No users match')}</td></tr>`;
    OP.$$('[data-edit]').forEach(b => b.addEventListener('click', () => form(users.find(u => String(u.id) === b.dataset.edit))));
    OP.$$('[data-off]').forEach(b => b.addEventListener('click', async () => {
      const u = users.find(x => String(x.id) === b.dataset.off);
      if (!(await OP.confirm({ title: 'Deactivate user', message: `Deactivate ${u.fullName}? They will be signed out and unable to log in.`, confirmText: 'Deactivate', danger: true }))) return;
      try { await OP.del('/api/users/' + u.id); OP.toast('User deactivated.', 'success'); load(); } catch (e) { OP.toast(OP.errorText(e), 'danger'); }
    }));
  }

  async function form(u) {
    const ok = await OP.dialog({
      title: u ? 'Edit user - ' + u.username : 'New user', submitText: u ? 'Save' : 'Create user', size: 'modal-lg',
      html: `<div class="row g-3">
        ${u ? '' : '<div class="col-md-6"><label class="form-label">Username *</label><input class="form-control" name="username" minlength="3" maxlength="50" pattern="[A-Za-z0-9._-]+" required></div>'}
        <div class="col-md-6"><label class="form-label">Full name *</label><input class="form-control" name="fullName" maxlength="120" required value="${OP.esc(u ? u.fullName : '')}"></div>
        <div class="col-md-6"><label class="form-label">Email *</label><input type="email" class="form-control" name="email" maxlength="150" required value="${OP.esc(u ? u.email : '')}"></div>
        <div class="col-md-6"><label class="form-label">Role *</label><select class="form-select" name="role" required ${u && u.id === me.id ? 'disabled' : ''}>${OP.enumOptions(OP.enums.role, u ? u.role : 'ENGINEER')}</select></div>
        <div class="col-md-6"><label class="form-label">Team</label><select class="form-select" name="teamId">${OP.options(teams.map(t => ({ value: t.id, label: t.name })), u ? u.teamId : '', 'No team')}</select></div>
        <div class="col-md-6"><label class="form-label">${u ? 'New password (leave empty to keep)' : 'Password *'}</label><input type="password" class="form-control" name="password" autocomplete="new-password" ${u ? '' : 'required'} minlength="${u ? 0 : 8}"></div>
        <div class="col-12"><div class="form-check form-switch"><input type="checkbox" class="form-check-input" id="ua" name="active" ${!u || u.active ? 'checked' : ''} ${u && u.id === me.id ? 'disabled' : ''}><label class="form-check-label" for="ua">Account active</label></div></div>
        <div class="col-12 small text-muted">Passwords need 8+ characters with upper-case, lower-case and a digit. Only engineers should belong to a team; viewers cannot.</div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        const body = { email: d.email, fullName: d.fullName, password: d.password, teamId: d.teamId ? Number(d.teamId) : null };
        if (u) {
          body.clearTeam = !d.teamId;
          if (u.id !== me.id) { body.role = d.role; body.active = d.active; }
          await OP.put('/api/users/' + u.id, body);
        } else {
          Object.assign(body, { username: d.username, role: d.role, active: d.active });
          await OP.post('/api/users', body);
        }
        OP.toast('User saved.', 'success');
      }
    });
    if (ok) load();
  }
  load();
})();
