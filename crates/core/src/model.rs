//! Serde models for config.json and the profiles/accounts in accounts.json.

use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};

use crate::error::Result;
use crate::ram::{RamHint, RamSource};
use crate::validation::{config_field, config_patch, profile_field};

pub use crate::ram::{default_ram_mb, total_ram_mb};

/// A string that never shows up in `Debug` output (API keys). Serializes as a
/// plain string so it can live in `config.json`.
#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(transparent)]
pub struct Secret(String);

impl Secret {
    pub fn new(value: impl Into<String>) -> Self {
        Secret(value.into())
    }

    pub fn expose(&self) -> &str {
        &self.0
    }
}

impl std::fmt::Debug for Secret {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("Secret(<redacted>)")
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Config {
    pub language: String,
    pub theme: String,
    pub ram: u32,
    pub java_path: String,
    pub java_args: String,
    pub fullscreen: bool,
    pub width: u32,
    pub height: u32,
    pub keep_launcher_open: bool,
    pub hide_on_launch: bool,
    pub show_snapshots: bool,
    pub mango_config: bool,
    pub performance_mods: bool,
    pub sidebar_open: bool,
    pub concurrent_downloads: u32,
    pub performance_preset: String,
    pub selected_profile: Option<String>,
    pub selected_account: Option<String>,
    pub first_run_done: bool,
    pub telemetry: bool,
    /// Take an automatic snapshot before content is updated or removed. Off unless the user turns it on.
    #[serde(default)]
    pub auto_snapshot: bool,
    /// Automatic backups kept per instance (1..=50); manual ones never expire.
    #[serde(default = "default_backup_keep")]
    pub backup_keep: u32,
    /// Set once the pre-2.0 "performance mods on by default" value has been
    /// reset; from then on `performance_mods` only changes by the user's hand.
    #[serde(default)]
    pub performance_mods_reset: bool,
    /// Linux AppImage: keep a menu entry and icon in the user's applications (on by default, set in the first-run setup).
    #[serde(default = "default_true")]
    pub desktop_integration: bool,
    /// MangoConfig's in-game menu as the launcher's own page: the launcher fetches Chromium once (see mango_mango::chromium).
    #[serde(default = "default_true")]
    pub chromium_menu: bool,
}

fn default_backup_keep() -> u32 {
    5
}

fn default_true() -> bool {
    true
}

impl Config {
    pub fn with_total_ram(total_mb: u64) -> Self {
        Config {
            language: "de".into(),
            theme: "mango".into(),
            ram: default_ram_mb(total_mb),
            java_path: String::new(),
            java_args: String::new(),
            fullscreen: false,
            width: 1280,
            height: 720,
            keep_launcher_open: true,
            hide_on_launch: false,
            show_snapshots: false,
            mango_config: true,
            performance_mods: false,
            sidebar_open: true,
            concurrent_downloads: 12,
            performance_preset: "balanced".into(),
            selected_profile: None,
            selected_account: None,
            first_run_done: false,
            telemetry: true,
            auto_snapshot: false,
            backup_keep: default_backup_keep(),
            performance_mods_reset: true,
            desktop_integration: true,
            chromium_menu: true,
        }
    }

    /// Per-key tolerant load: an invalid or unknown key falls back to default.
    pub fn from_value(raw: &Value, total_mb: u64) -> Self {
        let mut config = Config::with_total_ram(total_mb);
        let Some(obj) = raw.as_object() else {
            return config;
        };
        let mut clean = Map::new();
        for (key, value) in obj {
            if let Some(Ok(v)) = config_field(key, value) {
                clean.insert(key.clone(), v);
            }
        }
        // Older configs carry `performanceMods: true` as the old default, not
        // as a choice: switch it off once, then keep whatever the user sets.
        let reset_done = obj.get("performanceModsReset").and_then(Value::as_bool) == Some(true);
        if !reset_done {
            clean.insert("performanceMods".into(), Value::Bool(false));
        }
        // Validated keys always fit the typed struct.
        let _ = config.merge(clean);
        config.performance_mods_reset = true;
        config
    }

    fn merge(&mut self, patch: Map<String, Value>) -> Result<()> {
        let Value::Object(mut current) = serde_json::to_value(&*self)? else {
            return Ok(());
        };
        current.extend(patch);
        *self = serde_json::from_value(Value::Object(current))?;
        Ok(())
    }

