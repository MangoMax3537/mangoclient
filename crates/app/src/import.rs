//! Part 9 of `docs/ipc.md`: importing an instance from a pack file.
//!
//! The kind is detected from the archive's content, never from its name:
//!
//! * Modrinth `.mrpack`: `modrinth.index.json` at the root,
//! * Prism / MultiMC instance zip: `instance.cfg` + `mmc-pack.json` (at the
//!   root or inside one top-level folder); `.minecraft/` or `minecraft/` is
//!   the overrides folder.
//!
//! and from a folder:
//!
//! * a CurseForge app instance: `minecraftinstance.json` in the folder, which
//!   is itself the game directory (mods, config, saves, ...). Its files are
//!   copied; nothing is downloaded, so no CurseForge API (and no key) is
//!   involved. `curseforge_instances` lists the ones at the app's default
//!   locations, which may be imported without a picker.
//!
//! A `.mrpack` goes through the same code as installing a pack from Modrinth
//! (`finish_modrinth_info`), so downloads, hash checks and the safe extraction
//! of overrides behave identically. A CurseForge pack zip (`manifest.json`
//! with `manifestType` `minecraftModpack`) is refused with
//! `import.unsupported_curseforge`: it lists file ids only, and turning those
//! into files takes the CurseForge API. The app's installed instance is the
//! way in for such a pack.

use crate::content::InstallReporter;
use crate::error::{AppError, Res};
use crate::service::AppService;
use crate::types::ProfileView;
use mango_archive::{extract_zip_subtree, scan_zip_subtree, ArchiveError, Limits};
use mango_core::validation::is_safe_version;
use mango_core::{Loader, Profile};
use mango_modrinth as modrinth;
use serde::Serialize;
use serde_json::{json, Value};
use std::fs::File;
use std::io::Read;
use std::path::{Path, PathBuf};
use std::sync::Arc;
use ts_rs::TS;

/// Largest pack file accepted (the path comes from a dialog or a drop).
pub const MAX_IMPORT_BYTES: u64 = 2 * 1024 * 1024 * 1024;
/// Largest manifest / config entry read into memory.
const MAX_META_BYTES: u64 = 4 * 1024 * 1024;
/// Largest pack icon.
const MAX_ICON_BYTES: u64 = 5 * 1024 * 1024;
const MRPACK_INDEX: &str = "modrinth.index.json";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "lowercase")]
pub enum ImportKind {
    Mrpack,
    Prism,
    Curseforge,
}

/// What importing a file would create.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct ImportPlan {
    pub kind: ImportKind,
    pub name: String,
    pub mc_version: String,
    pub loader: Loader,
    pub loader_version: Option<String>,
    /// Files the import puts in the instance (downloads plus, for a Prism
    /// instance, its files).
    pub file_count: u64,
    pub size_bytes: Option<u64>,
    /// The pack's memory wish (Prism), else `null`.
    pub ram: Option<mango_core::RamHint>,
    /// The heap the new instance gets after clamping; `null` without a hint.
    pub applied_ram_mb: Option<u32>,
}

fn invalid(msg: impl std::fmt::Display) -> AppError {
    AppError::new("import.invalid_pack", format!("Not a usable pack: {msg}"))
}

fn archive_err(e: ArchiveError) -> AppError {
    AppError::new("import.unsafe_archive", e.to_string())
}

/// A regular file (never a link) of a sane size, or a CurseForge instance
/// folder, from an absolute path; `true` for a folder.
fn validate_import_target(raw: &str) -> Res<(PathBuf, bool)> {
    if !raw.is_empty() && raw.len() <= 4096 && !raw.contains('\0') {
        let path = PathBuf::from(raw);
        if path.is_absolute() && std::fs::symlink_metadata(&path).is_ok_and(|m| m.is_dir()) {
            if !std::fs::symlink_metadata(path.join(CF_INSTANCE)).is_ok_and(|m| m.is_file()) {
                return Err(AppError::new(
                    "import.not_an_instance",
                    "The folder is not a CurseForge instance (it has no minecraftinstance.json)",
                ));
            }
            return Ok((path, true));
        }
    }
    validate_import_path(raw).map(|p| (p, false))
}

