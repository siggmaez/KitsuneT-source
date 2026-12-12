// node --test server/cloudflare/economy.test.mjs   (real SQL: node:sqlite with the Worker's schema)
import test from "node:test";
import assert from "node:assert/strict";
import { d1 } from "./testdb.mjs";
import * as coins from "./coins.js";
import * as presents from "./presents.js";
import * as codes from "./codes.js";
import { handleEconomy } from "./economy.js";

const A = "7551880794956989495", B = "7667914312798752014", C = "7713586833686367502";
const DAY = Date.UTC(2026, 11, 14, 9, 0, 0); // a Monday, midday in Moscow
const aid = (n) => String(7700000000000000000n + BigInt(n));
const ADMIN = "k".repeat(40);

const fresh = () => ({ db: d1() });
async function give(db, uid, delta, now = DAY) { await coins.earn(db, uid, delta, "test", "", now); }

// ---------------------------------------------------------------- time

test("Moscow days and ISO weeks", () => {
  assert.equal(coins.today(Date.UTC(2026, 11, 11, 22, 0)), "2026-12-12", "22:00 UTC is already tomorrow in Moscow");
  assert.equal(coins.today(Date.UTC(2026, 11, 11, 20, 59)), "2026-12-11");
  assert.deepEqual(coins.weekDays(DAY), ["2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20"]);
  assert.deepEqual(coins.weekDays(Date.UTC(2026, 11, 20, 12)).slice(0, 1), ["2026-12-14"], "Sunday belongs to the week before it");
  assert.equal(coins.weekKey(DAY), "2026-W51");
  assert.equal(coins.weekKey(Date.UTC(2027, 0, 1, 12)), "2026-W53");
  assert.equal(coins.weekStartMs(DAY), Date.UTC(2026, 11, 13, 21, 0), "Monday 00:00 in Moscow");
});

test("the same person gets the same quests all day, shaped by tier", () => {
  const q = coins.dailyFor(A, "2026-12-14");
  assert.deepEqual(q, coins.dailyFor(A, "2026-12-14"));
  assert.deepEqual(q.map((x) => x.tier), [0, 1, 1, 2]);
  assert.notDeepEqual(coins.dailyFor(A, "2026-12-14").map((x) => x.id) + "", coins.dailyFor(B, "2026-12-15").map((x) => x.id) + "", "another day or person differs (almost surely)");
  const w = coins.weeklyFor(A, "2026-W51");
  assert.equal(w.length, 4);
  assert.equal(w[3].id, "week_alldays4");
});

// ---------------------------------------------------------------- the ledger

test("a spend only goes through when the balance covers it, even two at once", async () => {
  const { db } = fresh();
  await give(db, A, 100);
  const both = await Promise.all([coins.spend(db, A, 70, "t", "", DAY), coins.spend(db, A, 70, "t", "", DAY)]);
  assert.equal(both.filter(Boolean).length, 1, "only one of two 70-coin spends fits in 100");
  assert.equal(await coins.balance(db, A), 30);
  assert.equal(await coins.spend(db, A, 31, "t", "", DAY), false);
  assert.equal(await coins.spend(db, A, 30, "t", "", DAY), true);
  assert.equal(await coins.balance(db, A), 0);
});

// ---------------------------------------------------------------- report

const watched = (n, s = 12) => Array.from({ length: n }, (_, i) => ({ k: "w", a: aid(i), s }));

test("a watched video counts once, and likes only on watched videos", async () => {
  const { db } = fresh();
  const [status, out] = await coins.report(db, A, { events: [...watched(3), { k: "l", a: aid(1) }, { k: "l", a: aid(99) }, { k: "c", a: aid(2) }] }, DAY);
  assert.equal(status, 200);
  assert.deepEqual(out.counted, { w: 3, l: 1, c: 1 }, "the like on an unwatched video is not counted");
  // a later report with the same videos counts nothing new
  const [, again] = await coins.report(db, A, { events: watched(3) }, DAY + 60000);
  assert.deepEqual(again.counted, { w: 0, l: 0, c: 0 });
  assert.equal(coins.today(DAY), "2026-12-14");
  const row = await db.prepare("SELECT watched, seconds, likes, comments FROM coin_day WHERE uid = ?").bind(A).first();
  assert.deepEqual({ ...row }, { watched: 3, seconds: 36, likes: 1, comments: 1 });
});

