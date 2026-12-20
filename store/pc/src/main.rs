#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
//! KitsuStore for PC: the window, and everything that touches the machine (files, links, the network).
//! The page (ui/) reaches nothing but the commands below.

mod logic;
mod patch;

use base64::Engine as _;
use futures_util::StreamExt;
use logic::{is_https, safe_name, SERVER};
use serde_json::{json, Map, Value};
use sha2::{Digest, Sha256};
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use std::time::{Duration, Instant};
use tauri::{Emitter, Manager, State};
use tokio::io::AsyncWriteExt;

const AGENT: &str = "KitsuStore-PC";

struct Store {
    file: PathBuf,
    settings: Mutex<Map<String, Value>>,
    cache: Mutex<HashMap<String, (Instant, Value)>>,
    http: reqwest::Client,
}

impl Store {
    fn load() -> Store {
        let folder = dirs::config_dir().unwrap_or_else(|| PathBuf::from(".")).join("KitsuStore");
        let _ = std::fs::create_dir_all(&folder);
        let file = folder.join("settings.json");
        let settings = std::fs::read_to_string(&file)
            .ok()
            .and_then(|t| serde_json::from_str::<Value>(&t).ok())
            .and_then(|v| v.as_object().cloned())
            .unwrap_or_default();
        let http = reqwest::Client::builder().user_agent(AGENT).timeout(Duration::from_secs(30)).build().unwrap();
        Store { file, settings: Mutex::new(settings), cache: Mutex::new(HashMap::new()), http }
    }

    fn save(&self, s: &Map<String, Value>) {
        let _ = std::fs::write(&self.file, Value::Object(s.clone()).to_string());
    }

    fn text(&self, key: &str) -> String {
        self.settings.lock().unwrap().get(key).and_then(|v| v.as_str()).unwrap_or("").to_string()
    }

    /// One request to the store's server; failing to reach it is an "offline" error, not a crash.
    async fn server(&self, method: &str, route: &str, json_body: Option<Value>, bytes: Option<Vec<u8>>) -> Value {
        let url = format!("{SERVER}{route}");
        let mut req = if method == "GET" { self.http.get(url) } else { self.http.post(url) };
        if let Some(b) = bytes {
            req = req.header("x-kitsu-token", self.text("token")).body(b);
        } else if let Some(mut j) = json_body {
            if let Some(o) = j.as_object_mut() {
                o.insert("token".into(), Value::String(self.text("token")));
            }
            req = req.json(&j);
        }
        match req.send().await {
            Ok(r) => {
                let status = r.status();
                let text = r.text().await.unwrap_or_default();
                let mut answer: Value = serde_json::from_str(&text).unwrap_or_else(|_| json!({}));
                if !status.is_success() && answer.get("error").is_none() {
                    answer["error"] = json!(format!("server {}", status.as_u16()));
                }
                answer
            }
            Err(_) => json!({"error": "offline"}),
        }
    }
}

fn downloads() -> PathBuf {
    dirs::download_dir().unwrap_or_else(|| PathBuf::from("."))
}

// ---------------------------------------------------------------- commands

#[tauri::command]
fn settings_get(store: State<Store>) -> Value {
    let s = store.settings.lock().unwrap();
    let mut out = Map::new();
    for k in ["language", "unverified", "theme"] {
        if let Some(v) = s.get(k) {
            out.insert(k.into(), v.clone());
        }
    }
    Value::Object(out)
}

#[tauri::command]
fn settings_set(store: State<Store>, patch: Map<String, Value>) {
    let mut s = store.settings.lock().unwrap();
    for k in ["language", "unverified", "theme"] {
        if let Some(v) = patch.get(k) {
            s.insert(k.into(), v.clone());
        }
    }
    store.save(&s);
}

#[tauri::command]
async fn server(store: State<'_, Store>, method: String, route: String, json: Option<Value>) -> Result<Value, ()> {
    if !route.starts_with('/') {
        return Ok(json!({"error": "route"}));
    }
    Ok(store.server(if method == "GET" { "GET" } else { "POST" }, &route, json, None).await)
}