/// A regular file (never a link) of a sane size, from an absolute path.
fn validate_import_path(raw: &str) -> Res<PathBuf> {
    if raw.is_empty() || raw.len() > 4096 || raw.contains('\0') {
        return Err(AppError::new("import.not_a_file", "Invalid file path"));
    }
    let path = PathBuf::from(raw);
    if !path.is_absolute() {
        return Err(AppError::new(
            "import.not_a_file",
            "The file path must be absolute",
        ));
    }
    let meta = std::fs::symlink_metadata(&path)
        .map_err(|_| AppError::new("import.not_found", "The file does not exist"))?;
    if !meta.is_file() {
        return Err(AppError::new(
            "import.not_a_file",
            "Only regular files can be imported",
        ));
    }
    if meta.len() > MAX_IMPORT_BYTES {
        return Err(AppError::new(
            "import.too_large",
            "The file is larger than 2 GB",
        ));
    }
    Ok(path)
}

fn open_zip(path: &Path) -> Res<zip::ZipArchive<File>> {
    let file = File::open(path)
        .map_err(|_| AppError::new("import.not_found", "The file cannot be opened"))?;
    // The opened handle cannot be a link: check what we actually got.
    let meta = file.metadata()?;
    if !meta.is_file() || meta.len() > MAX_IMPORT_BYTES {
        return Err(AppError::new(
            "import.not_a_file",
            "Only regular files can be imported",
        ));
    }
    let zip = zip::ZipArchive::new(file)
        .map_err(|_| AppError::new("import.not_an_archive", "The file is not a zip archive"))?;
    if zip.len() > Limits::default().entries {
        return Err(invalid("too many entries"));
    }
    Ok(zip)
}

/// One entry, at most `max` bytes (`None` when absent, too large or unreadable).
fn read_entry(zip: &mut zip::ZipArchive<File>, name: &str, max: u64) -> Option<Vec<u8>> {
    let entry = zip.by_name(name).ok()?;
    if entry.size() > max {
        return None;
    }
    let mut buf = Vec::new();
    entry.take(max + 1).read_to_end(&mut buf).ok()?;
    (buf.len() as u64 <= max).then_some(buf)
}

// ---------------------------------------------------------------- Prism

#[derive(Debug, Clone, PartialEq, Eq)]
pub(crate) struct PrismInfo {
    pub name: Option<String>,
    pub mc_version: String,
    pub loader: Loader,
    pub loader_version: String,
    /// `MinMemAlloc`/`MaxMemAlloc` unless the instance says
    /// `OverrideMemory=false`.
    pub ram_hint: Option<mango_core::RamHint>,
}

/// `key=value` lines of an `instance.cfg` (sections, comments and a BOM are
/// ignored; the last assignment of a key wins).
fn parse_cfg(text: &str) -> std::collections::HashMap<String, String> {
    let mut out = std::collections::HashMap::new();
    for line in text.trim_start_matches('\u{feff}').lines() {
        let line = line.trim();
        if line.is_empty() || line.starts_with(['#', ';', '[']) {
            continue;
        }
        if let Some((k, v)) = line.split_once('=') {
            out.insert(k.trim().to_string(), v.trim().to_string());
        }
    }
    out
}

/// Name, Minecraft version, loader and memory of a Prism/MultiMC instance
/// from its `instance.cfg` and `mmc-pack.json`.
pub(crate) fn parse_prism(cfg_text: &str, pack: &[u8]) -> Res<PrismInfo> {
    let cfg = parse_cfg(cfg_text);
    let pack: Value =
        serde_json::from_slice(pack).map_err(|e| invalid(format!("mmc-pack.json: {e}")))?;
    let components = pack
        .get("components")
        .and_then(Value::as_array)
        .ok_or_else(|| invalid("mmc-pack.json has no components"))?;
    let version_of = |uid: &str| {
        components
            .iter()
            .find(|c| c.get("uid").and_then(Value::as_str) == Some(uid))
            .and_then(|c| c.get("version").and_then(Value::as_str))
            .map(str::trim)
            .filter(|v| !v.is_empty())
    };
    let mc_version = version_of("net.minecraft")
        .ok_or_else(|| invalid("the instance names no Minecraft version"))?
        .to_string();
    let (loader, raw) = [
        ("org.quiltmc.quilt-loader", Loader::Quilt),
        ("net.neoforged", Loader::Neoforge),
        ("net.minecraftforge", Loader::Forge),
        ("net.fabricmc.fabric-loader", Loader::Fabric),
    ]
    .into_iter()
    .find_map(|(uid, l)| version_of(uid).map(|v| (l, v)))
    .unwrap_or((Loader::Vanilla, ""));
    // Older Forge components carry the game version: `1.20.1-47.2.0`.
    let loader_version = raw
        .strip_prefix(&format!("{mc_version}-"))
        .unwrap_or(raw)
        .to_string();
    check_versions(&mc_version, &loader_version)?;
    let ram_hint = (cfg.get("OverrideMemory").map(String::as_str) != Some("false"))
        .then(|| mango_core::ram::parse_prism_ram(cfg_text))
        .flatten();
    Ok(PrismInfo {
        name: cfg.get("name").filter(|n| !n.is_empty()).cloned(),
        mc_version,
        loader,
        loader_version,
        ram_hint,
    })
}

