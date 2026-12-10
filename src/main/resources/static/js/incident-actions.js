/* Shared incident dialogs (create, status, assign, edit, reassignment request) used by several pages. */
(function () {
  'use strict';
  const ACTION_LABEL = {
    ACKNOWLEDGED: 'Acknowledge', IN_PROGRESS: 'Start / resume investigation', RESOLVED: 'Resolve', CLOSED: 'Close'
  };

  const A = {};

  A.create = async function (onDone) {
    const services = (await OP.get('/api/services')).filter(s => s.active);
    const created = await OP.dialog({
      title: 'Create incident', submitText: 'Create incident', size: 'modal-lg',
      html: `<div class="row g-3">
        <div class="col-12"><label class="form-label">Title *</label><input class="form-control" name="title" maxlength="200" required></div>
        <div class="col-md-6"><label class="form-label">Affected service *</label>
          <select class="form-select" name="serviceId" required>${OP.options(services.map(s => ({ value: s.id, label: s.name })), '', 'Select service...')}</select></div>
        <div class="col-md-3"><label class="form-label">Severity *</label><select class="form-select" name="severity" required>${OP.enumOptions(OP.enums.severity, 'MEDIUM')}</select></div>
        <div class="col-md-3"><label class="form-label">Services affected</label><input type="number" min="1" max="50" class="form-control" name="affectedServices" value="1"></div>
        <div class="col-12"><div class="form-check"><input type="checkbox" class="form-check-input" id="ci" name="customerImpact"><label class="form-check-label" for="ci">Customers are impacted</label></div></div>
        <div class="col-12"><label class="form-label">Description</label><textarea class="form-control" rows="4" name="description" maxlength="4000"></textarea></div>
        <div class="col-12 text-muted small">Priority is calculated automatically from severity, service criticality, customer impact and affected services. The incident is then assigned to the best available team.</div></div>`,
      onSubmit: async (el) => {
        const d = OP.formData(el);
        d.serviceId = Number(d.serviceId);
        const inc = await OP.post('/api/incidents', d);
        OP.toast(`${inc.refNo} created as ${inc.priority} and assigned to ${inc.assignedTeamName || 'nobody yet'}.`, 'success', 'Incident created');
      }
    });
    if (created && onDone) onDone();
  };

  A.status = async function (id, onDone) {
    const detail = await OP.get('/api/incidents/' + id);
    const next = detail.allowedTransitions;
    if (!next.length) { OP.toast('No status changes are available to you for this incident right now.', 'warning'); return; }
    const inc = detail.incident;
    const ok = await OP.dialog({
      title: `Update status - ${inc.refNo}`, submitText: 'Update status',
      html: `<div class="mb-3">Current status: ${OP.badge.status(inc.status)}</div>
        <div class="mb-3"><label class="form-label">New status *</label>
          <select class="form-select" name="status" required>${OP.options(next.map(s => ({ value: s, label: ACTION_LABEL[s] || OP.title(s) })), next[0])}</select></div>
        <div id="resolveFields" class="d-none">
          <div class="mb-3"><label class="form-label">Root cause</label><textarea class="form-control" rows="2" name="rootCause" maxlength="4000">${OP.esc(inc.rootCause || '')}</textarea></div>
          <div class="mb-3"><label class="form-label">Resolution notes *</label><textarea class="form-control" rows="3" name="resolutionNotes" maxlength="4000">${OP.esc(inc.resolutionNotes || '')}</textarea></div></div>
        <div class="mb-0"><label class="form-label" id="noteLabel">Note (optional)</label><textarea class="form-control" rows="2" name="note" maxlength="2000"></textarea></div>`,
      onOpen: (el) => {
        const sel = OP.$('[name=status]', el);
        const sync = () => {
          const s = sel.value;
          const reopen = (inc.status === 'RESOLVED' || inc.status === 'CLOSED') && s === 'IN_PROGRESS';
          OP.$('#resolveFields', el).classList.toggle('d-none', s !== 'RESOLVED');
          OP.$('[name=resolutionNotes]', el).required = s === 'RESOLVED';
          OP.$('[name=note]', el).required = reopen;
          OP.$('#noteLabel', el).textContent = reopen ? 'Reason for reopening *' : 'Note (optional)';
        };
        sel.addEventListener('change', sync); sync();
      },
      onSubmit: async (el) => {
        const d = OP.formData(el);
        const body = { status: d.status, note: d.note };
        if (d.status === 'RESOLVED') { body.rootCause = d.rootCause; body.resolutionNotes = d.resolutionNotes; }
        await OP.patch('/api/incidents/' + id + '/status', body);
        OP.toast(`${inc.refNo} is now ${OP.title(d.status)}.`, 'success');
      }
    });
    if (ok && onDone) onDone();
  };

  /** One-click transition with a confirmation (used for Acknowledge / Start work buttons). */
  A.quick = async function (inc, status, onDone) {
    const label = ACTION_LABEL[status] || OP.title(status);
    if (!(await OP.confirm({ title: label, message: `${label} ${inc.refNo}?`, confirmText: label }))) return;
    try { await OP.patch('/api/incidents/' + inc.id + '/status', { status }); OP.toast(`${inc.refNo} updated.`, 'success'); if (onDone) onDone(); }
    catch (e) { OP.toast(OP.errorText(e), 'danger'); }
  };

  A.assign = async function (id, onDone) {
    const [detail, teams, engineers] = await Promise.all([OP.get('/api/incidents/' + id), OP.get('/api/teams'), OP.get('/api/lookup/engineers')]);
    const inc = detail.incident;
    const ok = await OP.dialog({
      title: `Assign - ${inc.refNo}`, submitText: 'Assign',
      html: `<div class="mb-3 small text-muted">Currently: ${OP.esc(inc.assignedTeamName || 'Unassigned')}${inc.assignedEngineerName ? ' / ' + OP.esc(inc.assignedEngineerName) : ''}</div>
        <div class="mb-3"><label class="form-label">Team *</label>
          <select class="form-select" name="teamId" required>${OP.options(teams.filter(t => t.available).map(t => ({ value: t.id, label: `${t.name} (${t.openIncidents}/${t.maxCapacity})` })), inc.assignedTeamId, 'Select team...')}</select></div>
        <div class="mb-3"><label class="form-label">Engineer</label><select class="form-select" name="engineerId"></select></div>
        <div class="mb-0"><label class="form-label">Reason</label><input class="form-control" name="reason" maxlength="500" placeholder="Why is this being (re)assigned?"></div>`,
      onOpen: (el) => {
        const teamSel = OP.$('[name=teamId]', el), engSel = OP.$('[name=engineerId]', el);
        const fill = () => {
          const list = engineers.filter(e => String(e.teamId) === teamSel.value);
          engSel.innerHTML = OP.options(list.map(e => ({ value: e.id, label: e.fullName })), inc.assignedEngineerId, 'Any engineer in the team');
        };
        teamSel.addEventListener('change', fill); fill();
      },
      onSubmit: async (el) => {
        const d = OP.formData(el);
        await OP.patch('/api/incidents/' + id + '/assign', { teamId: Number(d.teamId), engineerId: d.engineerId ? Number(d.engineerId) : null, reason: d.reason });
        OP.toast(`${inc.refNo} assigned.`, 'success');
      }
    });
    if (ok && onDone) onDone();
  };

  A.edit = async function (inc, onDone) {
    const ok = await OP.dialog({
      title: `Edit - ${inc.refNo}`, size: 'modal-lg',
      html: `<div class="row g-3">
        <div class="col-md-9"><label class="form-label">Title</label><input class="form-control" name="title" maxlength="200" value="${OP.esc(inc.title)}" required></div>
        <div class="col-md-3"><label class="form-label">Priority</label><select class="form-select" name="priority">${OP.enumOptions(OP.enums.priority, inc.priority)}</select></div>
        <div class="col-12"><label class="form-label">Description</label><textarea class="form-control" rows="3" name="description" maxlength="4000">${OP.esc(inc.description || '')}</textarea></div>
        <div class="col-12"><label class="form-label">Root cause</label><textarea class="form-control" rows="2" name="rootCause" maxlength="4000">${OP.esc(inc.rootCause || '')}</textarea></div>
        <div class="col-12"><label class="form-label">Resolution notes</label><textarea class="form-control" rows="2" name="resolutionNotes" maxlength="4000">${OP.esc(inc.resolutionNotes || '')}</textarea></div>
        <div class="col-12 text-muted small">Changing the priority recalculates the SLA deadlines from the time the incident was created.</div></div>`,
      onSubmit: async (el) => { await OP.put('/api/incidents/' + inc.id, OP.formData(el)); OP.toast('Incident updated.', 'success'); }
    });
    if (ok && onDone) onDone();
  };

  A.requestReassign = async function (inc, onDone) {
    const ok = await OP.dialog({
      title: `Request reassignment - ${inc.refNo}`, submitText: 'Send request',
      html: `<label class="form-label">Why should this incident be reassigned? *</label><textarea class="form-control" rows="3" name="reason" maxlength="500" required></textarea>
        <div class="small text-muted mt-2">Administrators will be notified.</div>`,
      onSubmit: async (el) => { await OP.post('/api/incidents/' + inc.id + '/reassign-request', OP.formData(el)); OP.toast('Reassignment requested.', 'success'); }
    });
    if (ok && onDone) onDone();
  };

  OP.incidentActions = A;
})();
