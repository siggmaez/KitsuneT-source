// Finding a proof code in a TikTok profile, forgivingly.
//
// The code is handed out as "kitsunet-3fa9c1". People write it as they like: in capitals, with a
// space instead of the hyphen, without "kitsunet", next to other words, in the bio or in the
// name. All of that counts. What must be there is the code's own six characters, as a word.

/** Lower case, only letters and digits. */
export const squash = (text) => String(text || "").toLowerCase().replace(/[^a-z0-9]/g, "");

/** The six characters that make a code, from "kitsunet-3fa9c1". */
export const codeCore = (code) => squash(code).replace(/^kitsunet/, "");

/** Whether a text carries the code: the whole of it squashed, or its core standing as a word. */
export function carries(text, code) {
  const core = codeCore(code);
  if (core.length < 6) return false;
  const t = String(text || "").toLowerCase();
  if (squash(t).includes("kitsunet" + core)) return true;
  // the core alone, not glued inside a longer run of letters and digits
  return new RegExp("(^|[^a-z0-9])" + core + "($|[^a-z0-9])").test(t);
}

/**
 * The account in a profile's embed page: its id, its bio and its name, from the page's userInfo
 * object, not from the first id the page happens to carry (videos have ids too).
 */
export function readProfile(page) {
  const at = page.indexOf('"userInfo":{');
  if (at < 0) return null;
  const part = page.slice(at, at + 20000);
  const id = part.match(/"id":"(\d{5,25})"/);
  if (!id) return null;
  const field = (name) => {
    const m = part.match(new RegExp('"' + name + '":"((?:[^"\\\\]|\\\\.)*)"'));
    if (!m) return "";
    try {
      return JSON.parse(`"${m[1]}"`);
    } catch {
      return m[1];
    }
  };
  return { uid: id[1], signature: field("signature"), nickname: field("nickname") };
}