    /// Validate and apply a patch from the UI. Nothing changes on error.
    pub fn apply_patch(&mut self, patch: &Value) -> Result<()> {
        let clean = config_patch(patch)?;
        self.merge(clean)
    }
}

impl Default for Config {
    fn default() -> Self {
        Config::with_total_ram(total_ram_mb())
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "ts", derive(ts_rs::TS))]
#[serde(rename_all = "lowercase")]
pub enum Loader {
    Vanilla,
    Fabric,
    Quilt,
    Forge,
    Neoforge,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "ts", derive(ts_rs::TS))]
#[serde(rename_all = "lowercase")]
pub enum ModType {
    Mod,
    Shader,
    Resourcepack,
    Datapack,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ModDependency {
    pub project_id: String,
    pub version_id: Option<String>,
}

/// An installed content record. `file` is an absolute path, kept as stored.
/// Unknown fields survive a load/save round trip.
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ModRecord {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub project_id: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub slug: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub title: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub version_id: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub version_number: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub filename: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub file: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub icon: Option<String>,
    #[serde(default, rename = "type", skip_serializing_if = "Option::is_none")]
    pub kind: Option<ModType>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub enabled: Option<bool>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub dependency: Option<bool>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub local: Option<bool>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub installed_at: Option<u64>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub game_versions: Option<Vec<String>>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub loaders: Option<Vec<String>>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub required_dependencies: Option<Vec<ModDependency>>,
    /// Legacy: the source a record came from. Only `modrinth` (or absent) is
    /// a Modrinth record; any other value (the removed CurseForge
    /// integration wrote `curseforge`) marks a file the launcher handles as
    /// a local jar. Read and written back unchanged, never interpreted.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub provider: Option<String>,
    #[serde(flatten)]
    pub extra: Map<String, Value>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Session {
    pub pid: u32,
    pub version_id: String,
    pub started_at: u64,
}

/// How the game window opens for one instance.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[cfg_attr(feature = "ts", derive(ts_rs::TS))]
#[serde(rename_all = "lowercase")]
pub enum WindowMode {
    /// Use the global `fullscreen` / `width` / `height` settings.
    #[default]
    Default,
    /// An explicit window size (`width` and `height` set).
    Size,
    Fullscreen,
}

/// Per-instance game window settings; absent on a profile = `default`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "ts", derive(ts_rs::TS))]
#[serde(rename_all = "camelCase")]
pub struct WindowSettings {
    pub mode: WindowMode,
    /// 640..=16384; only with `mode: size`.
    pub width: Option<u32>,
    /// 480..=16384; only with `mode: size`.
    pub height: Option<u32>,
}

impl Default for WindowSettings {
    fn default() -> Self {
        WindowSettings {
            mode: WindowMode::Default,
            width: None,
            height: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Profile {
    pub id: String,
    pub name: String,
    pub mc_version: String,
    pub loader: Loader,
    pub loader_version: String,
    pub color: Option<String>,
    /// Derived from the existence of `covers/<id>.png`.
    pub cover: bool,
    /// Chosen gallery block (`grass_block`); `None` = automatic.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub icon_block: Option<String>,
    /// `none` or `image`; `None` = automatic (the version's panorama).
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub background: Option<String>,
    /// Where the image icon came from: `custom` or `modpack`.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub icon_source: Option<String>,
    /// Darkening over the background, `0..=1`; `None` = the default scrim.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub background_dim: Option<f64>,
    /// Blur of the background in px, `0..=24`; `None` = no override.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub background_blur: Option<f64>,
    pub ram: Option<u32>,
    /// Stored marker for who set `ram` (`modpack` | `user`); `None` on legacy
    /// profiles. Read it through [`Profile::ram_source`].
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub ram_source: Option<RamSource>,
    /// The memory wish of the pack this instance came from.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub ram_hint: Option<RamHint>,
    pub java_args: String,
    /// Absolute path of this instance's own Java executable; `None` = the
    /// automatic resolution (config path, managed or system runtime).
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub java_path: Option<String>,
    /// Game window override; `None` = the global settings.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub window: Option<WindowSettings>,
    pub mods: Vec<ModRecord>,
    pub mango_config: Option<bool>,
    /// Library group (at most 48 chars); `None` = ungrouped.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub group: Option<String>,
    /// Free-form labels (at most 12, each at most 24 chars).
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub tags: Vec<String>,
    pub session: Option<Session>,
    pub last_played: Option<u64>,
    pub play_time_ms: u64,
    pub created: u64,
}

impl Profile {
    pub fn new(id: String, created: u64) -> Self {
        Profile {
            id,
            name: "New Profile".into(),
            mc_version: "1.21.11".into(),
            loader: Loader::Vanilla,
            loader_version: String::new(),
            color: None,
            cover: false,
            icon_block: None,
            background: None,
            icon_source: None,
            background_dim: None,
            background_blur: None,
            ram: None,
            ram_source: None,
            ram_hint: None,
            java_args: String::new(),
            java_path: None,
            window: None,
            mods: Vec::new(),
            mango_config: None,
            group: None,
            tags: Vec::new(),
            session: None,
            last_played: None,
            play_time_ms: 0,
            created,
        }
    }

    /// Who chose the heap: no override = `default`; an override without a
    /// marker (legacy profile) = `user`.
    pub fn ram_source(&self) -> RamSource {
        match (self.ram, self.ram_source) {
            (None, _) => RamSource::Default,
            (Some(_), Some(RamSource::Modpack)) => RamSource::Modpack,
            (Some(_), _) => RamSource::User,
        }
    }

    /// The heap a launch uses: the override, else the config default.
    pub fn effective_ram_mb(&self, config_ram: u32) -> u32 {
        self.ram.unwrap_or(config_ram)
    }

    /// Merge an already validated patch (see `profile_patch`).
    pub fn apply_clean_patch(&mut self, patch: Map<String, Value>) -> Result<()> {
        let Value::Object(mut current) = serde_json::to_value(&*self)? else {
            return Ok(());
        };
        current.extend(patch);
        *self = serde_json::from_value(Value::Object(current))?;
        Ok(())
    }

    /// Per-key tolerant parse of a stored profile (invalid keys keep their
    /// default). `None` when the id is not a UUID. Mod records are validated
    /// individually; ones that fail validation are dropped, unknown fields are
    /// preserved. Path safety and `cover` are applied by the store.
    pub fn from_stored(raw: &Value, now_ms: u64) -> Option<Profile> {
        let obj = raw.as_object()?;
        let id = obj.get("id")?.as_str()?;
        if !crate::validation::is_uuid(id) {
            return None;
        }
        let mut p = Profile::new(id.to_string(), now_ms);
        let mut clean = Map::new();
        for (key, value) in obj {
            if key == "id" || key == "mods" {
                continue;
            }
            if let Some(Ok(v)) = profile_field(key, value) {
                clean.insert(key.clone(), v);
            }
        }
        let _ = p.apply_clean_patch(clean);
        if let Some(Value::Array(mods)) = obj.get("mods") {
            p.mods = mods.iter().filter_map(stored_mod).collect();
        }
        if let Some(c) = obj
            .get("created")
            .and_then(|v| v.as_u64())
            .filter(|c| *c <= 9_007_199_254_740_991)
        {
            p.created = c;
        }
        Some(p)
    }
}

fn stored_mod(raw: &Value) -> Option<ModRecord> {
    let mut clean = crate::validation::validate_mod(raw).ok()?;
    clean.extend(crate::validation::unknown_mod_keys(raw));
    serde_json::from_value(Value::Object(clean)).ok()
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "ts", derive(ts_rs::TS))]
#[serde(rename_all = "lowercase")]
pub enum AccountType {
    Microsoft,
    Offline,
}

/// Plain account record. Credential encryption lives elsewhere; the encrypted
/// blob is passed through untouched.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Account {
    #[serde(rename = "type")]
    pub kind: AccountType,
    pub uuid: String,
    pub name: String,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub access_token: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub msa_refresh_token: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub expires_at: Option<i64>,
    #[serde(default)]
    pub skins: Vec<Value>,
    #[serde(default)]
    pub capes: Vec<Value>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub encrypted_credentials: Option<String>,
    #[serde(flatten)]
    pub extra: Map<String, Value>,
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn default_ram_rules() {
        assert_eq!(default_ram_mb(4096), 2048);
        assert_eq!(default_ram_mb(16384), 4096);
        assert_eq!(default_ram_mb(32768), 5120);
        assert_eq!(default_ram_mb(10000), 3072);
    }

    #[test]
    fn performance_mods_default_off_and_legacy_true_is_reset_once() {
        assert!(!Config::with_total_ram(16384).performance_mods);
        // A pre-2.0 config: `true` was only the default, not a choice.
        let old = Config::from_value(&json!({"performanceMods": true}), 16384);
        assert!(!old.performance_mods);
        assert!(old.performance_mods_reset);
        // After the reset an explicit opt-in survives reloads.
        let mut c = old;
        c.apply_patch(&json!({"performanceMods": true})).unwrap();
        let saved = serde_json::to_value(&c).unwrap();
        assert!(Config::from_value(&saved, 16384).performance_mods);
    }

    #[test]
    fn config_invalid_keys_fall_back_to_default() {
        let c = Config::from_value(
            &json!({"language": "fr", "ram": 4096, "width": 1, "fullscreen": true, "bogus": 1}),
            16384,
        );
        assert_eq!(c.language, "de");
        assert_eq!(c.ram, 4096);
        assert_eq!(c.width, 1280);
        assert!(c.fullscreen);
        assert_eq!(c.concurrent_downloads, 12);
        assert_eq!(Config::from_value(&json!("junk"), 16384).ram, 4096);
    }

    #[test]
    fn config_patch_is_atomic() {
        let mut c = Config::with_total_ram(16384);
        assert!(c.apply_patch(&json!({"language": "en", "ram": 1})).is_err());
        assert_eq!(c.language, "de");
        c.apply_patch(&json!({"language": "en"})).unwrap();
        assert_eq!(c.language, "en");
    }

    #[test]
    fn mod_record_keeps_unknown_fields_and_absolute_path() {
        let raw = json!({"title": "t", "file": "/abs/old/x.jar", "future": {"a": 1}});
        let m: ModRecord = serde_json::from_value(raw.clone()).unwrap();
        assert_eq!(m.file.as_deref(), Some("/abs/old/x.jar"));
        assert_eq!(serde_json::to_value(&m).unwrap(), raw);
    }

    #[test]
    fn account_roundtrip_with_encrypted_passthrough() {
        let raw = json!({"type": "microsoft", "uuid": "u", "name": "n", "skins": [],
            "capes": [], "encryptedCredentials": "blob==", "extraField": 3});
        let a: Account = serde_json::from_value(raw.clone()).unwrap();
        assert_eq!(a.encrypted_credentials.as_deref(), Some("blob=="));
        assert_eq!(serde_json::to_value(&a).unwrap(), raw);
    }
}

#[cfg(test)]
mod ram_tests {
    use super::*;
    use serde_json::json;

    fn profile(extra: Value) -> Profile {
        let mut v = json!({"id": "x", "name": "n", "mcVersion": "1.21", "loader": "vanilla",
            "loaderVersion": "", "color": null, "cover": false, "ram": null, "javaArgs": "",
            "mods": [], "mangoConfig": null, "session": null, "lastPlayed": null,
            "playTimeMs": 0, "created": 0});
        v.as_object_mut()
            .unwrap()
            .extend(extra.as_object().unwrap().clone());
        serde_json::from_value(v).unwrap()
    }

    #[test]
    fn legacy_profiles_with_ram_count_as_user() {
        let p = profile(json!({"ram": 4096}));
        assert_eq!(p.ram_source(), RamSource::User);
        assert_eq!(p.effective_ram_mb(6144), 4096);
        let p = profile(json!({}));
        assert_eq!(p.ram_source(), RamSource::Default);
        assert_eq!(p.effective_ram_mb(6144), 6144);
        // Stored marker and hint survive a round trip, additively.
        let p = profile(json!({"ram": 3072, "ramSource": "modpack",
            "ramHint": {"recommendedMb": 3072, "minMb": null, "maxMb": null, "source": "prism"}}));
        assert_eq!(p.ram_source(), RamSource::Modpack);
        let again: Profile = serde_json::from_value(serde_json::to_value(&p).unwrap()).unwrap();
        assert_eq!(again, p);
        // A stale marker without an override is just the default.
        assert_eq!(
            profile(json!({"ramSource": "user"})).ram_source(),
            RamSource::Default
        );
        assert!(serde_json::to_value(profile(json!({})))
            .unwrap()
            .get("ramSource")
            .is_none());
    }
}
