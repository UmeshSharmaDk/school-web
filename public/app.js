// Public site: loads data via the API and renders one page per #hash.
let D, photoIndex = 0, enrollCat = '';
const $ = s => document.querySelector(s);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const initials = n => esc(String(n).replace(/^(Mr|Mrs|Ms|Dr|Prof)\.?\s+/i, '').split(/\s+/).map(w => w[0]).slice(0, 2).join('').toUpperCase());
const avatar = (src, name) => src ? `<img class="avatar" src="${esc(src)}" alt="${esc(name)}">` : `<div class="avatar">${initials(name)}</div>`;
const fmtDate = d => { const t = new Date(d); return isNaN(t) ? esc(d) : t.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }); };
const sum = (rows, k) => rows.reduce((a, r) => a + (+r[k] || 0), 0);
const unique = (rows, k) => [...new Set(rows.map(r => r[k]).filter(Boolean))];
const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;

// Crayon box, cycled by position. Sunshine yellow needs dark text.
const COLORS = ['var(--tomato)', 'var(--sun)', 'var(--grass)', 'var(--sky)', 'var(--grape)'];
const color = i => COLORS[i % COLORS.length];
const darkText = i => i % COLORS.length === 1 ? ' dark-text' : '';
const TILTS = [-3, 2, -1.5, 3, -2.5, 1.5];
const tilt = i => TILTS[i % TILTS.length] + 'deg';

// Splits the school name into letters that bounce in one after another (kept per word so lines wrap cleanly).
const bouncy = text => {
  let i = 0;
  return String(text).split(' ').map(w => `<span style="white-space:nowrap">${[...w].map(ch => `<span class="ch" style="--i:${i++}">${esc(ch)}</span>`).join('')}</span>`).join(' ');
};