fn check_versions(mc: &str, loader_version: &str) -> Res<()> {
    if !is_safe_version(mc) {
        return Err(invalid("unsupported Minecraft version"));
    }
    if !loader_version.is_empty() && !is_safe_version(loader_version) {
        return Err(invalid("unsupported loader version"));
    }
    Ok(())
}

/// Folder (relative path inside the zip, with trailing `/`) holding the
/// instance's `instance.cfg`: the root or one top-level folder.
fn prism_root(names: &[String]) -> Option<String> {
    let mut roots: Vec<String> = Vec::new();
    for n in names {
        let dir = match n.rsplit_once('/') {
            None if n == "instance.cfg" => String::new(),
            Some((d, f)) if f == "instance.cfg" && !d.contains('/') => format!("{d}/"),
            _ => continue,
        };
        roots.push(dir);
    }
    roots.sort_by_key(String::len);
    roots
        .into_iter()
        .find(|r| names.iter().any(|n| *n == format!("{r}mmc-pack.json")))
}

/// What the launcher's own work must never be overwritten with.
fn prism_skip(rel: &str) -> bool {
    const SKIP: [&str; 4] = ["logs/", "crash-reports/", ".fabric/", ".mixin.out/"];
    mango_archive::is_launcher_private(rel) || SKIP.iter().any(|p| rel.starts_with(p))
}

// ---------------------------------------------------------------- CurseForge app

/// The CurseForge app's description of an instance, in the instance folder.
pub(crate) const CF_INSTANCE: &str = "minecraftinstance.json";
/// The most instances listed from one location.
const MAX_CF_INSTANCES: usize = 500;

#[derive(Debug, Clone, PartialEq, Eq)]
pub(crate) struct CurseForgeInfo {
    pub name: Option<String>,
    pub mc_version: String,
    pub loader: Loader,
    pub loader_version: String,
    /// The memory the instance was given in the app, when it overrides the default.
    pub ram_hint: Option<mango_core::RamHint>,
}

