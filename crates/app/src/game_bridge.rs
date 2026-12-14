//! The running game's line back to the launcher, for MangoConfig's in-game account switcher.
//!
//! One listener on 127.0.0.1 (a random port, never another interface), started with the first game. Every launched game gets its
//! own random 256-bit secret through its environment (`MANGOCLIENT_BRIDGE`, `MANGOCLIENT_BRIDGE_SECRET`); it is forgotten when the
//! game exits. A request is one JSON line, the answer one JSON line:
//!
//! - `{"secret", "op": "accounts"}`: the signed-in accounts (uuid, name, kind, whether it is the launcher's selected one), no tokens.
//! - `{"secret", "op": "session", "uuid"}`: a fresh session for that account, as a launch gets it: name, uuid and the short-lived
//!   Minecraft access token (refreshed by the launcher when needed). The Microsoft refresh token never leaves the launcher.
//!
//! The game already holds a Minecraft access token from its launch; this hands it another of the same kind, to the process that was
//! started with the secret. Nothing is logged with a token in it.

use std::collections::HashMap;
use std::sync::{Arc, Mutex, OnceLock, Weak};
use std::time::Duration;

use serde_json::{json, Value};
use tokio::io::{AsyncBufReadExt, AsyncWriteExt, BufReader};
use tokio::net::{TcpListener, TcpStream};
use zeroize::Zeroize;

use crate::service::{AppService, Inner};

struct Bridge {
    port: u16,
    /// secret (hex) -> profile id of the game it was given to
    secrets: Mutex<HashMap<String, String>>,
}

static BRIDGE: OnceLock<Arc<Bridge>> = OnceLock::new();

/// What the launcher window shows right now (kind, wallpaper id, profile id), reported by its UI on every change.
/// (kind, wallpaper id, profile id)
type Shown = (String, Option<String>, Option<String>);
static LAUNCHER_BG: Mutex<Option<Shown>> = Mutex::new(None);

pub(crate) fn set_launcher_background(
    kind: String,
    id: Option<String>,
    profile_id: Option<String>,
) {
    if let Ok(mut b) = LAUNCHER_BG.lock() {
        *b = Some((kind, id, profile_id));
    }
}
static STARTING: tokio::sync::Mutex<()> = tokio::sync::Mutex::const_new(());

/// The environment for a game about to start (starting the listener on first use); empty when it cannot listen.
pub(crate) async fn env_for(inner: &Arc<Inner>, profile_id: &str) -> Vec<(String, String)> {
    let Some(bridge) = bridge(inner).await else {
        return Vec::new();
    };
    let mut bytes = [0u8; 32];
    if getrandom::getrandom(&mut bytes).is_err() {
        return Vec::new();
    }
    let secret = hex::encode(bytes);
    bytes.zeroize();
    if let Ok(mut map) = bridge.secrets.lock() {
        map.retain(|_, p| p != profile_id);
        map.insert(secret.clone(), profile_id.to_string());
    }
    vec![
        (
            "MANGOCLIENT_BRIDGE".into(),
            format!("127.0.0.1:{}", bridge.port),
        ),
        ("MANGOCLIENT_BRIDGE_SECRET".into(), secret),
    ]
}

/// The game of `profile_id` has exited: its secret stops working.
pub(crate) fn forget(profile_id: &str) {
    if let Some(bridge) = BRIDGE.get() {
        if let Ok(mut map) = bridge.secrets.lock() {
            map.retain(|_, p| p != profile_id);
        }
    }
}

async fn bridge(inner: &Arc<Inner>) -> Option<Arc<Bridge>> {
    if let Some(b) = BRIDGE.get() {
        return Some(b.clone());
    }
    let _guard = STARTING.lock().await;
    if let Some(b) = BRIDGE.get() {
        return Some(b.clone());
    }
    let listener = match TcpListener::bind(("127.0.0.1", 0)).await {
        Ok(l) => l,
        Err(e) => {
            tracing::warn!("game bridge: cannot listen: {e}");
            return None;
        }
    };
    let port = listener.local_addr().ok()?.port();
    let bridge = Arc::new(Bridge {
        port,
        secrets: Mutex::new(HashMap::new()),
    });
    let _ = BRIDGE.set(bridge.clone());
    let weak = Arc::downgrade(inner);
    tokio::spawn(accept(listener, weak, bridge.clone()));
    Some(bridge)
}

