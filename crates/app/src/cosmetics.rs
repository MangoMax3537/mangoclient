//! MangoConfig cosmetics (capes, wings, hats) chosen in the launcher.
//!
//! The pick is the launcher's (`cosmetics.json` in the data root) and is written into the MangoConfig settings of every Fabric / Quilt
//! instance (`config/mangoconfig.json`, keys `mods.cosmeticCape|Wings|Hat`), and again at every launch, so a new instance has it too. The mod
//! reads it at start and, when it differs from what the presence server has, sends it there itself (Mojang-verified).
//!
//! Exclusive items (Mango+, staff) are only offered to an account that has the rank: the public `/v1/ranks` list of the MangoClient API (api.mangoclient.com)
//! says which; nothing about the user is sent to ask it. The catalogue mirrors `mod/.../Cosmetics.java` and `server/cosmetics.go`.

use crate::error::{AppError, Res};
use crate::service::{lock, AppService};
use mango_core::{Loader, Paths, Profile};
use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};
use std::path::Path;
use std::time::{Duration, Instant};
use ts_rs::TS;

/// One item of the catalogue: slot, id, and who may wear it (`""` anyone, `"plus"` Mango+ and staff, `"staff"` staff only).
pub(crate) const CATALOGUE: &[(&str, &str, &str)] = &[
    ("cape", "mango", ""),
    ("cape", "sunset", ""),
    ("cape", "midnight", ""),
    ("cape", "aurora", ""),
    ("cape", "ocean", ""),
    ("cape", "sakura", ""),
    ("cape", "ember", ""),
    ("cape", "forest", ""),
    ("cape", "plus", "plus"),
    ("cape", "staff", "staff"),
    ("wings", "angel", ""),
    ("wings", "demon", ""),
    ("wings", "butterfly", ""),
    ("wings", "phoenix", ""),
    ("wings", "crystal", ""),
    ("hat", "crown", ""),
    ("hat", "tophat", ""),
    ("hat", "halo", ""),
    ("hat", "horns", ""),
    ("hat", "mango", ""),
];

/// What the player wears; `""` is an empty slot.
#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize, TS)]
#[serde(rename_all = "camelCase", default)]
pub struct Loadout {
    pub cape: String,
    pub wings: String,
    pub hat: String,
}

/// The launcher's cosmetics: the loadout, the account's rank (`null` = none or not known), and the items this account may wear.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct CosmeticsState {
    pub loadout: Loadout,
    pub rank: Option<String>,
    /// `slot:id` of every item the account may wear (exclusive ones only with the rank).
    pub available: Vec<String>,
}

fn allowed(need: &str, rank: Option<&str>) -> bool {
    match need {
        "" => true,
        // Every role sits at Mango+ or above, custom ones included.
        "plus" => rank.is_some_and(|r| !r.is_empty()),
        "staff" => matches!(rank, Some("owner" | "engineer" | "support")),
        _ => false,
    }
}

fn need_of(slot: &str, id: &str) -> Option<&'static str> {
    CATALOGUE
        .iter()
        .find(|(s, i, _)| *s == slot && *i == id)
        .map(|(_, _, n)| *n)
}

fn file(paths: &Paths) -> std::path::PathBuf {
    paths.root().join("cosmetics.json")
}

pub(crate) fn load(paths: &Paths) -> Loadout {
    let l: Loadout = std::fs::read(file(paths))
        .ok()
        .and_then(|b| serde_json::from_slice(&b).ok())
        .unwrap_or_default();
    // ids this build does not know (an older catalogue) are dropped
    let keep = |slot: &str, id: String| {
        if need_of(slot, &id).is_some() {
            id
        } else {
            String::new()
        }
    };
    Loadout {
        cape: keep("cape", l.cape),
        wings: keep("wings", l.wings),
        hat: keep("hat", l.hat),
    }
}

