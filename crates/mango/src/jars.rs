//! MangoConfig jars on demand.
//!
//! The installers no longer carry the ~30 MangoConfig jars. Each launcher version fetches the one a profile needs from
//! its own GitHub release (`v<launcher version>`):
//!
//! 1. `mangoconfig.json` and its detached signature `mangoconfig.json.sig`: base64 Ed25519 over
//!    `mango-mangoconfig-v1|<launcher version>|<sha256 of mangoconfig.json>` ([`mango_updater::mangoconfig_message`]),
//!    made with the update key and checked against the compiled-in public key. Kept in memory for [`MANIFEST_TTL`].
//! 2. The jar named there, verified by SHA-512 and exact size ([`mango_net::download_file`], temp file removed on
//!    failure), into `<data>/mangoconfig/` ([`mango_core::Paths::mangoconfig_cache`]) under its instance name.
//!
//! Which Minecraft versions have a build ([`BUILDS`], [`MOD_VERSION`]) is compiled in from `bundle/mangoconfig`
//! (build.rs), so the UI and the vanilla -> Fabric switch know it without the network. The cache keeps only the jars of
//! the current mod version: older ones are ignored and deleted after the next successful download. Local jars (the dev
//! bundle dir, `MANGO_BUNDLE_DIR`) always win over the cache, see [`crate::mangoconfig::Bundle::with_cache`].

use std::collections::{BTreeMap, BTreeSet};
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use mango_net::{
    download_file, get_bytes, DownloadOptions, Expected, FetchOptions, HostPolicy, NetError,
    ProgressFn,
};
use serde::Deserialize;
use sha2::{Digest, Sha256};

include!(concat!(env!("OUT_DIR"), "/mangoconfig_builds.rs"));

/// MangoClient's GitHub releases; the launcher reads only the one of its own version.
pub const RELEASES: &str = "https://github.com/MangoMax3537/mangoclient/releases/download";
pub const MANIFEST_FILE: &str = "mangoconfig.json";
pub const SIGNATURE_FILE: &str = "mangoconfig.json.sig";
/// Largest manifest / signature we read.
pub const MAX_MANIFEST_BYTES: usize = 256 * 1024;
const MAX_SIGNATURE_BYTES: usize = 1024;
/// Bounds for one jar (bytes).
pub const MIN_JAR_SIZE: u64 = 1024;
pub const MAX_JAR_SIZE: u64 = 128 * 1024 * 1024;
/// How long a verified manifest is reused without asking GitHub again.
pub const MANIFEST_TTL: Duration = Duration::from_secs(10 * 60);

#[derive(Debug, thiserror::Error)]
pub enum JarError {
    #[error("no MangoConfig build for Minecraft {0}")]
    NoBuild(String),
    #[error("invalid mangoconfig.json: {0}")]
    ManifestInvalid(String),
    #[error("mangoconfig.json is not signed with the MangoClient key")]
    SignatureInvalid,
    #[error("mangoconfig.json is for MangoConfig {found}, this launcher expects {expected}")]
    VersionMismatch { expected: String, found: String },
    #[error("MangoConfig download failed: {0}")]
    Net(#[from] NetError),
    #[error("MangoConfig cache could not be written: {0}")]
    Io(#[from] std::io::Error),
}

impl JarError {
    /// Stable code for logs and the UI.
    pub fn code(&self) -> &'static str {
        match self {
            JarError::NoBuild(_) => "mangoconfig.no_build",
            JarError::ManifestInvalid(_) => "mangoconfig.manifest_invalid",
            JarError::SignatureInvalid => "mangoconfig.signature_invalid",
            JarError::VersionMismatch { .. } => "mangoconfig.version_mismatch",
            JarError::Net(NetError::Status { status: 404, .. }) => "mangoconfig.not_found",
            JarError::Net(NetError::Request { .. } | NetError::Timeout { .. }) => {
                "mangoconfig.offline"
            }
            JarError::Net(
                NetError::ChecksumMismatch { .. }
                | NetError::SizeMismatch { .. }
                | NetError::AdvertisedSizeMismatch { .. }
                | NetError::Oversized { .. },
            ) => "mangoconfig.integrity",
            JarError::Net(_) => "mangoconfig.download",
            JarError::Io(_) => "mangoconfig.io",
        }
    }
}

/// One jar of `mangoconfig.json`.
#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct JarEntry {
    /// Exact Minecraft version.
    pub mc: String,
    /// Name in the instance (and the cache): `MangoConfig-<modVersion>+mc<mc>.jar`.
    pub file: String,
    /// Release asset name (GitHub rewrites `+`, so the asset has its own name).
    pub asset: String,
    pub size: u64,
    /// Lowercase hex SHA-512.
    pub sha512: String,
}

