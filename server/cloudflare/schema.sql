-- Which Fox badge an account shows beside its name. Only ordinary, earnable
-- badges are accepted here; hand-given and admin badges live in fox.json on
-- GitHub, written by the owner alone.
CREATE TABLE IF NOT EXISTS shown (
  uid   TEXT PRIMARY KEY,
  badge TEXT NOT NULL,
  at    INTEGER NOT NULL
);

-- Proving an account: a code handed out, waiting to be found in the profile's bio.
CREATE TABLE IF NOT EXISTS proofs (
  uid    TEXT PRIMARY KEY,
  code   TEXT NOT NULL,
  holder TEXT NOT NULL,
  at     INTEGER NOT NULL,
  looks  INTEGER NOT NULL DEFAULT 0
);

-- Badges given by hand, by the owner: "granted" or "giveaway".
CREATE TABLE IF NOT EXISTS grants (
  uid    TEXT NOT NULL,
  badge  TEXT NOT NULL,
  source TEXT NOT NULL,
  by     TEXT NOT NULL,
  at     INTEGER NOT NULL,
  PRIMARY KEY (uid, badge)
);

-- Who gave or took what from whom, and when.
CREATE TABLE IF NOT EXISTS journal (
  id     INTEGER PRIMARY KEY AUTOINCREMENT,
  by     TEXT NOT NULL,
  uid    TEXT NOT NULL,
  name   TEXT NOT NULL,
  badge  TEXT NOT NULL,
  action TEXT NOT NULL,
  source TEXT NOT NULL,
  at     INTEGER NOT NULL
);

-- The key a proved account signs its writes with.
CREATE TABLE IF NOT EXISTS keys (
  uid   TEXT PRIMARY KEY,
  token TEXT NOT NULL,
  at    INTEGER NOT NULL
);

-- Shared clips: a moment of a video. No account, no device: only what the clip is.
CREATE TABLE IF NOT EXISTS clips (
  code     TEXT PRIMARY KEY,
  aid      TEXT NOT NULL,
  start_ms INTEGER NOT NULL,
  end_ms   INTEGER NOT NULL,
  caption  TEXT NOT NULL,
  at       INTEGER NOT NULL
);

