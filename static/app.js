/**
 * Lingua — Translation Services Agency frontend.
 * Talks to Flask + SQLite API (app.py).
 */
const state = {
  tab: 'jobs',
  status: '',
  jobs: [],
  clients: [],
  translators: [],
  editingJobId: null,
};

const $ = (id) => document.getElementById(id);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (m) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
const fmtINR = (n) => '₹' + Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 2, minimumFractionDigits: 0 });
const fmtDate = (iso) => {
  if (!iso) return '—';
  const d = new Date(iso + 'T00:00:00');
  if (isNaN(d)) return iso;
  return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
};
const statusLabel = (s) => ({ PENDING: 'Pending', IN_PROGRESS: 'In progress', COMPLETED: 'Completed', DELIVERED: 'Delivered' }[s] || s);
const pillClass = (s) => 'pill ' + (s || '').toLowerCase();

async function api(path, opts = {}) {
  const res = await fetch(path, { headers: { 'Content-Type': 'application/json', ...(opts.headers || {}) }, ...opts });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = { raw: text }; }
  if (!res.ok) throw new Error((data && data.error) || res.statusText || 'Request failed');
  return data;
}

function setMsg(id, text, kind = '') {
  const el = $(id);
  el.textContent = text;
  el.className = 'msg' + (kind ? ' ' + kind : '');
}
function setFoot(text) { $('foot-status').textContent = text; }

/* ---------- init ---------- */
document.addEventListener('DOMContentLoaded', () => {
  bindTabs();
  bindFilters();
  bindJobModal();
  bindClientForm();
  bindTranslatorForm();
  $('btn-new-job').addEventListener('click', () => openJobModal());
  refreshAll();
});

async function refreshAll() {
  await Promise.all([loadStats(), loadClients(), loadTranslators(), loadJobs()]);
}

async function loadStats() {
  try {
    const s = await api('/api/stats');
    $('s-total').textContent = s.total;
    $('s-pending-note').textContent = `${s.pending} pending`;
    $('s-progress').textContent = s.inProgress;
    $('s-delivered').textContent = s.delivered;
    $('s-earned').textContent = fmtINR(s.earnedValue);
    $('s-total-value').textContent = `${fmtINR(s.totalValue)} total value`;
  } catch (e) { console.error(e); }
}

/* ---------- tabs ---------- */
function bindTabs() {
  document.querySelectorAll('.tab[data-tab]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.tab = btn.dataset.tab;
      document.querySelectorAll('.tab[data-tab]').forEach((b) => b.classList.toggle('active', b.dataset.tab === state.tab));
      ['jobs', 'clients', 'translators'].forEach((t) => { $('tab-' + t).hidden = state.tab !== t; });
    });
  });
}

/* ---------- jobs ---------- */
function bindFilters() {
  document.querySelectorAll('.filter[data-status]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.status = btn.dataset.status;
      document.querySelectorAll('.filter[data-status]').forEach((b) => b.classList.toggle('active', b.dataset.status === state.status));
      loadJobs();
    });
  });
}

async function loadJobs() {
  try {
    const q = state.status ? `?status=${encodeURIComponent(state.status)}` : '';
    state.jobs = await api('/api/jobs' + q);
    renderJobs();
  } catch (e) {
    $('job-rows').innerHTML = `<tr><td colspan="9" class="empty">Could not load jobs: ${esc(e.message)}</td></tr>`;
  }
}

function renderJobs() {
  const tbody = $('job-rows');
  if (!state.jobs.length) {
    tbody.innerHTML = `<tr><td colspan="9" class="empty">${state.status ? 'No jobs with this status.' : 'No jobs yet. Create one to start.'}</td></tr>`;
    return;
  }
  tbody.innerHTML = state.jobs.map((j) => `
    <tr>
      <td>
        <span class="t-title">${esc(j.title)}</span>
        <span class="t-sub">#${j.id}${j.notes ? ' · ' + esc(j.notes).slice(0, 40) : ''}</span>
      </td>
      <td>
        <span class="t-title" style="font-weight:500">${esc(j.client_name)}</span>
        <span class="t-sub">${esc(j.client_company || '')}</span>
      </td>
      <td>${esc(j.source_lang)} <span style="color:#a8a8a3">→</span> ${esc(j.target_lang)}</td>
      <td>${j.translator_name ? esc(j.translator_name) : '<span style="color:#a5a5a0">Unassigned</span>'}</td>
      <td class="num">${Number(j.word_count).toLocaleString('en-IN')}</td>
      <td class="num">${fmtINR(j.amount)}</td>
      <td>${fmtDate(j.due_date)}</td>
      <td><span class="${pillClass(j.status)}">${esc(statusLabel(j.status))}</span></td>
      <td>
        <div class="actions">
          <button class="icon-btn" data-edit-job="${j.id}" title="Edit" aria-label="Edit">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z"/></svg>
          </button>
          <button class="icon-btn danger" data-del-job="${j.id}" title="Delete" aria-label="Delete">
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 6h18M8 6V4h8v2M7 6l1 14h8l1-14"/></svg>
          </button>
        </div>
      </td>
    </tr>`).join('');

  tbody.querySelectorAll('[data-edit-job]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const job = state.jobs.find((j) => j.id === Number(btn.dataset.editJob));
      if (job) openJobModal(job);
    });
  });
  tbody.querySelectorAll('[data-del-job]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const job = state.jobs.find((j) => j.id === Number(btn.dataset.delJob));
      if (!confirm(`Delete job "${job?.title || 'this job'}"?`)) return;
      try {
        await api('/api/jobs/' + btn.dataset.delJob, { method: 'DELETE' });
        setFoot('Job deleted.');
        await Promise.all([loadStats(), loadJobs()]);
      } catch (e) { alert(e.message); }
    });
  });
}