test("watching is limited by the time that has passed, and reports by a gap", async () => {
  const { db } = fresh();
  // the first report may carry 90 seconds: 5 videos of 30 s do not fit
  const [, first] = await coins.report(db, A, { events: watched(5, 30) }, DAY);
  assert.equal(first.counted.w, 3);
  const [tooSoon, said] = await coins.report(db, A, { events: watched(1, 10).map((e) => ({ ...e, a: aid(500) })) }, DAY + 5000);
  assert.equal(tooSoon, 429);
  assert.ok(said.wait > 0);
  // very short or very long views: under 5 s is nothing, over 600 s is cut to 600
  const [, later] = await coins.report(db, B, { events: [{ k: "w", a: aid(1), s: 3 }, { k: "w", a: aid(2), s: 9999 }] }, DAY);
  assert.equal(later.counted.w, 0, "9999 s is cut to 600, which is more than the 90 the first report may carry");
  assert.equal((await coins.report(db, C, { events: "nope" }, DAY))[0], 400);
});

test("a quest is paid once, however often the state is asked", async () => {
  const { db } = fresh();
  const day = coins.today(DAY);
  await db.prepare("INSERT INTO coin_day (uid, day, watched, seconds, likes, comments, deep) VALUES (?, ?, 1000, 100000, 1000, 1000, 1000)").bind(A, day).run();
  const [, first] = await coins.state(db, A, { lang: "ru" }, DAY);
  const owed = coins.dailyFor(A, day).reduce((a, q) => a + q.reward, 0) + coins.allReward(0);
  const paidDaily = first.daily.filter((q) => q.done).length;
  assert.equal(paidDaily, 5, "four quests and the all-quests one");
  assert.ok(first.balance >= owed, "the day's quests and the bonus are paid");
  const before = first.balance;
  for (let i = 0; i < 3; i++) assert.equal((await coins.state(db, A, {}, DAY))[1].balance, before);
  const both = await Promise.all([coins.settle(db, A, DAY), coins.settle(db, A, DAY)]);
  assert.deepEqual(both.flat(), []);
  assert.equal(await coins.balance(db, A), before);
});

test("the streak raises the all-quests bonus", async () => {
  const { db } = fresh();
  for (let back = 1; back <= 3; back++) {
    await db.prepare("INSERT INTO coin_claim (uid, period, quest, at) VALUES (?, ?, ?, 0)").bind(A, "d:" + coins.today(DAY - back * 86400000), coins.ALL_DAILY).run();
  }
  const [, out] = await coins.state(db, A, { lang: "en" }, DAY);
  assert.equal(out.streak, 3);
  assert.equal(out.daily[4].reward, coins.ALL_BASE + 3 * coins.ALL_STEP);
  assert.match(out.daily[4].title, /3-day streak/);
  assert.equal(coins.allReward(99), coins.ALL_BASE + coins.ALL_STEP * coins.ALL_MOST_STREAK);
});

// ---------------------------------------------------------------- the tapper

const taps = (n, start = 0, gap = 137) => Array.from({ length: n }, (_, i) => ({ t: start + i * gap + (i % 7) * 11, x: 100 + ((i * 37) % 500), y: 200 + ((i * 53) % 700) }));

test("ten taps make a coin; the day has a cap", async () => {
  const { db } = fresh();
  const [, out] = await coins.tap(db, A, { events: taps(25) }, DAY);
  assert.equal(out.counted, 25);
  assert.equal(out.earned, 2);
  assert.equal(out.tap.left, 5);
  assert.equal(await coins.balance(db, A), 2);
  const [, more] = await coins.tap(db, A, { events: taps(5) }, DAY + 10000);
  assert.equal(more.earned, 1, "five more finish the third coin");
  // the cap: pretend 249 coins are already earned
  await db.prepare("UPDATE coin_tap SET coins = 249, taps = 2490 WHERE uid = ?").bind(A).run();
  const [, last] = await coins.tap(db, A, { events: taps(40) }, DAY + 20000);
  assert.equal(last.earned, 1);
  assert.equal(last.tap.locked, true);
  const [, locked] = await coins.tap(db, A, { events: taps(40) }, DAY + 30000);
  assert.equal(locked.locked, true);
  assert.equal(locked.counted, 0);
});

