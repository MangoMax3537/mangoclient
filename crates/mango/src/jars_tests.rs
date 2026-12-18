use super::*;
use crate::mangoconfig::Bundle;
use base64::Engine;
use ed25519_dalek::{Signer, SigningKey};
use std::collections::HashMap;
use std::sync::atomic::{AtomicUsize, Ordering};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;

const B64: base64::engine::GeneralPurpose = base64::engine::general_purpose::STANDARD;
const LAUNCHER: &str = "2.6.0";
const MODV: &str = "1.15.0";

fn key(seed: u8) -> SigningKey {
    SigningKey::from_bytes(&[seed; 32])
}

fn jar_bytes(mc: &str) -> Vec<u8> {
    let mut v: Vec<u8> = (0..4096u32).map(|i| (i % 251) as u8).collect();
    v.extend_from_slice(mc.as_bytes());
    v
}

fn sha512_hex(b: &[u8]) -> String {
    use sha2::Sha512;
    hex::encode(Sha512::digest(b))
}

fn entry(mc: &str, data: &[u8]) -> serde_json::Value {
    serde_json::json!({
        "mc": mc,
        "file": jar_file_name(MODV, mc),
        "asset": format!("MangoConfig-{MODV}-mc{mc}.jar"),
        "size": data.len(),
        "sha512": sha512_hex(data),
    })
}

fn manifest_bytes(entries: Vec<serde_json::Value>) -> Vec<u8> {
    serde_json::to_vec_pretty(&serde_json::json!({ "modVersion": MODV, "jars": entries })).unwrap()
}

fn sign(k: &SigningKey, version: &str, bytes: &[u8]) -> String {
    let msg = mango_updater::mangoconfig_message(version, &hex::encode(Sha256::digest(bytes)));
    B64.encode(k.sign(&msg).to_bytes())
}

struct Server {
    port: u16,
    hits: Arc<Mutex<HashMap<String, usize>>>,
    total: Arc<AtomicUsize>,
}

impl Server {
    /// Serve `routes` (path -> (status, body)); anything else is 404. Counts requests per path.
    async fn start(routes: HashMap<String, (u16, Vec<u8>)>) -> Server {
        let l = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let port = l.local_addr().unwrap().port();
        let routes = Arc::new(routes);
        let hits = Arc::new(Mutex::new(HashMap::<String, usize>::new()));
        let total = Arc::new(AtomicUsize::new(0));
        let (h, t) = (hits.clone(), total.clone());
        tokio::spawn(async move {
            loop {
                let Ok((mut s, _)) = l.accept().await else {
                    return;
                };
                let (routes, h, t) = (routes.clone(), h.clone(), t.clone());
                tokio::spawn(async move {
                    let mut buf = Vec::new();
                    let mut chunk = [0u8; 1024];
                    while !buf.windows(4).any(|w| w == b"\r\n\r\n") {
                        match s.read(&mut chunk).await {
                            Ok(0) | Err(_) => return,
                            Ok(n) => buf.extend_from_slice(&chunk[..n]),
                        }
                    }
                    let head = String::from_utf8_lossy(&buf).to_string();
                    let path = head.split_whitespace().nth(1).unwrap_or("/").to_string();
                    *h.lock().unwrap().entry(path.clone()).or_default() += 1;
                    t.fetch_add(1, Ordering::SeqCst);
                    let (status, body) = routes
                        .get(&path)
                        .cloned()
                        .unwrap_or((404, b"nope".to_vec()));
                    let resp = format!(
                        "HTTP/1.1 {status} X\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",
                        body.len()
                    );
                    let _ = s.write_all(resp.as_bytes()).await;
                    let _ = s.write_all(&body).await;
                    let _ = s.shutdown().await;
                });
            }
        });
        Server { port, hits, total }
    }

    fn hits(&self, path: &str) -> usize {
        self.hits.lock().unwrap().get(path).copied().unwrap_or(0)
    }

    fn total(&self) -> usize {
        self.total.load(Ordering::SeqCst)
    }

    fn remote(&self, k: &SigningKey) -> Remote {
        remote_at(&format!("http://127.0.0.1:{}/v{LAUNCHER}", self.port), k)
    }
}