-- Recent requests per device, for the hourly limits; rows older than an hour are deleted.
CREATE TABLE IF NOT EXISTS clip_hits (
  device TEXT NOT NULL,
  kind   TEXT NOT NULL,
  at     INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS clip_hits_device ON clip_hits (device, kind, at);

-- Watching together. A room: its code, the video and the position; the creating device only as a hash.
CREATE TABLE IF NOT EXISTS rooms (
  code         TEXT PRIMARY KEY,
  owner        TEXT NOT NULL,
  owner_member TEXT NOT NULL,
  aid          TEXT NOT NULL,
  position     INTEGER NOT NULL,
  at           INTEGER NOT NULL,
  version      INTEGER NOT NULL,
  leader_only  INTEGER NOT NULL,
  active       INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS rooms_owner ON rooms (owner);
CREATE INDEX IF NOT EXISTS rooms_active ON rooms (active);

-- Who is in a room: a random id each, and when it was last seen.
CREATE TABLE IF NOT EXISTS room_members (
  code   TEXT NOT NULL,
  member TEXT NOT NULL,
  seen   INTEGER NOT NULL,
  PRIMARY KEY (code, member)
);

-- Reactions, for the few seconds they are shown; deleted after ten.
CREATE TABLE IF NOT EXISTS room_reactions (
  id    INTEGER PRIMARY KEY AUTOINCREMENT,
  code  TEXT NOT NULL,
  emoji TEXT NOT NULL,
  at    INTEGER NOT NULL
);

-- Recent create/join/act requests, for the limits; older than an hour are deleted.
CREATE TABLE IF NOT EXISTS room_hits (
  who  TEXT NOT NULL,
  kind TEXT NOT NULL,
  at   INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS room_hits_who ON room_hits (who, kind, at);

-- KitsuneT plugins. Who first sent a plugin, as a hash of its device ("admin" for the owner).
CREATE TABLE IF NOT EXISTS plugins (
  id    TEXT PRIMARY KEY,
  owner TEXT NOT NULL,
  at    INTEGER NOT NULL
);

-- Every version of every plugin: what its manifest says, the file, and whether it is reviewed.
CREATE TABLE IF NOT EXISTS plugin_versions (
  id       TEXT NOT NULL,
  version  TEXT NOT NULL,
  name     TEXT NOT NULL,
  author   TEXT NOT NULL,
  about    TEXT NOT NULL,
  tiktok   TEXT NOT NULL,
  size     INTEGER NOT NULL,
  sha256   TEXT NOT NULL,
  file     BLOB NOT NULL,
  verified INTEGER NOT NULL,
  at       INTEGER NOT NULL,
  PRIMARY KEY (id, version)
);

-- Plugins sent per device in the last day; older rows are deleted.
CREATE TABLE IF NOT EXISTS plugin_hits (
  who TEXT NOT NULL,
  at  INTEGER NOT NULL
);

-- Coins. Every earn and spend is a ledger row; the balance is their sum.
CREATE TABLE IF NOT EXISTS coin_ledger (
  id     INTEGER PRIMARY KEY AUTOINCREMENT,
  uid    TEXT NOT NULL,
  delta  INTEGER NOT NULL,
  reason TEXT NOT NULL DEFAULT '',
  note   TEXT NOT NULL DEFAULT '',
  at     INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS coin_ledger_uid ON coin_ledger (uid, id);
CREATE INDEX IF NOT EXISTS coin_ledger_tap ON coin_ledger (uid, reason, note);

-- What a person watched, liked and commented on, per day (Moscow days).
CREATE TABLE IF NOT EXISTS coin_day (
  uid      TEXT NOT NULL,
  day      TEXT NOT NULL,
  watched  INTEGER NOT NULL DEFAULT 0,
  seconds  INTEGER NOT NULL DEFAULT 0,
  likes    INTEGER NOT NULL DEFAULT 0,
  comments INTEGER NOT NULL DEFAULT 0,
  deep     INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (uid, day)
);

-- Videos already counted today, so a video counts once.
CREATE TABLE IF NOT EXISTS coin_seen (
  uid  TEXT NOT NULL,
  day  TEXT NOT NULL,
  aid  TEXT NOT NULL,
  kind TEXT NOT NULL,
  PRIMARY KEY (uid, day, aid, kind)
);
CREATE INDEX IF NOT EXISTS coin_seen_day ON coin_seen (day);

-- Quests already paid.
CREATE TABLE IF NOT EXISTS coin_claim (
  uid    TEXT NOT NULL,
  period TEXT NOT NULL,
  quest  TEXT NOT NULL,
  at     INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (uid, period, quest)
);

-- When a person last reported, for the time they cannot have watched more than.
CREATE TABLE IF NOT EXISTS coin_clock (
  uid  TEXT PRIMARY KEY,
  last INTEGER NOT NULL DEFAULT 0
);

-- The tapper, per day.
CREATE TABLE IF NOT EXISTS coin_tap (
  uid     TEXT NOT NULL,
  day     TEXT NOT NULL,
  taps    INTEGER NOT NULL DEFAULT 0,
  coins   INTEGER NOT NULL DEFAULT 0,
  strikes INTEGER NOT NULL DEFAULT 0,
  last    INTEGER NOT NULL DEFAULT 0,
  hold    INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (uid, day)
);

-- What the coin shop sells (badges of KitsuneT).
CREATE TABLE IF NOT EXISTS coin_offer (
  id    INTEGER PRIMARY KEY AUTOINCREMENT,
  type  TEXT NOT NULL,
  item  TEXT NOT NULL,
  price INTEGER NOT NULL DEFAULT 0,
  live  INTEGER NOT NULL DEFAULT 1,
  place INTEGER NOT NULL DEFAULT 0
);

-- Gifts: kinds, the numbered presents, their history, who gave them, and the pictures.
CREATE TABLE IF NOT EXISTS present_kind (
  id          TEXT PRIMARY KEY,
  title       TEXT NOT NULL DEFAULT '',
  title_ru    TEXT NOT NULL DEFAULT '',
  title_uk    TEXT NOT NULL DEFAULT '',
  colour      TEXT NOT NULL DEFAULT '',
  total       INTEGER NOT NULL DEFAULT 0,
  price       INTEGER NOT NULL DEFAULT 0,
  live        INTEGER NOT NULL DEFAULT 1,
  collectible INTEGER NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS present_art (
  kind TEXT PRIMARY KEY,
  png  BLOB NOT NULL,
  at   INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS present (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  kind        TEXT NOT NULL,
  num         INTEGER NOT NULL,
  owner       TEXT NOT NULL,
  got_at      INTEGER NOT NULL DEFAULT 0,
  origin      TEXT NOT NULL DEFAULT '',
  from_uid    TEXT NOT NULL DEFAULT '',
  caption     TEXT NOT NULL DEFAULT '',
  backdrop    TEXT NOT NULL DEFAULT '',
  pattern     TEXT NOT NULL DEFAULT '',
  pinned      INTEGER NOT NULL DEFAULT 0,
  worn        INTEGER NOT NULL DEFAULT 0,
  sale        INTEGER NOT NULL DEFAULT 0,
  sale_at     INTEGER NOT NULL DEFAULT 0,
  hidden      INTEGER NOT NULL DEFAULT 0,
  badge_place INTEGER NOT NULL DEFAULT 0,
  anon        INTEGER NOT NULL DEFAULT 0,
  UNIQUE (kind, num)
);
CREATE INDEX IF NOT EXISTS present_owner ON present (owner);
CREATE INDEX IF NOT EXISTS present_sale ON present (sale);
CREATE TABLE IF NOT EXISTS present_log (
  id       INTEGER PRIMARY KEY AUTOINCREMENT,
  present  INTEGER NOT NULL,
  event    TEXT NOT NULL,
  from_uid TEXT NOT NULL DEFAULT '',
  to_uid   TEXT NOT NULL DEFAULT '',
  price    INTEGER NOT NULL DEFAULT 0,
  at       INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS present_log_present ON present_log (present);
CREATE INDEX IF NOT EXISTS present_log_from ON present_log (from_uid, at);
CREATE TABLE IF NOT EXISTS present_face (
  uid    TEXT PRIMARY KEY,
  name   TEXT NOT NULL DEFAULT '',
  handle TEXT NOT NULL DEFAULT '',
  avatar TEXT NOT NULL DEFAULT '',
  at     INTEGER NOT NULL DEFAULT 0
);

-- Gift codes.
CREATE TABLE IF NOT EXISTS gift_code (
  code     TEXT PRIMARY KEY,
  coins    INTEGER NOT NULL DEFAULT 0,
  presents TEXT NOT NULL DEFAULT '',
  badges   TEXT NOT NULL DEFAULT '',
  uses_max INTEGER NOT NULL DEFAULT 1,
  uses     INTEGER NOT NULL DEFAULT 0,
  note     TEXT NOT NULL DEFAULT '',
  made     INTEGER NOT NULL DEFAULT 0,
  off      INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS gift_used (
  code TEXT NOT NULL,
  uid  TEXT NOT NULL,
  at   INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (code, uid)
);
CREATE TABLE IF NOT EXISTS gift_try (
  uid TEXT NOT NULL,
  at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS gift_try_uid ON gift_try (uid, at);

CREATE TABLE IF NOT EXISTS gradients (
  uid     TEXT PRIMARY KEY,
  colours TEXT NOT NULL,
  mode    INTEGER NOT NULL,
  at      INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS sb_marks (
  aid   TEXT NOT NULL,
  uid   TEXT NOT NULL,
  start INTEGER NOT NULL,
  stop  INTEGER NOT NULL,
  wrong INTEGER NOT NULL DEFAULT 0,
  print TEXT NOT NULL DEFAULT '',
  at    INTEGER NOT NULL,
  PRIMARY KEY (aid, uid, start)
);
CREATE INDEX IF NOT EXISTS sb_marks_uid ON sb_marks (uid, at);
CREATE TABLE IF NOT EXISTS sb_parts (
  id    INTEGER PRIMARY KEY AUTOINCREMENT,
  aid   TEXT NOT NULL,
  start INTEGER NOT NULL,
  stop  INTEGER NOT NULL,
  print TEXT NOT NULL DEFAULT '',
  at    INTEGER NOT NULL,
  off   INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS sb_parts_aid ON sb_parts (aid);
CREATE INDEX IF NOT EXISTS sb_parts_at ON sb_parts (at);