/// Name, Minecraft version, loader and memory of a CurseForge app instance
/// from its `minecraftinstance.json`.
///
/// `baseModLoader.name` reads `forge-47.2.0`, `neoforge-21.1.77`,
/// `fabric-0.15.11-1.20.1` or `quilt-0.26.0-1.20.1`; `type` (1 Forge, 4
/// Fabric, 5 Quilt, 6 NeoForge) is the fallback when the name is unusual. No
/// `baseModLoader` is a vanilla instance.
pub(crate) fn parse_curseforge_instance(bytes: &[u8]) -> Res<CurseForgeInfo> {
    let text = String::from_utf8_lossy(bytes);
    let v: Value = serde_json::from_str(text.trim_start_matches('\u{feff}'))
        .map_err(|e| invalid(format!("{CF_INSTANCE}: {e}")))?;
    let str_at = |v: &Value, key: &str| {
        v.get(key)
            .and_then(Value::as_str)
            .map(str::trim)
            .filter(|s| !s.is_empty())
            .map(str::to_string)
    };
    let base = v.get("baseModLoader").filter(|b| b.is_object());
    let mc_version = str_at(&v, "gameVersion")
        .or_else(|| base.and_then(|b| str_at(b, "minecraftVersion")))
        .ok_or_else(|| invalid("the instance names no Minecraft version"))?;
    let (loader, loader_version) = match base {
        None => (Loader::Vanilla, String::new()),
        Some(b) => {
            let name = str_at(b, "name").unwrap_or_default();
            let (kind, rest) = name.split_once('-').unwrap_or((name.as_str(), ""));
            let loader = match kind.to_ascii_lowercase().as_str() {
                "forge" => Some(Loader::Forge),
                "neoforge" => Some(Loader::Neoforge),
                "fabric" => Some(Loader::Fabric),
                "quilt" => Some(Loader::Quilt),
                _ => None,
            }
            .or(match b.get("type").and_then(Value::as_i64) {
                Some(1) => Some(Loader::Forge),
                Some(4) => Some(Loader::Fabric),
                Some(5) => Some(Loader::Quilt),
                Some(6) => Some(Loader::Neoforge),
                _ => None,
            })
            .ok_or_else(|| invalid(format!("unknown mod loader `{name}`")))?;
            // `fabric-0.15.11-1.20.1` carries the game version at the end,
            // an old Forge name `forge-1.20.1-47.2.0` at the start.
            let mut version = rest
                .strip_suffix(&format!("-{mc_version}"))
                .unwrap_or(rest)
                .to_string();
            if let Some(stripped) = version.strip_prefix(&format!("{mc_version}-")) {
                version = stripped.to_string();
            }
            if version.is_empty() {
                version = str_at(b, "forgeVersion").unwrap_or_default();
            }
            (loader, version)
        }
    };
    check_versions(&mc_version, &loader_version)?;
    let ram_hint = (v.get("isMemoryOverride").and_then(Value::as_bool) == Some(true))
        .then(|| v.get("allocatedMemory").and_then(Value::as_u64))
        .flatten()
        .and_then(|mb| u32::try_from(mb).ok())
        .and_then(|mb| {
            mango_core::RamHint::new(Some(mb), None, None, mango_core::RamHintSource::User)
        });
    Ok(CurseForgeInfo {
        name: str_at(&v, "name"),
        mc_version,
        loader,
        loader_version,
        ram_hint,
    })
}

/// What is never copied out of a CurseForge instance: the app's own file, the
/// launcher's private files and what the game writes for itself each run.
fn curseforge_skip(rel: &str) -> bool {
    const SKIP: [&str; 4] = ["logs/", "crash-reports/", ".fabric/", ".mixin.out/"];
    rel == CF_INSTANCE
        || mango_archive::is_launcher_private(rel)
        || SKIP.iter().any(|p| rel.starts_with(p))
}

/// Every regular file below `root` (links are never followed or copied), as a
/// `/`-separated relative path, within `limits`; `visit` sees each one.
fn walk_folder(
    root: &Path,
    limits: &Limits,
    skip: &dyn Fn(&str) -> bool,
    visit: &mut dyn FnMut(&Path, &str) -> Res<()>,
) -> Res<(usize, u64)> {
    fn rec(
        dir: &Path,
        prefix: &str,
        limits: &Limits,
        skip: &dyn Fn(&str) -> bool,
        visit: &mut dyn FnMut(&Path, &str) -> Res<()>,
        seen: &mut (usize, u64),
    ) -> Res<()> {
        let mut entries: Vec<_> = std::fs::read_dir(dir)?.collect::<Result<_, _>>()?;
        entries.sort_by_key(|e| e.file_name());
        for entry in entries {
            let Some(name) = entry.file_name().to_str().map(str::to_string) else {
                continue; // a name that is not UTF-8 is left behind
            };
            let kind = entry.file_type()?;
            if kind.is_symlink() {
                continue;
            }
            let rel = format!("{prefix}{name}");
            if kind.is_dir() {
                if skip(&format!("{rel}/")) {
                    continue;
                }
                rec(&entry.path(), &format!("{rel}/"), limits, skip, visit, seen)?;
            } else if kind.is_file() {
                if skip(&rel) {
                    continue;
                }
                let len = entry.metadata()?.len();
                seen.0 += 1;
                seen.1 += len;
                if seen.0 > limits.entries || len > limits.entry_size || seen.1 > limits.total_size
                {
                    return Err(AppError::new(
                        "import.too_large",
                        "The instance holds more files or data than can be imported",
                    ));
                }
                visit(&entry.path(), &rel)?;
            }
        }
        Ok(())
    }
    let mut seen = (0usize, 0u64);
    rec(root, "", limits, skip, visit, &mut seen)?;
    Ok(seen)
}

