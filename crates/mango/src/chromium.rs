//! Chromium (CEF, the CinemaMod java-cef build MangoConfig's web screens use) for the in-game menu as the launcher's own page.
//!
//! The launcher fetches the build for this platform once, from MangoClient's own GitHub release (a mirror of CinemaMod's
//! builds, so the game talks to no third-party host), verified by SHA-512 and exact size, extracts it safely into
//! `<data>/chromium/<platform>` ([`Paths::chromium`]) and the game is pointed at it ([`crate::mangoconfig::chromium_arg`]).
//! Never blocks a launch: the first launch fetches in the background, the next one uses it.

use std::path::{Path, PathBuf};

use mango_core::Paths;
use mango_net::{download_file, DownloadOptions, Expected, FetchOptions, HostPolicy};

/// The java-cef commit of the build (CinemaMod/java-cef); its Java side is vendored into mod/src/jcef.
pub const BUILD: &str = "eaeb3d4370aa3526ee237ad1981ad59af3de4dd1";

/// MangoClient's GitHub release that mirrors CinemaMod's archives for [`BUILD`], one `<platform>.tar.gz` each.
pub const MIRROR: &str =
    "https://github.com/MangoMax3537/mangoclient/releases/download/chromium-eaeb3d4";

/// Written next to an extracted build: which build it is (a different one is fetched again).
const STAMP: &str = ".mangoclient-chromium";

/// One platform's archive: exact size and SHA-512 (checked against CinemaMod's own SHA-256 when they were pinned).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Asset {
    pub platform: &'static str,
    pub size: u64,
    pub sha512: &'static str,
}

pub const ASSETS: &[Asset] = &[
    Asset { platform: "linux_amd64", size: 128126455, sha512: "f1292f4391d7d9af18961d67da23c1c525c1339f6b8d0c2f86e93f3b9396bc42fefe452eb6bd6fa9c1f8e667e3ab1e87e8ba77f2982a6870fc845b7c75401916" },
    Asset { platform: "linux_arm64", size: 128126088, sha512: "cf585674db5dbee3c5c5fd8de0e550f95e58947da560a76103241a4083c017d06a9f3a701fbcd627cbf4de9d72943f3af94a40598a35a7f231d1d91a13cf1f4e" },
    Asset { platform: "macos_amd64", size: 121554313, sha512: "5c430a80bffa2c914fe627f03ff4d90a06e08cb4033e9309445b2d475343925b9d9d6c05f72b976825ecf7dda5ebb1ffbcf0e507f3215606eaa80c9d4b01aa42" },
    Asset { platform: "macos_arm64", size: 116480530, sha512: "58fad953eef06f0eb095fab325baa3264f3ac2e98451072517b3958fe3b28325ea0fecd07f55b2ee10b21cb6f42761aa4a2542a706eaa1fc0fa7294cf81f8f56" },
    Asset { platform: "windows_amd64", size: 124309309, sha512: "7a889d9eb904d40b5fc2389b412bf1f68138d90c9bb41efeeb6f4660be617b13e222afc58cea6215ea87ee3a3e9ce6f824347cc03d41ab35e2a887f966b1edc6" },
];

