//! CI helper: sign a release's `mangoconfig.json` (the on-demand MangoConfig jars).
//!
//!   MANGO_UPDATE_PRIVATE_KEY=<seed b64> \
//!   cargo run -p mango-updater --example sign_mangoconfig -- <version> <mangoconfig.json> > mangoconfig.json.sig
//!
//! Prints the base64 Ed25519 signature over
//! `mango-mangoconfig-v1|<version>|<sha256 of the file>` (see `mango_updater::mangoconfig_message`), made with the update
//! key, and checks it against the derived public key before printing. The private key is never printed.

use base64::Engine;
use ed25519_dalek::{Signer, SigningKey};
use sha2::{Digest, Sha256};

const B64: base64::engine::GeneralPurpose = base64::engine::general_purpose::STANDARD;

fn main() -> Result<(), Box<dyn std::error::Error>> {
    let mut args = std::env::args().skip(1);
    let usage = "usage: sign_mangoconfig <version> <mangoconfig.json>";
    let version = args.next().ok_or(usage)?;
    let file = args.next().ok_or(usage)?;
    // Must equal the launcher's CARGO_PKG_VERSION, which is what it verifies against.
    let version: semver::Version = version.trim_start_matches('v').parse()?;
    let bytes = std::fs::read(&file)?;
    // A quick shape check: the launcher's parser is stricter, this catches a wrong file.
    let json: serde_json::Value = serde_json::from_slice(&bytes)?;
    if json.get("modVersion").and_then(|v| v.as_str()).is_none()
        || json
            .get("jars")
            .and_then(|v| v.as_array())
            .is_none_or(Vec::is_empty)
    {
        return Err("not a mangoconfig.json (modVersion and jars expected)".into());
    }
    let seed: [u8; 32] = B64
        .decode(std::env::var("MANGO_UPDATE_PRIVATE_KEY")?.trim())?
        .try_into()
        .map_err(|_| "private key must be 32 bytes")?;
    let key = SigningKey::from_bytes(&seed);
    let message = mango_updater::mangoconfig_message(
        &version.to_string(),
        &hex::encode(Sha256::digest(&bytes)),
    );
    let sig = B64.encode(key.sign(&message).to_bytes());
    mango_updater::verify_bytes(&B64.encode(key.verifying_key().to_bytes()), &sig, &message)?;
    eprintln!("signed {file} for {version}");
    println!("{sig}");
    Ok(())
}