/// Blocking: copy a CurseForge instance's files into `game_dir`.
fn copy_curseforge_instance(root: &Path, game_dir: &Path) -> Res<()> {
    std::fs::create_dir_all(game_dir)?;
    walk_folder(
        root,
        &Limits::default(),
        &curseforge_skip,
        &mut |from, rel| {
            let to = mango_archive::safe_archive_path(game_dir, rel).map_err(archive_err)?;
            if let Some(parent) = to.parent() {
                std::fs::create_dir_all(parent)?;
            }
            std::fs::copy(from, &to)?;
            Ok(())
        },
    )?;
    Ok(())
}

/// One instance of the CurseForge app found on this computer.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct CurseForgeInstance {
    /// The instance folder; pass it to `instance_import_plan` / `instance_import`.
    pub path: String,
    pub name: String,
    pub mc_version: String,
    pub loader: Loader,
    pub loader_version: Option<String>,
    /// `.jar` files in its `mods` folder.
    pub mod_count: u32,
}

/// Where the CurseForge app keeps instances unless told otherwise: on
/// Windows and Linux in the home folder, on macOS in Documents.
pub(crate) fn curseforge_roots(home: &Path) -> Vec<PathBuf> {
    [
        home.join("curseforge/minecraft/Instances"),
        home.join("Documents/curseforge/minecraft/Instances"),
    ]
    .into_iter()
    .collect()
}

fn home_dir() -> Option<PathBuf> {
    std::env::var_os("HOME")
        .or_else(|| std::env::var_os("USERPROFILE"))
        .filter(|h| !h.is_empty())
        .map(PathBuf::from)
}

/// Blocking: the instances below `roots` (one level deep), by name.
pub(crate) fn list_curseforge_instances(roots: &[PathBuf]) -> Vec<CurseForgeInstance> {
    let mut out = Vec::new();
    for root in roots {
        let Ok(entries) = std::fs::read_dir(root) else {
            continue;
        };
        for entry in entries.flatten().take(MAX_CF_INSTANCES) {
            let dir = entry.path();
            if !entry.file_type().is_ok_and(|t| t.is_dir()) {
                continue;
            }
            let Some(info) =
                read_small(&dir.join(CF_INSTANCE)).and_then(|b| parse_curseforge_instance(&b).ok())
            else {
                continue;
            };
            let mod_count = std::fs::read_dir(dir.join("mods"))
                .map(|it| {
                    it.flatten()
                        .filter(|e| {
                            e.file_type().is_ok_and(|t| t.is_file())
                                && e.path()
                                    .extension()
                                    .is_some_and(|x| x.eq_ignore_ascii_case("jar"))
                        })
                        .count() as u32
                })
                .unwrap_or(0);
            let folder = entry.file_name().to_string_lossy().to_string();
            out.push(CurseForgeInstance {
                path: dir.display().to_string(),
                name: info
                    .name
                    .as_deref()
                    .map(clean_name)
                    .filter(|n| !n.is_empty())
                    .unwrap_or(folder),
                mc_version: info.mc_version,
                loader: info.loader,
                loader_version: (!info.loader_version.is_empty()).then_some(info.loader_version),
                mod_count,
            });
        }
    }
    out.sort_by_key(|i| i.name.to_lowercase());
    out
}

/// A regular file (never a link) of at most `MAX_META_BYTES`.
fn read_small(path: &Path) -> Option<Vec<u8>> {
    let meta = std::fs::symlink_metadata(path).ok()?;
    if !meta.is_file() || meta.len() > MAX_META_BYTES {
        return None;
    }
    std::fs::read(path).ok()
}

// ---------------------------------------------------------------- detection

enum Scanned {
    Mrpack(modrinth::PackSummary),
    Prism {
        info: PrismInfo,
        /// Prefix of the overrides folder inside the zip, if any.
        overrides: Option<String>,
        files: usize,
        bytes: u64,
    },
}

struct Scan {
    what: Scanned,
    icon: Option<Vec<u8>>,
}

