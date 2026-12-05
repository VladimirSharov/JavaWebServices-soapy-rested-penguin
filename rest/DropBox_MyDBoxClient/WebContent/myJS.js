// Tether page logic. Talks only to our own servlet (DBoxClientMediator); the servlet talks to
// Dropbox and keeps the access token in the server-side session, so this page never sees it.

const API = 'DBoxClientMediator';
const SAMPLES = ['penguin.png', 'cat.png', 'fish.png', 'penguin.jpg', 'cat.jpg', 'fish.jpg'];
const DEFAULT_SAMPLES = ['penguin.png', 'cat.png', 'fish.png'];
const MAX_UPLOAD_BYTES = 10 * 1024 * 1024;

let expiresAt = 0;
let countdown = null;
let credentialsOk = false;   // card 0: Connect is possible only with working app credentials

const $ = (id) => document.getElementById(id);

document.addEventListener('DOMContentLoaded', start);

async function start() {
	renderSamples();
	applyConnectedState();   // until the server answers, nothing that needs a token is clickable
	$('btnCredSave').onclick = () => busy($('btnCredSave'), saveCredentials);
	$('credShow').onchange = () => { $('credSecret').type = $('credShow').checked ? 'text' : 'password'; };
	$('btnConnect').onclick = () => busy($('btnConnect'), connect);
	$('btnDisconnect').onclick = () => busy($('btnDisconnect'), disconnect);
	$('btnAccount').onclick = () => busy($('btnAccount'), showAccount);
	$('btnUploadSamples').onclick = () => busy($('btnUploadSamples'), uploadSamples);
	$('btnUploadFile').onclick = () => busy($('btnUploadFile'), uploadFile);
	$('btnList').onclick = () => busy($('btnList'), listFiles);

	await refreshCredentials();

	// Coming back from the Dropbox login page: ?code=...&state=... (or ?error=... if cancelled)
	const params = new URLSearchParams(location.search);
	if (params.has('code') || params.has('error')) {
		// The code works once: remove it from the address bar right away, so a reload can't resend it.
		history.replaceState(null, '', location.pathname);
	}
	if (params.has('error')) {
		setStatus({ connected: false, problem: 'Dropbox login cancelled or failed: '
			+ (params.get('error_description') || params.get('error')) });
		return;
	}
	if (params.has('code')) {
		setStatusText('Finishing login…', '');
		await refreshStatus(() => call('token', { code: params.get('code'), state: params.get('state') || '' }));
		return;
	}
	await refreshStatus(() => call('status'));
}

// ---------------------------------------------------------------- talking to the servlet

/**
 * POSTs to the servlet and returns its JSON. Throws an Error with a readable message on failure.
 * Every request carries the X-Tether header: other websites can't add it, so the servlet knows the
 * request really comes from this page (protection against cross-site request forgery).
 */
async function call(reqType, params = {}, options = {}) {
	const query = new URLSearchParams({ reqType, ...params });
	const headers = { 'X-Tether': '1', ...(options.headers || {}) };
	const response = await fetch(API + '?' + query, { method: 'POST', ...options, headers });
	let data;
	try {
		data = await response.json();
	} catch (e) {
		data = { error: 'HTTP ' + response.status };
	}
	if (data.reconnect) {
		// Token expired, revoked, or missing a permission added later
		setStatus({ connected: false, problem: describe(data) + ' Press Connect again.' });
	}
	if (!response.ok) {
		throw new Error(describe(data));
	}
	return data;
}

/** Turns a servlet/Dropbox error object into one readable line. */
function describe(data) {
	if (typeof data.error_summary === 'string' && data.error_summary) return data.error_summary;
	if (typeof data.error === 'string') return data.error;
	if (data.error && data.error['.tag']) return data.error['.tag'];
	return 'Unknown error';
}

/** Double-click guard: the button is disabled and says "working…" until the action finishes. */
async function busy(button, action) {
	const label = button.textContent;
	button.disabled = true;
	button.textContent = 'working…';
	try {
		await action();
	} catch (e) {
		// Errors are shown by the actions themselves; this only keeps the page alive.
		console.error(e);
	} finally {
		button.textContent = label;
		applyConnectedState();
	}
}

// ---------------------------------------------------------------- status line