fn remote_at(base: &str, k: &SigningKey) -> Remote {
    Remote {
        base_url: base.to_string(),
        launcher_version: LAUNCHER.to_string(),
        public_key_b64: B64.encode(k.verifying_key().to_bytes()),
        mod_version: MODV.to_string(),
        builds: ["1.21.4", "1.21.11", "26.1"]
            .iter()
            .map(|mc| (mc.to_string(), jar_file_name(MODV, mc)))
            .collect(),
        fetch: FetchOptions {
            retries: 0,
            timeout: Duration::from_secs(5),
            host_policy: Some(HostPolicy::allow_all()),
            ..FetchOptions::default()
        },
    }
}

/// A release with jars for 1.21.4 and 1.21.11, signed by `signer` for `signed_for`.
fn release(
    signer: &SigningKey,
    signed_for: &str,
    tamper_jar: bool,
) -> HashMap<String, (u16, Vec<u8>)> {
    let mut routes = HashMap::new();
    let mut entries = Vec::new();
    for mc in ["1.21.4", "1.21.11"] {
        let data = jar_bytes(mc);
        entries.push(entry(mc, &data));
        let mut served = data.clone();
        if tamper_jar {
            served[10] ^= 0xff;
        }
        routes.insert(
            format!("/v{LAUNCHER}/MangoConfig-{MODV}-mc{mc}.jar"),
            (200, served),
        );
    }
    let m = manifest_bytes(entries);
    routes.insert(
        format!("/v{LAUNCHER}/{SIGNATURE_FILE}"),
        (200, sign(signer, signed_for, &m).into_bytes()),
    );
    routes.insert(format!("/v{LAUNCHER}/{MANIFEST_FILE}"), (200, m));
    routes
}

fn names(dir: &Path) -> Vec<String> {
    let mut v: Vec<String> = std::fs::read_dir(dir)
        .map(|rd| {
            rd.flatten()
                .map(|e| e.file_name().to_string_lossy().into_owned())
                .collect()
        })
        .unwrap_or_default();
    v.sort();
    v
}

#[test]
fn compiled_builds_match_the_mod_version() {
    for (mc, file) in BUILDS {
        assert_eq!(*file, jar_file_name(MOD_VERSION, mc));
    }
    let r = Remote::release("2.5.0");
    assert_eq!(
        r.base_url,
        "https://github.com/MangoMax3537/mangoclient/releases/download/v2.5.0"
    );
    assert_eq!(
        r.url(MANIFEST_FILE),
        format!("{}/mangoconfig.json", r.base_url)
    );
    assert_eq!(r.public_key_b64, mango_updater::UPDATE_PUBLIC_KEY_B64);
    assert!(r
        .fetch
        .host_policy
        .as_ref()
        .is_some_and(|p| p.allows(&r.base_url)
            && !p.allows("http://github.com/x")
            && !p.allows("https://example.com/x")));
}

#[test]
fn manifest_parses_and_selects_by_exact_version() {
    let m = Manifest::parse(&manifest_bytes(vec![
        entry("1.21", &jar_bytes("1.21")),
        entry("1.21.11", &jar_bytes("1.21.11")),
    ]))
    .unwrap();
    assert_eq!(m.mod_version, MODV);
    assert_eq!(
        m.jar("1.21.11").unwrap().file,
        "MangoConfig-1.15.0+mc1.21.11.jar"
    );
    assert_eq!(m.jar("1.21").unwrap().mc, "1.21");
    assert!(m.jar("1.21.1").is_none());
    assert!(m.jar("1.21.110").is_none());
}

#[test]
fn manifest_rejects_bad_entries() {
    let good = || entry("1.21.4", &jar_bytes("1.21.4"));
    let with = |f: &dyn Fn(&mut serde_json::Value)| {
        let mut e = good();
        f(&mut e);
        manifest_bytes(vec![e])
    };
    let cases: Vec<(&str, Vec<u8>)> = vec![
        ("not json", b"{".to_vec()),
        ("no jars", manifest_bytes(vec![])),
        ("dup", manifest_bytes(vec![good(), good()])),
        (
            "file name",
            with(&|e| e["file"] = "MangoConfig-9.9.9+mc1.21.4.jar".into()),
        ),
        (
            "traversal",
            with(&|e| e["file"] = "../MangoConfig-1.15.0+mc1.21.4.jar".into()),
        ),
        ("asset slash", with(&|e| e["asset"] = "x/y.jar".into())),
        ("asset dots", with(&|e| e["asset"] = "..jar".into())),
        (
            "asset ext",
            with(&|e| e["asset"] = "MangoConfig.exe".into()),
        ),
        ("small", with(&|e| e["size"] = 10.into())),
        ("huge", with(&|e| e["size"] = (MAX_JAR_SIZE + 1).into())),
        ("sha short", with(&|e| e["sha512"] = "abcd".into())),
        (
            "sha upper",
            with(&|e| {
                let s = e["sha512"].as_str().unwrap().to_uppercase();
                e["sha512"] = s.into();
            }),
        ),
        ("mc", with(&|e| e["mc"] = "../1.21".into())),
        ("too large", vec![b' '; MAX_MANIFEST_BYTES + 1]),
    ];
    for (why, bytes) in cases {
        assert!(
            matches!(Manifest::parse(&bytes), Err(JarError::ManifestInvalid(_))),
            "{why}"
        );
    }
    let bad_version = serde_json::to_vec(&serde_json::json!({
        "modVersion": "../x", "jars": [good()]
    }))
    .unwrap();
    assert!(Manifest::parse(&bad_version).is_err());
}