fn write_atomic(path: &Path, bytes: &[u8]) -> std::io::Result<()> {
    if let Some(dir) = path.parent() {
        std::fs::create_dir_all(dir)?;
    }
    let tmp = path.with_extension("json.tmp");
    std::fs::write(&tmp, bytes)?;
    std::fs::rename(&tmp, path)
}

/// Writes the loadout into one instance's MangoConfig settings, keeping every other setting as it is. Only Fabric / Quilt instances (the
/// ones MangoConfig runs in). Never fails a caller: an unreadable file is left alone.
pub(crate) fn write_to_instance(paths: &Paths, profile: &Profile, loadout: &Loadout) {
    if !matches!(profile.loader, Loader::Fabric | Loader::Quilt) {
        return;
    }
    let Ok(dir) = paths.instance_dir(&profile.id) else {
        return;
    };
    let path = dir.join("config").join("mangoconfig.json");
    let mut root: Map<String, Value> = match std::fs::read(&path) {
        Ok(b) => match serde_json::from_slice::<Value>(&b) {
            Ok(Value::Object(m)) => m,
            // a file the mod could not read either is not overwritten
            _ => return,
        },
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Map::new(),
        Err(_) => return,
    };
    let mods = root
        .entry("mods")
        .or_insert_with(|| Value::Object(Map::new()));
    let Value::Object(mods) = mods else { return };
    let want = [
        ("cosmeticCape", &loadout.cape),
        ("cosmeticWings", &loadout.wings),
        ("cosmeticHat", &loadout.hat),
    ];
    if want
        .iter()
        .all(|(k, v)| mods.get(*k).and_then(Value::as_str) == Some(v.as_str()))
    {
        return;
    }
    for (k, v) in want {
        mods.insert(k.to_string(), Value::String(v.clone()));
    }
    match serde_json::to_vec_pretty(&Value::Object(root)) {
        Ok(bytes) => {
            if let Err(e) = write_atomic(&path, &bytes) {
                tracing::warn!("cosmetics not written to {}: {e}", path.display());
            }
        }
        Err(e) => tracing::warn!("cosmetics not serialized: {e}"),
    }
}

/// The loadout an instance's MangoConfig settings hold (what was worn in that game), `None` when they have none.
pub(crate) fn read_from_instance(paths: &Paths, profile: &Profile) -> Option<Loadout> {
    if !matches!(profile.loader, Loader::Fabric | Loader::Quilt) {
        return None;
    }
    let path = paths
        .instance_dir(&profile.id)
        .ok()?
        .join("config")
        .join("mangoconfig.json");
    let root: Value = serde_json::from_slice(&std::fs::read(path).ok()?).ok()?;
    let mods = root.get("mods")?;
    let get = |k: &str| mods.get(k).and_then(Value::as_str).map(str::to_string);
    Some(Loadout {
        cape: get("cosmeticCape")?,
        wings: get("cosmeticWings").unwrap_or_default(),
        hat: get("cosmeticHat").unwrap_or_default(),
    })
}

/// A loadout chosen in the game (its MangoConfig menu) becomes the launcher's: saved and written into every Fabric / Quilt instance, so
/// the next launch does not put the old one back. Ids the catalogue does not know keep the launcher's. True when anything changed.
pub(crate) fn adopt(paths: &Paths, profiles: &[Profile], from_game: &Loadout) -> bool {
    let now = load(paths);
    let pick = |slot: &str, game: &str, old: &str| {
        if game.is_empty() || need_of(slot, game).is_some() {
            game.to_string()
        } else {
            old.to_string()
        }
    };
    let next = Loadout {
        cape: pick("cape", &from_game.cape, &now.cape),
        wings: pick("wings", &from_game.wings, &now.wings),
        hat: pick("hat", &from_game.hat, &now.hat),
    };
    if next == now {
        return false;
    }
    match serde_json::to_vec_pretty(&next) {
        Ok(bytes) => {
            if let Err(e) = write_atomic(&file(paths), &bytes) {
                tracing::warn!("cosmetics from the game not saved: {e}");
                return false;
            }
        }
        Err(_) => return false,
    }
    for p in profiles {
        write_to_instance(paths, p, &next);
    }
    true
}

