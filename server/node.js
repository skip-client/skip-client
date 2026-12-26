// To samo bez Cloudflare: `node node.js` na dowolnym serwerze z Node 20+. Przed nim postaw HTTPS (np. Caddy).
import { createServer } from 'node:http';
import { existsSync, readFileSync, writeFileSync, renameSync } from 'node:fs';
import { Hub } from './hub.js';

const FILE = process.env.DATA ?? 'players.json';
const data = existsSync(FILE) ? JSON.parse(readFileSync(FILE, 'utf8')) : { secret: crypto.randomUUID() + crypto.randomUUID(), players: {} };
let timer = null;
const save = () => {
  timer ??= setTimeout(() => {
    timer = null;
    writeFileSync(FILE + '.tmp', JSON.stringify(data));
    renameSync(FILE + '.tmp', FILE);
  }, 500);
};
save();
const hub = new Hub({
  secret: data.secret,
  players: Object.values(data.players),
  put: (p) => { data.players[p.id] = p; save(); },
  drop: (id) => { delete data.players[id]; save(); },
}, process.env.TEST_KEY ? { keys: [process.env.TEST_KEY] } : {});

const port = Number(process.env.PORT ?? 8787);
createServer(async (req, res) => {
  const chunks = [];
  let size = 0;
  for await (const c of req) if ((size += c.length) < 10_000) chunks.push(c);
  const headers = new Headers({ authorization: req.headers.authorization ?? '', 'cf-connecting-ip': req.socket.remoteAddress ?? 'local' });
  const body = req.method === 'POST' ? Buffer.concat(chunks) : undefined;
  const out = await hub.handle(new Request(`http://${req.headers.host}${req.url}`, { method: req.method, headers, body }));
  res.writeHead(out.status, { 'content-type': 'application/json' }).end(await out.text());
}).listen(port, () => console.log(`Skip Client online: http://localhost:${port}`));
