/* =====================================================================
   DineEase – frontend logic (vanilla JS, fetch API)
   Talks to the Spring Boot REST API:
     /api/dashboard   /api/tables   /api/customers   /api/reservations
   ===================================================================== */

// If the page is served by Spring Boot (port 8080) use relative URLs,
// otherwise (Live Server / file://) call the backend on localhost:8080.
const API = location.port === '8080' ? '/api' : 'http://localhost:8080/api';

const STATUSES = ['PENDING', 'CONFIRMED', 'SEATED', 'COMPLETED', 'CANCELLED'];
const LOCATIONS = ['Indoor', 'Outdoor', 'Rooftop', 'Private Room', 'Bar Area'];
const DURATIONS = [30, 60, 90, 120, 150, 180, 240];

const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];

/* ---------------------------------------------------------------- helpers */
function esc(v) {
  return String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
function todayISO() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
function fmtDate(iso) {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
}
function fmtTime(time) {
  const [hours, minutes] = String(time).split(':').map(Number);
  const hour12 = hours % 12 || 12;
  return `${String(hour12).padStart(2, '0')}:${String(minutes).padStart(2, '0')} ${hours < 12 ? 'AM' : 'PM'} IST`;
}
function debounce(fn, ms = 250) {
  let t;
  return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); };
}
function label(s) { return s.replace(/_/g, ' ').toLowerCase().replace(/^\w/, c => c.toUpperCase()); }
function badge(s) { return `<span class="badge b-${esc(s)}">${esc(label(s))}</span>`; }

let toastTimer;
function toast(msg, isError = false) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'toast' + (isError ? ' err' : '');
  t.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => (t.hidden = true), 3200);
}

async function api(path, options = {}) {
  let res;
  try {
    res = await fetch(API + path, {
      headers: options.body ? { 'Content-Type': 'application/json' } : undefined,
      ...options
    });
  } catch (e) {
    setApi(false);
    throw new Error('Cannot reach the server. Is the Spring Boot app running on port 8080?');
  }
  setApi(true);
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const err = new Error(data?.message || `Request failed (${res.status})`);
    err.fieldErrors = data?.fieldErrors || {};
    throw err;
  }
  return data;
}
function setApi(ok) {
  $('#apiDot').className = 'dot ' + (ok ? 'ok' : 'bad');
  $('#apiStatus').textContent = ok ? 'API connected' : 'API offline';
}

/* ------------------------------------------------------------------ modal */
let modalSubmit = null;

function openModal(title, bodyHtml, onSubmit, submitText = 'Save', danger = false) {
  $('#modalTitle').textContent = title;
  $('#modalBody').innerHTML = bodyHtml;
  $('#formError').hidden = true;
  const btn = $('#modalSubmit');
  btn.textContent = submitText;
  btn.className = 'btn ' + (danger ? 'danger' : 'primary');
  btn.disabled = false;
  modalSubmit = onSubmit;
  $('#overlay').hidden = false;
  const first = $('#modalBody input, #modalBody select, #modalBody textarea');
  if (first) first.focus();
}
function closeModal() { $('#overlay').hidden = true; modalSubmit = null; }
function showFormError(msg) { const e = $('#formError'); e.textContent = msg; e.hidden = false; }
function markInvalid(fieldErrors) {
  $$('.field').forEach(f => f.classList.remove('invalid'));
  $$('.field .err').forEach(e => e.remove());
  Object.entries(fieldErrors || {}).forEach(([name, msg]) => {
    const input = $(`#modalForm [name="${name}"]`);
    if (!input) return;
    const f = input.closest('.field');
    f.classList.add('invalid');
    f.insertAdjacentHTML('beforeend', `<span class="err">${esc(msg)}</span>`);
  });
}

