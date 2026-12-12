import test from "node:test";
import assert from "node:assert/strict";
import { handleGradient } from "./gradient.js";
import { d1 } from "./testdb.mjs";

test("gradient: needs the key, is checked, listed and taken off", async () => {
  const env = { DB: d1() };
  env.DB.raw.exec("INSERT INTO keys (uid, token, at) VALUES ('1234567', 'k', 0)");
  const ask = async (path, body, now) => {
    const res = await handleGradient(new Request("https://x" + path, { method: "POST", body: JSON.stringify(body) }), env, path, now);
    return [res.status, await res.json()];
  };
  assert.equal((await ask("/gradient", { uid: "1234567", token: "no", colours: ["FF0000", "00FF00"] }, 1e6))[0], 401);
  assert.equal((await ask("/gradient", { uid: "1234567", token: "k", colours: ["FF0000"] }, 1e6))[0], 400);
  assert.equal((await ask("/gradient", { uid: "1234567", token: "k", colours: ["ff0000", "00FF00"], mode: 2 }, 1e6))[0], 200);
  assert.deepEqual((await ask("/gradients", {}, 1e6))[1].gradients, { 1234567: { c: ["FF0000", "00FF00"], m: 2 } });
  assert.equal((await ask("/gradient", { uid: "1234567", token: "k" }, 1e6 + 1))[0], 429);
  assert.equal((await ask("/gradient", { uid: "1234567", token: "k" }, 2e6))[0], 200);
  assert.deepEqual((await ask("/gradients", {}, 2e6))[1].gradients, {});
});