const pages = {
  home() {
    const s = D.school, total = sum(D.enrollments, 'boys') + sum(D.enrollments, 'girls');
    const stats = [[total, 'Students'], [D.staff.length, 'Teachers & staff'], [unique(D.enrollments, 'class').length, 'Classes']];
    if (s.founded) stats.push([new Date().getFullYear() - +s.founded || s.founded, isNaN(+s.founded) ? 'Established' : 'Years of learning']);
    return `
      <section class="hero">
        <span class="doodle" style="top:-10px;left:42%">✏️</span>
        <span class="doodle" style="bottom:10px;left:-10px;animation-delay:-2s">⭐</span>
        <span class="doodle" style="top:30%;right:-6px;animation-delay:-1s">🎨</span>
        <span class="doodle" style="bottom:-6px;right:38%;animation-delay:-3s">📚</span>
        <div>
          <h1>${bouncy(s.name)}</h1>
          <div class="tag"><span class="squiggle">${esc(s.tagline)}</span></div>
          <p>${esc(s.heroText)}</p>
          <div class="btn-row"><a class="btn" href="#about">Meet our school</a><a class="btn secondary" href="#gallery">See the photos</a></div>
        </div>
        <figure class="polaroid"><img src="${esc(s.heroImage)}" alt="${esc(s.name)}"><figcaption>${s.founded ? `Since ${esc(s.founded)}` : esc(s.name)}</figcaption></figure>
      </section>
      <div class="stats">${stats.map(([n, label], i) => `
        <div class="stat${darkText(i + 2)}" style="--c:${color(i + 2)};--r:${TILTS[i] / 2}deg"><b data-count="${+n || 0}">${esc(n)}</b><span>${esc(label)}</span></div>`).join('')}
      </div>
      <h2 class="section-title">Why families pick us</h2>
      <div class="notes">${D.highlights.map((h, i) => `
        <div class="note" style="--c:color-mix(in srgb, ${color(i + 1)} 38%, #fff);--r:${tilt(i)}"><h3>${esc(h.title)}</h3><p>${esc(h.text)}</p></div>`).join('')}
      </div>
      <div class="board-row">
        <div class="chalkboard"><h3>On the notice board</h3>
          ${D.notices.length ? `<ul>${D.notices.map(n => `<li><time>${fmtDate(n.date)}</time><span>${esc(n.text)}</span></li>`).join('')}</ul>` : '<p>Nothing new today. Check back soon!</p>'}
        </div>
        <div class="card contact"><h3>Say hello 👋</h3>
          <p>${esc(s.address)}</p>
          <p>📞 <a href="tel:${esc(s.phone)}">${esc(s.phone)}</a></p>
          <p>✉️ <a href="mailto:${esc(s.email)}">${esc(s.email)}</a></p>
        </div>
      </div>`;
  },

  about() {
    const s = D.school;
    return `
      <h1 class="page-title"><span class="squiggle">About us</span></h1>
      <p class="lede">${esc(s.affiliation)}${s.founded ? `, teaching since ${esc(s.founded)}` : ''}</p>
      <div class="about-grid">
        <div class="card prose">${esc(s.about)}</div>
        <div class="mv">
          <div class="note" style="--c:color-mix(in srgb, var(--sun) 45%, #fff)"><h3>🎯 Our mission</h3><p>${esc(s.mission)}</p></div>
          <div class="note" style="--c:color-mix(in srgb, var(--grass) 35%, #fff)"><h3>🔭 Our vision</h3><p>${esc(s.vision)}</p></div>
        </div>
      </div>
      ${s.principalMessage ? `
      <h2 class="section-title">A note from our principal</h2>
      <div class="principal">
        ${s.principalPhoto ? `<figure class="polaroid"><img src="${esc(s.principalPhoto)}" alt="${esc(s.principalName)}"><figcaption>${esc(s.principalName)}</figcaption></figure>` : `<div class="avatar" style="width:180px;height:180px;font-size:3.5rem;background:var(--sun)">${initials(s.principalName)}</div>`}
        <blockquote>“${esc(s.principalMessage)}”<cite>${esc(s.principalName)}</cite></blockquote>
      </div>` : ''}`;
  },

  gallery() {
    return `
      <h1 class="page-title"><span class="squiggle">Gallery</span></h1>
      <p class="lede">Snapshots from our classrooms, playground and celebrations. Tap a photo to see it bigger.</p>
      ${D.gallery.length ? `<div class="gallery">${D.gallery.map((g, i) => `
        <figure class="polaroid" style="--tilt:${tilt(i)}" tabindex="0" role="button" onclick="openPhoto(${i})" onkeydown="if(event.key==='Enter')openPhoto(${i})">
          <img loading="lazy" src="${esc(g.src)}" alt="${esc(g.caption)}"><figcaption>${esc(g.caption)}</figcaption>
        </figure>`).join('')}</div>`
        : '<p class="empty">No photos yet. They will appear here once the school adds them.</p>'}`;
  },

  staff() {
    setTimeout(renderStaff);
    return `
      <h1 class="page-title"><span class="squiggle">Our staff</span></h1>
      <p class="lede">The people who teach, coach and look after our students. Flip a card to see what they teach.</p>
      <div class="toolbar"><input class="search" id="staffSearch" type="search" placeholder="Find a teacher or subject" aria-label="Find a teacher or subject" oninput="renderStaff()"></div>
      <div class="staff-grid" id="staffGrid"></div>`;
  },

  enrollments() {
    setTimeout(renderEnroll);
    const cats = unique(D.enrollments, 'category');
    return `
      <h1 class="page-title"><span class="squiggle">Enrollments</span></h1>
      <p class="lede">How many students are in each class. Pick a category or a class to narrow it down.</p>
      <div class="filters">
        <div class="chips" role="group" aria-label="Category">
          ${['', ...cats].map(c => `<button class="chip" aria-pressed="${c === enrollCat}" onclick="enrollCat=this.dataset.c;document.querySelectorAll('.chip').forEach(b=>b.setAttribute('aria-pressed',b===this));renderEnroll()" data-c="${esc(c)}">${c ? esc(c) : 'All categories'}</button>`).join('')}
        </div>
        <label>Class <select id="fClass" onchange="renderEnroll()"><option value="">All classes</option>${unique(D.enrollments, 'class').map(v => `<option>${esc(v)}</option>`).join('')}</select></label>
      </div>
      <div class="stats" id="enrollStats"></div>
      <div class="bars" id="enrollBars"></div>`;
  },
};