async function refreshStatus(request) {
	try {
		setStatus(await request());
	} catch (e) {
		setStatus({ connected: false, problem: e.message });
	}
}

function setStatus(status) {
	clearInterval(countdown);
	document.body.classList.toggle('is-connected', !!status.connected);
	if (status.connected) {
		expiresAt = Date.now() + status.expiresInSeconds * 1000;
		const who = status.name ? 'Connected as ' + status.name : 'Connected';
		const tick = () => {
			const left = expiresAt - Date.now();
			if (left <= 0) {
				setStatus({ connected: false, problem: 'The token has expired. Press Connect again.' });
				return;
			}
			setStatusText('● ' + who + ' · token expires in ' + formatDuration(left), 'ok');
		};
		tick();
		countdown = setInterval(tick, 30 * 1000);
	} else if (status.problem) {
		setStatusText('● ' + status.problem, 'bad');
	} else if (!credentialsOk) {
		setStatusText('○ Not connected. Set up the app credentials first (card 0).', '');
	} else {
		setStatusText('○ Not connected. Press Connect.', '');
	}
	applyConnectedState();
}

function setStatusText(text, kind) {
	$('status').textContent = text;
	$('status').className = 'status' + (kind ? ' ' + kind : '');
}

/** Buttons that need a token are enabled only while connected. */
function applyConnectedState() {
	const connected = document.body.classList.contains('is-connected');
	document.querySelectorAll('.needs-token button, .needs-token input').forEach((el) => {
		if (el.textContent !== 'working…') el.disabled = !connected;
	});
	if ($('btnConnect').textContent !== 'working…') $('btnConnect').disabled = connected || !credentialsOk;
	if ($('btnDisconnect').textContent !== 'working…') $('btnDisconnect').disabled = !connected;
}

function formatDuration(ms) {
	const minutes = Math.ceil(ms / 60000);
	const h = Math.floor(minutes / 60);
	return (h > 0 ? h + 'h ' : '') + (minutes % 60) + 'm';
}

// ---------------------------------------------------------------- card 0: app credentials

async function refreshCredentials() {
	try {
		showCredentials(await call('credStatus'));
	} catch (e) {
		credentialsOk = false;
		setCredLine('✗ Could not ask the server: ' + e.message, 'bad', true);
	}
}

function showCredentials(c) {
	const where = c.source === 'page' ? 'entered on this page' : 'from .env';
	if (!c.set) {
		credentialsOk = false;
		setCredLine('✗ No app key / secret on the server. Enter them below, or put them in .env and restart.', 'bad', true);
	} else if (c.check === 'ok') {
		credentialsOk = true;
		setCredLine('✓ App key and secret (' + where + ') are valid.', 'ok', false);
	} else if (c.check === 'invalid') {
		credentialsOk = false;
		setCredLine('✗ Dropbox rejected the app key / secret (' + where + '). Enter the correct ones below.', 'bad', true);
	} else {
		credentialsOk = true;   // set, but Dropbox couldn't be asked right now: let the user try
		setCredLine('? App key and secret are set (' + where + '), but Dropbox could not be reached to check them.', '', false);
	}
	// Refresh the "not connected" hint (card 0 vs Connect), unless it shows a problem
	if (!document.body.classList.contains('is-connected') && !$('status').classList.contains('bad')
			&& $('status').textContent !== 'Checking connection…') {
		setStatus({ connected: false });
	}
	applyConnectedState();
}

function setCredLine(text, kind, openForm) {
	$('credStatus').textContent = text;
	$('credStatus').className = 'cred-line' + (kind ? ' ' + kind : '');
	$('credForm').open = openForm;
}

async function saveCredentials() {
	const key = $('credKey').value.trim();
	const secret = $('credSecret').value.trim();
	if (!key || !secret) {
		$('credResult').innerHTML = '<span class="bad">Enter both the app key and the app secret.</span>';
		return;
	}
	$('credResult').textContent = 'Checking with Dropbox…';
	try {
		// In the request body, not the address: addresses end up in logs and browser history.
		const c = await call('credSet', {}, { body: new URLSearchParams({ key, secret }) });
		$('credSecret').value = '';
		$('credResult').innerHTML = '';
		showCredentials(c);
	} catch (e) {
		showError('credResult', e);
	}
}

