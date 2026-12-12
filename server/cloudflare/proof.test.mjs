// node --test server/cloudflare/proof.test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import { carries, codeCore, readProfile } from "./proof.js";

const CODE = "kitsunet-3fa9c1";

test("the code is found however it is written", () => {
  for (const bio of [
    "kitsunet-3fa9c1",
    "KITSUNET-3FA9C1",
    "kitsunet 3fa9c1",
    "kitsunet3fa9c1",
    "мой код: 3fa9c1 спасибо",
    "3FA9C1",
    "тг: @me\nkitsunet—3fa9c1\nещё строка",
    "#kitsunet_3fa9c1",
  ]) assert.ok(carries(bio, CODE), bio);
});

test("not found when it is not there", () => {
  for (const bio of ["", "kitsunet-3fa9c2", "a3fa9c1b", "x3fa9c1", "kitsunet", "margyt-d0c349"])
    assert.equal(carries(bio, CODE), false, bio);
  assert.equal(carries("abc", "kitsunet-"), false, "an empty code finds nothing");
  assert.equal(codeCore(CODE), "3fa9c1");
});

test("the account is read from userInfo, not from the first id on the page", () => {
  const page = '{"videoList":[{"id":"111111111111"}],"userInfo":{"id":"7551880794956989495","uniqueId":"x",'
    + '"signature":"line\\nkitsunet-3fa9c1 \\u2764","nickname":"Fox 3fa9c1"}}';
  const p = readProfile(page);
  assert.equal(p.uid, "7551880794956989495");
  assert.equal(p.signature, "line\nkitsunet-3fa9c1 ❤");
  assert.equal(p.nickname, "Fox 3fa9c1");
  assert.equal(readProfile("<html>please verify you are human</html>"), null);
});
