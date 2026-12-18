//! Compiles in which MangoConfig builds this launcher version offers: the jar names in the repo's
//! `bundle/mangoconfig` (checked by scripts/check-jars.mjs). The installers no longer carry the jars; the launcher
//! fetches the one a profile needs from its own release (see `src/jars.rs`), and this list says which Minecraft
//! versions have one without asking the network. No jars (e.g. a source tree without them) = nothing to fetch.

use std::collections::BTreeMap;
use std::fmt::Write as _;
use std::path::Path;

/// `MangoConfig-<mod version>+mc<mc>.jar` -> (mod version, mc).
fn parse(name: &str) -> Option<(&str, &str)> {
    let rest = name.strip_prefix("MangoConfig-")?.strip_suffix(".jar")?;
    let (modv, mc) = rest.split_once("+mc")?;
    let ok = |s: &str| {
        !s.is_empty()
            && s.chars()
                .all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-')
    };
    (ok(modv) && ok(mc)).then_some((modv, mc))
}

fn main() {
    let manifest_dir = std::env::var("CARGO_MANIFEST_DIR").unwrap_or_default();
    let dir = Path::new(&manifest_dir).join("../../bundle/mangoconfig");
    println!("cargo:rerun-if-changed={}", dir.display());
    println!("cargo:rerun-if-changed=build.rs");

    let mut names: Vec<String> = std::fs::read_dir(&dir)
        .map(|rd| {
            rd.flatten()
                .filter_map(|e| e.file_name().into_string().ok())
                .collect()
        })
        .unwrap_or_default();
    names.sort();
    // One mod version per release: the one most jars have (check-jars refuses a mix in CI).
    let mut per_version: BTreeMap<String, usize> = BTreeMap::new();
    for n in &names {
        if let Some((v, _)) = parse(n) {
            *per_version.entry(v.to_string()).or_default() += 1;
        }
    }
    if per_version.len() > 1 {
        println!(
            "cargo:warning=bundle/mangoconfig holds more than one MangoConfig version: {:?}",
            per_version.keys().collect::<Vec<_>>()
        );
    }
    let mod_version = per_version
        .iter()
        .max_by_key(|(v, n)| (**n, (*v).clone()))
        .map(|(v, _)| v.clone())
        .unwrap_or_default();

    let mut out = String::new();
    let _ = writeln!(
        out,
        "/// MangoConfig version of the jars this launcher offers."
    );
    let _ = writeln!(out, "pub const MOD_VERSION: &str = {mod_version:?};");
    let _ = writeln!(
        out,
        "/// (Minecraft version, jar file name) of every build this launcher offers."
    );
    let _ = writeln!(out, "pub const BUILDS: &[(&str, &str)] = &[");
    for n in &names {
        if let Some((v, mc)) = parse(n) {
            if v == mod_version {
                let _ = writeln!(out, "    ({mc:?}, {n:?}),");
            }
        }
    }
    let _ = writeln!(out, "];");
    let out_dir = std::env::var("OUT_DIR").unwrap_or_default();
    if let Err(e) = std::fs::write(Path::new(&out_dir).join("mangoconfig_builds.rs"), out) {
        panic!("could not write mangoconfig_builds.rs: {e}");
    }
}
