import test from "node:test";
import assert from "node:assert/strict";
import { handleSponsor } from "./sponsor.js";
import { d1 } from "./testdb.mjs";

function setup() {
  const env = { DB: d1(), OWNER_UID: "1000001" };
  for (const uid of ["1000001", "2000001", "2000002", "2000003"])
    env.DB.raw.exec(`INSERT INTO keys (uid, token, at) VALUES ('${uid}', 'k', 0)`);
  const ask = async (path, body, now = 1e9) => {
    const init = body ? { method: "POST", body: JSON.stringify(body) } : {};
    const res = await handleSponsor(new Request("https://x" + path, init), env, path.split("?")[0], now);
    return [res.status, await res.json()];
  };
  const mark = (uid, extra = {}, now) =>
    ask("/sb/report", { uid, token: "k", aid: "7777777", start: 1000, stop: 9000, length: 20000, ...extra }, now);
  return { ask, mark };
}

test("sponsor: the owner's mark is taken at once, with its print", async () => {
  const { ask, mark } = setup();
  const [status, said] = await mark("1000001", { print: [1, -2, 3] });
  assert.equal(status, 200);
  assert.equal(said.taken, true);
  assert.equal((await ask("/sb?ids=7777777"))[1].segments["7777777"].length, 1);
  const prints = (await ask("/sb/prints?since=0"))[1];
  assert.deepEqual(prints.prints[0].hashes, [1, -2, 3]);
  assert.equal(prints.prints[0].length, 8000);
  assert.deepEqual((await ask("/sb/prints?since=" + prints.until))[1].prints, []);
  await mark("1000001", { wrong: true });
  assert.deepEqual((await ask("/sb?ids=7777777"))[1].segments, {});
});

test("sponsor: others need three who agree; bad input and strangers are refused", async () => {
  const { mark } = setup();
  assert.equal((await mark("2000001"))[1].taken, false);
  assert.equal((await mark("2000002", { start: 2000 }))[1].taken, false);
  assert.equal((await mark("2000003", { stop: 10000 }))[1].taken, true);
  assert.equal((await mark("2000001", { stop: 1500 }))[0], 400);
  assert.equal((await mark("2000001", { token: "no" }))[0], 401);
});
