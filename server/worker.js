// Cloudflare: jeden pokoj dla wszystkich graczy, wyglad zapisany w jego bazie.
import { DurableObject } from 'cloudflare:workers';
import { Hub } from './hub.js';

export class Room extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    const sql = ctx.storage.sql;
    sql.exec('CREATE TABLE IF NOT EXISTS player (id TEXT PRIMARY KEY, name TEXT, look TEXT, seen INTEGER); CREATE TABLE IF NOT EXISTS secret (value TEXT)');
    if (!sql.exec('SELECT value FROM secret').toArray().length) sql.exec('INSERT INTO secret VALUES (?)', crypto.randomUUID() + crypto.randomUUID());
    this.hub = new Hub({
      secret: sql.exec('SELECT value FROM secret').one().value,
      players: sql.exec('SELECT id, name, look, seen FROM player').toArray(),
      put: (p) => sql.exec('INSERT OR REPLACE INTO player VALUES (?, ?, ?, ?)', p.id, p.name, p.look, p.seen),
      drop: (id) => sql.exec('DELETE FROM player WHERE id = ?', id),
    }, env.TEST_KEY ? { keys: [env.TEST_KEY] } : {});
  }

  fetch(req) {
    return this.hub.handle(req);
  }
}

export default {
  fetch: (req, env) => env.ROOM.get(env.ROOM.idFromName('main')).fetch(req),
};
