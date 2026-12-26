// Cala logika serwera kosmetykow. Nie wie, gdzie dziala: Cloudflare (worker.js) i Node (node.js) podaja mu tylko pamiec.
import { MOJANG_KEYS } from './mojang-keys.js';

const ONLINE_MS = 100_000;        // tyle ciszy i gracz znika z listy
const NONCE_MS = 120_000;
const TOKEN_MS = 12 * 3600_000;
const KEEP_MS = 90 * 24 * 3600_000; // po tylu dniach bez gry wpis jest usuwany
const MAX_ONLINE = 3000;
const MAX_LOOK = 1500;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const NAME = /^[A-Za-z0-9_]{1,16}$/;
const LOOK = /^[A-Za-z0-9 _.,;|=+#-]*$/; // tylko nazwy i liczby, zadnych wlasnych tekstow ani linkow

const utf8 = new TextEncoder();
const b64 = (bytes) => btoa(String.fromCharCode(...new Uint8Array(bytes)));
const unb64 = (s) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));

class Refused extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

/** Numer gracza + termin + klucz: dokladnie te bajty podpisuje Mojang (SHA1withRSA). */
export function certificateBytes(uuid, expires, key) {
  const out = new Uint8Array(24 + key.length), view = new DataView(out.buffer), hex = uuid.replaceAll('-', '');
  view.setBigUint64(0, BigInt('0x' + hex.slice(0, 16)));
  view.setBigUint64(8, BigInt('0x' + hex.slice(16)));
  view.setBigInt64(16, BigInt(expires));
  out.set(key, 24);
  return out;
}

export const loginBytes = (host, nonce) => utf8.encode(`skip-client login\n${host}\n${nonce}`);

const rsa = (key, hash) => crypto.subtle.importKey('spki', key, { name: 'RSASSA-PKCS1-v1_5', hash }, false, ['verify']);

export class Hub {
  /** store: { secret, players: [{id, name, look, seen}], put(player), drop(id) } */
  constructor(store, { now = Date.now, keys = MOJANG_KEYS } = {}) {
    this.now = now;
    this.store = store;
    this.keys = keys;
    this.epoch = crypto.randomUUID().slice(0, 8); // po restarcie klienci pobieraja pelna liste
    this.rev = 1;
    this.players = new Map();
    this.names = new Map();
    this.logins = new Map();
    for (const p of store.players) {
      if (now() - p.seen > KEEP_MS) store.drop(p.id);
      else this.remember({ ...p, online: false, at: 0, rev: 0 });
    }
  }

  remember(p) {
    this.players.set(p.id, p);
    if (!this.names.has(p.name.toLowerCase())) this.names.set(p.name.toLowerCase(), p.id);
  }