#[test]
fn signature_good_and_bad() {
    let k = key(7);
    let pk = B64.encode(k.verifying_key().to_bytes());
    let m = manifest_bytes(vec![entry("1.21.4", &jar_bytes("1.21.4"))]);
    let sig = sign(&k, LAUNCHER, &m);
    assert!(Manifest::verify(&m, &sig, LAUNCHER, &pk).is_ok());
    // trailing newline of the .sig file is fine
    assert!(Manifest::verify(&m, &format!("{sig}\n"), LAUNCHER, &pk).is_ok());
    // another key
    let other = sign(&key(8), LAUNCHER, &m);
    assert!(matches!(
        Manifest::verify(&m, &other, LAUNCHER, &pk),
        Err(JarError::SignatureInvalid)
    ));
    // signed for another launcher release
    let old = sign(&k, "2.5.0", &m);
    assert!(matches!(
        Manifest::verify(&m, &old, LAUNCHER, &pk),
        Err(JarError::SignatureInvalid)
    ));
    // tampered bytes
    let mut t = m.clone();
    let i = t.iter().position(|b| *b == b'4').unwrap();
    t[i] = b'5';
    assert!(Manifest::verify(&t, &sig, LAUNCHER, &pk).is_err());
    // an update-installer signature over the same hash is not a manifest signature
    let upd =
        mango_updater::update_message(LAUNCHER, "linux-x86_64", &hex::encode(Sha256::digest(&m)));
    let upd = B64.encode(k.sign(&upd).to_bytes());
    assert!(Manifest::verify(&m, &upd, LAUNCHER, &pk).is_err());
    assert!(Manifest::verify(&m, "garbage", LAUNCHER, &pk).is_err());
}

#[test]
fn error_codes_are_stable() {
    assert_eq!(
        JarError::SignatureInvalid.code(),
        "mangoconfig.signature_invalid"
    );
    assert_eq!(JarError::NoBuild("x".into()).code(), "mangoconfig.no_build");
    let nf = JarError::Net(NetError::Status {
        status: 404,
        url: "u".into(),
    });
    assert_eq!(nf.code(), "mangoconfig.not_found");
    let ck = JarError::Net(NetError::SizeMismatch {
        url: "u".into(),
        expected: 1,
        actual: 2,
    });
    assert_eq!(ck.code(), "mangoconfig.integrity");
}

#[tokio::test]
async fn downloads_verifies_and_then_uses_the_cache_without_network() {
    let k = key(1);
    let srv = Server::start(release(&k, LAUNCHER, false)).await;
    let tmp = tempfile::tempdir().unwrap();
    let cache = tmp.path().join("mangoconfig");
    let remote = srv.remote(&k);
    let manifests = ManifestCache::default();

    let seen = Arc::new(Mutex::new((0u64, 0u64)));
    let s2 = seen.clone();
    let progress: ProgressFn = Arc::new(move |d, t| *s2.lock().unwrap() = (d, t));
    let path = fetch(&remote, &manifests, &cache, "1.21.4", Some(progress))
        .await
        .unwrap();
    assert_eq!(path, cache.join("MangoConfig-1.15.0+mc1.21.4.jar"));
    assert_eq!(std::fs::read(&path).unwrap(), jar_bytes("1.21.4"));
    let len = jar_bytes("1.21.4").len() as u64;
    assert_eq!(*seen.lock().unwrap(), (len, len));
    assert_eq!(names(&cache), ["MangoConfig-1.15.0+mc1.21.4.jar"]);

    // a second version reuses the manifest from memory
    fetch(&remote, &manifests, &cache, "1.21.11", None)
        .await
        .unwrap();
    assert_eq!(srv.hits(&format!("/v{LAUNCHER}/{MANIFEST_FILE}")), 1);
    assert_eq!(srv.hits(&format!("/v{LAUNCHER}/{SIGNATURE_FILE}")), 1);

    // cache hit: no request at all, also with a fresh manifest cache and a dead server
    let before = srv.total();
    let dead = remote_at("http://127.0.0.1:1/v0", &k);
    let again = fetch(&dead, &ManifestCache::default(), &cache, "1.21.4", None)
        .await
        .unwrap();
    assert_eq!(again, path);
    assert_eq!(srv.total(), before);

    // the bundle sees the cached jars
    let b = Bundle::scan(&tmp.path().join("no-bundle")).with_cache(&cache, &remote.builds);
    assert_eq!(b.jar_for("1.21.4"), Some(path.as_path()));
    assert!(!b.needs_download("1.21.4"));
    assert!(b.needs_download("26.1") && b.has_build_for("26.1"));
    assert!(!b.has_build_for("1.20"));
}