// ---------------------------------------------------------------- actions

async function connect() {
	try {
		const data = await call('connect');
		setStatusText('Opening the Dropbox login page…', '');
		location.href = data.url;   // to the Dropbox login page
	} catch (e) {
		setStatus({ connected: false, problem: 'Connect failed: ' + e.message });
	}
}

async function disconnect() {
	try {
		await call('disconnect');
	} catch (e) {
		// The session is cleared on the server anyway; show it as disconnected.
	}
	$('accountResult').innerHTML = '';
	$('uploadResult').innerHTML = '';
	$('fileList').innerHTML = '';
	setStatus({ connected: false });
}

async function showAccount() {
	try {
		const a = await call('account');
		const rows = [
			['Name', a.name && a.name.display_name],
			['Email', a.email],
			['Email verified', a.email_verified ? 'yes' : 'no'],
			['Account ID', a.account_id],
			['Disabled', a.disabled ? 'yes' : 'no'],
		];
		$('accountResult').innerHTML = '<table>' + rows.map(([k, v]) =>
			'<tr><td>' + escapeHtml(k) + '</td><td>' + escapeHtml(v) + '</td></tr>').join('') + '</table>';
	} catch (e) {
		showError('accountResult', e);
	}
}

function renderSamples() {
	$('samples').innerHTML = SAMPLES.map((name) =>
		'<label><img src="samples/' + name + '" alt=""><input type="checkbox" value="' + name + '"'
		+ (DEFAULT_SAMPLES.includes(name) ? ' checked' : '') + '> ' + name + '</label>').join('');
}

async function uploadSamples() {
	const names = [...document.querySelectorAll('#samples input:checked')].map((box) => box.value);
	if (names.length === 0) {
		$('uploadResult').innerHTML = '<span class="bad">Tick at least one sample first.</span>';
		return;
	}
	$('uploadResult').textContent = 'Uploading ' + names.join(', ') + '…';
	try {
		const data = await call('uploadSamples', { names: names.join(',') });
		$('uploadResult').innerHTML = '<span class="ok">Uploaded: '
			+ data.results.map((r) => escapeHtml(r.name)).join(', ') + '</span>';
		await listFiles();
	} catch (e) {
		showError('uploadResult', e);
	}
}

async function uploadFile() {
	const file = $('fileInput').files[0];
	if (!file) {
		$('uploadResult').innerHTML = '<span class="bad">Choose a file first.</span>';
		return;
	}
	if (file.size > MAX_UPLOAD_BYTES) {   // quick check here; the server checks again
		$('uploadResult').innerHTML = '<span class="bad">The file is larger than 10 MB.</span>';
		return;
	}
	$('uploadResult').textContent = 'Uploading ' + file.name + '…';
	try {
		const data = await call('uploadFile', { name: file.name },
			{ body: file, headers: { 'Content-Type': 'application/octet-stream' } });
		$('uploadResult').innerHTML = '<span class="ok">Uploaded as ' + escapeHtml(data.name) + '</span>';
		$('fileInput').value = '';
		await listFiles();
	} catch (e) {
		showError('uploadResult', e);
	}
}

async function listFiles() {
	try {
		const data = await call('list');
		const files = (data.entries || []).filter((entry) => entry['.tag'] === 'file');
		if (files.length === 0) {
			$('fileList').innerHTML = '<p class="empty">No files yet. Upload the sample animals above.</p>';
			return;
		}
		$('fileList').innerHTML = files.map((f) =>
			'<figure><img loading="lazy" alt="" src="' + API + '?reqType=thumb&name=' + encodeURIComponent(f.name) + '">'
			+ '<figcaption>' + escapeHtml(f.name) + '<br>' + Math.max(1, Math.round(f.size / 1024)) + ' KB</figcaption></figure>'
		).join('');
	} catch (e) {
		showError('fileList', e);
	}
}

// ---------------------------------------------------------------- small helpers

function showError(elementId, error) {
	$(elementId).innerHTML = '<span class="bad">' + escapeHtml(error.message) + '</span>';
}

/** Makes text safe to put inside HTML (file names and Dropbox data are not trusted). */
function escapeHtml(value) {
	return String(value == null ? '' : value)
		.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
		.replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}
