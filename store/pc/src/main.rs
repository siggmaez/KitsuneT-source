#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
//! KitsuStore for PC: the window, and everything that touches the machine (files, links, the network).
//! The page (ui/) reaches nothing but the commands below.

mod logic;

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

/// Downloads a file into the Downloads folder, checks it against its hash and tells the page how far it is.
#[tauri::command]
async fn download(app: tauri::AppHandle, store: State<'_, Store>, url: String, name: String, sha256: String, size: u64) -> Result<Value, ()> {
    if !is_https(&url) {
        return Ok(json!({"error": "https only"}));
    }
    let file = downloads().join(safe_name(&name));
    let part = file.with_extension("part");
    let r = match store.http.get(&url).timeout(Duration::from_secs(3600)).send().await {
        Ok(r) if r.status().is_success() => r,
        Ok(r) => return Ok(json!({"error": format!("host {}", r.status().as_u16())})),
        Err(_) => return Ok(json!({"error": "offline"})),
    };
    let total = r.content_length().filter(|n| *n > 0).unwrap_or(size);
    let Ok(mut out) = tokio::fs::File::create(&part).await else { return Ok(json!({"error": "no room to save"})) };
    let mut hash = Sha256::new();
    let mut done = 0u64;
    let mut stream = r.bytes_stream();
    while let Some(chunk) = stream.next().await {
        let Ok(chunk) = chunk else {
            let _ = tokio::fs::remove_file(&part).await;
            return Ok(json!({"error": "offline"}));
        };
        hash.update(&chunk);
        if out.write_all(&chunk).await.is_err() {
            let _ = tokio::fs::remove_file(&part).await;
            return Ok(json!({"error": "no room to save"}));
        }
        done += chunk.len() as u64;
        let _ = app.emit("progress", json!({"url": url, "done": done, "total": total}));
    }
    let _ = out.flush().await;
    drop(out);
    if !sha256.is_empty() && hex::encode(hash.finalize()) != sha256.to_lowercase() {
        let _ = tokio::fs::remove_file(&part).await;
        return Ok(json!({"error": "the file did not arrive whole"}));
    }
    let _ = tokio::fs::remove_file(&file).await;
    if tokio::fs::rename(&part, &file).await.is_err() {
        return Ok(json!({"error": "no room to save"}));
    }
    Ok(json!({"path": file.to_string_lossy()}))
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
            settings_get, settings_set, server, plugin_send, releases, download, open_path, show_path, open_link,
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