/// `mangoconfig.json` of a release.
#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Manifest {
    pub mod_version: String,
    pub jars: Vec<JarEntry>,
}

fn version_like(s: &str) -> bool {
    !s.is_empty()
        && s.len() <= 64
        && s.chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-')
        && !s.starts_with(['.', '-'])
        && !s.contains("..")
}

fn asset_name_ok(s: &str) -> bool {
    s.len() <= 200
        && s.ends_with(".jar")
        && !s.starts_with(['.', '-'])
        && !s.contains("..")
        && s.chars()
            .all(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '-' | '_'))
}

impl Manifest {
    /// Strict parse: every entry must be well formed (one bad entry rejects the whole file: fail closed).
    pub fn parse(bytes: &[u8]) -> Result<Manifest, JarError> {
        let bad = |why: String| JarError::ManifestInvalid(why);
        if bytes.len() > MAX_MANIFEST_BYTES {
            return Err(bad("too large".into()));
        }
        let m: Manifest = serde_json::from_slice(bytes).map_err(|e| bad(e.to_string()))?;
        if !version_like(&m.mod_version) {
            return Err(bad("bad modVersion".into()));
        }
        if m.jars.is_empty() {
            return Err(bad("no jars".into()));
        }
        let mut seen = BTreeSet::new();
        for j in &m.jars {
            if !version_like(&j.mc) {
                return Err(bad("bad Minecraft version".into()));
            }
            if !seen.insert(j.mc.as_str()) {
                return Err(bad(format!("two jars for {}", j.mc)));
            }
            if j.file != jar_file_name(&m.mod_version, &j.mc) {
                return Err(bad(format!("unexpected jar name for {}", j.mc)));
            }
            if !asset_name_ok(&j.asset) {
                return Err(bad(format!("unsafe asset name for {}", j.mc)));
            }
            if !(MIN_JAR_SIZE..=MAX_JAR_SIZE).contains(&j.size) {
                return Err(bad(format!("size out of bounds for {}", j.mc)));
            }
            if j.sha512.len() != 128
                || !j.sha512.chars().all(|c| matches!(c, '0'..='9' | 'a'..='f'))
            {
                return Err(bad(format!(
                    "sha512 must be 128 lowercase hex chars for {}",
                    j.mc
                )));
            }
        }
        Ok(m)
    }

    /// Check the detached signature over [`mango_updater::mangoconfig_message`] first, then parse.
    pub fn verify(
        bytes: &[u8],
        signature_b64: &str,
        launcher_version: &str,
        public_key_b64: &str,
    ) -> Result<Manifest, JarError> {
        let sha = hex::encode(Sha256::digest(bytes));
        let message = mango_updater::mangoconfig_message(launcher_version, &sha);
        mango_updater::verify_bytes(public_key_b64, signature_b64.trim(), &message)
            .map_err(|_| JarError::SignatureInvalid)?;
        Manifest::parse(bytes)
    }

    pub fn jar(&self, mc: &str) -> Option<&JarEntry> {
        self.jars.iter().find(|j| j.mc == mc)
    }
}

/// `MangoConfig-<mod version>+mc<mc>.jar`.
pub fn jar_file_name(mod_version: &str, mc: &str) -> String {
    format!("MangoConfig-{mod_version}+mc{mc}.jar")
}

/// GitHub and the storage it redirects release assets to.
pub fn github_policy() -> HostPolicy {
    HostPolicy::https_hosts(&[
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    ])
}

/// Where this launcher's jars come from. Injectable for tests and mirrors.
#[derive(Debug, Clone)]
pub struct Remote {
    /// The release folder: `<RELEASES>/v<launcher version>`, no trailing slash.
    pub base_url: String,
    /// Bound into the signature: a manifest of another release does not verify.
    pub launcher_version: String,
    /// Base64 Ed25519 key the manifest must be signed with.
    pub public_key_b64: String,
    /// The only MangoConfig version this launcher accepts (and keeps in the cache).
    pub mod_version: String,
    /// Minecraft version -> jar name, the builds the release has.
    pub builds: BTreeMap<String, String>,
    pub fetch: FetchOptions,
}

impl Remote {
    /// The launcher's own release on GitHub with the compiled-in builds and the update key.
    pub fn release(launcher_version: &str) -> Remote {
        Remote {
            base_url: format!("{RELEASES}/v{launcher_version}"),
            launcher_version: launcher_version.to_string(),
            public_key_b64: mango_updater::UPDATE_PUBLIC_KEY_B64.to_string(),
            mod_version: MOD_VERSION.to_string(),
            builds: BUILDS
                .iter()
                .map(|(mc, file)| (mc.to_string(), file.to_string()))
                .collect(),
            fetch: FetchOptions {
                retries: 2,
                timeout: Duration::from_secs(30),
                host_policy: Some(github_policy()),
                ..FetchOptions::default()
            },
        }
    }

