(async function () {
  'use strict';
  const user = await OP.initPage();
  function paint(u) {
    OP.$('#account').innerHTML = `<div class="d-flex align-items-center gap-3 mb-3"><span class="op-avatar" style="width:56px;height:56px;font-size:20px">${OP.esc(OP.initials(u.fullName))}</span>
      <div><div class="fs-5 fw-semibold">${OP.esc(u.fullName)}</div>${OP.badge.role(u.role)}</div></div>
      <dl class="op-kv"><dt>Username</dt><dd><code>${OP.esc(u.username)}</code></dd><dt>Email</dt><dd>${OP.esc(u.email)}</dd>
      <dt>Team</dt><dd>${OP.esc(u.teamName || '-')}</dd><dt>Member since</dt><dd>${OP.fmt.date(u.createdAt)}</dd></dl>`;
    OP.$('[name=fullName]', OP.$('#profileForm')).value = u.fullName;
    OP.$('[name=email]', OP.$('#profileForm')).value = u.email;
  }
  paint(user);

  OP.$('#profileForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const f = e.target;
    if (!f.checkValidity()) { f.classList.add('was-validated'); return; }
    try { const u = await OP.put('/api/auth/me', OP.formData(f)); OP.setSession(OP.token(), u); paint(u); OP.toast('Profile updated.', 'success'); }
    catch (ex) { OP.toast(OP.errorText(ex), 'danger'); }
  });

  OP.$('#pwForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const f = e.target, d = OP.formData(f);
    if (!f.checkValidity()) { f.classList.add('was-validated'); return; }
    if (d.newPassword !== d.confirm) { OP.toast('The new passwords do not match.', 'warning'); return; }
    if (!(await OP.confirm({ title: 'Change password', message: 'You will be signed out on all devices after changing your password.', confirmText: 'Change password' }))) return;
    try {
      await OP.put('/api/auth/password', { currentPassword: d.currentPassword, newPassword: d.newPassword });
      OP.clearSession();
      location.href = 'login.html';
    } catch (ex) { OP.toast(OP.errorText(ex), 'danger'); }
  });
})();
