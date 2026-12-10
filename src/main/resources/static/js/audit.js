(async function () {
  'use strict';
  await OP.initPage();
  const state = { page: 0, size: 20 };
  const ids = ['fEntity', 'fAction', 'fActor', 'fFrom', 'fTo'];
  ids.forEach(id => OP.$('#' + id).addEventListener(id === 'fAction' || id === 'fActor' ? 'input' : 'change', OP.debounce(() => { state.page = 0; load(); }, 350)));
  OP.$('#fClear').addEventListener('click', () => { ids.forEach(id => { OP.$('#' + id).value = ''; }); state.page = 0; load(); });
  OP.$('#btnRefresh').addEventListener('click', load);

  async function load() {
    const body = OP.$('#body');
    try {
      const res = await OP.get('/api/audit', { page: state.page, size: state.size, entityType: OP.$('#fEntity').value, action: OP.$('#fAction').value.trim(),
        actor: OP.$('#fActor').value.trim(), from: OP.$('#fFrom').value, to: OP.$('#fTo').value });
      body.innerHTML = res.content.length ? res.content.map(a => `<tr><td class="small text-muted text-nowrap">${OP.fmt.dt(a.createdAt)}</td>
        <td><code>${OP.esc(a.actorUsername)}</code></td><td><span class="op-badge b-neutral">${OP.esc(a.action)}</span></td>
        <td>${OP.esc(a.entityType)}${a.entityId ? ' #' + a.entityId : ''}</td><td>${OP.esc(a.details || '')}</td><td class="small text-muted">${OP.esc(a.ip || '')}</td></tr>`).join('')
        : `<tr><td colspan="6">${OP.empty('No audit entries match', 'fa-clipboard')}</td></tr>`;
      OP.renderPager(OP.$('#pager'), res, (p) => { state.page = p; load(); });
    } catch (e) { body.innerHTML = `<tr><td colspan="6" class="text-danger p-4">${OP.esc(OP.errorText(e))}</td></tr>`; }
  }
  load();
})();
