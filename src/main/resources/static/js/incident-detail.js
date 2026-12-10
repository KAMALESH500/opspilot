(async function () {
  'use strict';
  const user = await OP.initPage();
  const A = OP.incidentActions;
  const id = OP.param('id');
  const root = OP.$('#root');
  if (!id) { root.innerHTML = OP.empty('No incident specified'); return; }
  let detail = null;

  const tone = (a, nv) => /BREACH|ESCALAT/.test(a) ? 'bad' : /PRIORITY|REOPEN|REASSIGN/.test(a) ? 'warn' : (/RESOLVED|CLOSED/.test(nv || '') || /RESOLUTION|ROOT/.test(a)) ? 'ok' : '';

  async function load() {
    try { detail = await OP.get('/api/incidents/' + id); render(); }
    catch (e) { root.innerHTML = `<div class="op-card">${OP.empty(e.status === 404 ? 'Incident not found' : OP.errorText(e), 'fa-circle-exclamation')}</div>`; }
  }

  function render() {
    const i = detail.incident, open = !['RESOLVED', 'CLOSED'].includes(i.status);
    const btns = [];
    if (detail.allowedTransitions.length) btns.push('<button class="btn btn-primary btn-sm" id="bStatus"><i class="fa-solid fa-arrows-rotate me-1"></i>Update status</button>');
    if (user.role === 'ADMIN' && open) btns.push('<button class="btn btn-outline-secondary btn-sm" id="bAssign"><i class="fa-solid fa-user-plus me-1"></i>Assign</button>');
    if (detail.canModify && i.status !== 'CLOSED') btns.push('<button class="btn btn-outline-secondary btn-sm" id="bEdit"><i class="fa-solid fa-pen me-1"></i>Edit</button>');
    if (user.role === 'ENGINEER' && detail.canModify && open) btns.push('<button class="btn btn-outline-warning btn-sm" id="bReassign"><i class="fa-solid fa-right-left me-1"></i>Request reassignment</button>');

    const alertsRows = detail.alerts.length ? detail.alerts.map(a => `<tr><td class="small">${OP.fmt.dt(a.occurredAt)}</td><td><code>${OP.esc(a.externalId)}</code></td>
      <td>${OP.badge.severity(a.severity)}</td><td>${OP.esc(a.description)}</td><td class="small text-muted">${OP.esc(a.sourceSystem)}</td></tr>`).join('')
      : `<tr><td colspan="5">${OP.empty('No alerts linked (manually created incident)')}</td></tr>`;

    const comments = detail.comments.length ? detail.comments.map(c => `<div class="op-comment"><div class="d-flex justify-content-between mb-1">
      <div><strong>${OP.esc(c.authorName)}</strong> <span class="op-badge b-neutral ms-1">${OP.title(c.type)}</span></div><span class="small text-muted">${OP.fmt.dt(c.createdAt)}</span></div>${OP.esc(c.body)}</div>`).join('')
      : '<div class="text-muted">No comments yet.</div>';

    const canComment = detail.canModify && i.status !== 'CLOSED';
    const commentForm = canComment ? `<form id="cForm" class="mt-3" novalidate><div class="row g-2">
        <div class="col-md-3"><select class="form-select" name="type">${OP.enumOptions(['INVESTIGATION', 'ROOT_CAUSE', 'RESOLUTION', 'NOTE'], 'INVESTIGATION')}</select></div>
        <div class="col-md-9"><textarea class="form-control" name="body" rows="2" maxlength="4000" placeholder="Add an investigation comment, root cause or resolution note..." required></textarea></div>
        <div class="col-12 text-end"><button class="btn btn-primary btn-sm" type="submit"><i class="fa-solid fa-paper-plane me-1"></i>Add comment</button></div></div></form>` : '';

    const timeline = detail.history.map(h => `<li class="${tone(h.action, h.newValue)}"><span class="pt"></span>
      <div class="fw-semibold">${OP.esc(OP.title(h.action))}</div>
      ${h.newValue ? `<div class="small">${h.oldValue ? OP.esc(h.oldValue) + ' &rarr; ' : ''}${OP.esc(h.newValue)}</div>` : ''}
      <div class="small text-muted">${OP.esc(h.actorName)} &middot; ${OP.fmt.dt(h.createdAt)}</div></li>`).join('');

    const esc = detail.escalations.length ? `<div class="op-card mb-3"><div class="op-card-h text-danger"><span><i class="fa-solid fa-arrow-up-right-dots me-2"></i>Escalations</span></div><div class="op-card-b">${
      detail.escalations.map(e => `<div class="mb-2"><span class="op-badge b-breached">Level ${e.level}</span> <span class="small text-muted">${OP.fmt.dt(e.createdAt)}</span><div class="small">${OP.esc(e.reason)}</div></div>`).join('')}</div></div>` : '';

    const clock = (label, due, breached, done) => `<div class="mb-3"><div class="d-flex justify-content-between"><span class="text-muted">${label}</span>${breached ? OP.badge.sla('BREACHED') : done ? OP.badge.sla('MET') : ''}</div>
      <div>Due ${OP.fmt.dt(due)}</div>${!done && due ? `<div class="sla-clock fs-5" data-due="${OP.esc(due)}"></div>` : ''}</div>`;
    const respondedDone = !!i.respondedAt || !open;
    const slaCard = i.responseDueAt ? `<div class="op-card mb-3"><div class="op-card-h"><span>SLA</span>${OP.badge.sla(i.slaState)}</div><div class="op-card-b">
      ${clock('Response', i.responseDueAt, i.responseBreached, respondedDone)}${clock('Resolution', i.resolutionDueAt, i.resolutionBreached, !open)}
      <div class="small text-muted">Demonstration targets for ${i.priority}, configurable on the SLA page.</div></div></div>` : '';

    root.innerHTML = `
      <div class="op-card mb-3"><div class="op-card-b d-flex flex-wrap justify-content-between gap-3">
        <div><div class="text-muted mb-1">${OP.esc(i.refNo)} &middot; ${OP.esc(i.serviceName)}</div><h3 class="mb-2">${OP.esc(i.title)}</h3>
          <div class="d-flex flex-wrap gap-2">${OP.badge.priority(i.priority)}${OP.badge.status(i.status)}${OP.badge.severity(i.severity)}${OP.badge.category(i.category)}${i.customerImpact ? '<span class="op-badge b-down"><i class="fa-solid fa-users"></i>Customer impact</span>' : ''}</div></div>
        <div class="d-flex gap-2 align-items-start flex-wrap">${btns.join('')}</div></div></div>
      <div class="row g-3"><div class="col-lg-8">
        <div class="op-card mb-3"><div class="op-card-h">Description</div><div class="op-card-b" style="white-space:pre-wrap">${OP.esc(i.description || 'No description')}</div></div>
        <div class="op-card mb-3"><div class="op-card-h">Root cause and resolution</div><div class="op-card-b"><dl class="op-kv">
          <dt>Root cause</dt><dd style="white-space:pre-wrap">${i.rootCause ? OP.esc(i.rootCause) : '<span class="text-muted">Not recorded</span>'}</dd>
          <dt>Resolution</dt><dd style="white-space:pre-wrap">${i.resolutionNotes ? OP.esc(i.resolutionNotes) : '<span class="text-muted">Not recorded</span>'}</dd></dl></div></div>
        <div class="op-card mb-3"><div class="op-card-h"><span>Correlated alerts</span><span class="op-badge ${i.alertCount > 1 ? 'b-warning' : 'b-neutral'}"><i class="fa-solid fa-link"></i>${i.alertCount}</span></div>
          <div class="table-responsive"><table class="table op-table"><thead><tr><th>Time</th><th>Alert</th><th>Severity</th><th>Description</th><th>Source</th></tr></thead><tbody>${alertsRows}</tbody></table></div></div>
        <div class="op-card"><div class="op-card-h">Investigation and comments</div><div class="op-card-b">${comments}${commentForm}</div></div>
      </div><div class="col-lg-4">
        ${slaCard}${esc}
        <div class="op-card mb-3"><div class="op-card-h">Assignment</div><div class="op-card-b"><dl class="op-kv">
          <dt>Team</dt><dd>${OP.esc(i.assignedTeamName || 'Unassigned')}</dd><dt>Engineer</dt><dd>${OP.esc(i.assignedEngineerName || 'Unclaimed')}</dd></dl>
          ${detail.assignments.length ? `<hr><div class="small text-muted mb-1">History</div>${detail.assignments.map(a => `<div class="small mb-1"><strong>${OP.esc(a.teamName)}</strong>${a.engineerName ? ' / ' + OP.esc(a.engineerName) : ''}<div class="text-muted">${OP.esc(a.assignedByName)} &middot; ${OP.fmt.dt(a.assignedAt)}${a.reason ? ' &middot; ' + OP.esc(a.reason) : ''}</div></div>`).join('')}` : ''}</div></div>
        <div class="op-card mb-3"><div class="op-card-h">Details</div><div class="op-card-b"><dl class="op-kv">
          <dt>Created</dt><dd>${OP.fmt.dt(i.createdAt)}</dd><dt>Acknowledged</dt><dd>${OP.fmt.dt(i.respondedAt)}</dd>
          <dt>Resolved</dt><dd>${OP.fmt.dt(i.resolvedAt)}</dd><dt>Closed</dt><dd>${OP.fmt.dt(i.closedAt)}</dd>
          <dt>Services affected</dt><dd>${i.affectedServices}</dd><dt>Escalation level</dt><dd>${i.escalationLevel}</dd></dl></div></div>
        <div class="op-card"><div class="op-card-h">Timeline</div><div class="op-card-b"><ul class="op-timeline">${timeline}</ul></div></div>
      </div></div>`;

    const on = (sel, fn) => { const el = OP.$(sel); if (el) el.addEventListener('click', fn); };
    const fail = (e) => OP.toast(OP.errorText(e), 'danger');
    on('#bStatus', () => A.status(id, load).catch(fail));
    on('#bAssign', () => A.assign(id, load).catch(fail));
    on('#bEdit', () => A.edit(i, load));
    on('#bReassign', () => A.requestReassign(i, load));
    const form = OP.$('#cForm');
    if (form) form.addEventListener('submit', async (e) => {
      e.preventDefault();
      if (!form.checkValidity()) { form.classList.add('was-validated'); return; }
      try { await OP.post('/api/incidents/' + id + '/comments', OP.formData(form)); OP.toast('Comment added.', 'success'); load(); }
      catch (ex) { OP.toast(OP.errorText(ex), 'danger'); }
    });
  }

  OP.realtime.on('incidents', (ev) => { if (String(ev.incidentId) === String(id)) OP.debounce(load, 500)(); });
  load();
})();
