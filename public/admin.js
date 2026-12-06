// Admin panel: edits the whole data.json in the browser, then saves it in one PUT.
let D, token = sessionStorage.getItem('token'), isDirty = false, tab = 'landing';
const $ = s => document.querySelector(s);

// Field = [key, label, type]. Types: text (default), textarea, number, date, image.
const FORMS = {
  landing: { tab: 'Landing Page', fields: [
    ['name', 'School name'], ['tagline', 'Tagline'], ['heroText', 'Intro text (under the name)', 'textarea'],
    ['heroImage', 'Main banner photo', 'image'], ['admissionNote', 'Highlighted notice bar (leave blank to hide)'],
    ['address', 'Address'], ['phone', 'Phone'], ['email', 'Email'] ] },
  about: { tab: 'About Us', fields: [
    ['founded', 'Established (year)'], ['affiliation', 'Affiliation / board'], ['about', 'About the school', 'textarea'],
    ['mission', 'Mission', 'textarea'], ['vision', 'Vision', 'textarea'], ['principalName', 'Principal name'],
    ['principalMessage', "Principal's message", 'textarea'], ['principalPhoto', 'Principal photo', 'image'] ] },
};
const LISTS = {
  highlights: { tab: 'Highlights', title: 'Why choose us (landing page)', fields: [['title', 'Title'], ['text', 'Description', 'textarea']] },
  notices: { tab: 'Notices', title: 'Notices & events (landing page)', fields: [['date', 'Date', 'date'], ['text', 'Notice']] },
  gallery: { tab: 'Gallery', title: 'Gallery photos', fields: [['src', 'Photo', 'image'], ['caption', 'Caption']], bulkPhotos: true },
  staff: { tab: 'Staff', title: 'Staff members', fields: [['photo', 'Photo', 'image'], ['name', 'Name'], ['designation', 'Designation'], ['subject', 'Subject / department'], ['qualification', 'Qualification']] },
  enrollments: { tab: 'Enrollments', title: 'Enrollments', fields: [['class', 'Class'], ['category', 'Category'], ['boys', 'Boys', 'number'], ['girls', 'Girls', 'number']],
    hint: 'One row per class + category. The public page adds them up and lets visitors filter by category and class.' },
};

const el = (tag, props = {}, ...kids) => { const e = Object.assign(document.createElement(tag), props); e.append(...kids); return e; };

async function call(method, url, body) {
  const r = await fetch(url, { method, headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token }, body: body && JSON.stringify(body) });
  const json = await r.json().catch(() => ({}));
  if (r.status === 401 && url !== 'api/login') { logout(true); throw new Error('Session expired, please log in again'); }
  if (!r.ok) throw new Error(json.error || 'Request failed');
  return json;
}

function dirty(on = true) {
  isDirty = on;
  $('#status').textContent = on ? 'Unsaved changes' : 'All changes saved';
  $('#status').classList.toggle('dirty', on);
}

// Shrink big phone photos before upload (max 1600px, JPEG). GIFs are sent as-is to keep animation.
function readImage(file) {
  return new Promise((resolve, reject) => {
    const fr = new FileReader();
    fr.onerror = reject;
    fr.onload = () => {
      if (file.type === 'image/gif') return resolve(fr.result);
      const img = new Image();
      img.onerror = () => reject(new Error('Not a valid image'));
      img.onload = () => {
        const k = Math.min(1, 1600 / Math.max(img.width, img.height));
        const c = el('canvas', { width: Math.round(img.width * k), height: Math.round(img.height * k) });
        c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
        resolve(c.toDataURL('image/jpeg', 0.85));
      };
      img.src = fr.result;
    };
    fr.readAsDataURL(file);
  });
}
const upload = async file => (await call('POST', 'api/upload', { name: file.name, data: await readImage(file) })).src;

function field(obj, [key, label, type = 'text']) {
  const wrap = el('label', { className: 'field' }, label);
  if (type === 'image') {
    const img = el('img', { className: 'thumb', alt: '' });
    img.setAttribute('src', obj[key] || '');
    const input = el('input', { type: 'file', accept: 'image/*' });
    input.onchange = async () => {
      if (!input.files[0]) return;
      try { obj[key] = await upload(input.files[0]); img.setAttribute('src', obj[key]); dirty(); }
      catch (e) { alert(e.message); }
    };
    const clear = el('button', { type: 'button', className: 'btn ghost', textContent: 'Remove photo', onclick: e => { e.preventDefault(); obj[key] = ''; img.setAttribute('src', ''); dirty(); } });
    wrap.append(img, input, clear);
  } else {
    const input = el(type === 'textarea' ? 'textarea' : 'input', type === 'textarea' ? {} : { type });
    if (type === 'number') input.min = 0;
    input.value = obj[key] ?? '';
    if (LISTS.enrollments.fields.some(f => f[0] === key) && type === 'text') input.setAttribute('list', 'dl-' + key);
    input.oninput = () => { obj[key] = type === 'number' ? Math.max(0, +input.value || 0) : input.value; dirty(); };
    wrap.append(input);
  }
  return wrap;
}

