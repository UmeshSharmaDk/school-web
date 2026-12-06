// School website server. Node.js built-ins only — no npm install needed.
// Run: node server.js   (Node 18+)
const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const ROOT = __dirname;
const PUB = path.join(ROOT, 'public');

// Load .env (KEY=value lines) without a dependency.
const envFile = path.join(ROOT, '.env');
if (fs.existsSync(envFile)) {
  for (const line of fs.readFileSync(envFile, 'utf8').split(/\r?\n/)) {
    const m = line.match(/^\s*([\w.]+)\s*=\s*(.*?)\s*$/);
    if (m && !(m[1] in process.env)) process.env[m[1]] = m[2].replace(/^(["'])(.*)\1$/, '$2');
  }
}
const { ADMIN_USER = 'admin', ADMIN_PASS, PORT = 3000 } = process.env;
if (!ADMIN_PASS) { console.error('ADMIN_PASS is missing. Set it in the .env file.'); process.exit(1); }

// DATA_DIR (optional) keeps content and uploaded photos outside the code folder,
// so redeploying the code never overwrites what the admin panel saved.
const DATA_DIR = process.env.DATA_DIR ? path.resolve(process.env.DATA_DIR) : ROOT;
const DATA = path.join(DATA_DIR, 'data.json');
const UPLOADS = process.env.DATA_DIR ? path.join(DATA_DIR, 'uploads') : path.join(PUB, 'uploads');
fs.mkdirSync(UPLOADS, { recursive: true });
// Content nobody has saved through the admin panel yet follows the data.json in the code, so a
// redeploy can update it. Once the admin panel saves, the live copy is never overwritten again.
// .seed remembers the hash of the copy taken from the code; an admin save changes the live hash.
if (DATA_DIR !== ROOT) {
  const sha = text => crypto.createHash('sha256').update(text).digest('hex');
  const bundled = fs.readFileSync(path.join(ROOT, 'data.json'), 'utf8');
  const marker = path.join(DATA_DIR, '.seed');
  const live = fs.existsSync(DATA) ? sha(fs.readFileSync(DATA, 'utf8')) : null;
  // ponytail: one-off for the copy made before .seed existed (the original sample); drop once deployed.
  const seeded = fs.existsSync(marker) ? fs.readFileSync(marker, 'utf8').trim() : '07af06fb0ad87099ff1d9dd4ba5561e501ab1064a63f8a6d91ab82961a156d4b';
  if (live === null || (live === seeded && live !== sha(bundled))) {
    fs.writeFileSync(DATA, bundled);
    fs.writeFileSync(marker, sha(bundled));
    console.log('Loaded school content from data.json');
  }
}
try { console.log(`Content: ${JSON.parse(fs.readFileSync(DATA, 'utf8')).school.name} (data folder: ${DATA_DIR})`); } catch { console.log(`Content could not be read from ${DATA}`); }

const SESSION_MS = 8 * 60 * 60 * 1000;
const sessions = new Map(); // token -> expiry time. ponytail: in memory, so a server restart logs admins out.

const TYPES = {
  '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json', '.png': 'image/png', '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg',
  '.gif': 'image/gif', '.webp': 'image/webp', '.svg': 'image/svg+xml', '.ico': 'image/x-icon',
};

const same = (a, b) => {
  a = Buffer.from(String(a)); b = Buffer.from(String(b));
  return a.length === b.length && crypto.timingSafeEqual(a, b);
};

const send = (res, code, body) => {
  res.writeHead(code, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(body));
};

const readJson = (req, limit = 12 * 1024 * 1024) => new Promise((resolve, reject) => {
  const chunks = []; let size = 0;
  req.on('data', c => {
    size += c.length;
    if (size > limit) { reject(Object.assign(new Error('Request too large'), { code: 413 })); req.destroy(); }
    else chunks.push(c);
  });
  req.on('end', () => {
    try { resolve(JSON.parse(Buffer.concat(chunks).toString() || '{}')); }
    catch { reject(Object.assign(new Error('Invalid JSON'), { code: 400 })); }
  });
  req.on('error', reject);
});

const isAdmin = req => {
  const token = (req.headers.authorization || '').replace(/^Bearer /, '');
  const exp = sessions.get(token);
  if (exp && exp > Date.now()) return true;
  sessions.delete(token);
  return false;
};

// Write to a temp file then rename, so a crash never leaves data.json half-written.
const writeData = obj => {
  const tmp = DATA + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(obj, null, 2));
  fs.renameSync(tmp, DATA);
};

const LIST_KEYS = ['highlights', 'notices', 'gallery', 'staff', 'enrollments'];

async function api(req, res, url) {
  const route = `${req.method} ${url.pathname}`;

  if (route === 'GET /api/data') {
    res.writeHead(200, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
    return fs.createReadStream(DATA).pipe(res);
  }

  if (route === 'POST /api/login') {
    const { user, pass } = await readJson(req, 10_000);
    if (!(same(user, ADMIN_USER) & same(pass, ADMIN_PASS))) {
      await new Promise(r => setTimeout(r, 1000)); // slow down password guessing
      return send(res, 401, { error: 'Wrong username or password' });
    }
    const token = crypto.randomBytes(32).toString('hex');
    sessions.set(token, Date.now() + SESSION_MS);
    return send(res, 200, { token });
  }

  if (!isAdmin(req)) return send(res, 401, { error: 'Please log in again' });

  if (route === 'POST /api/logout') {
    sessions.delete((req.headers.authorization || '').replace(/^Bearer /, ''));
    return send(res, 200, { ok: true });
  }

  if (route === 'PUT /api/data') {
    const data = await readJson(req, 2 * 1024 * 1024);
    if (typeof data.school !== 'object' || !LIST_KEYS.every(k => Array.isArray(data[k])))
      return send(res, 400, { error: 'Data is missing required sections' });
    writeData(data);
    return send(res, 200, { ok: true });
  }

  if (route === 'POST /api/upload') {
    const { name = 'photo', data = '' } = await readJson(req);
    const m = /^data:image\/(png|jpe?g|gif|webp);base64,([A-Za-z0-9+/=]+)$/.exec(data);
    if (!m) return send(res, 400, { error: 'Only PNG, JPG, GIF or WEBP images are allowed' });
    const ext = m[1] === 'jpeg' ? 'jpg' : m[1];
    const base = path.parse(name).name.replace(/[^a-z0-9-]+/gi, '-').slice(0, 40) || 'photo';
    const file = `${Date.now()}-${base}.${ext}`;
    fs.writeFileSync(path.join(UPLOADS, file), Buffer.from(m[2], 'base64'));
    return send(res, 200, { src: `uploads/${file}` });
  }

  send(res, 404, { error: 'Not found' });
}

function serveStatic(req, res, url) {
  let rel = decodeURIComponent(url.pathname);
  if (rel === '/') rel = '/index.html';
  if (rel === '/admin') rel = '/admin.html';
  // Uploaded photos live in UPLOADS; the sample pictures shipped with the code stay in public/uploads.
  const tries = rel.startsWith('/uploads/') ? [[UPLOADS, rel.slice('/uploads'.length)], [PUB, rel]] : [[PUB, rel]];
  const next = () => {
    const [base, p] = tries.shift() || [];
    if (!base) { res.writeHead(404, { 'Content-Type': 'text/plain' }); return res.end('Not found'); }
    const file = path.normalize(path.join(base, p));
    if (!file.startsWith(base + path.sep)) { res.writeHead(403); return res.end(); }
    fs.stat(file, (err, st) => {
      if (err || !st.isFile()) return next();
      res.writeHead(200, { 'Content-Type': TYPES[path.extname(file).toLowerCase()] || 'application/octet-stream' });
      fs.createReadStream(file).pipe(res);
    });
  };
  next();
}

http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  try {
    if (url.pathname.startsWith('/api/')) await api(req, res, url);
    else serveStatic(req, res, url);
  } catch (e) {
    if (!res.headersSent) send(res, e.code || 500, { error: e.code ? e.message : 'Server error' });
    if (!e.code) console.error(e);
  }
}).listen(PORT, () => console.log(`School site running at http://localhost:${PORT}  (admin: /admin)`));