$('#modalForm').addEventListener('submit', async e => {
  e.preventDefault();
  if (!modalSubmit) return;
  const btn = $('#modalSubmit');
  btn.disabled = true;
  $('#formError').hidden = true;
  markInvalid({});
  try {
    await modalSubmit();
  } catch (err) {
    markInvalid(err.fieldErrors);
    showFormError(err.message);
    btn.disabled = false;
  }
});
$('#modalClose').onclick = $('#modalCancel').onclick = closeModal;
$('#overlay').addEventListener('mousedown', e => { if (e.target.id === 'overlay') closeModal(); });
document.addEventListener('keydown', e => { if (e.key === 'Escape' && !$('#overlay').hidden) closeModal(); });

function confirmDialog(title, message, onYes) {
  openModal(title, `<p class="confirm-text">${message}</p>`, async () => { await onYes(); closeModal(); }, 'Delete', true);
}

function formData() {
  const o = {};
  new FormData($('#modalForm')).forEach((v, k) => (o[k] = typeof v === 'string' ? v.trim() : v));
  return o;
}

/* ------------------------------------------------------------- navigation */
const TITLES = { dashboard: 'Dashboard', reservations: 'Reservations', tables: 'Tables', customers: 'Customers' };
const LOADERS = { dashboard: loadDashboard, reservations: loadReservations, tables: loadTables, customers: loadCustomers };

function showView(name) {
  $$('.view').forEach(v => v.classList.toggle('active', v.id === 'view-' + name));
  $$('.nav-btn').forEach(b => b.classList.toggle('active', b.dataset.view === name));
  $('#pageTitle').textContent = TITLES[name];
  $('#sidebar').classList.remove('open');
  location.hash = name;
  LOADERS[name]().catch(err => toast(err.message, true));
}
$$('.nav-btn').forEach(b => (b.onclick = () => showView(b.dataset.view)));
$('#menuBtn').onclick = () => $('#sidebar').classList.toggle('open');

/* -------------------------------------------------------------- dashboard */
async function loadDashboard() {
  const [s, today] = await Promise.all([api('/dashboard'), api('/reservations?date=' + todayISO())]);
  const cards = [
    ['Today\'s reservations', s.todayReservations],
    ['Upcoming (active)', s.upcomingReservations],
    ['Tables in service', `${s.tablesInService} / ${s.totalTables}`],
    ['Customers', s.totalCustomers],
    ['Total bookings', s.totalReservations]
  ];
  $('#statCards').innerHTML = cards.map(([l, v]) => `<div class="stat"><div class="label">${l}</div><div class="value">${esc(v)}</div></div>`).join('');

  today.sort((a, b) => a.startTime.localeCompare(b.startTime));
  $('#todayList').innerHTML = today.length
    ? today.map(r => `
      <div class="list-item">
        <div class="list-time">${esc(fmtTime(r.startTime))}</div>
        <div class="list-main"><strong>${esc(r.customer.name)}</strong>
          <span>Table ${esc(r.diningTable.tableNumber)} · ${r.guests} guests · until ${esc(fmtTime(r.endTime))}</span></div>
        ${badge(r.status)}
      </div>`).join('')
    : '<div class="empty">No reservations for today.</div>';

  const colors = { PENDING: 'var(--amber)', CONFIRMED: 'var(--blue)', SEATED: 'var(--green)', COMPLETED: 'var(--grey)', CANCELLED: 'var(--red)' };
  const max = Math.max(1, ...Object.values(s.byStatus));
  $('#statusBars').innerHTML = STATUSES.map(k => `
    <div class="bar-row">
      <div class="bar-label"><span>${label(k)}</span><strong>${s.byStatus[k] ?? 0}</strong></div>
      <div class="bar"><i style="width:${((s.byStatus[k] ?? 0) / max) * 100}%;background:${colors[k]}"></i></div>
    </div>`).join('');
}

/* ----------------------------------------------------------------- tables */
let tablesCache = [];