test("taps too close together are refused, and robots are held back", async () => {
  const { db } = fresh();
  assert.equal((await coins.tap(db, A, { events: taps(10) }, DAY))[0], 200);
  assert.equal((await coins.tap(db, A, { events: taps(10) }, DAY + 1000))[0], 429);
  assert.equal((await coins.tap(db, B, { events: [] }, DAY))[0], 400);
  // evenly spaced, always the same spot: a machine
  const robot = Array.from({ length: 60 }, (_, i) => ({ t: i * 100, x: 300, y: 300 }));
  const [, caught] = await coins.tap(db, C, { events: robot }, DAY);
  assert.equal(caught.rejected, true);
  assert.equal(caught.counted, 0);
  assert.ok(caught.hold >= coins.TAP_REST);
  const [, waiting] = await coins.tap(db, C, { events: taps(10) }, DAY + 20000);
  assert.equal(waiting.counted, 0, "held back for a while");
  assert.equal(await coins.balance(db, C), 0);
  const triples = (list) => list.map((o) => [o.t, o.x, o.y]);
  assert.equal(coins.robotic(triples(taps(40))), false);
  assert.equal(coins.robotic(triples(robot)), true);
});

// ---------------------------------------------------------------- the shop

test("the shop sells a badge once, for the price it showed", async () => {
  const { db } = fresh();
  const [, made] = await coins.offerNew(db, "badge", "fox_gold", 200, 1);
  assert.deepEqual((await coins.offerNew(db, "badge", "owner", 5, 0))[0], 200, "the owner can list it, but it cannot be bought:");
  await give(db, A, 500);
  assert.equal((await coins.buy(db, A, { offer: 99 }, DAY))[0], 404);
  assert.equal((await coins.buy(db, A, { offer: made.id, price: 150 }, DAY))[0], 409, "the price changed");
  const [ok, done] = await coins.buy(db, A, { offer: made.id, price: 200 }, DAY);
  assert.equal(ok, 200);
  assert.equal(done.balance, 300);
  assert.equal((await db.prepare("SELECT source FROM grants WHERE uid = ? AND badge = 'fox_gold'").bind(A).first()).source, "shop");
  assert.equal((await coins.buy(db, A, { offer: made.id }, DAY))[0], 409, "already have it");
  assert.equal((await coins.buy(db, B, { offer: made.id }, DAY))[0], 402, "no coins");
  const [, listed] = await coins.state(db, A, {}, DAY);
  assert.deepEqual(listed.shop.map((o) => [o.item, o.owned]), [["owner", false], ["fox_gold", true]], "in the order of their place");
  const [, other] = await coins.state(db, B, {}, DAY);
  assert.equal(other.shop[0].owned, false);
  // an offer for a badge that is not for coins
  const hidden = (await db.prepare("SELECT id FROM coin_offer WHERE item = 'owner'").first()).id;
  await give(db, B, 999);
  assert.equal((await coins.buy(db, B, { offer: hidden }, DAY))[0], 403);
  assert.equal((await coins.convert())[0], 403);
  assert.equal((await coins.offerNew(db, "frame", "x_y", 5))[0], 400, "only badges here");
});

test("two buys at once take the coins once", async () => {
  const { db } = fresh();
  const [, made] = await coins.offerNew(db, "badge", "fox_silver", 100, 0);
  await give(db, A, 150);
  const both = await Promise.all([coins.buy(db, A, { offer: made.id }, DAY), coins.buy(db, A, { offer: made.id }, DAY)]);
  const codes = both.map((r) => r[0]).sort();
  assert.equal(codes[0], 200);
  assert.ok([402, 409].includes(codes[1]), "the second one is turned away");
  assert.equal(await coins.balance(db, A), 50, "charged once");
});

test("the owner adds and takes coins, and not more than there are", async () => {
  const { db } = fresh();
  assert.equal((await coins.adjust(db, A, 120, "welcome", DAY))[1].balance, 120);
  assert.equal((await coins.adjust(db, A, -200, "oops", DAY))[0], 402);
  assert.equal((await coins.adjust(db, A, -20, "fix", DAY))[1].balance, 100);
  assert.equal((await coins.adjust(db, A, 0, "", DAY))[0], 400);
});