#[tauri::command]
async fn plugin_send(store: State<'_, Store>, bytes: Vec<u8>) -> Result<Value, ()> {
    Ok(store.server("POST", "/store/plugin", None, Some(bytes)).await)
}

#[tauri::command]
async fn releases(store: State<'_, Store>, repo: String, format: String) -> Result<Value, ()> {
    let Some(url) = logic::releases_url(&repo) else { return Ok(json!({"error": "repository"})) };
    let cached = store.cache.lock().unwrap().get(&url).cloned();
    if let Some((at, list)) = &cached {
        if at.elapsed() < Duration::from_secs(600) {
            return Ok(json!({"releases": logic::releases_of(list, &format)}));
        }
    }
    let got = store.http.get(&url).header("accept", "application/vnd.github+json").send().await;
    let list = match got {
        Ok(r) if r.status().is_success() => r.json::<Value>().await.ok(),
        Ok(r) => return Ok(stale(&cached, &format, format!("host {}", r.status().as_u16()))),
        Err(_) => return Ok(stale(&cached, &format, "offline".into())),
    };
    let Some(list) = list else { return Ok(json!({"error": "answer"})) };
    store.cache.lock().unwrap().insert(url, (Instant::now(), list.clone()));
    Ok(json!({"releases": logic::releases_of(&list, &format)}))
}

fn stale(cached: &Option<(Instant, Value)>, format: &str, error: String) -> Value {
    match cached {
        Some((_, list)) => json!({"releases": logic::releases_of(list, format)}),
        None => json!({"error": error}),
    }
}

/// Fetches [url] into [dest], checking it against its hash and telling the page how far it is.
async fn fetch(app: &tauri::AppHandle, http: &reqwest::Client, url: &str, dest: &Path, sha256: &str, size: u64, phase: &str) -> Result<(), String> {
    if !is_https(url) {
        return Err("https only".into());
    }
    let part = dest.with_extension("part");
    let r = match http.get(url).timeout(Duration::from_secs(3600)).send().await {
        Ok(r) if r.status().is_success() => r,
        Ok(r) => return Err(format!("host {}", r.status().as_u16())),
        Err(_) => return Err("offline".into()),
    };
    let total = r.content_length().filter(|n| *n > 0).unwrap_or(size);
    let mut out = tokio::fs::File::create(&part).await.map_err(|_| "no room to save".to_string())?;
    let mut hash = Sha256::new();
    let mut done = 0u64;
    let mut stream = r.bytes_stream();
    while let Some(chunk) = stream.next().await {
        let chunk = match chunk {
            Ok(c) => c,
            Err(_) => {
                let _ = tokio::fs::remove_file(&part).await;
                return Err("offline".into());
            }
        };
        hash.update(&chunk);
        if out.write_all(&chunk).await.is_err() {
            let _ = tokio::fs::remove_file(&part).await;
            return Err("no room to save".into());
        }
        done += chunk.len() as u64;
        let _ = app.emit("progress", json!({"url": url, "done": done, "total": total, "phase": phase}));
    }
    let _ = out.flush().await;
    drop(out);
    if !sha256.is_empty() && hex::encode(hash.finalize()) != sha256.to_lowercase() {
        let _ = tokio::fs::remove_file(&part).await;
        return Err("the file did not arrive whole".into());
    }
    let _ = tokio::fs::remove_file(dest).await;
    tokio::fs::rename(&part, dest).await.map_err(|_| "no room to save".to_string())
}

/// Downloads a file into the Downloads folder.
#[tauri::command]
async fn download(app: tauri::AppHandle, store: State<'_, Store>, url: String, name: String, sha256: String, size: u64) -> Result<Value, ()> {
    let file = downloads().join(safe_name(&name));
    Ok(match fetch(&app, &store.http, &url, &file, &sha256, size, "download").await {
        Ok(()) => json!({"path": file.to_string_lossy()}),
        Err(e) => json!({"error": e}),
    })
}

fn originals() -> PathBuf {
    dirs::config_dir().unwrap_or_else(|| PathBuf::from(".")).join("KitsuStore").join("originals")
}