function renderStaff() {
  const q = ($('#staffSearch')?.value || '').toLowerCase();
  const list = D.staff.map((p, i) => [p, i]).filter(([p]) => !q || [p.name, p.designation, p.subject].join(' ').toLowerCase().includes(q));
  $('#staffGrid').innerHTML = list.length ? list.map(([p, i]) => `
    <button class="flip" style="--c:${color(i)}" onclick="this.classList.toggle('flipped')" aria-label="${esc(p.name)}, ${esc(p.designation)}. ${esc(p.subject)}, ${esc(p.qualification)}">
      <div class="flip-inner">
        <div class="face front">${avatar(p.photo, p.name)}<h3>${esc(p.name)}</h3><div class="role">${esc(p.designation)}</div><div class="flip-hint">↻ flip</div></div>
        <div class="face back${darkText(i)}"><div>Teaches</div><div class="big">${esc(p.subject)}</div><div>${esc(p.qualification)}</div></div>
      </div>
    </button>`).join('') : `<p class="empty">No one matches “${esc(q)}”. Try a subject like Maths or English.</p>`;
}

// Groups the filtered rows by class, or by category when only a class is picked.
function renderEnroll() {
  const cls = $('#fClass').value;
  const rows = D.enrollments.filter(r => (!enrollCat || r.category === enrollCat) && (!cls || r.class === cls));
  const key = cls && !enrollCat ? 'category' : 'class';
  const groups = unique(rows, key).map(k => { const g = rows.filter(r => r[key] === k); return { k, boys: sum(g, 'boys'), girls: sum(g, 'girls') }; });
  const max = Math.max(1, ...groups.map(g => g.boys + g.girls));
  const boys = sum(rows, 'boys'), girls = sum(rows, 'girls');

  $('#enrollStats').innerHTML = [[boys + girls, 'Students', 'var(--grape)'], [boys, 'Boys', 'var(--sky)'], [girls, 'Girls', 'var(--tomato)']]
    .map(([n, l, c], i) => `<div class="stat" style="--c:${c};--r:${TILTS[i] / 2}deg"><b data-count="${n}">${n}</b><span>${l}</span></div>`).join('');
  $('#enrollBars').innerHTML = rows.length ? `
    <div class="legend"><span><i style="background:var(--sky)"></i>Boys</span><span><i style="background:var(--tomato)"></i>Girls</span></div>
    ${groups.map(g => `
      <div class="bar-row"><span class="label">${esc(g.k)}</span>
        <div class="track" title="${g.boys} boys, ${g.girls} girls">
          <span class="boys" data-w="${g.boys / max * 100}">${g.boys}</span><span class="girls" data-w="${g.girls / max * 100}">${g.girls}</span>
        </div><span class="total">${g.boys + g.girls}</span></div>`).join('')}
    <div class="bar-total"><span>Total</span><span>${boys + girls}</span></div>`
    : '<p class="empty">No students match this filter. Try “All categories”.</p>';
  requestAnimationFrame(() => requestAnimationFrame(() => document.querySelectorAll('.track span').forEach(s => s.style.width = s.dataset.w + '%')));
  countUp();
}

