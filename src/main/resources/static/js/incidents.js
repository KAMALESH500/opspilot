(async function () {
  'use strict';
  const user = await OP.initPage();
  const A = OP.incidentActions;
  const state = { page: 0, size: 10, sort: 'createdAt', dir: 'desc' };
  let rows = {};

  if (user.role !== 'VIEWER') { const b = OP.$('#btnNew'); b.classList.remove('d-none'); b.addEventListener('click', () => A.create(load)); }
  if (user.role === 'ENGINEER') OP.$('#mineWrap').classList.remove('d-none');

  // filter controls
  OP.$('#fPriority').innerHTML = OP.enumOptions(OP.enums.priority, OP.param('priority') || '', 'All priorities');
  OP.$('#fStatus').innerHTML = OP.enumOptions(OP.enums.status, OP.param('status') || '', 'All statuses');
  OP.$('#fSearch').value = OP.param('search') || '';
  if (OP.param('mine')) { OP.$('#fMine').checked = true; OP.$('#fOpen').checked = true; }
  try {
    const [services, engineers] = await Promise.all([OP.get('/api/services'), OP.get('/api/lookup/engineers')]);
    OP.$('#fService').innerHTML = OP.options(services.map(s => ({ value: s.id, label: s.name })), '', 'All services');
    OP.$('#fEngineer').innerHTML = OP.options(engineers.map(e => ({ value: e.id, label: e.fullName })), '', 'Any engineer');
  } catch (e) { OP.toast(OP.errorText(e), 'danger'); }

  OP.sortable(OP.$('#tbl'), state, () => { state.page = 0; load(); });
  const reload = () => { state.page = 0; load(); };
  ['fPriority', 'fStatus', 'fService', 'fEngineer', 'fOpen', 'fMine'].forEach(id => OP.$('#' + id).addEventListener('change', reload));
  OP.$('#fSearch').addEventListener('input', OP.debounce(reload, 350));
  OP.$('#fClear').addEventListener('click', () => {
    ['fSearch', 'fPriority', 'fStatus', 'fService', 'fEngineer'].forEach(id => { OP.$('#' + id).value = ''; });
    OP.$('#fOpen').checked = false; OP.$('#fMine').checked = false; reload();
  });

  function query() {
    return {
      page: state.page, size: state.size, sort: state.sort, dir: state.dir,
      search: OP.$('#fSearch').value.trim(), priority: OP.$('#fPriority').value, status: OP.$('#fStatus').value,
      serviceId: OP.$('#fService').value, engineerId: OP.$('#fEngineer').value,
      openOnly: OP.$('#fOpen').checked ? true : '', assignedToMe: OP.$('#fMine').checked ? true : ''
    };
  }

  function actionButtons(i) {
    const b = [`<a class="btn btn-sm btn-light" href="incident-detail.html?id=${i.id}" title="View details"><i class="fa-regular fa-eye"></i></a>`];
    const open = !['RESOLVED', 'CLOSED'].includes(i.status);
    if (user.role === 'ADMIN' && open) b.push(`<button class="btn btn-sm btn-outline-secondary" data-act="assign" data-id="${i.id}" title="Assign"><i class="fa-solid fa-user-plus"></i></button>`);
    if (user.role !== 'VIEWER' && OP.canAct(i, user) && (user.role === 'ADMIN' || open)) b.push(`<button class="btn btn-sm btn-outline-primary" data-act="status" data-id="${i.id}" title="Update status"><i class="fa-solid fa-arrows-rotate"></i></button>`);
    return `<div class="d-flex gap-1 justify-content-end">${b.join('')}</div>`;
  }

  async function load() {
    const body = OP.$('#body');
    try {
      const res = await OP.get('/api/incidents', query());
      rows = {}; res.content.forEach(i => { rows[i.id] = i; });
      body.innerHTML = res.content.length ? res.content.map(i => `<tr class="clickable" data-id="${i.id}">
        <td><div class="fw-semibold">${OP.esc(i.refNo)}</div><div>${OP.esc(i.title)}</div><div class="small text-muted">${OP.esc(i.serviceName)} &middot; ${OP.badge.category(i.category)}</div></td>
        <td>${OP.badge.priority(i.priority)}</td><td>${OP.badge.status(i.status)}</td><td>${OP.slaCell(i)}</td>
        <td>${i.assignedTeamName ? `<div>${OP.esc(i.assignedTeamName)}</div><div class="small text-muted">${OP.esc(i.assignedEngineerName || 'Unclaimed')}</div>` : '<span class="text-muted">Unassigned</span>'}</td>
        <td><span class="op-badge ${i.alertCount > 1 ? 'b-warning' : 'b-neutral'}" title="Correlated alerts"><i class="fa-solid fa-link"></i>${i.alertCount}</span></td>
        <td class="small text-muted">${OP.fmt.dt(i.createdAt)}</td><td>${actionButtons(i)}</td></tr>`).join('')
        : `<tr><td colspan="8">${OP.empty('No incidents match your filters')}</td></tr>`;
      OP.renderPager(OP.$('#pager'), res, (p) => { state.page = p; load(); });
    } catch (e) { body.innerHTML = `<tr><td colspan="8" class="text-danger p-4">${OP.esc(OP.errorText(e))}</td></tr>`; }
  }

  OP.$('#body').addEventListener('click', (ev) => {
    const btn = ev.target.closest('[data-act]');
    if (btn) {
      ev.stopPropagation();
      const fail = (e) => OP.toast(OP.errorText(e), 'danger');
      if (btn.dataset.act === 'assign') A.assign(btn.dataset.id, load).catch(fail);
      else A.status(btn.dataset.id, load).catch(fail);
      return;
    }
    if (ev.target.closest('a')) return;
    const tr = ev.target.closest('tr[data-id]');
    if (tr) location.href = 'incident-detail.html?id=' + tr.dataset.id;
  });

  OP.realtime.on('incidents', OP.debounce(load, 700));
  load();
})();
