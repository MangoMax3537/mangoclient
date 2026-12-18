#![allow(clippy::unwrap_used)]
//! MangoConfig on demand in the launch pipeline: the jar comes from the (mock) release and lands in the instance, a
//! failure never fails the launch, and the player gets a localized notice instead of a raw error.

use crate::tests_p2::{serve, Handler, Req};
use crate::tests_p4::Sink;
use crate::*;
use base64::Engine;
use ed25519_dalek::{Signer, SigningKey};
use mango_core::Paths;
use mango_mango::jars::{jar_file_name, Remote};
use serde_json::json;
use sha2::{Digest, Sha256, Sha512};
use std::path::Path;
use std::sync::Arc;
use std::time::Duration;

const B64: base64::engine::GeneralPurpose = base64::engine::general_purpose::STANDARD;
const MODV: &str = "1.15.0";
const MC: &str = "1.21.4";
const JAR: &str = "MangoConfig-1.15.0+mc1.21.4.jar";

fn jar() -> Vec<u8> {
    (0..5000u32).map(|i| (i % 253) as u8).collect()
}

/// A release folder `/v9.9.9/` with a signed `mangoconfig.json` and the 1.21.4 jar.
fn release(key: &SigningKey) -> impl FnOnce(&str) -> Handler {
    let key = key.clone();
    move |_base: &str| -> Handler {
        let data = jar();
        let manifest = serde_json::to_vec(&json!({
            "modVersion": MODV,
            "jars": [{
                "mc": MC, "file": JAR, "asset": "MangoConfig-1.15.0-mc1.21.4.jar",
                "size": data.len(), "sha512": hex::encode(Sha512::digest(&data)),
            }]
        }))
        .unwrap();
        let msg =
            mango_updater::mangoconfig_message("9.9.9", &hex::encode(Sha256::digest(&manifest)));
        let sig = B64.encode(key.sign(&msg).to_bytes()).into_bytes();
        Arc::new(move |r: &Req| match r.path.as_str() {
            "/v9.9.9/mangoconfig.json" => (200, manifest.clone()),
            "/v9.9.9/mangoconfig.json.sig" => (200, sig.clone()),
            "/v9.9.9/MangoConfig-1.15.0-mc1.21.4.jar" => (200, data.clone()),
            _ => (404, Vec::new()),
        })
    }
}

fn remote(base: &str, key: &SigningKey) -> Remote {
    Remote {
        base_url: format!("{base}/v9.9.9"),
        launcher_version: "9.9.9".into(),
        public_key_b64: B64.encode(key.verifying_key().to_bytes()),
        mod_version: MODV.into(),
        builds: [(MC.to_string(), jar_file_name(MODV, MC))].into(),
        fetch: mango_net::FetchOptions {
            retries: 0,
            timeout: Duration::from_secs(5),
            host_policy: Some(mango_net::HostPolicy::allow_all()),
            ..mango_net::FetchOptions::default()
        },
    }
}

/// A service whose launch gets past MangoConfig and then stops at the (dead) version manifest.
fn service(root: &Path, remote: Remote, sink: Arc<Sink>) -> AppService {
    let dead = "http://127.0.0.1:1";
    let opts = ServiceOptions {
        open_folders: false,
        auto_update_check: false,
        partners: Vec::new(),
        bundle_dir: root.join("no-bundle"),
        mangoconfig_remote: Some(remote),
        manifest_url: format!("{dead}/manifest.json"),
        modrinth_api: format!("{dead}/modrinth"),
        fetch: mango_net::FetchOptions {
            retries: 0,
            timeout: Duration::from_secs(2),
            ..mango_net::FetchOptions::default()
        },
        ..ServiceOptions::default()
    };
    let svc = AppService::with_host(
        Paths::new(root.join("data")),
        sink,
        opts,
        Host::system(false),
    )
    .unwrap();
    // No Chromium, no performance mods: nothing else may reach a network.
    svc.config_set(json!({"telemetry": false, "performanceMods": false, "chromiumMenu": false}))
        .unwrap();
    let acc = svc.account_add_offline("Player_1".into()).unwrap();
    svc.account_select(acc.uuid).unwrap();
    svc
}

fn states(sink: &Sink, id: &str) -> Vec<LaunchState> {
    let mut out = Vec::new();
    for e in sink.events() {
        if let Event::LaunchState(s) = e {
            if s.profile_id == id && out.last() != Some(&s.state) {
                out.push(s.state);
            }
        }
    }
    out
}

fn notices(sink: &Sink) -> Vec<String> {
    sink.events()
        .into_iter()
        .filter_map(|e| match e {
            Event::LaunchNotice(n) => Some(n.code),
            _ => None,
        })
        .collect()
}

fn logs(sink: &Sink) -> Vec<String> {
    sink.events()
        .into_iter()
        .filter_map(|e| match e {
            Event::LaunchLog(l) => Some(l.line),
            _ => None,
        })
        .collect()
}