// ---------------------------------------------------------------- gifts

async function kind(db, id = "fox_tail", over = {}) {
  const r = await presents.kindSave(db, { id, title: "Fox tail", title_ru: "Лисий хвост", colour: "FF8A3D", total: 3, price: 100, ...over }, new Uint8Array([137, 80, 78, 71]), DAY);
  assert.equal(r[0], 200);
}

test("a gift is bought in order, and the last one is the last", async () => {
  const { db } = fresh();
  await kind(db);
  await give(db, A, 1000);
  const first = (await presents.buy(db, A, { kind: "fox_tail" }, DAY))[1];
  assert.deepEqual([first.present.num, first.balance], [1, 900]);
  const sent = (await presents.buy(db, A, { kind: "fox_tail", to: B, caption: "  с   днём\nрождения  " }, DAY))[1];
  assert.equal(sent.present.num, 2);
  const mine = (await presents.of(db, B, true, DAY))[0];
  assert.deepEqual([mine.from, mine.caption, mine.origin], [A, "с днём рождения", "gift"]);
  await presents.buy(db, A, { kind: "fox_tail" }, DAY);
  const [gone, said] = await presents.buy(db, A, { kind: "fox_tail" }, DAY);
  assert.equal(gone, 410, said.error);
  assert.equal(await coins.balance(db, A), 700, "nothing was charged for the sold-out one");
  assert.equal((await presents.buy(db, A, { kind: "nope" }, DAY))[0], 404);
  assert.equal((await presents.buy(db, A, { kind: "fox_tail", to: "x" }, DAY))[0], 400);
  const list = await presents.kinds(db);
  assert.deepEqual([list[0].made, list[0].left, list[0].image], [3, 0, `fox_tail.png?v=${Math.floor(DAY / 1000)}`]);
});

test("numbers stay different when two are made at once", async () => {
  const { db } = fresh();
  await kind(db, "fox_mask", { total: 0 });
  const made = await Promise.all([1, 2, 3, 4, 5].map(() => presents.mint(db, "fox_mask", A, "owner", "", "", false, false, DAY)));
  assert.equal(new Set(made.map((m) => m.num)).size, 5);
});

test("upgrading costs once, and only then a gift can be worn, sold or given", async () => {
  const { db } = fresh();
  await kind(db, "fox_star", { total: 0 });
  await give(db, A, 400);
  const pid = (await presents.buy(db, A, { kind: "fox_star" }, DAY))[1].present.id;
  assert.equal((await presents.wear(db, A, { present: pid, on: true }, DAY))[0], 412);
  assert.equal((await presents.sell(db, A, { present: pid, price: 500 }, DAY))[0], 412);
  assert.equal((await presents.give(db, A, { present: pid, to: B }, DAY + 9000))[0], 412);
  const [ok, up] = await presents.upgrade(db, A, { present: pid }, DAY, () => 0);
  assert.equal(ok, 200);
  assert.deepEqual([up.backdrop, up.pattern, up.balance], ["dawn", "star", 150]);
  const twice = await Promise.all([presents.upgrade(db, A, { present: pid }, DAY), presents.upgrade(db, A, { present: pid }, DAY)]);
  assert.deepEqual(twice.map((r) => r[0]), [409, 409]);
  assert.equal(await coins.balance(db, A), 150, "no second charge");
  assert.equal((await presents.upgrade(db, B, { present: pid }, DAY))[0], 403, "not yours");
  assert.equal((await presents.wear(db, A, { present: pid, on: true }, DAY))[0], 200);
  const worn = await presents.wornBadges(db, DAY);
  assert.deepEqual(Object.keys(worn), ["gift_" + pid]);
  assert.deepEqual(worn["gift_" + pid].present.backdrop_colours, ["FFC09F", "E07A5F"]);
  assert.equal((await presents.hide(db, A, { present: pid, on: true }, DAY))[0], 200);
  assert.deepEqual(Object.keys(await presents.wornBadges(db, DAY)), [], "a hidden gift is not worn");
  assert.equal((await presents.of(db, A, false, DAY)).length, 0);
  assert.equal((await presents.of(db, A, true, DAY)).length, 1);
});