async function loadTables() {
  const q = $('#tblSearch').value.trim();
  tablesCache = await api('/tables' + (q ? '?q=' + encodeURIComponent(q) : ''));
  $('#tblEmpty').hidden = tablesCache.length > 0;
  $('#tblGrid').innerHTML = tablesCache.map(t => `
    <div class="tcard">
      <div class="tnum">Table ${esc(t.tableNumber)}</div>
      <div class="meta">${esc(t.location)}</div>
      <div class="seats" title="${t.capacity} seats">${'●'.repeat(Math.min(t.capacity, 12))}${t.capacity > 12 ? '+' : ''}</div>
      <div class="meta">Seats ${t.capacity}</div>
      <div class="row">
        ${badge(t.status)}
        <span>
          <button class="btn ghost small" onclick="editTable(${t.id})">Edit</button>
          <button class="btn ghost small" onclick="deleteTable(${t.id})">Delete</button>
        </span>
      </div>
    </div>`).join('');
}

function tableForm(t = {}) {
  return `
    <div class="field"><label>Table number *</label>
      <input name="tableNumber" value="${esc(t.tableNumber)}" maxlength="20" placeholder="e.g. T7" required></div>
    <div class="field"><label>Capacity *</label>
      <input name="capacity" type="number" min="1" max="30" value="${esc(t.capacity ?? 2)}" required></div>
    <div class="field"><label>Location *</label>
      <select name="location">${LOCATIONS.map(l => `<option ${l === t.location ? 'selected' : ''}>${l}</option>`).join('')}</select></div>
    <div class="field"><label>Status</label>
      <select name="status">
        <option value="AVAILABLE" ${t.status !== 'OUT_OF_SERVICE' ? 'selected' : ''}>Available</option>
        <option value="OUT_OF_SERVICE" ${t.status === 'OUT_OF_SERVICE' ? 'selected' : ''}>Out of service</option>
      </select></div>`;
}
function tablePayload() {
  const f = formData();
  return { tableNumber: f.tableNumber, capacity: f.capacity === '' ? null : Number(f.capacity), location: f.location, status: f.status };
}

$('#tblAdd').onclick = () =>
  openModal('Add table', tableForm(), async () => {
    await api('/tables', { method: 'POST', body: JSON.stringify(tablePayload()) });
    closeModal(); toast('Table added'); loadTables();
  });

window.editTable = id => {
  const t = tablesCache.find(x => x.id === id);
  openModal('Edit table ' + t.tableNumber, tableForm(t), async () => {
    await api('/tables/' + id, { method: 'PUT', body: JSON.stringify(tablePayload()) });
    closeModal(); toast('Table updated'); loadTables();
  });
};
window.deleteTable = id => {
  const t = tablesCache.find(x => x.id === id);
  confirmDialog('Delete table', `Delete <strong>Table ${esc(t.tableNumber)}</strong>? This cannot be undone.`, async () => {
    await api('/tables/' + id, { method: 'DELETE' });
    toast('Table deleted'); loadTables();
  });
};
$('#tblSearch').addEventListener('input', debounce(() => loadTables().catch(e => toast(e.message, true))));

/* -------------------------------------------------------------- customers */
let customersCache = [];

async function loadCustomers() {
  const q = $('#cusSearch').value.trim();
  customersCache = await api('/customers' + (q ? '?q=' + encodeURIComponent(q) : ''));
  $('#cusEmpty').hidden = customersCache.length > 0;
  $('#cusBody').innerHTML = customersCache.map(c => `
    <tr>
      <td>${c.id}</td>
      <td><strong>${esc(c.name)}</strong></td>
      <td>${esc(c.email)}</td>
      <td>${esc(c.phone)}</td>
      <td class="wrap sub">${esc(c.notes || '—')}</td>
      <td class="actions">
        <button class="btn ghost small" onclick="editCustomer(${c.id})">Edit</button>
        <button class="btn ghost small" onclick="deleteCustomer(${c.id})">Delete</button>
      </td>
    </tr>`).join('');
}