/// Rank lookups are cached: the list changes rarely.
const RANK_TTL: Duration = Duration::from_secs(10 * 60);

impl AppService {
    /// The account's rank from the public ranks list of the MangoClient API; `None` when it has none or the API cannot be reached.
    async fn cosmetic_rank(&self, uuid: &str) -> Option<String> {
        let key: String = uuid
            .chars()
            .filter(|c| *c != '-')
            .collect::<String>()
            .to_ascii_lowercase();
        if let Some((at, ranks)) = lock(&self.inner.ranks_cache).clone() {
            if at.elapsed() < RANK_TTL {
                return rank_in(&ranks, &key);
            }
        }
        let base = self
            .inner
            .opts
            .api_base
            .clone()
            .unwrap_or_else(mango_mango::telemetry::base_from_env);
        let url = format!("{}/v1/ranks", base.trim_end_matches('/'));
        let v: Value = mango_net::get_json(&url, &self.inner.opts.fetch)
            .await
            .ok()?;
        let ranks = v.get("ranks").cloned().unwrap_or(Value::Null);
        *lock(&self.inner.ranks_cache) = Some((Instant::now(), ranks.clone()));
        rank_in(&ranks, &key)
    }

    pub async fn cosmetics_get(&self, uuid: Option<String>) -> Res<CosmeticsState> {
        let rank = match uuid.as_deref() {
            Some(u) if !u.is_empty() => self.cosmetic_rank(u).await,
            _ => None,
        };
        let available = CATALOGUE
            .iter()
            .filter(|(_, _, need)| allowed(need, rank.as_deref()))
            .map(|(s, i, _)| format!("{s}:{i}"))
            .collect();
        Ok(CosmeticsState {
            loadout: load(&self.inner.paths),
            rank,
            available,
        })
    }

    /// Puts an item on (`id` empty = take the slot off), saves the pick and writes it into every Fabric / Quilt instance.
    pub async fn cosmetics_set(
        &self,
        uuid: Option<String>,
        slot: String,
        id: String,
    ) -> Res<CosmeticsState> {
        if !matches!(slot.as_str(), "cape" | "wings" | "hat") {
            return Err(AppError::validation("Unknown cosmetics slot"));
        }
        if !id.is_empty() {
            let need =
                need_of(&slot, &id).ok_or_else(|| AppError::validation("Unknown cosmetic"))?;
            if !need.is_empty() {
                let rank = match uuid.as_deref() {
                    Some(u) if !u.is_empty() => self.cosmetic_rank(u).await,
                    _ => None,
                };
                if !allowed(need, rank.as_deref()) {
                    return Err(AppError::new("cosmetics.locked", "This item is exclusive"));
                }
            }
        }
        let paths = self.inner.paths.clone();
        let mut l = load(&paths);
        match slot.as_str() {
            "cape" => l.cape = id,
            "wings" => l.wings = id,
            _ => l.hat = id,
        }
        let profiles: Vec<Profile> = self.inner.with_store(|s| s.profiles.clone());
        let saved = l.clone();
        tokio::task::spawn_blocking(move || -> Res<()> {
            let bytes = serde_json::to_vec_pretty(&saved)
                .map_err(|e| AppError::new("io", e.to_string()))?;
            write_atomic(&file(&paths), &bytes).map_err(|e| AppError::new("io", e.to_string()))?;
            for p in &profiles {
                write_to_instance(&paths, p, &saved);
            }
            Ok(())
        })
        .await??;
        self.cosmetics_get(uuid).await
    }
}