test("a gift moves to another person, and not twice, and not at once", async () => {
  const { db } = fresh();
  await kind(db, "fox_lamp", { total: 0 });
  await give(db, A, 400);
  const pid = (await presents.buy(db, A, { kind: "fox_lamp" }, DAY))[1].present.id;
  await presents.upgrade(db, A, { present: pid }, DAY);
  assert.equal((await presents.give(db, A, { present: pid, to: B }, DAY + 1000))[0], 429, "just got it");
  assert.equal((await presents.give(db, A, { present: pid, to: A }, DAY + 9000))[0], 400);
  const twice = await Promise.all([presents.give(db, A, { present: pid, to: B, anon: true }, DAY + 9000), presents.give(db, A, { present: pid, to: C }, DAY + 9000)]);
  assert.deepEqual(twice.map((r) => r[0]).sort(), [200, 403]);
  const owner = (await db.prepare("SELECT owner, anon, worn FROM present WHERE id = ?").bind(pid).first());
  assert.ok([B, C].includes(owner.owner));
});

test("the market: price, fee, and a gift cannot be bought twice", async () => {
  const { db } = fresh();
  await kind(db, "fox_cup", { total: 0 });
  await give(db, A, 400);
  await give(db, B, 1000);
  await give(db, C, 1000);
  const pid = (await presents.buy(db, A, { kind: "fox_cup" }, DAY))[1].present.id;
  await presents.upgrade(db, A, { present: pid }, DAY);
  assert.equal((await presents.sell(db, A, { present: pid, price: 5 }, DAY))[0], 400, "under the least");
  const [, listed] = await presents.sell(db, A, { present: pid, price: 400 }, DAY);
  assert.equal(listed.fee, 20);
  const shelf = await presents.market(db, { sort: "cheap" }, DAY);
  assert.deepEqual([shelf.count, shelf.floor, shelf.items[0].seller, shelf.floors.fox_cup], [1, 400, A, 400]);
  assert.equal((await presents.purchase(db, A, { present: pid }, DAY))[0], 409, "its own");
  assert.equal((await presents.purchase(db, B, { present: pid, price: 300 }, DAY))[0], 409, "the price changed");
  assert.equal((await presents.purchase(db, B, { present: 9999 }, DAY))[0], 410);
  const both = await Promise.all([presents.purchase(db, B, { present: pid, price: 400 }, DAY), presents.purchase(db, C, { present: pid, price: 400 }, DAY)]);
  assert.deepEqual(both.map((r) => r[0]).sort(), [200, 410]);
  const nowOwner = (await db.prepare("SELECT owner, sale FROM present WHERE id = ?").bind(pid).first());
  assert.equal(nowOwner.sale, 0);
  const buyer = nowOwner.owner;
  assert.equal(await coins.balance(db, buyer), 600, "the buyer paid once");
  const loser = buyer === B ? C : B;
  assert.equal(await coins.balance(db, loser), 1000, "the other got the coins back, or was never charged");
  assert.equal(await coins.balance(db, A), 400 - 100 - presents.UPGRADE_COST + 380, "the seller got the price less the fee");
  assert.equal((await presents.market(db, {}, DAY)).count, 0);
  // taking a gift off sale
  const [, c2] = await presents.buy(db, buyer, { kind: "fox_cup" }, DAY);
  assert.equal((await presents.sell(db, buyer, { present: c2.present.id, price: 0 }, DAY))[0], 200);
});

test("a gift for somebody else on the market arrives from the buyer", async () => {
  const { db } = fresh();
  await kind(db, "fox_hat", { total: 0 });
  await give(db, A, 400);
  await give(db, B, 1000);
  const pid = (await presents.buy(db, A, { kind: "fox_hat" }, DAY))[1].present.id;
  await presents.upgrade(db, A, { present: pid }, DAY);
  await presents.sell(db, A, { present: pid, price: 100 }, DAY);
  assert.equal((await presents.purchase(db, B, { present: pid, to: C }, DAY))[0], 200);
  const got = (await presents.of(db, C, true, DAY))[0];
  assert.deepEqual([got.origin, got.from], ["gift", B]);
});

