(function () {
  'use strict';
  if (OP.param('expired')) OP.$('#expired').classList.remove('d-none');
  if (OP.token()) {   // already signed in?
    OP.api('/api/auth/me', { noRedirect: true }).then(u => location.replace(OP.home(u))).catch(() => OP.clearSession());
  }
  const form = OP.$('#loginForm'), err = OP.$('#error'), btn = OP.$('#submit');
  OP.$$('.demo').forEach(r => r.addEventListener('click', () => { OP.$('#username').value = r.dataset.u; OP.$('#password').value = r.dataset.p; }));
  OP.$('#togglePw').addEventListener('click', () => {
    const f = OP.$('#password'); f.type = f.type === 'password' ? 'text' : 'password';
  });
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    err.classList.add('d-none');
    const username = OP.$('#username').value.trim(), password = OP.$('#password').value;
    if (!username || !password) { err.textContent = 'Enter your username and password.'; err.classList.remove('d-none'); return; }
    btn.disabled = true; btn.textContent = 'Signing in...';
    try {
      const res = await OP.api('/api/auth/login', { method: 'POST', body: { username, password }, noRedirect: true });
      OP.setSession(res.token, res.user);
      location.href = OP.home(res.user);
    } catch (ex) {
      err.textContent = ex.status === 401 ? 'Invalid username or password.' : OP.errorText(ex);
      err.classList.remove('d-none');
      btn.disabled = false; btn.textContent = 'Sign in';
    }
  });
})();