function customerForm(c = {}) {
  return `
    <div class="field full"><label>Full name *</label><input name="name" value="${esc(c.name)}" maxlength="80" required></div>
    <div class="field"><label>Email *</label><input name="email" type="email" value="${esc(c.email)}" required></div>
    <div class="field"><label>Phone *</label><input name="phone" value="${esc(c.phone)}" maxlength="15" placeholder="9876543210" required></div>
    <div class="field full"><label>Notes</label><textarea name="notes" rows="2" maxlength="255" placeholder="Allergies, seating preference…">${esc(c.notes)}</textarea></div>`;
}
function customerPayload() {
  const f = formData();
  return { name: f.name, email: f.email, phone: f.phone, notes: f.notes || null };
}

$('#cusAdd').onclick = () =>
  openModal('Add customer', customerForm(), async () => {
    await api('/customers', { method: 'POST', body: JSON.stringify(customerPayload()) });
    closeModal(); toast('Customer added'); loadCustomers();
  });

window.editCustomer = id => {
  const c = customersCache.find(x => x.id === id);
  openModal('Edit customer', customerForm(c), async () => {
    await api('/customers/' + id, { method: 'PUT', body: JSON.stringify(customerPayload()) });
    closeModal(); toast('Customer updated'); loadCustomers();
  });
};
window.deleteCustomer = id => {
  const c = customersCache.find(x => x.id === id);
  confirmDialog('Delete customer', `Delete <strong>${esc(c.name)}</strong>? This cannot be undone.`, async () => {
    await api('/customers/' + id, { method: 'DELETE' });
    toast('Customer deleted'); loadCustomers();
  });
};
$('#cusSearch').addEventListener('input', debounce(() => loadCustomers().catch(e => toast(e.message, true))));

/* ----------------------------------------------------------- reservations */
let reservationsCache = [];

async function loadReservations() {
  const params = new URLSearchParams();
  if ($('#resDate').value) params.set('date', $('#resDate').value);
  if ($('#resStatus').value) params.set('status', $('#resStatus').value);
  reservationsCache = await api('/reservations' + (params.toString() ? '?' + params : ''));
  renderReservations();
}

function renderReservations() {
  const q = $('#resSearch').value.trim().toLowerCase();
  const rows = reservationsCache.filter(r =>
    !q || r.customer.name.toLowerCase().includes(q) || r.diningTable.tableNumber.toLowerCase().includes(q));
  $('#resEmpty').hidden = rows.length > 0;
  $('#resBody').innerHTML = rows.map(r => `
    <tr>
      <td>${r.id}</td>
      <td><strong>${esc(r.customer.name)}</strong><div class="sub">${esc(r.customer.phone)}</div></td>
      <td>${esc(r.diningTable.tableNumber)}<div class="sub">${esc(r.diningTable.location)}</div></td>
      <td>${fmtDate(r.reservationDate)}</td>
      <td>${esc(fmtTime(r.startTime))} – ${esc(fmtTime(r.endTime))}</td>
      <td>${r.guests}</td>
      <td>
        <select class="status-select" onchange="changeStatus(${r.id}, this.value)" title="Change status">
          ${STATUSES.map(s => `<option value="${s}" ${s === r.status ? 'selected' : ''}>${label(s)}</option>`).join('')}
        </select>
      </td>
      <td class="actions">
        <button class="btn ghost small" onclick="editReservation(${r.id})">Edit</button>
        <button class="btn ghost small" onclick="deleteReservation(${r.id})">Delete</button>
      </td>
    </tr>`).join('');
}

['resDate', 'resStatus'].forEach(id => $('#' + id).addEventListener('change', () => loadReservations().catch(e => toast(e.message, true))));
$('#resSearch').addEventListener('input', debounce(renderReservations, 150));
$('#resClear').onclick = () => {
  $('#resDate').value = ''; $('#resStatus').value = ''; $('#resSearch').value = '';
  loadReservations().catch(e => toast(e.message, true));
};