/// Is `manifest.json` a CurseForge pack manifest? (Only used to refuse it.)
fn is_curseforge_manifest(zip: &mut zip::ZipArchive<File>) -> bool {
    read_entry(zip, "manifest.json", MAX_META_BYTES)
        .and_then(|b| serde_json::from_slice::<Value>(&b).ok())
        .is_some_and(|v| v.get("manifestType").and_then(Value::as_str) == Some("minecraftModpack"))
}

/// Blocking: classify the archive and validate what can be validated without
/// the network.
fn scan_archive(path: &Path) -> Res<Scan> {
    let mut zip = open_zip(path)?;
    // an entry name that cannot be decoded makes the whole archive invalid
    let names: Vec<String> = zip
        .file_names()
        .map(|n| n.map(|n| n.into_owned()))
        .collect::<Result<_, _>>()
        .map_err(|_| invalid("unreadable entry name"))?;
    let has = |n: &str| names.iter().any(|x| x == n);
    // Nothing is extracted here, so a root that never exists is enough to
    // check that the paths stay inside.
    let scratch = path.with_extension("import-scratch-nonexistent");

    if has(MRPACK_INDEX) {
        let summary = modrinth::inspect_pack(path, &scratch)?;
        let icon = read_entry(&mut zip, "icon.png", MAX_ICON_BYTES);
        return Ok(Scan {
            what: Scanned::Mrpack(summary),
            icon,
        });
    }
    if has("manifest.json") && is_curseforge_manifest(&mut zip) {
        return Err(AppError::new(
            "import.unsupported_curseforge",
            "A CurseForge modpack file lists only file ids; install the pack in the CurseForge \
             app and import that instance instead",
        ));
    }
    if let Some(root) = prism_root(&names) {
        let cfg = read_entry(&mut zip, &format!("{root}instance.cfg"), MAX_META_BYTES)
            .ok_or_else(|| invalid("instance.cfg is unreadable"))?;
        let pack = read_entry(&mut zip, &format!("{root}mmc-pack.json"), MAX_META_BYTES)
            .ok_or_else(|| invalid("mmc-pack.json is unreadable"))?;
        let info = parse_prism(&String::from_utf8_lossy(&cfg), &pack)?;
        let overrides = [".minecraft/", "minecraft/"]
            .into_iter()
            .map(|d| format!("{root}{d}"))
            .find(|p| names.iter().any(|n| n.starts_with(p.as_str())));
        let (files, bytes) = match &overrides {
            Some(prefix) => scan_zip_subtree(
                File::open(path)?,
                prefix,
                &scratch,
                &Limits::default(),
                &prism_skip,
            )
            .map_err(archive_err)?,
            None => (0, 0),
        };
        let icon = read_entry(&mut zip, &format!("{root}icon.png"), MAX_ICON_BYTES);
        return Ok(Scan {
            what: Scanned::Prism {
                info,
                overrides,
                files,
                bytes,
            },
            icon,
        });
    }
    Err(AppError::new(
        "import.unsupported_format",
        "This archive is not a Modrinth or Prism/MultiMC pack",
    ))
}

enum How {
    Mrpack,
    Prism { overrides: Option<String> },
    Curseforge,
}

struct Prepared {
    path: PathBuf,
    plan: ImportPlan,
    how: How,
    icon: Option<Vec<u8>>,
}

fn file_stem(path: &Path) -> String {
    path.file_stem()
        .map(|s| s.to_string_lossy().trim().to_string())
        .filter(|s| !s.is_empty())
        .unwrap_or_else(|| "Imported pack".to_string())
}

/// A profile name: no control characters, at most 128 characters.
fn clean_name(raw: &str) -> String {
    raw.chars()
        .filter(|c| !c.is_control())
        .collect::<String>()
        .trim()
        .chars()
        .take(128)
        .collect::<String>()
        .trim()
        .to_string()
}

