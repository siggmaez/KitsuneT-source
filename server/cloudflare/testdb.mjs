// D1's shape over a real in-memory SQLite with the Worker's schema, for the tests.
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";

export function d1() {
  const db = new DatabaseSync(":memory:");
  db.exec(readFileSync(new URL("./schema.sql", import.meta.url), "utf8"));
  const fix = (a) => a.map((x) => (x instanceof Uint8Array ? Buffer.from(x) : x === undefined ? null : x));
  const make = (sql) => {
    const st = db.prepare(sql);
    const self = {
      bind(...a) {
        const args = fix(a);
        return {
          sql, args,
          run: async () => {
            const r = st.run(...args);
            return { meta: { changes: Number(r.changes), last_row_id: Number(r.lastInsertRowid) } };
          },
          first: async () => st.get(...args) ?? null,
          all: async () => ({ results: st.all(...args) }),
          _exec() {
            const r = st.run(...args);
            return { meta: { changes: Number(r.changes), last_row_id: Number(r.lastInsertRowid) } };
          },
        };
      },
    };
    // a statement with nothing to bind runs as it is, as in D1
    self.run = () => self.bind().run();
    self.first = () => self.bind().first();
    self.all = () => self.bind().all();
    return self;
  };
  return {
    raw: db,
    prepare: make,
    // one transaction, the statements one after the other, as D1 does it
    async batch(list) {
      db.exec("BEGIN");
      try {
        const out = list.map((s) => s._exec());
        db.exec("COMMIT");
        return out;
      } catch (error) {
        db.exec("ROLLBACK");
        throw error;
      }
    },
  };
}
