import test from "node:test";
import assert from "node:assert/strict";
import { handleEconomy } from "./economy.js";
import { d1 } from "./testdb.mjs";

test("the owner's account may make codes and give coins by name; nobody else may", async () => {
  const env = { DB: d1(), OWNER_UID: "1111111" };
  env.DB.raw.exec("INSERT INTO keys (uid, token, at) VALUES ('1111111', 'own', 0), ('2222222', 'other', 0)");
  const tools = { profile: async (name) => (name === "fox" ? { uid: "3333333" } : null) };
  const ask = async (path, body) => {
    const r = await handleEconomy(new Request("https://x" + path, { method: "POST", body: JSON.stringify(body) }), env, path, 1e12, tools);
    return [r.status, await r.json()];
  };
  const me = { owner: "1111111", token: "own" };
  assert.equal((await ask("/admin/gift/make", { owner: "2222222", token: "other", coins: 5 }))[0], 403);
  assert.equal((await ask("/admin/gift/make", { owner: "1111111", token: "wrong", coins: 5 }))[0], 403);
  const [status, made] = await ask("/admin/gift/make", { ...me, coins: 5, badges: ["fox_one"], uses: 3 });
  assert.equal(status, 200);
  assert.equal((await ask("/admin/gift/list", me))[1].codes[0].code, made.codes[0]);
  assert.deepEqual(await ask("/admin/coins/adjust", { ...me, name: "@fox", delta: 50 }), [200, { balance: 50 }]);
  assert.equal((await ask("/admin/coins/adjust", { ...me, name: "nobody", delta: 50 }))[0], 404);
});