impl AppService {
    async fn prepare_import(&self, file_path: &str) -> Res<Prepared> {
        let (path, folder) = validate_import_target(file_path)?;
        if folder {
            return self.prepare_curseforge(path).await;
        }
        let p = path.clone();
        let scan = tokio::task::spawn_blocking(move || scan_archive(&p)).await??;
        let stem = file_stem(&path);
        let (plan, how) = match scan.what {
            Scanned::Mrpack(summary) => {
                let info = summary.info;
                let mc = info
                    .mc_version
                    .filter(|m| !m.is_empty())
                    .ok_or_else(|| invalid("the pack names no Minecraft version"))?;
                check_versions(&mc, &info.loader_version)?;
                let plan = ImportPlan {
                    kind: ImportKind::Mrpack,
                    name: info
                        .name
                        .map(|n| clean_name(&n))
                        .filter(|n| !n.is_empty())
                        .unwrap_or(stem),
                    mc_version: mc,
                    loader: info.loader,
                    loader_version: (!info.loader_version.is_empty())
                        .then_some(info.loader_version),
                    file_count: info.file_count as u64,
                    size_bytes: Some(summary.download_bytes),
                    ram: None,
                    applied_ram_mb: None,
                };
                (plan, How::Mrpack)
            }
            Scanned::Prism {
                info,
                overrides,
                files,
                bytes,
            } => {
                let plan = ImportPlan {
                    kind: ImportKind::Prism,
                    name: info
                        .name
                        .as_deref()
                        .map(clean_name)
                        .filter(|n| !n.is_empty())
                        .unwrap_or(stem),
                    mc_version: info.mc_version.clone(),
                    loader: info.loader,
                    loader_version: (!info.loader_version.is_empty())
                        .then(|| info.loader_version.clone()),
                    file_count: files as u64,
                    size_bytes: Some(bytes),
                    ram: info.ram_hint.clone(),
                    applied_ram_mb: crate::install::applied_ram_mb(info.ram_hint.as_ref()),
                };
                (plan, How::Prism { overrides })
            }
        };
        Ok(Prepared {
            path,
            plan,
            how,
            icon: scan.icon,
        })
    }

    async fn prepare_curseforge(&self, path: PathBuf) -> Res<Prepared> {
        let p = path.clone();
        let (info, files, bytes) = tokio::task::spawn_blocking(move || -> Res<_> {
            let raw = read_small(&p.join(CF_INSTANCE))
                .ok_or_else(|| invalid(format!("{CF_INSTANCE} is unreadable")))?;
            let info = parse_curseforge_instance(&raw)?;
            let (files, bytes) =
                walk_folder(&p, &Limits::default(), &curseforge_skip, &mut |_, _| Ok(()))?;
            Ok((info, files, bytes))
        })
        .await??;
        let folder = path
            .file_name()
            .map(|n| n.to_string_lossy().trim().to_string())
            .filter(|n| !n.is_empty())
            .unwrap_or_else(|| "CurseForge instance".to_string());
        let plan = ImportPlan {
            kind: ImportKind::Curseforge,
            name: info
                .name
                .as_deref()
                .map(clean_name)
                .filter(|n| !n.is_empty())
                .unwrap_or(folder),
            mc_version: info.mc_version.clone(),
            loader: info.loader,
            loader_version: (!info.loader_version.is_empty()).then(|| info.loader_version.clone()),
            file_count: files as u64,
            size_bytes: Some(bytes),
            ram: info.ram_hint.clone(),
            applied_ram_mb: crate::install::applied_ram_mb(info.ram_hint.as_ref()),
        };
        Ok(Prepared {
            path,
            plan,
            how: How::Curseforge,
            icon: None,
        })
    }

    /// The CurseForge app's instances at its default locations, by name.
    pub async fn curseforge_instances(&self) -> Res<Vec<CurseForgeInstance>> {
        let roots = home_dir().map(|h| curseforge_roots(&h)).unwrap_or_default();
        Ok(tokio::task::spawn_blocking(move || list_curseforge_instances(&roots)).await?)
    }

    /// May `raw` be imported? A file or folder needs a picker grant, except a
    /// CurseForge instance that `curseforge_instances` lists: the launcher
    /// found that one itself.
    fn check_import_path(&self, raw: &str) -> Res<()> {
        crate::path_grants::reject_special_path(raw)?;
        let listed = home_dir().is_some_and(|home| {
            let Ok(dir) = std::fs::canonicalize(raw) else {
                return false;
            };
            curseforge_roots(&home).iter().any(|root| {
                std::fs::canonicalize(root).is_ok_and(|r| dir.parent() == Some(r.as_path()))
            }) && std::fs::symlink_metadata(dir.join(CF_INSTANCE)).is_ok_and(|m| m.is_file())
        });
        if listed {
            return Ok(());
        }
        self.checked_in_path(raw, crate::path_grants::GrantKind::File)
    }