test("a plain gift can be taken back for half within three days, once", async () => {
  const { db } = fresh();
  await kind(db, "fox_card", { total: 0, collectible: false, price: 80 });
  await kind(db, "fox_big", { total: 0, price: 80 });
  await give(db, A, 400);
  const card = (await presents.buy(db, A, { kind: "fox_card" }, DAY))[1].present.id;
  const big = (await presents.buy(db, A, { kind: "fox_big" }, DAY))[1].present.id;
  const shown = (await presents.of(db, A, true, DAY)).find((p) => p.id === card);
  assert.deepEqual([shown.collectible, shown.refund], [false, 40]);
  assert.equal((await presents.refund(db, A, { present: big }, DAY))[0], 406, "a collectible stays");
  assert.equal((await presents.upgrade(db, A, { present: card }, DAY))[0], 406);
  const both = await Promise.all([presents.refund(db, A, { present: card }, DAY), presents.refund(db, A, { present: card }, DAY)]);
  assert.deepEqual(both.map((r) => r[0]).sort(), [200, 403]);
  assert.equal(await coins.balance(db, A), 400 - 160 + 40, "paid back once");
  const late = (await presents.buy(db, A, { kind: "fox_card" }, DAY))[1].present.id;
  assert.equal((await presents.refund(db, A, { present: late }, DAY + 4 * 86400000))[0], 410);
});

test("pinning has a limit", async () => {
  const { db } = fresh();
  await kind(db, "fox_pin", { total: 0, price: 1 });
  await give(db, A, 100);
  const ids = [];
  for (let i = 0; i < 8; i++) ids.push((await presents.buy(db, A, { kind: "fox_pin" }, DAY))[1].present.id);
  for (let i = 0; i < presents.MOST_PINNED; i++) assert.equal((await presents.pin(db, A, { present: ids[i], on: true }, DAY + i))[0], 200);
  assert.equal((await presents.pin(db, A, { present: ids[6], on: true }, DAY))[0], 409);
  assert.equal((await presents.pin(db, A, { present: ids[0], on: false }, DAY))[0], 200);
  assert.equal((await presents.pin(db, A, { present: ids[6], on: true }, DAY))[0], 200);
});

test("what a gift is worth: scarcity, upgrade, and the look", () => {
  const kind = { id: "k", total: 10, price: 100, colour: "FF8A3D" };
  const plain = presents.worth(kind, 20, "", "");
  assert.equal(plain, 200, "100 times (1 + 10/10)");
  assert.ok(presents.worth(kind, 20, "snow", "star") > plain + presents.UPGRADE_COST, "an upgrade adds its cost and rarity");
  assert.ok(presents.worth(kind, 20, "void", "redeem") > presents.worth(kind, 20, "snow", "star"), "a rare look is worth more");
  assert.ok(presents.worth(kind, 5, "", "") > plain, "the first ten are worth a bit more");
  assert.ok(presents.worth(kind, 20, "maple", "") > presents.worth(kind, 20, "ink", ""), "a backdrop of the gift's own colour is worth more");
  assert.deepEqual(presents.hue("ZZZZZZ"), null);
  assert.equal(presents.looks().backdrops.length, presents.BACKDROPS.length);
});

// ---------------------------------------------------------------- gift codes

test("a code gives coins, a gift and a badge, once to each person", async () => {
  const { db } = fresh();
  await kind(db, "fox_code", { total: 1 });
  const [, made] = await codes.make(db, { coins: 250, presents: ["fox_code", "nope!"], badges: ["fox_gold"], uses: 2, count: 1 }, DAY);
  const code = made.codes[0];
  assert.match(code, /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/);
  assert.equal(codes.tidy(code.toLowerCase().replace(/-/g, " ")), code);
  const [ok, got] = await codes.redeem(db, A, { code: code.toLowerCase() }, DAY);
  assert.equal(ok, 200);
  assert.equal(got.coins, 250);
  assert.equal(got.presents.length, 1);
  assert.equal(await coins.balance(db, A), 250);
  assert.ok(await db.prepare("SELECT 1 AS x FROM grants WHERE uid = ? AND badge = 'fox_gold'").bind(A).first());
  assert.equal((await codes.redeem(db, A, { code }, DAY))[0], 409, "the same person twice");
  assert.equal((await codes.redeem(db, B, { code }, DAY))[0], 200, "a code may be a present past the kind's total");
  assert.equal((await codes.redeem(db, C, { code }, DAY))[0], 410, "used up");
  assert.equal((await presents.kinds(db))[0].made, 2);
});