#[tokio::test]
async fn hash_mismatch_is_rejected_and_leaves_nothing() {
    let k = key(2);
    let srv = Server::start(release(&k, LAUNCHER, true)).await;
    let tmp = tempfile::tempdir().unwrap();
    let cache = tmp.path().join("c");
    let e = fetch(
        &srv.remote(&k),
        &ManifestCache::default(),
        &cache,
        "1.21.4",
        None,
    )
    .await
    .unwrap_err();
    assert_eq!(e.code(), "mangoconfig.integrity", "{e}");
    assert!(names(&cache).is_empty(), "{:?}", names(&cache));
}

#[tokio::test]
async fn size_mismatch_is_rejected_and_leaves_nothing() {
    let k = key(3);
    let mut routes = release(&k, LAUNCHER, false);
    // the served jar is longer than the manifest says
    let jar = routes
        .get_mut(&format!("/v{LAUNCHER}/MangoConfig-{MODV}-mc1.21.4.jar"))
        .unwrap();
    jar.1.extend_from_slice(b"extra");
    let srv = Server::start(routes).await;
    let tmp = tempfile::tempdir().unwrap();
    let cache = tmp.path().join("c");
    let e = fetch(
        &srv.remote(&k),
        &ManifestCache::default(),
        &cache,
        "1.21.4",
        None,
    )
    .await
    .unwrap_err();
    assert_eq!(e.code(), "mangoconfig.integrity", "{e}");
    assert!(names(&cache).is_empty(), "{:?}", names(&cache));
}

#[tokio::test]
async fn bad_signature_downloads_no_jar() {
    let k = key(4);
    // signed by another key, and (second server) for another release
    for routes in [
        release(&key(5), LAUNCHER, false),
        release(&k, "2.5.0", false),
    ] {
        let srv = Server::start(routes).await;
        let tmp = tempfile::tempdir().unwrap();
        let cache = tmp.path().join("c");
        let e = fetch(
            &srv.remote(&k),
            &ManifestCache::default(),
            &cache,
            "1.21.4",
            None,
        )
        .await
        .unwrap_err();
        assert!(matches!(e, JarError::SignatureInvalid), "{e}");
        assert_eq!(
            srv.hits(&format!("/v{LAUNCHER}/MangoConfig-{MODV}-mc1.21.4.jar")),
            0
        );
        assert!(!cache.exists());
    }
}

#[tokio::test]
async fn missing_release_and_unknown_versions_fail_cleanly() {
    let k = key(6);
    let srv = Server::start(HashMap::new()).await;
    let tmp = tempfile::tempdir().unwrap();
    let e = fetch(
        &srv.remote(&k),
        &ManifestCache::default(),
        tmp.path(),
        "1.21.4",
        None,
    )
    .await
    .unwrap_err();
    assert_eq!(e.code(), "mangoconfig.not_found");
    // not offered by this launcher: no request
    let before = srv.total();
    let e = fetch(
        &srv.remote(&k),
        &ManifestCache::default(),
        tmp.path(),
        "1.8.9",
        None,
    )
    .await
    .unwrap_err();
    assert!(matches!(e, JarError::NoBuild(_)));
    assert_eq!(srv.total(), before);
    // offered by the launcher but missing in the release's manifest
    let srv = Server::start(release(&k, LAUNCHER, false)).await;
    let e = fetch(
        &srv.remote(&k),
        &ManifestCache::default(),
        tmp.path(),
        "26.1",
        None,
    )
    .await
    .unwrap_err();
    assert!(matches!(e, JarError::NoBuild(_)), "{e}");
}