    /// The jar name for `mc`, when this launcher has a build for it.
    pub fn file_for(&self, mc: &str) -> Option<&str> {
        self.builds.get(mc).map(String::as_str)
    }

    fn url(&self, name: &str) -> String {
        format!("{}/{name}", self.base_url.trim_end_matches('/'))
    }
}

/// The verified manifest, reused for [`MANIFEST_TTL`]. Only successes are kept.
#[derive(Debug, Default)]
pub struct ManifestCache {
    slot: Mutex<Option<(Instant, Arc<Manifest>)>>,
}

impl ManifestCache {
    fn fresh(&self) -> Option<Arc<Manifest>> {
        let slot = self.slot.lock().unwrap_or_else(|e| e.into_inner());
        slot.as_ref()
            .filter(|(at, _)| at.elapsed() < MANIFEST_TTL)
            .map(|(_, m)| Arc::clone(m))
    }

    /// The release's manifest: signature checked, parsed strictly and for this launcher's mod version.
    pub async fn get(&self, remote: &Remote) -> Result<Arc<Manifest>, JarError> {
        if let Some(m) = self.fresh() {
            return Ok(m);
        }
        let bytes = get_bytes(&remote.url(MANIFEST_FILE), &remote.fetch).await?;
        if bytes.len() > MAX_MANIFEST_BYTES {
            return Err(JarError::ManifestInvalid("too large".into()));
        }
        let sig = get_bytes(&remote.url(SIGNATURE_FILE), &remote.fetch).await?;
        if sig.len() > MAX_SIGNATURE_BYTES {
            return Err(JarError::SignatureInvalid);
        }
        let sig = String::from_utf8(sig).map_err(|_| JarError::SignatureInvalid)?;
        let m = Manifest::verify(
            &bytes,
            &sig,
            &remote.launcher_version,
            &remote.public_key_b64,
        )?;
        if m.mod_version != remote.mod_version {
            return Err(JarError::VersionMismatch {
                expected: remote.mod_version.clone(),
                found: m.mod_version,
            });
        }
        let m = Arc::new(m);
        *self.slot.lock().unwrap_or_else(|e| e.into_inner()) =
            Some((Instant::now(), Arc::clone(&m)));
        Ok(m)
    }
}

/// A finished cache file (written by an atomic rename after verification).
fn cached(path: &Path) -> bool {
    std::fs::metadata(path).is_ok_and(|m| m.is_file() && m.len() > 0)
}

/// The jar for `mc` in `cache_dir`: from the cache when it is there (no network), else downloaded and verified. After a
/// download, jars of other mod versions are removed from the cache.
pub async fn fetch(
    remote: &Remote,
    manifests: &ManifestCache,
    cache_dir: &Path,
    mc: &str,
    progress: Option<ProgressFn>,
) -> Result<PathBuf, JarError> {
    let file = remote
        .file_for(mc)
        .ok_or_else(|| JarError::NoBuild(mc.to_string()))?;
    let dest = cache_dir.join(file);
    if cached(&dest) {
        return Ok(dest);
    }
    let manifest = manifests.get(remote).await?;
    let entry = manifest
        .jar(mc)
        .ok_or_else(|| JarError::NoBuild(mc.to_string()))?;
    if entry.file != file {
        return Err(JarError::ManifestInvalid(format!(
            "unexpected jar name for {mc}"
        )));
    }
    tokio::fs::create_dir_all(cache_dir).await?;
    let opts = DownloadOptions {
        expected: Expected {
            sha512: Some(entry.sha512.clone()),
            size: Some(entry.size),
            ..Expected::default()
        },
        progress,
        cache: None,
        fetch: remote.fetch.clone(),
    };
    download_file(&remote.url(&entry.asset), &dest, &opts).await?;
    prune(cache_dir, &remote.mod_version);
    Ok(dest)
}

/// Delete every MangoConfig jar in `cache_dir` that is not of `mod_version`. Returns how many were removed; a file that
/// cannot be removed now is left for the next time.
pub fn prune(cache_dir: &Path, mod_version: &str) -> usize {
    let keep = format!("MangoConfig-{mod_version}+mc");
    let Ok(rd) = std::fs::read_dir(cache_dir) else {
        return 0;
    };
    let mut removed = 0;
    for entry in rd.flatten() {
        let name = entry.file_name();
        let Some(name) = name.to_str() else { continue };
        if !crate::mangoconfig::is_own_jar(name) {
            continue;
        }
        let current = name.starts_with(&keep) && name.ends_with(".jar");
        if !current
            && entry.file_type().is_ok_and(|t| t.is_file())
            && std::fs::remove_file(entry.path()).is_ok()
        {
            removed += 1;
        }
    }
    removed
}

#[cfg(test)]
#[path = "jars_tests.rs"]
mod tests;