#[tokio::test]
async fn the_jar_is_downloaded_once_and_injected() {
    let key = SigningKey::from_bytes(&[3; 32]);
    let (base, seen) = serve(release(&key)).await;
    let tmp = tempfile::tempdir().unwrap();
    let sink = Arc::new(Sink::default());
    let svc = service(tmp.path(), remote(&base, &key), sink.clone());
    let p = svc
        .profile_create("F".into(), MC.into(), "fabric".into(), None)
        .unwrap();
    assert!(p.mango_config_supported && p.mango_config_active);

    // the launch itself fails later (dead version manifest), after MangoConfig
    assert!(svc.game_launch(p.id.clone(), None).await.is_err());
    assert!(states(&sink, &p.id).contains(&LaunchState::Java));
    let mods = svc.paths().instance_dir(&p.id).unwrap().join("mods");
    assert_eq!(std::fs::read(mods.join(JAR)).unwrap(), jar());
    assert_eq!(
        std::fs::read(svc.paths().mangoconfig_cache().join(JAR)).unwrap(),
        jar()
    );
    assert!(sink.events().iter().any(|e| matches!(e,
        Event::LaunchProgress(pr) if pr.phase == ProgressPhase::Mangoconfig && pr.done == pr.total && pr.total > 0)));
    assert!(notices(&sink).is_empty());

    // the next launch takes the jar from the cache: no request to the release
    let before = seen.lock().unwrap().len();
    std::fs::remove_file(mods.join(JAR)).unwrap();
    assert!(svc.game_launch(p.id.clone(), None).await.is_err());
    assert_eq!(seen.lock().unwrap().len(), before);
    assert!(mods.join(JAR).is_file());
}

#[tokio::test]
async fn a_failed_download_never_stops_the_launch() {
    let key = SigningKey::from_bytes(&[4; 32]);
    // nothing published: every request is a 404
    let (base, _seen) = serve(|_: &str| -> Handler { Arc::new(|_: &Req| (404, Vec::new())) }).await;
    let tmp = tempfile::tempdir().unwrap();
    let sink = Arc::new(Sink::default());
    let svc = service(tmp.path(), remote(&base, &key), sink.clone());
    let p = svc
        .profile_create("F".into(), MC.into(), "fabric".into(), None)
        .unwrap();
    let mods = svc.paths().instance_dir(&p.id).unwrap().join("mods");
    std::fs::create_dir_all(&mods).unwrap();
    // an older build must not stay behind (two jars, one mod id)
    std::fs::write(mods.join("MangoConfig-1.14.0+mc1.21.4.jar"), b"old").unwrap();

    let err = svc.game_launch(p.id.clone(), None).await.unwrap_err();
    assert!(!err.code.contains("mangoconfig"), "{}", err.code);
    assert!(states(&sink, &p.id).contains(&LaunchState::Java));
    assert_eq!(notices(&sink), ["mangoconfig_unavailable"]);
    assert!(
        logs(&sink)
            .iter()
            .any(|l| l.contains("MangoConfig: not available (mangoconfig.not_found)")),
        "{:?}",
        logs(&sink)
    );
    assert!(std::fs::read_dir(&mods).unwrap().next().is_none());
    assert!(!svc.paths().mangoconfig_cache().join(JAR).exists());

    // a bad signature is the same: no jar, a notice, the launch goes on
    let other = SigningKey::from_bytes(&[5; 32]);
    let (base2, seen2) = serve(release(&other)).await;
    let sink2 = Arc::new(Sink::default());
    let tmp2 = tempfile::tempdir().unwrap();
    let svc2 = service(tmp2.path(), remote(&base2, &key), sink2.clone());
    let p2 = svc2
        .profile_create("F".into(), MC.into(), "quilt".into(), None)
        .unwrap();
    assert!(svc2.game_launch(p2.id.clone(), None).await.is_err());
    assert_eq!(notices(&sink2), ["mangoconfig_unavailable"]);
    assert!(seen2
        .lock()
        .unwrap()
        .iter()
        .all(|r| !r.path.ends_with(".jar")));

    // offline, the copy already in the instance (an earlier download) is kept, without a notice
    std::fs::write(mods.join(JAR), b"earlier download").unwrap();
    let sink3 = Arc::new(Sink::default());
    let svc3 = service(tmp.path(), remote(&base, &key), sink3.clone());
    assert!(svc3.game_launch(p.id.clone(), None).await.is_err());
    assert!(notices(&sink3).is_empty());
    assert_eq!(std::fs::read(mods.join(JAR)).unwrap(), b"earlier download");
}

#[tokio::test]
async fn versions_without_a_build_and_switched_off_profiles_fetch_nothing() {
    let key = SigningKey::from_bytes(&[6; 32]);
    let (base, seen) = serve(release(&key)).await;
    let tmp = tempfile::tempdir().unwrap();
    let sink = Arc::new(Sink::default());
    let svc = service(tmp.path(), remote(&base, &key), sink.clone());
    let off = svc
        .profile_create("Off".into(), MC.into(), "fabric".into(), None)
        .unwrap();
    svc.profile_update(off.id.clone(), json!({"mangoConfig": false}))
        .await
        .unwrap();
    let forge = svc
        .profile_create("Forge".into(), MC.into(), "forge".into(), None)
        .unwrap();
    let old = svc
        .profile_create("Old".into(), "1.8.9".into(), "fabric".into(), None)
        .unwrap();
    assert!(!old.mango_config_supported && !forge.mango_config_supported);
    for id in [&off.id, &forge.id, &old.id] {
        let _ = svc.game_launch(id.clone(), None).await;
    }
    assert!(seen.lock().unwrap().is_empty());
    assert!(notices(&sink).is_empty());
}