test("the last use of a code goes to one of two at once", async () => {
  const { db } = fresh();
  const [, made] = await codes.make(db, { coins: 10, uses: 1 }, DAY);
  const code = made.codes[0];
  const both = await Promise.all([codes.redeem(db, A, { code }, DAY), codes.redeem(db, B, { code }, DAY)]);
  assert.deepEqual(both.map((r) => r[0]).sort(), [200, 410]);
  assert.equal((await coins.balance(db, A)) + (await coins.balance(db, B)), 10);
});

test("wrong codes are counted and stop being answered", async () => {
  const { db } = fresh();
  const [, made] = await codes.make(db, { coins: 5, uses: 0 }, DAY);
  for (let i = 0; i < codes.FAILS_MOST; i++) assert.equal((await codes.redeem(db, A, { code: "AAAA-BBBB-CCC" + (i % 9 + 2) }, DAY + i))[0], 404);
  assert.equal((await codes.redeem(db, A, { code: made.codes[0] }, DAY + 100))[0], 429, "even the right one");
  assert.equal((await codes.redeem(db, B, { code: made.codes[0] }, DAY + 100))[0], 200, "others are not held back");
  assert.equal((await codes.redeem(db, A, { code: made.codes[0] }, DAY + (codes.FAILS_WINDOW_S + 5) * 1000))[0], 200, "ten minutes later");
  assert.equal((await codes.make(db, { count: 1 }, DAY))[0], 400, "a code that gives nothing");
  assert.equal((await codes.toggle(db, made.codes[0], true))[0], 200);
  assert.equal((await codes.redeem(db, C, { code: made.codes[0] }, DAY))[0], 404, "switched off");
});

// ---------------------------------------------------------------- the routes

function api(env) {
  return async (method, path, body, headers = {}) => {
    const init = method === "GET" ? { headers } : { method, body: JSON.stringify(body), headers };
    const r = await handleEconomy(new Request("https://x" + path, init), env, path.split("?")[0], DAY, { profile: async (name) => (name === "fox" ? { uid: A, nickname: "Fox" } : null) });
    return r ? { status: r.status, body: r.headers.get("content-type").includes("json") ? await r.json() : new Uint8Array(await r.arrayBuffer()) } : null;
  };
}

test("only a proved account can act, and only the owner can administer", async () => {
  const env = { DB: d1(), ADMIN_KEY: ADMIN };
  const call = api(env);
  await env.DB.prepare("INSERT INTO keys (uid, token, at) VALUES (?, 'secret', 0)").bind(A).run();
  assert.equal((await call("POST", "/coins/state", { uid: A, token: "wrong" })).status, 403);
  assert.equal((await call("POST", "/coins/state", { token: "secret" })).status, 403);
  assert.equal((await call("POST", "/coins/state", { uid: A, token: "secret" })).status, 200);
  assert.equal((await call("POST", "/gift", { uid: A, token: "secret", code: "x" })).status, 404);
  assert.equal((await call("POST", "/admin/coins/adjust", { uid: A, delta: 5 })).status, 403);
  assert.equal((await call("POST", "/admin/coins/adjust", { uid: A, delta: 5 }, { "x-admin-key": "short" })).status, 403);
  const adj = await call("POST", "/admin/coins/adjust", { uid: A, delta: 500, note: "hi" }, { "x-admin-key": ADMIN });
  assert.equal(adj.body.balance, 500);
  assert.equal((await call("POST", "/nothing", {})), null);
  assert.equal((await call("POST", "/coins/state", null, {})).status, 400);
});

