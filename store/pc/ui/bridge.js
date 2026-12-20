"use strict";
// The page's only way out: the commands of the Rust side (src/main.rs).
(() => {
  const { invoke } = window.__TAURI__.core;
  const { listen } = window.__TAURI__.event;
  window.kitsu = {
    settings: () => invoke("settings_get"),
    setSettings: (patch) => invoke("settings_set", { patch }),
    server: (method, route, json) => invoke("server", { method, route, json: json ?? null }),
    sendPlugin: (bytes) => invoke("plugin_send", { bytes }),
    releases: (repo, format) => invoke("releases", { repo, format }),
    download: (url, name, sha256, size) => invoke("download", { url, name, sha256: sha256 || "", size: size || 0 }),
    updateWithPatch: (url, sha256, size, name, original) => invoke("update_with_patch", { url, sha256: sha256 || "", size: size || 0, name, original: original ?? null }),
    pickOriginal: () => invoke("pick_original"),
    openPath: (file) => invoke("open_path", { file }),
    showPath: (file) => invoke("show_path", { file }),
    link: (url) => invoke("open_link", { url }),
    pickImage: () => invoke("pick_image"),
    pickPlugin: () => invoke("pick_plugin"),
    tgStart: () => invoke("tg_start"),
    tgPoll: (poll) => invoke("tg_poll", { poll }),
    tgOut: () => invoke("tg_out"),
    who: () => invoke("who"),
    onProgress: (fn) => listen("progress", (e) => fn(e.payload)),
  };
})();