/* ---------- job modal ---------- */
function bindJobModal() {
  const modal = $('job-modal');
  const close = () => { modal.classList.remove('open'); modal.setAttribute('aria-hidden', 'true'); setMsg('job-msg', ''); };
  $('modal-close').addEventListener('click', close);
  $('modal-cancel').addEventListener('click', close);
  $('modal-backdrop').addEventListener('click', close);
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && modal.classList.contains('open')) close(); });

  const recalc = () => {
    const words = parseFloat($('j-words').value || '0');
    const rate = parseFloat($('j-rate').value || '0');
    $('j-amount').value = (Math.max(0, words) * Math.max(0, rate)).toFixed(2);
  };
  $('j-words').addEventListener('input', recalc);
  $('j-rate').addEventListener('input', recalc);

  // when translator changes, auto-fill rate if rate is 0/empty
  $('j-translator').addEventListener('change', () => {
    const tid = Number($('j-translator').value);
    const t = state.translators.find((x) => x.id === tid);
    if (t && (!parseFloat($('j-rate').value) || parseFloat($('j-rate').value) === 0)) {
      $('j-rate').value = Number(t.rate_per_word || 0).toFixed(2);
      recalc();
    }
  });

  $('job-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    setMsg('job-msg', '');
    const id = $('j-id').value;
    const payload = {
      client_id: $('j-client').value,
      translator_id: $('j-translator').value || null,
      title: $('j-title').value.trim(),
      source_lang: $('j-source').value.trim(),
      target_lang: $('j-target').value.trim(),
      word_count: Number($('j-words').value || 0),
      rate_per_word: Number($('j-rate').value || 0),
      status: $('j-status').value,
      due_date: $('j-due').value || null,
      notes: $('j-notes').value.trim(),
    };
    try {
      if (id) {
        await api('/api/jobs/' + id, { method: 'PUT', body: JSON.stringify(payload) });
        setFoot('Job updated.');
      } else {
        await api('/api/jobs', { method: 'POST', body: JSON.stringify(payload) });
        setFoot('Job created.');
      }
      close();
      await Promise.all([loadStats(), loadJobs()]);
    } catch (err) {
      setMsg('job-msg', err.message, 'error');
    }
  });
}

function populateJobSelects() {
  const cSel = $('j-client');
  const prevC = cSel.value;
  cSel.innerHTML = '<option value="">Select client…</option>' + state.clients.map((c) =>
    `<option value="${c.id}">${esc(c.name)}${c.company ? ' — ' + esc(c.company) : ''}</option>`
  ).join('');
  if (prevC) cSel.value = prevC;

  const tSel = $('j-translator');
  const prevT = tSel.value;
  tSel.innerHTML = '<option value="">Unassigned</option>' + state.translators.map((t) =>
    `<option value="${t.id}">${esc(t.name)} (${esc(t.languages)})</option>`
  ).join('');
  if (prevT) tSel.value = prevT;
}

function openJobModal(job = null) {
  populateJobSelects();
  const modal = $('job-modal');
  state.editingJobId = job ? job.id : null;
  $('modal-eyebrow').textContent = job ? 'Edit job' : 'New job';
  $('modal-title').textContent = job ? 'Edit translation job' : 'Create translation job';
  $('job-submit').textContent = job ? 'Save changes' : 'Create job';
  $('j-id').value = job ? job.id : '';
  $('j-title').value = job ? job.title : '';
  $('j-client').value = job ? job.client_id : '';
  $('j-translator').value = job && job.translator_id ? job.translator_id : '';
  $('j-source').value = job ? job.source_lang : '';
  $('j-target').value = job ? job.target_lang : '';
  $('j-words').value = job ? job.word_count : 0;
  $('j-rate').value = job ? Number(job.rate_per_word).toFixed(2) : '0.00';
  $('j-amount').value = job ? Number(job.amount).toFixed(2) : '0.00';
  $('j-status').value = job ? job.status : 'PENDING';
  $('j-due').value = job && job.due_date ? job.due_date : '';
  $('j-notes').value = job ? (job.notes || '') : '';
  setMsg('job-msg', '');
  modal.classList.add('open');
  modal.setAttribute('aria-hidden', 'false');
  $('j-title').focus();
}