test("a whole round through the routes: kind, picture, buy, market, worn", async () => {
  const env = { DB: d1(), ADMIN_KEY: ADMIN };
  const call = api(env);
  const owner = { "x-admin-key": ADMIN };
  for (const [uid, token] of [[A, "ta"], [B, "tb"]]) await env.DB.prepare("INSERT INTO keys (uid, token, at) VALUES (?, ?, 0)").bind(uid, token).run();
  const png = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]).toString("base64");
  assert.equal((await call("POST", "/admin/present/kind", { id: "fox_tail", title_ru: "Лисий хвост", price: 100, total: 0, colour: "ff8a3d", png_b64: png }, owner)).status, 200);
  assert.equal((await call("POST", "/admin/present/kind", { id: "Bad Id" }, owner)).status, 400);
  const kinds = (await call("GET", "/presents/kinds")).body;
  assert.equal(kinds.kinds[0].colour, "FF8A3D");
  assert.equal(kinds.looks.upgrade, 150);
  const art = await call("GET", "/icon/" + kinds.kinds[0].image.split("?")[0]);
  assert.deepEqual([...art.body], [137, 80, 78, 71, 13, 10, 26, 10]);
  assert.equal((await call("GET", "/icon/nope.png")).status, 404);
  await call("POST", "/admin/coins/adjust", { uid: A, delta: 1000 }, owner);
  await call("POST", "/admin/coins/adjust", { uid: B, delta: 1000 }, owner);
  const me = { uid: A, token: "ta" };
  const bought = await call("POST", "/presents/buy", { ...me, kind: "fox_tail" });
  assert.equal(bought.body.present.num, 1);
  const pid = bought.body.present.id;
  assert.equal((await call("POST", "/presents/upgrade", { ...me, present: pid })).status, 200);
  assert.equal((await call("POST", "/presents/wear", { ...me, present: pid, on: true })).status, 200);
  assert.equal(Object.keys((await call("GET", "/presents/worn")).body.badges).length, 1);
  assert.equal((await call("GET", "/presents?uid=" + A)).body.presents.length, 1);
  assert.equal((await call("GET", "/presents?uid=abc")).status, 400);
  assert.equal((await call("POST", "/presents/sell", { ...me, present: pid, price: 300 })).status, 200);
  assert.equal((await call("GET", "/presents/market?sort=dear")).body.count, 1);
  assert.equal((await call("POST", "/presents/purchase", { uid: B, token: "tb", present: pid, price: 300 })).status, 200);
  assert.equal((await call("POST", "/presents/own", { uid: B, token: "tb" })).body.presents.length, 1);
  assert.equal((await call("GET", "/presents/who?name=%40fox")).body.uid, A);
  assert.equal((await call("GET", "/presents/who?name=nobody")).status, 404);
  const made = await call("POST", "/admin/gift/make", { coins: 70, uses: 1, count: 2 }, owner);
  assert.equal(made.body.codes.length, 2);
  assert.equal((await call("POST", "/gift", { ...me, code: made.body.codes[0] })).body.coins, 70);
  assert.equal((await call("POST", "/admin/present/give", { kind: "fox_tail", to: C, caption: "hi" }, owner)).status, 200);
  assert.equal((await call("POST", "/admin/present/toggle", { id: "fox_tail", live: false }, owner)).status, 200);
  assert.equal((await call("POST", "/presents/buy", { ...me, kind: "fox_tail" })).status, 404, "not for sale any more");
  const offer = await call("POST", "/admin/coins/offer", { type: "badge", item: "fox_gold", price: 50 }, owner);
  assert.equal(offer.status, 200);
  assert.equal((await call("POST", "/admin/coins/offer/toggle", { id: offer.body.id, live: false }, owner)).status, 200);
  assert.deepEqual((await call("POST", "/coins/state", me)).body.shop, []);
});

test("what the mod asks of the old server is answered quietly", async () => {
  const { handleQuiet } = await import("./quiet.js");
  const ask = async (method, path) => {
    const r = handleQuiet(new Request("https://x" + path, { method }), path);
    return r ? [r.status, await r.json()] : null;
  };
  assert.deepEqual(await ask("GET", "/patches"), [200, { patches: [] }]);
  assert.deepEqual(await ask("POST", "/mail"), [200, { mail: [] }]);
  assert.deepEqual(await ask("POST", "/crash"), [200, { ok: true }]);
  assert.equal((await ask("GET", "/cats/list.json"))[0], 404);
  assert.equal(await ask("GET", "/something"), null);
});
