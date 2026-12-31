import http from 'node:http';
import { timingSafeEqual } from 'node:crypto';
import { HttpError, mockMode } from './ai.mjs';

const token = process.env.APP_TOKEN || '';
if (!/^[0-9a-f]{64}$/.test(token))
  throw new Error('APP_TOKEN : 64 caractères hexadécimaux requis.');
const port = Number(process.env.PORT || 8787);
const routes = {
  '/transcribe': './transcribe.mjs',
  '/extract': './extract.mjs'
};
let active = 0;
let times = [];
function allowed(value) {
  const a = Buffer.from(value || '');
  const b = Buffer.from('Bearer ' + token);
  return a.length === b.length && timingSafeEqual(a, b);
}
function send(res, status, body) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store'
  });
  res.end(JSON.stringify(body));
}
async function read(req) {
  if (!(req.headers['content-type'] || '')
      .startsWith('application/json'))
    throw new HttpError(415, 'JSON attendu.');
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > 1400000) throw new HttpError(413, 'Requête trop grande.');
    chunks.push(chunk);
  }
  try {
    const value = JSON.parse(Buffer.concat(chunks).toString('utf8'));
    if (!value || typeof value !== 'object' || Array.isArray(value))
      throw new Error();
    return value;
  } catch { throw new HttpError(400, 'JSON invalide.'); }
}
const server = http.createServer(async (req, res) => {
  let counted = false;
  try {
    if (req.method === 'GET' && req.url === '/health')
      return send(res, 200, { ok: true, mock: mockMode() });
    if (!allowed(req.headers.authorization)) {
      req.resume();
      return send(res, 401, { error: 'Accès refusé.' });
    }
    const modulePath = Object.hasOwn(routes, req.url)
      ? routes[req.url] : null;
    if (req.method !== 'POST' || !modulePath) {
      req.resume();
      return send(res, 404, { error: 'Route inconnue.' });
    }
    const now = Date.now();
    times = times.filter(t => now - t < 60000);
    if (active >= 3 || times.length >= 12) {
      req.resume();
      throw new HttpError(429, 'Trop de requêtes. Attendez.');
    }
    times.push(now);
    active++;
    counted = true;
    const body = await read(req);
    let module;
    try { module = await import(modulePath); }
    catch (e) {
      if (e.code === 'ERR_MODULE_NOT_FOUND')
        throw new HttpError(501, 'Module pas encore intégré.');
      throw e;
    }
    const result = await module.handle(body);
    send(res, 200, { ...result, mock: mockMode() });
  } catch (e) {
    if (!res.headersSent)
      send(res, e.status || 500, {
        error: e instanceof HttpError ? e.message : 'Erreur serveur.'
      });
  } finally { if (counted) active--; }
});
server.requestTimeout = 30000;
server.headersTimeout = 10000;
server.listen(port, '127.0.0.1', () =>
  console.log('VoiceTask local : ' + port +
    (mockMode() ? ' [SIMULATION]' : ' [IA en ligne]')));
