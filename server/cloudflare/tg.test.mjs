import test from "node:test";
import assert from "node:assert/strict";
import { DatabaseSync } from "node:sqlite";
import { handleTg, sha } from "./tg.js";

function d1() {
  const sql = new DatabaseSync(":memory:");
  return {
    prepare(text) {
      let args = [];
      const s = {
        bind(...a) { args = a; return s; },
        async run() { return { meta: { changes: Number(sql.prepare(text).run(...args).changes) } }; },
        async first() { return sql.prepare(text).get(...args) || null; },
      };
      return s;
    },
  };
}

const env = { AUTH_DB: d1(), TG_BOT_TOKEN: "test-token" };
const said = [];
const send = async (url, o) => {
  said.push([url.split("/").pop(), JSON.parse(o.body)]);
  return { json: async () => ({ ok: true, result: { username: "kitsu_test_bot" } }) };
};
const call = (path, body, headers = {}, now = 1e9) =>
  handleTg(new Request("https://x.test" + path, { method: "POST", headers, body: JSON.stringify(body) }), env, path, now, false, send);
const hook = async (update) => call("/tg/hook", update, { "x-telegram-bot-api-secret-token": await sha("hook:test-token") });
const from = { id: 7, first_name: "Fox", username: "fox" };

test("a sign-in is asked for, confirmed in the bot and collected once", async () => {
  const [, start] = await call("/tg/start", {});
  const code = start.link.split("start=")[1];
  assert.deepEqual((await call("/tg/poll", { poll: start.poll }))[1], { pending: true });
  await hook({ message: { chat: { id: 7, type: "private" }, text: "/start " + code, from } });
  // opening the link alone signs nobody in
  assert.deepEqual((await call("/tg/poll", { poll: start.poll }))[1], { pending: true });
  await hook({ callback_query: { id: "1", data: said.at(-1)[1].reply_markup.inline_keyboard[0][0].callback_data, from } });
  const [status, got] = await call("/tg/poll", { poll: start.poll });
  assert.equal(status, 200);
  assert.equal(got.username, "fox");
  assert.equal(got.token.length, 48);
  assert.equal((await call("/tg/poll", { poll: start.poll }))[0], 410);
});

test("the link's code cannot collect, strangers cannot post as Telegram, old codes die", async () => {
  const [, start] = await call("/tg/start", {});
  assert.equal((await call("/tg/poll", { poll: start.link.split("start=")[1] }))[0], 410);
  assert.equal((await call("/tg/hook", {}, { "x-telegram-bot-api-secret-token": "no" }))[0], 403);
  assert.equal((await call("/tg/poll", { poll: start.poll }, {}, 1e9 + 601000))[0], 410);
  assert.equal((await call("/admin/tg/setup", {}))[0], 403);
});
