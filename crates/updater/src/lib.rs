//! mango-updater: signed self-update logic, independent of Tauri.
//!
//! Flow: fetch `latest.json` -> validate -> newer? -> download with SHA-256 and
//! size check -> verify the detached Ed25519 signature over
//! `mango-update-v1|<version>|<platform key>|<sha256>` -> `Installer::stage`.
//! An unsigned or badly signed file is deleted and never staged.

mod error;
#[cfg(test)]
mod install_tests;
mod installer;
mod manifest;
mod platform;
mod platform_install;
mod state;
mod updater;
mod verify;

pub use error::{ErrorCode, Result, UpdateError};
pub use installer::{Installer, NoopInstaller};
pub use manifest::{
    PlatformEntry, UpdateManifest, UrlPolicy, DEFAULT_ALLOWED_HOSTS, MAX_UPDATE_SIZE,
    MIN_UPDATE_SIZE,
};
pub use platform::Platform;
pub use platform_install::{PlatformInstaller, ProcessSpawner, QuitFn, Spawner, Target};
pub use state::{DisabledReason, UpdateState, UpdateStatus};
pub use updater::{is_newer, Updater, UpdaterConfig, RECHECK_INTERVAL};
pub use verify::{
    mangoconfig_message, update_message, verify_bytes, verify_update_or_delete,
    UPDATE_PUBLIC_KEY_B64,
};

#[cfg(test)]
mod tests;