/* ---------- clients ---------- */
async function loadClients() {
  try {
    state.clients = await api('/api/clients');
    renderClients();
    populateJobSelects();
  } catch (e) {
    $('client-rows').innerHTML = `<tr><td colspan="6" class="empty">Could not load clients.</td></tr>`;
  }
}

function renderClients() {
  const tbody = $('client-rows');
  if (!state.clients.length) {
    tbody.innerHTML = '<tr><td colspan="6" class="empty">No clients yet.</td></tr>';
    return;
  }
  tbody.innerHTML = state.clients.map((c) => `
    <tr>
      <td><span class="t-title">${esc(c.name)}</span></td>
      <td>${esc(c.company || '—')}</td>
      <td>${esc(c.email || '—')}</td>
      <td>${esc(c.phone || '—')}</td>
      <td class="num">${c.job_count || 0}</td>
      <td><div class="actions">
        <button class="icon-btn danger" data-del-client="${c.id}" title="Delete" aria-label="Delete">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 6h18M8 6V4h8v2M7 6l1 14h8l1-14"/></svg>
        </button>
      </div></td>
    </tr>`).join('');
  tbody.querySelectorAll('[data-del-client]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const c = state.clients.find((x) => x.id === Number(btn.dataset.delClient));
      if (!confirm(`Delete client "${c?.name || ''}"?`)) return;
      try {
        await api('/api/clients/' + btn.dataset.delClient, { method: 'DELETE' });
        setFoot('Client deleted.');
        await Promise.all([loadStats(), loadClients()]);
      } catch (e) { alert(e.message); }
    });
  });
}

function bindClientForm() {
  $('client-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    setMsg('client-msg', '');
    const payload = {
      name: $('c-name').value.trim(),
      company: $('c-company').value.trim(),
      email: $('c-email').value.trim(),
      phone: $('c-phone').value.trim(),
    };
    try {
      await api('/api/clients', { method: 'POST', body: JSON.stringify(payload) });
      $('client-form').reset();
      setMsg('client-msg', 'Client saved.', 'success');
      setFoot('Client added.');
      await Promise.all([loadStats(), loadClients()]);
    } catch (err) {
      setMsg('client-msg', err.message, 'error');
    }
  });
}

/* ---------- translators ---------- */
async function loadTranslators() {
  try {
    state.translators = await api('/api/translators');
    renderTranslators();
    populateJobSelects();
  } catch (e) {
    $('translator-rows').innerHTML = `<tr><td colspan="6" class="empty">Could not load translators.</td></tr>`;
  }
}

function renderTranslators() {
  const tbody = $('translator-rows');
  if (!state.translators.length) {
    tbody.innerHTML = '<tr><td colspan="6" class="empty">No translators yet.</td></tr>';
    return;
  }
  tbody.innerHTML = state.translators.map((t) => `
    <tr>
      <td><span class="t-title">${esc(t.name)}</span><span class="t-sub">${esc(t.email || '')}</span></td>
      <td>${esc(t.languages)}</td>
      <td class="num">${fmtINR(t.rate_per_word)}</td>
      <td>${esc(t.phone || '—')}</td>
      <td class="num">${t.job_count || 0}</td>
      <td><div class="actions">
        <button class="icon-btn danger" data-del-tr="${t.id}" title="Delete" aria-label="Delete">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 6h18M8 6V4h8v2M7 6l1 14h8l1-14"/></svg>
        </button>
      </div></td>
    </tr>`).join('');
  tbody.querySelectorAll('[data-del-tr]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const t = state.translators.find((x) => x.id === Number(btn.dataset.delTr));
      if (!confirm(`Delete translator "${t?.name || ''}"?`)) return;
      try {
        await api('/api/translators/' + btn.dataset.delTr, { method: 'DELETE' });
        setFoot('Translator deleted.');
        await Promise.all([loadStats(), loadTranslators()]);
      } catch (e) { alert(e.message); }
    });
  });
}

function bindTranslatorForm() {
  $('translator-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    setMsg('translator-msg', '');
    const payload = {
      name: $('t-name').value.trim(),
      languages: $('t-languages').value.trim(),
      rate_per_word: Number($('t-rate').value || 0),
      email: $('t-email').value.trim(),
      phone: $('t-phone').value.trim(),
    };
    try {
      await api('/api/translators', { method: 'POST', body: JSON.stringify(payload) });
      $('translator-form').reset();
      $('t-rate').value = '1.00';
      setMsg('translator-msg', 'Translator saved.', 'success');
      setFoot('Translator added.');
      await Promise.all([loadStats(), loadTranslators()]);
    } catch (err) {
      setMsg('translator-msg', err.message, 'error');
    }
  });
}
