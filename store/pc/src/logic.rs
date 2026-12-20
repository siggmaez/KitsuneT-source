//! The parts of KitsuStore for PC that need no window: tag formats, versions, which file of a release
//! a Windows person wants, and where a repository's releases are listed.

use regex::Regex;
use serde_json::{json, Value};
use std::cmp::Ordering;

pub const SERVER: &str = "https://kitsunet-badges.sonic-nurali.workers.dev";

/// "vX.X.X" -> a regex whose first group is the version; the letters around the X's are the tag's own.
pub fn tag_regex(format: &str) -> Regex {
    let text: Vec<char> = if format.is_empty() { "vX.X.X".chars().collect() } else { format.chars().collect() };
    let mut out = String::from("^");
    let mut i = 0;
    while i < text.len() {
        if text[i] == 'X' {
            let mut j = i + 1;
            while j + 1 < text.len() && text[j] == '.' && text[j + 1] == 'X' {
                j += 2;
            }
            out.push_str(r"(\d+(?:\.\d+)*)");
            i = j;
        } else {
            out.push_str(&regex::escape(&text[i].to_string()));
            i += 1;
        }
    }
    out.push('$');
    Regex::new(&out).expect("an escaped pattern is always valid")
}

/// 1.10.0 is newer than 1.9.2: numbers compared one by one.
pub fn compare(a: &str, b: &str) -> Ordering {
    let parts = |s: &str| -> Vec<u64> { s.split(|c| c == '.' || c == '-').map(|p| p.parse().unwrap_or(0)).collect() };
    let (x, y) = (parts(a), parts(b));
    for i in 0..x.len().max(y.len()) {
        let d = x.get(i).copied().unwrap_or(0).cmp(&y.get(i).copied().unwrap_or(0));
        if d != Ordering::Equal {
            return d;
        }
    }
    Ordering::Equal
}

/// The file of a release a Windows person wants: an installer first, then an archive. Files for other
/// systems and patches for the phone are never offered. Returns the index.
pub fn pick_file(names: &[String]) -> Option<usize> {
    let other = Regex::new(r"\.(apk|kpatch|mpatch|json|sha256|sig|asc|txt|dmg|pkg|deb|rpm|appimage)$").unwrap();
    let alien = Regex::new(r"(mac|darwin|linux|android|arm64-v8a)").unwrap();
    let win = Regex::new(r"(win|x64|x86_64|amd64)").unwrap();
    let mut best: Option<(i32, usize)> = None;
    for (i, name) in names.iter().enumerate() {
        let n = name.to_lowercase();
        if other.is_match(&n) || alien.is_match(&n) {
            continue;
        }
        let mut rank = if n.ends_with(".exe") {
            if n.contains("setup") || n.contains("install") { 100 } else { 90 }
        } else if n.ends_with(".msi") {
            80
        } else if n.ends_with(".zip") || n.ends_with(".7z") {
            50
        } else {
            continue;
        };
        if win.is_match(&n) {
            rank += 5;
        }
        if best.map_or(true, |(top, _)| rank > top) {
            best = Some((rank, i));
        }
    }
    best.map(|(_, i)| i)
}

/// A patch for the PC: a name like "app.tgpcpatch". The phone's kind ("app.tgapatch") is not offered here.
pub fn is_pc_patch(name: &str) -> bool {
    let n = name.to_lowercase();
    n.ends_with("pcpatch") && n.contains('.')
}

/// The repository's releases that fit the tag format, newest first, each with the file to download.
pub fn releases_of(list: &Value, format: &str) -> Vec<Value> {
    let tag = tag_regex(format);
    let mut out: Vec<(String, Value)> = Vec::new();
    for r in list.as_array().into_iter().flatten() {
        if r["draft"].as_bool().unwrap_or(false) {
            continue;
        }
        let Some(m) = tag.captures(r["tag_name"].as_str().unwrap_or("")) else { continue };
        let version = m[1].to_string();
        let assets: Vec<&Value> = r["assets"].as_array().map(|a| a.iter().collect()).unwrap_or_default();
        let names: Vec<String> = assets.iter().map(|a| a["name"].as_str().unwrap_or("").to_string()).collect();
        // patches made for the PC store: any name ending in "pcpatch" (.tgpcpatch, .kpcpatch ...)
        let patches: Vec<Value> = assets.iter().filter(|a| is_pc_patch(a["name"].as_str().unwrap_or(""))).map(|a| json!({
            "name": a["name"], "url": a["browser_download_url"], "size": a["size"].as_u64().unwrap_or(0),
            "sha256": a["digest"].as_str().unwrap_or("").trim_start_matches("sha256:"),
        })).collect();
        let file = pick_file(&names).map(|i| assets[i]);
        if file.is_none() && patches.is_empty() {
            continue;
        }
        let f = file.cloned().unwrap_or(Value::Null);
        out.push((version.clone(), json!({
            "version": version,
            "beta": r["prerelease"].as_bool().unwrap_or(false),
            "notes": r["body"].as_str().unwrap_or("").trim(),
            "name": f["name"], "url": f["browser_download_url"], "size": f["size"].as_u64().unwrap_or(0),
            "sha256": f["digest"].as_str().unwrap_or("").trim_start_matches("sha256:"),
            "patches": patches,
        })));
    }
    out.sort_by(|a, b| compare(&b.0, &a.0));
    out.into_iter().map(|(_, v)| v).collect()
}