/// The original a patch is made from, if it is already on this computer: the one remembered for it, then
/// files of the right size in Downloads and in the store's own folder, checked by hash.
fn find_original(store: &Store, about: &patch::About) -> Option<PathBuf> {
    let key = format!("orig:{}", about.base_sha256);
    let mut tried: Vec<PathBuf> = Vec::new();
    if let Some(p) = store.settings.lock().unwrap().get(&key).and_then(|v| v.as_str()) {
        tried.push(PathBuf::from(p));
    }
    for folder in [downloads(), originals()] {
        if let Ok(list) = std::fs::read_dir(folder) {
            tried.extend(list.flatten().map(|e| e.path()));
        }
    }
    tried.into_iter().find(|p| {
        p.is_file()
            && std::fs::metadata(p).map(|m| m.len()).ok() == Some(about.base_size)
            && patch::sha256_file(p).ok().map(|h| h == about.base_sha256.to_lowercase()).unwrap_or(false)
    })
}

/// Makes the new version from a patch and the original: the patch is fetched, the original is looked for on
/// this computer, and if it is not there the page is told to ask for it ({"need": {...}}) and calls again with [original].
#[tauri::command]
async fn update_with_patch(app: tauri::AppHandle, store: State<'_, Store>, url: String, sha256: String, size: u64, name: String, original: Option<String>) -> Result<Value, ()> {
    let folder = dirs::cache_dir().unwrap_or_else(std::env::temp_dir).join("KitsuStore").join("patches");
    let _ = std::fs::create_dir_all(&folder);
    let file = folder.join(safe_name(&format!("{}.pcpatch", if sha256.is_empty() { name.clone() } else { sha256.clone() })));
    if !file.exists() || (!sha256.is_empty() && patch::sha256_file(&file).ok().as_deref() != Some(&sha256.to_lowercase())) {
        if let Err(e) = fetch(&app, &store.http, &url, &file, &sha256, size, "download").await {
            return Ok(json!({"error": e}));
        }
    }
    let about = match patch::about(&file) {
        Ok(a) => a,
        Err(e) => return Ok(json!({"error": e})),
    };
    let base = match original.as_deref().map(PathBuf::from).or_else(|| find_original(&store, &about)) {
        Some(p) => p,
        None => return Ok(json!({"need": {"size": about.base_size, "sha256": about.base_sha256}})),
    };
    let ext = base.extension().map(|e| format!(".{}", e.to_string_lossy())).unwrap_or_default();
    let stem = safe_name(&name);
    let out = downloads().join(if stem.to_lowercase().ends_with(&ext.to_lowercase()) { stem } else { format!("{stem}{ext}") });
    let (patch_file, base_file, out_file) = (file.clone(), base.clone(), out.clone());
    let sender = app.clone();
    let tag = url.clone();
    let made = tokio::task::spawn_blocking(move || {
        patch::apply(&base_file, &patch_file, &out_file, &|done, total| {
            let _ = sender.emit("progress", json!({"url": tag, "done": done, "total": total, "phase": "make"}));
        })
    })
    .await;
    match made {
        Ok(Ok(())) => {
            let mut s = store.settings.lock().unwrap();
            s.insert(format!("orig:{}", about.base_sha256), json!(base.to_string_lossy()));
            store.save(&s);
            Ok(json!({"path": out.to_string_lossy()}))
        }
        Ok(Err(e)) => Ok(json!({"error": e, "original": original.is_some()})),
        Err(_) => Ok(json!({"error": "the patch did not run"})),
    }
}

#[tauri::command]
async fn pick_original() -> Option<String> {
    tokio::task::spawn_blocking(|| rfd::FileDialog::new().pick_file().map(|p| p.to_string_lossy().to_string())).await.ok().flatten()
}

/// Only what this store downloaded: the Downloads folder itself, no walking out of it.
fn ours(file: &str) -> Option<PathBuf> {
    let p = Path::new(file).canonicalize().ok()?;
    let d = downloads().canonicalize().ok()?;
    (p.parent()? == d).then_some(p)
}

#[tauri::command]
fn open_path(file: String) -> String {
    match ours(&file) {
        Some(p) => open::that(p).map(|_| String::new()).unwrap_or_else(|e| e.to_string()),
        None => "not here".into(),
    }
}