pub(crate) fn rank_in(ranks: &Value, uuid: &str) -> Option<String> {
    let Value::Object(by_rank) = ranks else {
        return None;
    };
    by_rank.iter().find_map(|(rank, members)| {
        members
            .as_array()?
            .iter()
            .any(|m| {
                m.get("uuid")
                    .and_then(Value::as_str)
                    .is_some_and(|u| u.replace('-', "").eq_ignore_ascii_case(uuid))
            })
            .then(|| rank.clone())
    })
}

#[cfg(test)]
#[allow(clippy::unwrap_used)]
mod tests {
    use super::*;

    #[test]
    fn exclusive_items_need_the_rank() {
        assert!(allowed("", None));
        assert!(!allowed("plus", None));
        assert!(allowed("plus", Some("mangoplus")));
        assert!(!allowed("staff", Some("mangoplus")));
        assert!(allowed("staff", Some("owner")));
    }

    #[test]
    fn rank_is_found_by_uuid_with_or_without_dashes() {
        let ranks = serde_json::json!({"mangoplus": [{"name": "a", "uuid": "0123456789abcdef0123456789abcdef"}], "owner": []});
        assert_eq!(
            rank_in(&ranks, "0123456789abcdef0123456789abcdef").as_deref(),
            Some("mangoplus")
        );
        assert_eq!(rank_in(&ranks, "ffffffffffffffffffffffffffffffff"), None);
    }

    #[test]
    fn writing_keeps_the_other_settings_and_skips_other_loaders() {
        let tmp = tempfile::tempdir().unwrap();
        let paths = Paths::new(tmp.path());
        let mut p = Profile::new("3f1c2a7e-5b1d-4c0a-9d51-0a6f5e2b7c11".into(), 0);
        p.loader = Loader::Fabric;
        let cfg = paths
            .instance_dir(&p.id)
            .unwrap()
            .join("config/mangoconfig.json");
        std::fs::create_dir_all(cfg.parent().unwrap()).unwrap();
        std::fs::write(&cfg, br#"{"mods":{"zoom":true},"version":3}"#).unwrap();
        let l = Loadout {
            cape: "mango".into(),
            wings: "".into(),
            hat: "crown".into(),
        };
        write_to_instance(&paths, &p, &l);
        let v: Value = serde_json::from_slice(&std::fs::read(&cfg).unwrap()).unwrap();
        assert_eq!(v["mods"]["zoom"], true);
        assert_eq!(v["version"], 3);
        assert_eq!(v["mods"]["cosmeticCape"], "mango");
        assert_eq!(v["mods"]["cosmeticHat"], "crown");
        // vanilla instances have no MangoConfig: nothing is written
        p.loader = Loader::Vanilla;
        std::fs::write(&cfg, b"{}").unwrap();
        write_to_instance(&paths, &p, &l);
        assert_eq!(std::fs::read(&cfg).unwrap(), b"{}");
    }

    #[test]
    fn a_pick_made_in_the_game_becomes_the_launchers() {
        let tmp = tempfile::tempdir().unwrap();
        let paths = Paths::new(tmp.path());
        let mut p = Profile::new("3f1c2a7e-5b1d-4c0a-9d51-0a6f5e2b7c11".into(), 0);
        p.loader = Loader::Fabric;
        let profiles = vec![p.clone()];
        let worn = Loadout {
            cape: "ember".into(),
            wings: "".into(),
            hat: "unknown-hat".into(),
        };
        assert!(adopt(&paths, &profiles, &worn));
        let l = load(&paths);
        assert_eq!(l.cape, "ember");
        // an id the catalogue does not know keeps the launcher's (here none)
        assert_eq!(l.hat, "");
        // the instance has it too, and reads back the same
        assert_eq!(
            read_from_instance(&paths, &p).map(|x| x.cape).as_deref(),
            Some("ember")
        );
        // the same pick again changes nothing
        assert!(!adopt(&paths, &profiles, &l));
    }
}