#[derive(Debug, thiserror::Error)]
pub enum ChromiumError {
    #[error("no Chromium build for this platform")]
    Unsupported,
    #[error("Chromium download failed: {0}")]
    Download(#[from] mango_net::NetError),
    #[error("Chromium archive is invalid: {0}")]
    Archive(#[from] mango_archive::ArchiveError),
    #[error("Chromium folder could not be written: {0}")]
    Io(#[from] std::io::Error),
}

/// This platform's archive, if there is a build for it.
pub fn asset() -> Option<&'static Asset> {
    let platform = Paths::chromium_platform();
    ASSETS.iter().find(|a| a.platform == platform)
}

/// Whether the current build is extracted for this platform.
pub fn installed(paths: &Paths) -> bool {
    let dir = paths.chromium();
    dir.join(Paths::chromium_marker()).exists()
        && std::fs::read_to_string(dir.join(STAMP)).is_ok_and(|s| s.trim() == BUILD)
}

/// The hosts a download may touch: GitHub and the storage it redirects release assets to.
fn policy() -> HostPolicy {
    HostPolicy::https_hosts(&[
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    ])
}

/// Fetches and extracts the build for this platform unless it is there already; the folder it is in.
pub async fn ensure(
    paths: &Paths,
    progress: Option<mango_net::ProgressFn>,
) -> Result<PathBuf, ChromiumError> {
    let asset = asset().ok_or(ChromiumError::Unsupported)?;
    let dir = paths.chromium();
    if installed(paths) {
        return Ok(dir);
    }
    let parent = dir
        .parent()
        .map(Path::to_path_buf)
        .unwrap_or_else(|| dir.clone());
    tokio::fs::create_dir_all(&parent).await?;
    let archive = parent.join(format!(".{}.tar.gz", asset.platform));
    let opts = DownloadOptions {
        expected: Expected {
            sha512: Some(asset.sha512.into()),
            size: Some(asset.size),
            ..Default::default()
        },
        progress,
        cache: None,
        fetch: FetchOptions {
            host_policy: Some(policy()),
            timeout: std::time::Duration::from_secs(120),
            ..Default::default()
        },
    };
    download_file(
        &format!("{MIRROR}/{}.tar.gz", asset.platform),
        &archive,
        &opts,
    )
    .await?;
    let staging = parent.join(format!(".{}.extracting", asset.platform));
    let (archive2, staging2, dir2) = (archive.clone(), staging.clone(), dir.clone());
    let result = tokio::task::spawn_blocking(move || extract(&archive2, &staging2, &dir2))
        .await
        .map_err(|e| ChromiumError::Io(std::io::Error::other(e)));
    let _ = tokio::fs::remove_file(&archive).await;
    if !matches!(result, Ok(Ok(()))) {
        let _ = tokio::fs::remove_dir_all(&staging).await;
    }
    result??;
    Ok(dir)
}

/// Extracts into `staging` (the archive holds one `<platform>/` folder), then swaps it in for `dir` and stamps it.
fn extract(archive: &Path, staging: &Path, dir: &Path) -> Result<(), ChromiumError> {
    if staging.exists() {
        std::fs::remove_dir_all(staging)?;
    }
    let limits = mango_archive::Limits {
        entries: 5_000,
        entry_size: 512 * 1024 * 1024,
        total_size: 1024 * 1024 * 1024,
    };
    let file = std::fs::File::open(archive)?;
    mango_archive::extract_tar_gz(std::io::BufReader::new(file), staging, &limits)?;
    let name = dir
        .file_name()
        .map(|n| n.to_os_string())
        .unwrap_or_default();
    let inner = staging.join(&name);
    if !inner.join(Paths::chromium_marker()).exists() {
        return Err(ChromiumError::Io(std::io::Error::other(
            "the archive does not hold this platform's build",
        )));
    }
    std::fs::write(inner.join(STAMP), BUILD)?;
    if dir.exists() || dir.is_symlink() {
        if dir.is_symlink() {
            std::fs::remove_file(dir)?;
        } else {
            std::fs::remove_dir_all(dir)?;
        }
    }
    std::fs::rename(&inner, dir)?;
    std::fs::remove_dir_all(staging)?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_asset_is_pinned() {
        assert!(ASSETS.len() >= 4);
        for a in ASSETS {
            assert_eq!(a.sha512.len(), 128, "{}", a.platform);
            assert!(
                a.sha512.bytes().all(|b| b.is_ascii_hexdigit()),
                "{}",
                a.platform
            );
            assert!(a.size > 50_000_000, "{}", a.platform);
        }
        assert!(
            MIRROR.starts_with("https://github.com/MangoMax3537/mangoclient/releases/download/")
        );
        assert!(policy().allows(&format!("{MIRROR}/linux_amd64.tar.gz")));
        assert!(!policy().allows("https://mcef-download.cinemamod.com/x.tar.gz"));
    }

    #[test]
    fn this_platform_has_a_build() {
        assert!(asset().is_some(), "{}", Paths::chromium_platform());
    }

    #[test]
    fn installed_needs_the_marker_and_the_stamp() {
        let tmp = tempfile::tempdir().unwrap();
        let paths = Paths::new(tmp.path());
        assert!(!installed(&paths));
        let dir = paths.chromium();
        std::fs::create_dir_all(&dir).unwrap();
        std::fs::write(dir.join(Paths::chromium_marker()), "x").unwrap();
        assert!(!installed(&paths));
        std::fs::write(dir.join(STAMP), BUILD).unwrap();
        assert!(installed(&paths));
        std::fs::write(dir.join(STAMP), "old").unwrap();
        assert!(!installed(&paths));
    }

    #[test]
    fn extract_swaps_the_platform_folder_in() {
        let tmp = tempfile::tempdir().unwrap();
        let paths = Paths::new(tmp.path());
        let dir = paths.chromium();
        let name = dir.file_name().unwrap().to_string_lossy().into_owned();
        // an archive like CinemaMod's: one <platform>/ folder holding the library
        let mut b = tar::Builder::new(Vec::new());
        let data = b"lib";
        let mut h = tar::Header::new_gnu();
        h.set_size(data.len() as u64);
        h.set_mode(0o644);
        h.set_cksum();
        b.append_data(
            &mut h,
            format!("{name}/{}", Paths::chromium_marker()),
            &data[..],
        )
        .unwrap();
        let tar = b.into_inner().unwrap();
        let mut gz = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::fast());
        std::io::Write::write_all(&mut gz, &tar).unwrap();
        let archive = tmp.path().join("a.tar.gz");
        std::fs::write(&archive, gz.finish().unwrap()).unwrap();
        // an old build in the way
        std::fs::create_dir_all(&dir).unwrap();
        std::fs::write(dir.join("stale"), "x").unwrap();
        extract(&archive, &tmp.path().join("staging"), &dir).unwrap();
        assert!(installed(&paths));
        assert!(!dir.join("stale").exists());
        assert!(!tmp.path().join("staging").exists());
    }

    /// The real archive (path in MANGO_TEST_CHROMIUM_ARCHIVE): fits the limits and lands as `chromium/<platform>`.
    #[test]
    #[ignore]
    fn real_archive_extracts() {
        let Some(archive) = std::env::var_os("MANGO_TEST_CHROMIUM_ARCHIVE") else {
            return;
        };
        let tmp = tempfile::tempdir().unwrap();
        let paths = Paths::new(tmp.path());
        let dir = paths.chromium();
        std::fs::create_dir_all(dir.parent().unwrap()).unwrap();
        extract(Path::new(&archive), &tmp.path().join("staging"), &dir).unwrap();
        assert!(installed(&paths));
    }
}