#[tauri::command]
fn show_path(file: String) {
    if let Some(p) = ours(&file) {
        #[cfg(windows)]
        {
            let _ = std::process::Command::new("explorer").arg(format!("/select,{}", p.display())).spawn();
        }
        #[cfg(not(windows))]
        {
            let _ = open::that(p.parent().unwrap_or(&p));
        }
    }
}

#[tauri::command]
fn open_link(url: String) {
    if is_https(&url) {
        let _ = open::that(url);
    }
}

#[tauri::command]
async fn pick_image() -> Option<String> {
    tokio::task::spawn_blocking(|| {
        let path = rfd::FileDialog::new().add_filter("Image", &["png", "jpg", "jpeg", "webp"]).pick_file()?;
        let bytes = std::fs::read(&path).ok().filter(|b| b.len() <= 12 * 1024 * 1024)?;
        let ext = path.extension()?.to_string_lossy().to_lowercase().replace("jpg", "jpeg");
        Some(format!("data:image/{ext};base64,{}", base64::engine::general_purpose::STANDARD.encode(bytes)))
    })
    .await
    .ok()
    .flatten()
}

#[tauri::command]
async fn pick_plugin() -> Option<Value> {
    tokio::task::spawn_blocking(|| {
        let path = rfd::FileDialog::new().add_filter("KitsuneT plugin", &["mtp"]).pick_file()?;
        let bytes = std::fs::read(&path).ok()?;
        if bytes.len() > 1024 * 1024 {
            return Some(json!({"error": "1 MB max"}));
        }
        Some(json!({"name": path.file_name()?.to_string_lossy(), "bytes": bytes}))
    })
    .await
    .ok()
    .flatten()
}

// Signing in through the Telegram bot: its link opens in the browser, the page waits for the token.

#[tauri::command]
async fn tg_start(store: State<'_, Store>) -> Result<Value, ()> {
    let start = store.server("POST", "/tg/start", Some(json!({})), None).await;
    let Some(link) = start["link"].as_str() else {
        return Ok(json!({"error": start["error"].as_str().unwrap_or("no link")}));
    };
    if is_https(link) {
        let _ = open::that(link);
    }
    Ok(json!({"poll": start["poll"], "link": link}))
}

#[tauri::command]
async fn tg_poll(store: State<'_, Store>, poll: String) -> Result<Value, ()> {
    let got = store.server("POST", "/tg/poll", Some(json!({"poll": poll})), None).await;
    if let Some(token) = got["token"].as_str() {
        let mut s = store.settings.lock().unwrap();
        s.insert("token".into(), json!(token));
        s.insert("name".into(), json!(got["name"].as_str().unwrap_or("")));
        s.insert("username".into(), json!(got["username"].as_str().unwrap_or("")));
        store.save(&s);
        return Ok(json!({"name": got["name"].as_str().unwrap_or(""), "username": got["username"].as_str().unwrap_or("")}));
    }
    match got["error"].as_str() {
        Some(e) if e != "offline" => Ok(json!({"error": e})),
        _ => Ok(json!({})),
    }
}

#[tauri::command]
async fn tg_out(store: State<'_, Store>) -> Result<(), ()> {
    let token = {
        let mut s = store.settings.lock().unwrap();
        let t = s.remove("token");
        s.remove("name");
        s.remove("username");
        store.save(&s);
        t
    };
    if let Some(t) = token.and_then(|t| t.as_str().map(String::from)) {
        store.server("POST", "/tg/logout", Some(json!({"token": t})), None).await;
    }
    Ok(())
}

#[tauri::command]
fn who(store: State<Store>) -> Value {
    if store.text("token").is_empty() {
        Value::Null
    } else {
        json!({"name": store.text("name"), "username": store.text("username")})
    }
}

fn main() {
    tauri::Builder::default()
        .manage(Store::load())
        .invoke_handler(tauri::generate_handler![
            settings_get, settings_set, server, plugin_send, releases, download, update_with_patch, pick_original, open_path, show_path, open_link,
            pick_image, pick_plugin, tg_start, tg_poll, tg_out, who
        ])
        .setup(|app| {
            if let Some(w) = app.get_webview_window("main") {
                let _ = w.set_title("KitsuStore");
            }
            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("KitsuStore could not start");
}