#[tokio::test]
async fn other_mod_version_in_the_manifest_is_refused() {
    let k = key(9);
    let srv = Server::start(release(&k, LAUNCHER, false)).await;
    let mut r = srv.remote(&k);
    r.mod_version = "1.16.0".into();
    r.builds = [("1.21.4".to_string(), jar_file_name("1.16.0", "1.21.4"))].into();
    let tmp = tempfile::tempdir().unwrap();
    let e = fetch(&r, &ManifestCache::default(), tmp.path(), "1.21.4", None)
        .await
        .unwrap_err();
    assert!(matches!(e, JarError::VersionMismatch { .. }), "{e}");
}

#[tokio::test]
async fn older_version_jars_are_removed_after_a_download() {
    let k = key(10);
    let srv = Server::start(release(&k, LAUNCHER, false)).await;
    let tmp = tempfile::tempdir().unwrap();
    let cache = tmp.path().join("c");
    std::fs::create_dir_all(&cache).unwrap();
    for n in [
        "MangoConfig-1.14.0+mc1.21.4.jar",
        "MangoConfig-1.14.0+mc1.20.1.jar",
        "MangoConfig-1.15.0+mc1.21.4.jar.disabled",
        "MangoConfig-1.15.0+mc1.21.11.jar",
        "notes.txt",
    ] {
        std::fs::write(cache.join(n), b"old").unwrap();
    }
    // an older-version jar is never used, the current one is downloaded
    let b = Bundle::scan(&tmp.path().join("none")).with_cache(&cache, &srv.remote(&k).builds);
    assert!(b.needs_download("1.21.4"));
    fetch(
        &srv.remote(&k),
        &ManifestCache::default(),
        &cache,
        "1.21.4",
        None,
    )
    .await
    .unwrap();
    assert_eq!(
        names(&cache),
        [
            "MangoConfig-1.15.0+mc1.21.11.jar",
            "MangoConfig-1.15.0+mc1.21.4.jar",
            "notes.txt"
        ]
    );
}

#[test]
fn bundle_dir_wins_over_the_cache() {
    let tmp = tempfile::tempdir().unwrap();
    let bundle = tmp.path().join("bundle");
    let cache = tmp.path().join("cache");
    std::fs::create_dir_all(&bundle).unwrap();
    std::fs::create_dir_all(&cache).unwrap();
    std::fs::write(bundle.join("MangoConfig-1.15.0+mc1.21.4.jar"), b"dev").unwrap();
    std::fs::write(cache.join("MangoConfig-1.15.0+mc1.21.4.jar"), b"cache").unwrap();
    std::fs::write(cache.join("MangoConfig-1.15.0+mc1.21.11.jar"), b"cache").unwrap();
    let builds = remote_at("http://x", &key(1)).builds;
    let b = Bundle::scan(&bundle).with_cache(&cache, &builds);
    assert_eq!(
        b.jar_for("1.21.4"),
        Some(bundle.join("MangoConfig-1.15.0+mc1.21.4.jar").as_path())
    );
    assert_eq!(
        b.jar_for("1.21.11"),
        Some(cache.join("MangoConfig-1.15.0+mc1.21.11.jar").as_path())
    );
    assert!(b.needs_download("26.1"));
    assert_eq!(b.game_versions(), ["1.21.4", "1.21.11", "26.1"]);
}

#[test]
fn a_leftover_bundle_jar_of_another_mod_version_is_ignored() {
    // a Windows update in place leaves the previous release's bundled jars in the install folder: they must not win
    let tmp = tempfile::tempdir().unwrap();
    let bundle = tmp.path().join("bundle");
    let cache = tmp.path().join("cache");
    std::fs::create_dir_all(&bundle).unwrap();
    std::fs::create_dir_all(&cache).unwrap();
    std::fs::write(bundle.join("MangoConfig-1.14.0+mc1.21.4.jar"), b"old").unwrap();
    std::fs::write(bundle.join("MangoConfig-1.14.0+mc1.21.11.jar"), b"old").unwrap();
    std::fs::write(cache.join("MangoConfig-1.15.0+mc1.21.11.jar"), b"cache").unwrap();
    let builds = remote_at("http://x", &key(1)).builds;
    let b = Bundle::scan(&bundle).with_cache(&cache, &builds);
    assert_eq!(b.jar_for("1.21.4"), None);
    assert!(b.needs_download("1.21.4"));
    assert_eq!(
        b.jar_for("1.21.11"),
        Some(cache.join("MangoConfig-1.15.0+mc1.21.11.jar").as_path())
    );
}