async fn accept(listener: TcpListener, inner: Weak<Inner>, bridge: Arc<Bridge>) {
    loop {
        let Ok((stream, peer)) = listener.accept().await else {
            continue;
        };
        if !peer.ip().is_loopback() {
            continue;
        }
        let (inner, bridge) = (inner.clone(), bridge.clone());
        tokio::spawn(async move {
            let _ =
                tokio::time::timeout(Duration::from_secs(20), serve(stream, inner, bridge)).await;
        });
    }
}

/// Constant-time comparison of two secrets, so their bytes cannot be found by timing.
fn same(a: &str, b: &str) -> bool {
    a.len() == b.len()
        && a.bytes()
            .zip(b.bytes())
            .fold(0u8, |acc, (x, y)| acc | (x ^ y))
            == 0
}

async fn serve(stream: TcpStream, inner: Weak<Inner>, bridge: Arc<Bridge>) {
    let (read, mut write) = stream.into_split();
    let mut line = String::new();
    let mut reader = BufReader::new(tokio::io::AsyncReadExt::take(read, 4096));
    if reader.read_line(&mut line).await.is_err() {
        return;
    }
    let answer = handle(&line, inner, &bridge).await;
    line.zeroize();
    let mut out = answer.to_string();
    out.push('\n');
    let _ = write.write_all(out.as_bytes()).await;
    out.zeroize();
    let _ = write.shutdown().await;
}