async function reservationForm(r = null) {
  const customers = await api('/customers');
  if (!customers.length) throw new Error('Add at least one customer first.');
  const date = r?.reservationDate ?? todayISO();
  return `
    <div class="field full"><label>Customer *</label>
      <select name="customerId">${customers.map(c =>
        `<option value="${c.id}" ${r?.customer.id === c.id ? 'selected' : ''}>${esc(c.name)} · ${esc(c.phone)}</option>`).join('')}</select></div>
    <div class="field"><label>Date *</label><input name="reservationDate" type="date" min="${r ? '' : todayISO()}" value="${date}" required></div>
    <div class="field"><label>Start time (IST) *</label><input name="startTime" type="time" lang="en-IN" min="10:00" max="22:00" step="900" value="${r?.startTime ?? '19:00'}" required>
      <span class="hint">India Standard Time. Open 10:00 AM – last seating 10:00 PM.</span></div>
    <div class="field"><label>Duration *</label>
      <select name="durationMinutes">${DURATIONS.map(d =>
        `<option value="${d}" ${d === (r?.durationMinutes ?? 90) ? 'selected' : ''}>${d} min</option>`).join('')}</select></div>
    <div class="field"><label>Guests *</label><input name="guests" type="number" min="1" max="30" value="${r?.guests ?? 2}" required></div>
    <div class="field full"><label>Table * <span id="availHint" class="hint"></span></label>
      <select name="tableId" required><option value="">Loading…</option></select></div>
    <div class="field"><label>Status</label>
      <select name="status">${STATUSES.map(s => `<option value="${s}" ${s === (r?.status ?? 'PENDING') ? 'selected' : ''}>${label(s)}</option>`).join('')}</select></div>
    <div class="field full"><label>Special request</label>
      <textarea name="specialRequest" rows="2" maxlength="255" placeholder="Birthday cake, high chair…">${esc(r?.specialRequest)}</textarea></div>`;
}

/** Fills the Table dropdown with tables that are free for the chosen date / time / guests. */
async function refreshAvailableTables(existing) {
  const sel = $('#modalForm [name="tableId"]');
  if (!sel) return;
  const f = formData();
  if (!f.reservationDate || !f.startTime || !f.guests) return;
  const qs = new URLSearchParams({ date: f.reservationDate, time: f.startTime, duration: f.durationMinutes, guests: f.guests });
  if (existing) qs.set('excludeReservationId', existing.id);
  const keep = sel.value || (existing ? String(existing.diningTable.id) : '');
  try {
    const list = await api('/tables/available?' + qs);
    sel.innerHTML = list.length
      ? list.map(t => `<option value="${t.id}">Table ${esc(t.tableNumber)} · ${esc(t.location)} · seats ${t.capacity}</option>`).join('')
      : '<option value="">No table available</option>';
    if (list.some(t => String(t.id) === keep)) sel.value = keep;
    $('#availHint').textContent = `(${list.length} available for this slot)`;
  } catch (e) {
    $('#availHint').textContent = '';
  }
}

function wireAvailability(existing) {
  ['reservationDate', 'startTime', 'durationMinutes', 'guests'].forEach(n =>
    $(`#modalForm [name="${n}"]`).addEventListener('change', () => refreshAvailableTables(existing)));
  refreshAvailableTables(existing);
}

function reservationPayload() {
  const f = formData();
  return {
    customerId: Number(f.customerId),
    tableId: f.tableId ? Number(f.tableId) : null,
    reservationDate: f.reservationDate || null,
    startTime: f.startTime || null,
    durationMinutes: Number(f.durationMinutes),
    guests: f.guests === '' ? null : Number(f.guests),
    status: f.status,
    specialRequest: f.specialRequest || null
  };
}

$('#resAdd').onclick = async () => {
  try {
    const html = await reservationForm();
    openModal('New reservation', html, async () => {
      await api('/reservations', { method: 'POST', body: JSON.stringify(reservationPayload()) });
      closeModal(); toast('Reservation created'); loadReservations();
    }, 'Book table');
    wireAvailability(null);
  } catch (e) { toast(e.message, true); }
};