    /// What importing `file_path` would create. Reads the archive; changes nothing.
    pub async fn instance_import_plan(&self, file_path: String) -> Res<ImportPlan> {
        self.check_import_path(&file_path)?;
        Ok(self.prepare_import(&file_path).await?.plan)
    }

    /// Create a profile from the file. Progress goes out as
    /// `install:progress` for the new profile; a failure leaves no profile.
    pub async fn instance_import(
        &self,
        file_path: String,
        name: Option<String>,
    ) -> Res<ProfileView> {
        let _busy = self.busy_guard();
        self.check_import_path(&file_path)?;
        let mut prepared = self.prepare_import(&file_path).await?;
        let plan = prepared.plan.clone();
        let name = name
            .as_deref()
            .map(clean_name)
            .filter(|n| !n.is_empty())
            .unwrap_or_else(|| plan.name.clone());
        let mut data = json!({
            "name": name,
            "mcVersion": plan.mc_version,
            "loader": plan.loader,
            "loaderVersion": plan.loader_version.clone().unwrap_or_default(),
        });
        if let (Some(hint), Some(mb)) = (&plan.ram, plan.applied_ram_mb) {
            crate::install::ram_patch(&mut data, hint, mb);
        }
        let created = self.inner.with_store(|s| s.add_profile(&data))?;
        match self.run_import(&created, &mut prepared).await {
            Ok(()) => {
                if let Some(icon) = prepared.icon.take() {
                    self.apply_pack_logo_bytes(&created.id, icon).await;
                }
                let fresh = self.profile(&created.id)?;
                Ok(self.inner.view(&fresh))
            }
            Err(e) => {
                // A half-installed pack is worse than none.
                let _ = self.inner.with_store(|s| s.delete_profile(&created.id));
                Err(e)
            }
        }
    }

    async fn run_import(&self, profile: &Profile, prepared: &mut Prepared) -> Res<()> {
        let reporter = InstallReporter::new(&self.inner, &profile.id, "import");
        reporter.emit(0, 1, "import");
        match &prepared.how {
            How::Mrpack => {
                let progress: Arc<modrinth::ProgressFn> = {
                    let r = reporter.clone();
                    Arc::new(move |p: &modrinth::ModpackProgress| {
                        r.emit_throttled(p.done as u64, p.total as u64, &p.label);
                    })
                };
                let info = modrinth::install_pack_file(
                    &prepared.path,
                    &self.inner.paths,
                    profile,
                    Some(progress),
                    self.inner.modrinth.download_policy(),
                )
                .await?;
                self.finish_modrinth_info(profile, &reporter, info).await?;
            }
            How::Curseforge => {
                let game_dir = self.inner.paths.instance_dir(&profile.id)?;
                let from = prepared.path.clone();
                tokio::task::spawn_blocking(move || copy_curseforge_instance(&from, &game_dir))
                    .await??;
                let paths = self.inner.paths.clone();
                let snapshot = self.profile(&profile.id)?;
                let synced = tokio::task::spawn_blocking(move || {
                    mango_content::sync_profile_mods(&paths, &snapshot)
                })
                .await??;
                self.save_mods(&profile.id, &synced.mods)?;
            }
            How::Prism { overrides } => {
                let game_dir = self.inner.paths.instance_dir(&profile.id)?;
                if let Some(prefix) = overrides.clone() {
                    let path = prepared.path.clone();
                    tokio::task::spawn_blocking(move || -> Res<()> {
                        extract_zip_subtree(
                            File::open(&path)?,
                            &prefix,
                            &game_dir,
                            &Limits::default(),
                            &prism_skip,
                        )
                        .map_err(archive_err)?;
                        Ok(())
                    })
                    .await??;
                }
                let paths = self.inner.paths.clone();
                let snapshot = self.profile(&profile.id)?;
                let synced = tokio::task::spawn_blocking(move || {
                    mango_content::sync_profile_mods(&paths, &snapshot)
                })
                .await??;
                self.save_mods(&profile.id, &synced.mods)?;
            }
        }
        reporter.emit(1, 1, "done");
        Ok(())
    }
}