/// https://host/owner/name -> where its releases are listed (GitHub's API, or Gitea's).
pub fn releases_url(repo: &str) -> Option<String> {
    let re = Regex::new(r"^https://([^/]+)/([^/]+)/([^/]+?)(?:\.git)?/?$").unwrap();
    let m = re.captures(repo)?;
    Some(if &m[1] == "github.com" {
        format!("https://api.github.com/repos/{}/{}/releases?per_page=30", &m[2], &m[3])
    } else {
        format!("https://{}/api/v1/repos/{}/{}/releases?limit=30", &m[1], &m[2], &m[3])
    })
}

/// The file name a download is saved under: nothing a path could use.
pub fn safe_name(name: &str) -> String {
    let cleaned: String = name
        .chars()
        .map(|c| if "\\/:*?\"<>|".contains(c) || (c as u32) < 32 { '_' } else { c })
        .collect();
    let cleaned = cleaned.trim_start_matches('.').trim().to_string();
    let cleaned: String = cleaned.chars().take(120).collect();
    if cleaned.is_empty() { "download".into() } else { cleaned }
}

pub fn is_https(url: &str) -> bool {
    url.starts_with("https://") && url.len() > 12
}

#[cfg(test)]
mod tests {
    use super::*;

    fn names(n: &[&str]) -> Vec<String> {
        n.iter().map(|s| s.to_string()).collect()
    }

    #[test]
    fn tag_formats() {
        assert_eq!(&tag_regex("vX.X.X").captures("v1.2.3").unwrap()[1], "1.2.3");
        assert!(tag_regex("vX.X.X").captures("1.2.3").is_none());
        assert_eq!(&tag_regex("app-X.X").captures("app-10.4").unwrap()[1], "10.4");
        assert_eq!(&tag_regex("X").captures("7").unwrap()[1], "7");
        assert!(tag_regex("v.X").captures("vx7").is_none());
    }

    #[test]
    fn versions_compare_as_numbers() {
        assert_eq!(compare("1.10.0", "1.9.2"), Ordering::Greater);
        assert_eq!(compare("1.0", "1.0.0"), Ordering::Equal);
        assert_eq!(compare("0.8", "0.10"), Ordering::Less);
    }

    #[test]
    fn the_file_for_windows() {
        assert_eq!(pick_file(&names(&["a.apk", "a.kpatch", "a.json"])), None);
        assert_eq!(pick_file(&names(&["a.zip", "a-setup.exe", "a.msi"])), Some(1));
        assert_eq!(pick_file(&names(&["a-linux.zip", "a-win-x64.zip"])), Some(1));
        assert_eq!(pick_file(&names(&["a-mac.zip", "a.AppImage"])), None);
    }

    #[test]
    fn releases_follow_the_tag_format_newest_first() {
        let rel = |tag: &str, extra: Value| {
            let mut r = json!({"tag_name": tag, "body": "x",
                "assets": [{"name": "t.exe", "browser_download_url": "https://h/t.exe", "size": 5, "digest": "sha256:ab"}]});
            for (k, v) in extra.as_object().unwrap() {
                r[k] = v.clone();
            }
            r
        };
        let list = json!([rel("v1.9.0", json!({})), rel("v1.10.0", json!({})), rel("nightly", json!({})),
            rel("v2.0.0", json!({"draft": true})), rel("v1.11.0", json!({"prerelease": true}))]);
        let got = releases_of(&list, "vX.X.X");
        let versions: Vec<&str> = got.iter().map(|r| r["version"].as_str().unwrap()).collect();
        assert_eq!(versions, ["1.11.0", "1.10.0", "1.9.0"]);
        assert_eq!(got[0]["beta"], true);
        assert_eq!(got[0]["sha256"], "ab");
    }

    #[test]
    fn pc_patches_are_told_from_the_phones() {
        assert!(is_pc_patch("Telegram.tgpcpatch") && is_pc_patch("x.KPCPATCH"));
        assert!(!is_pc_patch("Telegram.tgapatch") && !is_pc_patch("a.kpatch") && !is_pc_patch("pcpatch"));
        let list = json!([{"tag_name": "v1.0.0", "assets": [
            {"name": "t.tgapatch", "browser_download_url": "https://h/a", "size": 1},
            {"name": "t.tgpcpatch", "browser_download_url": "https://h/p", "size": 2, "digest": "sha256:cd"}]}]);
        let got = releases_of(&list, "vX.X.X");
        assert_eq!(got.len(), 1);
        assert!(got[0]["url"].is_null());
        assert_eq!(got[0]["patches"].as_array().unwrap().len(), 1);
        assert_eq!(got[0]["patches"][0]["sha256"], "cd");
    }

    #[test]
    fn repository_links() {
        assert_eq!(releases_url("https://github.com/a/b").unwrap(), "https://api.github.com/repos/a/b/releases?per_page=30");
        assert_eq!(releases_url("https://git.example.org/a/b.git").unwrap(), "https://git.example.org/api/v1/repos/a/b/releases?limit=30");
        assert!(releases_url("http://github.com/a/b").is_none());
    }

    #[test]
    fn file_names_cannot_leave_the_folder() {
        let n = safe_name("..\\..\\evil.exe");
        assert!(!n.starts_with('.') && !n.contains('\\') && !n.contains('/'));
        assert!(!safe_name("a/b\\c").contains('/'));
        assert_eq!(safe_name(""), "download");
    }
}