window.editReservation = async id => {
  const r = reservationsCache.find(x => x.id === id);
  try {
    const html = await reservationForm(r);
    openModal('Edit reservation #' + id, html, async () => {
      await api('/reservations/' + id, { method: 'PUT', body: JSON.stringify(reservationPayload()) });
      closeModal(); toast('Reservation updated'); loadReservations();
    }, 'Update');
    wireAvailability(r);
  } catch (e) { toast(e.message, true); }
};

window.changeStatus = async (id, status) => {
  try {
    await api(`/reservations/${id}/status?value=${status}`, { method: 'PATCH' });
    toast('Status changed to ' + label(status));
  } catch (e) {
    toast(e.message, true);
  }
  loadReservations().catch(() => {});
};

window.deleteReservation = id => {
  const r = reservationsCache.find(x => x.id === id);
  confirmDialog('Delete reservation',
    `Delete reservation #${id} for <strong>${esc(r.customer.name)}</strong> on ${fmtDate(r.reservationDate)} at ${esc(fmtTime(r.startTime))}?`,
    async () => { await api('/reservations/' + id, { method: 'DELETE' }); toast('Reservation deleted'); loadReservations(); });
};

/* ------------------------------------------------------------------- init */
$('#todayLabel').textContent = new Date().toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
const start = location.hash.slice(1);
showView(LOADERS[start] ? start : 'dashboard');

/* ================= DINEEASE LOGIN ================= */

document.addEventListener("DOMContentLoaded", () => {

    const loginPage = document.getElementById("loginPage");
    const appLayout = document.getElementById("appLayout");

    const loginForm = document.getElementById("loginForm");
    const loginUsername = document.getElementById("loginUsername");
    const loginPassword = document.getElementById("loginPassword");

    const loginError = document.getElementById("loginError");
    const togglePassword = document.getElementById("togglePassword");
    const rememberMe = document.getElementById("rememberMe");

    const logoutBtn = document.getElementById("logoutBtn");
    const forgotPassword = document.getElementById("forgotPassword");

    // Show application
    function showApplication() {
        loginPage.hidden = true;
        appLayout.hidden = false;
    }

    // Show login page
    function showLoginPage() {
        appLayout.hidden = true;
        loginPage.hidden = false;
        loginForm.reset();
        loginError.hidden = true;
    }

    // Check login session
    const rememberedLogin = localStorage.getItem("dineeaseLogin");
    const currentSession = sessionStorage.getItem("dineeaseLogin");

    if (rememberedLogin === "true" || currentSession === "true") {
        showApplication();
    } else {
        showLoginPage();
    }

    // Login form submission
    loginForm.addEventListener("submit", async function (event) {
        event.preventDefault();
        loginError.hidden = true;
        const submitButton = loginForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        try {
            await api('/auth/login', {
                method: 'POST',
                body: JSON.stringify({
                    username: loginUsername.value.trim(),
                    password: loginPassword.value
                })
            });
            loginError.hidden = true;

            if (rememberMe.checked) {
                localStorage.setItem("dineeaseLogin", "true");
                sessionStorage.removeItem("dineeaseLogin");
            } else {
                sessionStorage.setItem("dineeaseLogin", "true");
                localStorage.removeItem("dineeaseLogin");
            }

            showApplication();
        } catch (error) {
            loginError.textContent = error.message || "Invalid email or password. Please try again.";
            loginError.hidden = false;
        } finally {
            submitButton.disabled = false;
        }
    });

    // Show / hide password
    togglePassword.addEventListener("click", function () {

        if (loginPassword.type === "password") {
            loginPassword.type = "text";
            togglePassword.textContent = "Hide";
        } else {
            loginPassword.type = "password";
            togglePassword.textContent = "Show";
        }

    });

    // Logout
    logoutBtn.addEventListener("click", function () {

        localStorage.removeItem("dineeaseLogin");
        sessionStorage.removeItem("dineeaseLogin");

        showLoginPage();

    });

    // Forgot password
    forgotPassword.addEventListener("click", function (event) {

        event.preventDefault();

        alert(
            "Please contact the restaurant administrator to reset your password."
        );

    });

});
