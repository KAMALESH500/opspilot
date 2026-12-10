(async function () {
  'use strict';
  const user = await OP.initPage();
  const A = OP.incidentActions;
  OP.$('#btnNew').addEventListener('click', () => A.create(load));
  OP.$('#btnRefresh').addEventListener('click', load);

  function actions(i, claim) {
    const b = [];
    if (i.status === 'ASSIGNED') b.push(`<button class="btn btn-sm btn-primary" data-act="ack" data-id="${i.id}">${claim ? 'Claim &amp; acknowledge' : 'Acknowledge'}</button>`);
    if (i.status === 'ACKNOWLEDGED') b.push(`<button class="btn btn-sm btn-primary" data-act="start" data-id="${i.id}">Start work</button>`);
    if (OP.canAct(i, user) && ['ACKNOWLEDGED', 'IN_PROGRESS'].includes(i.status)) b.push(`<button class="btn btn-sm btn-outline-secondary" data-act="status" data-id="${i.id}">Update</button>`);
    b.push(`<a class="btn btn-sm btn-light" href="incident-detail.html?id=${i.id}">View</a>`);
    return `<div class="d-flex gap-1 justify-content-end flex-wrap">${b.join('')}</div>`;
  }
  function row(i, claim) {
    return `<tr data-row="${i.id}"><td><a class="fw-semibold" href="incident-detail.html?id=${i.id}">${OP.esc(i.refNo)}</a><div>${OP.esc(i.title)}</div>
      <div class="small text-muted">${OP.esc(i.serviceName)} &middot; ${i.alertCount} alert${i.alertCount === 1 ? '' : 's'}</div></td>
      <td>${OP.badge.priority(i.priority)}</td><td>${OP.badge.status(i.status)}</td><td>${OP.slaCell(i)}</td>
      <td class="small text-muted">${OP.fmt.ago(i.createdAt)}</td><td>${actions(i, claim)}</td></tr>`;
  }

  let cache = {};
  async function load() {
    try {
      const [sum, mine, queue] = await Promise.all([
        OP.get('/api/dashboard/my-summary'),
        OP.get('/api/incidents', { assignedToMe: true, openOnly: true, size: 50, sort: 'priority', dir: 'asc' }),
        user.teamId ? OP.get('/api/incidents', { teamId: user.teamId, openOnly: true, size: 50, sort: 'priority', dir: 'asc' }) : Promise.resolve({ content: [] })]);
      OP.$('#kpis').innerHTML =
        OP.kpi('My open incidents', sum.assignedOpen, 'fa-inbox', 'ico-blue') +
        OP.kpi('Critical (P1)', sum.criticalOpen, 'fa-fire', 'ico-red') +
        OP.kpi('SLA at risk', sum.atRisk, 'fa-triangle-exclamation', 'ico-amber') +
        OP.kpi('SLA breached', sum.breached, 'fa-hourglass-end', 'ico-purple') +
        OP.kpi('Resolved (7 days)', sum.resolvedLast7Days, 'fa-circle-check', 'ico-green');
      const unclaimed = queue.content.filter(i => !i.assignedEngineerId);
      cache = {}; [...mine.content, ...unclaimed].forEach(i => { cache[i.id] = i; });
      OP.$('#mineBody').innerHTML = mine.content.length ? mine.content.map(i => row(i, false)).join('') : `<tr><td colspan="6">${OP.empty('Nothing assigned to you right now', 'fa-face-smile')}</td></tr>`;
      OP.$('#queueBody').innerHTML = unclaimed.length ? unclaimed.map(i => row(i, true)).join('') : `<tr><td colspan="6">${OP.empty(user.teamId ? 'The team queue is empty' : 'You are not a member of a team')}</td></tr>`;
    } catch (e) { OP.toast(OP.errorText(e), 'danger', 'Could not load your workspace'); }
  }

  document.addEventListener('click', (ev) => {
    const btn = ev.target.closest('[data-act]');
    if (!btn) return;
    const i = cache[btn.dataset.id];
    if (!i) return;
    if (btn.dataset.act === 'ack') OP.incidentActions.quick(i, 'ACKNOWLEDGED', load);
    else if (btn.dataset.act === 'start') OP.incidentActions.quick(i, 'IN_PROGRESS', load);
    else OP.incidentActions.status(i.id, load).catch(e => OP.toast(OP.errorText(e), 'danger'));
  });

  OP.realtime.on('incidents', OP.debounce(load, 600));
  setInterval(load, 60000);
  load();
})();