async fn handle(line: &str, inner: Weak<Inner>, bridge: &Bridge) -> Value {
    let Ok(req) = serde_json::from_str::<Value>(line) else {
        return json!({"ok": false, "code": "bad_request"});
    };
    let secret = req.get("secret").and_then(Value::as_str).unwrap_or("");
    // the game the secret was given to (its instance's background is the one it shows)
    let profile_id = bridge.secrets.lock().ok().and_then(|m| {
        m.iter()
            .find(|(k, _)| same(k, secret))
            .map(|(_, p)| p.clone())
    });
    let Some(profile_id) = profile_id else {
        return json!({"ok": false, "code": "forbidden"});
    };
    let Some(inner) = inner.upgrade() else {
        return json!({"ok": false, "code": "closing"});
    };
    match req.get("op").and_then(Value::as_str).unwrap_or("") {
        "accounts" => {
            let (accounts, selected) = inner.with_store(|s| {
                (
                    s.accounts.clone(),
                    s.selected_account().map(|a| a.uuid.clone()),
                )
            });
            let list: Vec<Value> = accounts
                .iter()
                .map(|a| {
                    json!({
                        "uuid": a.uuid,
                        "name": a.name,
                        "kind": if a.kind == mango_core::AccountType::Offline { "offline" } else { "microsoft" },
                        "selected": selected.as_deref() == Some(a.uuid.as_str()),
                    })
                })
                .collect();
            json!({"ok": true, "accounts": list})
        }
        "session" => {
            let uuid = req
                .get("uuid")
                .and_then(Value::as_str)
                .unwrap_or("")
                .to_string();
            let svc = AppService { inner };
            match svc.launch_credentials(&uuid).await {
                Ok(c) => json!({
                    "ok": true,
                    "name": c.name,
                    "uuid": c.uuid,
                    "offline": c.offline,
                    "accessToken": c.access_token(),
                }),
                Err(e) => json!({"ok": false, "code": e.code}),
            }
        }
        "background" => {
            use base64::Engine;
            let Some(p) = inner.with_store(|s| s.get_profile(&profile_id).cloned()) else {
                return json!({"ok": false, "code": "not_found"});
            };
            // the launcher's own language rides along: the in-game menu falls back to it when the game's is neither English nor German
            let lang = inner.with_store(|s| s.config.language.clone());
            let mut out = json!({"ok": true, "dim": p.background_dim, "blur": p.background_blur});
            // the launcher's window, when it has told us what it shows: the same background, so both change together
            let shown = LAUNCHER_BG.lock().ok().and_then(|b| b.clone());
            if let Some((kind, id, owner)) = shown {
                out = json!({"ok": true, "lang": lang});
                match kind.as_str() {
                    "wallpaper" => {
                        out["kind"] = json!("wallpaper");
                        out["id"] = json!(id);
                    }
                    "custom" => {
                        let file = owner
                            .as_deref()
                            .and_then(|o| inner.paths.background_file(o).ok());
                        match file
                            .and_then(|f| std::fs::read(f).ok())
                            .filter(|b| b.len() <= 12 * 1024 * 1024)
                        {
                            Some(b) => {
                                out["kind"] = json!("image");
                                out["url"] = json!(format!(
                                    "data:image/png;base64,{}",
                                    base64::engine::general_purpose::STANDARD.encode(&b)
                                ));
                            }
                            None => out["kind"] = json!("auto"),
                        }
                    }
                    "none" => out["kind"] = json!("none"),
                    _ => out["kind"] = json!("auto"),
                }
                return out;
            }
            match p.background.as_deref() {
                Some("none") => out["kind"] = json!("none"),
                Some("panorama") => out["kind"] = json!("panorama"),
                Some(w)
                    if w.strip_prefix("wallpaper:")
                        .is_some_and(mango_core::is_wallpaper_id) =>
                {
                    out["kind"] = json!("wallpaper");
                    out["id"] = json!(&w["wallpaper:".len()..]);
                }
                Some("image") => {
                    // the instance's own picture, as the launcher shows it (capped: a background, not a file transfer)
                    let file = inner.paths.background_file(&profile_id).ok();
                    let png = file
                        .and_then(|f| std::fs::read(f).ok())
                        .filter(|b| b.len() <= 12 * 1024 * 1024);
                    match png {
                        Some(b) => {
                            out["kind"] = json!("image");
                            out["url"] = json!(format!(
                                "data:image/png;base64,{}",
                                base64::engine::general_purpose::STANDARD.encode(&b)
                            ));
                        }
                        None => out["kind"] = json!("auto"),
                    }
                }
                _ => out["kind"] = json!("auto"),
            }
            out["lang"] = json!(lang);
            out
        }
        "skins" => {
            use base64::Engine;
            let paths = inner.paths.clone();
            let list = tokio::task::spawn_blocking(move || crate::skins::library_with_png(&paths))
                .await
                .unwrap_or_default();
            let skins: Vec<Value> = list
                .iter()
                .map(|(s, png)| {
                    json!({
                        "id": s.id,
                        "name": s.name,
                        "slim": matches!(s.variant, crate::skins::SkinVariantName::Slim),
                        "png": base64::engine::general_purpose::STANDARD.encode(png),
                    })
                })
                .collect();
            json!({"ok": true, "skins": skins})
        }
        "skinSave" => {
            use base64::Engine;
            let Some(png) = req
                .get("png")
                .and_then(Value::as_str)
                .and_then(|b| base64::engine::general_purpose::STANDARD.decode(b).ok())
            else {
                return json!({"ok": false, "code": "bad_request"});
            };
            let name = req
                .get("name")
                .and_then(Value::as_str)
                .map(str::to_string)
                .filter(|n| !n.trim().is_empty());
            let slim = req.get("slim").and_then(Value::as_bool).unwrap_or(false);
            let paths = inner.paths.clone();
            let _gate = inner.skin_gate.lock();
            match crate::skins::library_add_from_game(&paths, name, slim, &png) {
                Ok(s) => json!({"ok": true, "id": s.id}),
                Err(e) => json!({"ok": false, "code": e.code}),
            }
        }
        // the game's MangoConfig menu put on a cape, wings or a hat: the launcher keeps that pick (see cosmetics::adopt)
        "cosmetics" => {
            let get = |k: &str| {
                req.get(k)
                    .and_then(Value::as_str)
                    .unwrap_or("")
                    .chars()
                    .take(64)
                    .collect::<String>()
            };
            let loadout = crate::cosmetics::Loadout {
                cape: get("cape"),
                wings: get("wings"),
                hat: get("hat"),
            };
            let paths = inner.paths.clone();
            let profiles = inner.with_store(|s| s.profiles.clone());
            let changed = crate::cosmetics::adopt(&paths, &profiles, &loadout);
            json!({"ok": true, "changed": changed})
        }
        _ => json!({"ok": false, "code": "bad_request"}),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn secrets_compare_in_full() {
        assert!(same("abc", "abc"));
        assert!(!same("abc", "abd"));
        assert!(!same("abc", "ab"));
        assert!(!same("", "a"));
    }
}