function renderForm(def) {
  return el('div', { className: 'card form' }, el('h2', { textContent: def.tab }), ...def.fields.map(f => field(D.school, f)));
}

function renderList(key, def) {
  const list = D[key];
  const box = el('div');
  const draw = () => {
    box.replaceChildren(...list.map((item, i) => el('div', { className: 'item' },
      ...def.fields.map(f => field(item, f)),
      el('div', { className: 'actions' },
        el('button', { className: 'icon', title: 'Move up', textContent: '↑', onclick: () => { if (i) { [list[i - 1], list[i]] = [list[i], list[i - 1]]; dirty(); draw(); } } }),
        el('button', { className: 'icon', title: 'Move down', textContent: '↓', onclick: () => { if (i < list.length - 1) { [list[i + 1], list[i]] = [list[i], list[i + 1]]; dirty(); draw(); } } }),
        el('button', { className: 'icon del', title: 'Delete', textContent: '✕', onclick: () => { if (confirm('Delete this entry?')) { list.splice(i, 1); dirty(); draw(); } } }),
      ))));
    if (!list.length) box.append(el('p', { className: 'empty', textContent: 'Nothing here yet. Use “Add” to create the first entry.' }));
  };
  draw();

  const add = el('button', { className: 'btn', textContent: '+ Add', onclick: () => {
    list.push(Object.fromEntries(def.fields.map(([k, , t]) => [k, t === 'number' ? 0 : ''])));
    dirty(); draw(); box.lastElementChild.scrollIntoView({ behavior: 'smooth' });
  } });
  const head = el('div', { className: 'list-head' }, el('h2', { textContent: `${def.title} (${list.length})` }), add);

  if (def.bulkPhotos) {
    const multi = el('input', { type: 'file', accept: 'image/*', multiple: true, hidden: true });
    multi.onchange = async () => {
      for (const f of multi.files) {
        try { list.push({ src: await upload(f), caption: f.name.replace(/\.[^.]+$/, '') }); }
        catch (e) { alert(`${f.name}: ${e.message}`); }
      }
      dirty(); draw();
    };
    head.append(multi, el('button', { className: 'btn ghost', textContent: 'Upload many photos', onclick: () => multi.click() }));
  }

  const kids = [head];
  if (def.hint) kids.push(el('p', { className: 'hint', textContent: def.hint }));
  if (key === 'enrollments') {
    // Suggestions so class/category names stay consistent (filters rely on exact matches).
    for (const k of ['class', 'category'])
      kids.push(el('datalist', { id: 'dl-' + k }, ...[...new Set(list.map(r => r[k]).filter(Boolean))].map(v => el('option', { value: v }))));
  }
  kids.push(box);
  return el('div', {}, ...kids);
}

function render() {
  const all = { ...FORMS, ...LISTS };
  $('#tabs').replaceChildren(...Object.entries(all).map(([k, d]) =>
    el('button', { textContent: d.tab, className: k === tab ? 'active' : '', onclick: () => { tab = k; render(); } })));
  $('#editor').replaceChildren(FORMS[tab] ? renderForm(FORMS[tab]) : renderList(tab, LISTS[tab]));
}

async function start() {
  D = await (await fetch('api/data', { cache: 'no-store' })).json();
  document.body.classList.add('logged-in');
  dirty(false);
  render();
}

function logout(expired) {
  if (!expired && token) call('POST', 'api/logout').catch(() => {});
  token = null; sessionStorage.removeItem('token');
  document.body.classList.remove('logged-in');
  if (expired) $('#loginError').textContent = 'Your session expired. Log in again — unsaved changes are kept.';
}

$('#loginForm').onsubmit = async e => {
  e.preventDefault();
  $('#loginError').textContent = '';
  const f = new FormData(e.target);
  try {
    token = (await call('POST', 'api/login', { user: f.get('user'), pass: f.get('pass') })).token;
    sessionStorage.setItem('token', token);
    e.target.reset();
    if (D) { document.body.classList.add('logged-in'); } // keep unsaved edits after re-login
    else await start();
  } catch (err) { $('#loginError').textContent = err.message; }
};

$('#saveBtn').onclick = async () => {
  try { $('#saveBtn').disabled = true; await call('PUT', 'api/data', D); dirty(false); }
  catch (e) { alert('Could not save: ' + e.message); }
  finally { $('#saveBtn').disabled = false; }
};

$('#logoutBtn').onclick = () => { if (!isDirty || confirm('You have unsaved changes. Log out anyway?')) logout(); };
addEventListener('beforeunload', e => { if (isDirty) e.preventDefault(); });

if (token) start();