// Numbers count up from zero when a page opens.
function countUp() {
  document.querySelectorAll('[data-count]').forEach(el => {
    const end = +el.dataset.count;
    if (calm || !end) return;
    const start = performance.now();
    const tick = now => {
      const t = Math.min(1, (now - start) / 900);
      el.textContent = Math.round(end * (1 - Math.pow(1 - t, 3)));
      if (t < 1) requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  });
}

function openPhoto(i) {
  photoIndex = (i + D.gallery.length) % D.gallery.length;
  const g = D.gallery[photoIndex];
  $('#lightboxImg').src = g.src; $('#lightboxImg').alt = g.caption; $('#lightboxCap').textContent = g.caption;
  if (!lightbox.open) lightbox.showModal();
}
const stepPhoto = d => openPhoto(photoIndex + d);
lightbox.addEventListener('click', e => { if (e.target === lightbox) lightbox.close(); });
addEventListener('keydown', e => { if (lightbox.open && (e.key === 'ArrowLeft' || e.key === 'ArrowRight')) stepPhoto(e.key === 'ArrowLeft' ? -1 : 1); });

// A burst of paper confetti — hidden treat when the logo is clicked.
function confetti() {
  if (calm) return;
  const c = $('#confetti'), ctx = c.getContext('2d');
  c.width = innerWidth; c.height = innerHeight;
  const cols = ['#ff5a5f', '#ffc93c', '#3bb273', '#3a86ff', '#8338ec'];
  const bits = Array.from({ length: 140 }, () => ({
    x: innerWidth / 2, y: innerHeight / 3, vx: (Math.random() - .5) * 16, vy: Math.random() * -14 - 4,
    s: 6 + Math.random() * 6, r: Math.random() * 6, vr: (Math.random() - .5) * .3, c: cols[Math.random() * 5 | 0],
  }));
  const end = performance.now() + 2600;
  (function frame(now) {
    ctx.clearRect(0, 0, c.width, c.height);
    for (const b of bits) {
      b.vy += .35; b.vx *= .99; b.x += b.vx; b.y += b.vy; b.r += b.vr;
      ctx.save(); ctx.translate(b.x, b.y); ctx.rotate(b.r); ctx.fillStyle = b.c; ctx.fillRect(-b.s / 2, -b.s / 4, b.s, b.s / 2); ctx.restore();
    }
    if (now < end) requestAnimationFrame(frame); else ctx.clearRect(0, 0, c.width, c.height);
  })(performance.now());
}
$('#logo').addEventListener('click', e => { e.preventDefault(); confetti(); });
$('#logo').addEventListener('keydown', e => { if (e.key === 'Enter') { e.preventDefault(); confetti(); } });

function route() {
  const name = location.hash.slice(1) || 'home';
  const main = $('#page');
  main.innerHTML = (pages[name] || pages.home)();
  main.classList.remove('enter'); void main.offsetWidth; main.classList.add('enter');
  document.querySelectorAll('nav a').forEach(a => a.classList.toggle('active', a.hash === '#' + name));
  document.body.classList.remove('nav-open');
  scrollTo(0, 0);
  if (name === 'home' || !pages[name]) countUp();
}

// Published previews embed the data as window.SCHOOL_DATA; the real site loads it from the server.
(window.SCHOOL_DATA ? Promise.resolve(window.SCHOOL_DATA) : fetch('api/data').then(r => r.json())).then(data => {
  D = data;
  const s = D.school;
  document.title = s.name;
  $('#brandName').textContent = s.name;
  $('#logo').textContent = (s.name || 'S')[0];
  const news = [s.admissionNote, ...D.notices.map(n => `${fmtDate(n.date)}: ${n.text}`)].filter(Boolean);
  if (news.length) { $('#tickerTrack').innerHTML = news.map(n => `<span>${esc(n)}</span>`).join(''); $('#ticker').hidden = false; }
  $('#footer').innerHTML = `
    <div class="inner">
      <div><h3>${esc(s.name)}</h3><p>${esc(s.tagline)}</p></div>
      <div><h3>Visit or call</h3><p>${esc(s.address)}<br>${esc(s.phone)}<br><a href="mailto:${esc(s.email)}">${esc(s.email)}</a></p></div>
      <div><h3>Explore</h3><p><a href="#about">About us</a><br><a href="#gallery">Gallery</a><br><a href="#staff">Our staff</a><br><a href="#enrollments">Enrollments</a></p></div>
    </div>
    <div class="copy">© ${new Date().getFullYear()} ${esc(s.name)}</div>`;
  addEventListener('hashchange', route);
  route();
}).catch(() => { $('#page').innerHTML = '<p class="empty">The school information didn’t load. Check your connection and refresh the page.</p>'; });