  async hmac(text) {
    this.key ??= crypto.subtle.importKey('raw', utf8.encode(this.store.secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
    return b64(await crypto.subtle.sign('HMAC', await this.key, utf8.encode(text))).slice(0, 32);
  }

  async nonce() {
    const t = `${this.now()}.${crypto.randomUUID()}`;
    return `${t}.${await this.hmac('nonce ' + t)}`;
  }

  async token(id, name) {
    const t = `${id}.${name}.${this.now() + TOKEN_MS}`;
    return `${t}.${await this.hmac('token ' + t)}`;
  }

  async who(token) {
    const p = String(token).split('.');
    if (p.length !== 4 || (await this.hmac('token ' + p.slice(0, 3).join('.'))) !== p[3] || Number(p[2]) < this.now()) throw new Refused(401, 'login again');
    return { id: p[0], name: p[1] };
  }

  limit(ip) {
    const now = this.now(), l = this.logins.get(ip);
    if (this.logins.size > 5000) this.logins.clear();
    if (!l || now - l.from > 60_000) this.logins.set(ip, { from: now, n: 1 });
    else if (++l.n > 20) throw new Refused(429, 'slow down');
  }

  /** Dowod, ze to konto gracza: klucz podpisany przez Mojang i nasz numerek podpisany tym kluczem. Haslo ani token gry tu nie trafia. */
  async login(b, host) {
    if (!UUID.test(b.id) || !NAME.test(b.name) || !Number.isSafeInteger(b.expires)) throw new Refused(400, 'bad request');
    if (b.expires < this.now()) throw new Refused(401, 'key expired');
    const n = String(b.nonce).split('.');
    if (n.length !== 3 || (await this.hmac('nonce ' + n[0] + '.' + n[1])) !== n[2] || Math.abs(this.now() - Number(n[0])) > NONCE_MS) throw new Refused(401, 'bad nonce');
    let ok = false;
    try {
      const key = unb64(b.key), signature = unb64(b.mojang), signed = certificateBytes(b.id, b.expires, key);
      for (const m of this.keys) ok ||= await crypto.subtle.verify('RSASSA-PKCS1-v1_5', await rsa(unb64(m), 'SHA-1'), signature, signed);
      ok &&= await crypto.subtle.verify('RSASSA-PKCS1-v1_5', await rsa(key, 'SHA-256'), unb64(b.sign), loginBytes(host, b.nonce));
    } catch {
      ok = false;
    }
    if (!ok) throw new Refused(401, 'not your account');
    return { token: await this.token(b.id, b.name) };
  }

  expire() {
    const now = this.now();
    for (const p of this.players.values()) if (p.online && now - p.at > ONLINE_MS) {
      p.online = false;
      p.rev = ++this.rev;
    }
  }

  async sync(me, b) {
    const now = this.now();
    this.expire();
    let p = this.players.get(me.id);
    if (p && now - p.at < 1500) throw new Refused(429, 'slow down');
    if (!p?.online && [...this.players.values()].filter((x) => x.online).length >= MAX_ONLINE) throw new Refused(503, 'full');
    if (b.look !== undefined && (typeof b.look !== 'string' || b.look.length > MAX_LOOK || !LOOK.test(b.look))) throw new Refused(400, 'bad look');
    if (!p) this.remember((p = { id: me.id, name: me.name, look: '', seen: 0, online: false, at: 0, rev: 0 }));
    const look = b.look ?? p.look, changed = look !== p.look || me.name !== p.name;
    if (changed || !p.online) p.rev = ++this.rev;
    if (me.name !== p.name && this.names.get(p.name.toLowerCase()) === p.id) this.names.delete(p.name.toLowerCase());
    Object.assign(p, { look, name: me.name, online: true, at: now });
    if (!this.names.has(p.name.toLowerCase())) this.names.set(p.name.toLowerCase(), p.id);
    if (changed || now - p.seen > 24 * 3600_000) {
      p.seen = now;
      this.store.put({ id: p.id, name: p.name, look: p.look, seen: p.seen });
    }
    const [epoch, from] = String(b.since ?? '').split(':'), full = epoch !== this.epoch, since = full ? 0 : Number(from) || 0;
    const players = [];
    for (const x of this.players.values()) {
      if (x.id === me.id || x.rev <= since || (full && !x.online)) continue;
      // nick tylko dla pierwszego, kto go uzywa: na serwerach offline gracza widac po samym nicku
      players.push(x.online ? { id: x.id, name: this.names.get(x.name.toLowerCase()) === x.id ? x.name : '', look: x.look } : { id: x.id, off: 1 });
    }
    return { since: `${this.epoch}:${this.rev}`, full, players };
  }

  async leave(me) {
    const p = this.players.get(me.id);
    if (p?.online) Object.assign(p, { online: false, at: 0, rev: ++this.rev });
    return {};
  }

  async handle(req) {
    const url = new URL(req.url), json = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: { 'content-type': 'application/json' } });
    try {
      if (req.method === 'GET' && url.pathname === '/') {
        this.expire();
        return json({ service: 'skip-client', online: [...this.players.values()].filter((p) => p.online).length });
      }
      if (req.method === 'GET' && url.pathname === '/nonce') return json({ nonce: await this.nonce() });
      if (req.method !== 'POST') throw new Refused(404, 'not found');
      const text = await req.text();
      if (text.length > 8000) throw new Refused(413, 'too big');
      let body;
      try {
        body = JSON.parse(text || '{}');
      } catch {
        throw new Refused(400, 'bad json');
      }
      if (body === null || typeof body !== 'object') throw new Refused(400, 'bad json');
      if (url.pathname === '/login') {
        this.limit(req.headers.get('cf-connecting-ip') ?? 'local');
        return json(await this.login(body, url.host));
      }
      const me = await this.who((req.headers.get('authorization') ?? '').replace(/^Bearer /, ''));
      if (url.pathname === '/sync') return json(await this.sync(me, body));
      if (url.pathname === '/leave') return json(await this.leave(me));
      throw new Refused(404, 'not found');
    } catch (e) {
      if (e instanceof Refused) return json({ error: e.message }, e.status);
      console.error(e);
      return json({ error: 'server error' }, 500);
    }
  }
}
