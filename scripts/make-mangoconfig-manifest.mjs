#!/usr/bin/env node
// Writes the release's mangoconfig.json and copies the MangoConfig jars under their release asset names, so the
// launcher can fetch the one jar a profile needs instead of the installer carrying all of them.
//
//   node scripts/make-mangoconfig-manifest.mjs <bundle-dir> <out-dir>
//
// <out-dir>/mangoconfig.json:
//   { "modVersion": "1.15.0",
//     "jars": [ { "mc": "1.21.11", "file": "MangoConfig-1.15.0+mc1.21.11.jar",
//                 "asset": "MangoConfig-1.15.0-mc1.21.11.jar", "size": 123, "sha512": "<hex>" }, ... ] }
// `file` is the name the jar gets in an instance; `asset` is the release asset name (GitHub rewrites "+" in asset
// names, so the asset uses "-"). The release workflow signs the file (mangoconfig.json.sig, see
// crates/updater/examples/sign_mangoconfig.rs). check-jars.mjs has already checked that the set is complete.
import { createHash } from 'node:crypto';
import { copyFileSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const [bundleDir, outDir] = process.argv.slice(2);
if (!bundleDir || !outDir) {
  console.error('usage: make-mangoconfig-manifest.mjs <bundle-dir> <out-dir>');
  process.exit(2);
}

const NAME = /^MangoConfig-([0-9A-Za-z.-]+)\+mc([0-9A-Za-z.-]+)\.jar$/;
const jars = [];
const versions = new Set();
for (const file of readdirSync(bundleDir).sort()) {
  const m = NAME.exec(file);
  if (!m) continue;
  const [, modVersion, mc] = m;
  versions.add(modVersion);
  const bytes = readFileSync(join(bundleDir, file));
  jars.push({
    mc,
    file,
    asset: `MangoConfig-${modVersion}-mc${mc}.jar`,
    size: bytes.length,
    sha512: createHash('sha512').update(bytes).digest('hex'),
  });
}
if (!jars.length) {
  console.error(`no MangoConfig jars in ${bundleDir}`);
  process.exit(1);
}
if (versions.size !== 1) {
  console.error(`more than one mod version in ${bundleDir}: ${[...versions].join(', ')}`);
  process.exit(1);
}
if (new Set(jars.map((j) => j.mc)).size !== jars.length) {
  console.error('two jars for one Minecraft version');
  process.exit(1);
}

mkdirSync(outDir, { recursive: true });
for (const j of jars) copyFileSync(join(bundleDir, j.file), join(outDir, j.asset));
const manifest = { modVersion: [...versions][0], jars };
writeFileSync(join(outDir, 'mangoconfig.json'), `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`mangoconfig.json: ${jars.length} jars for MangoConfig ${manifest.modVersion}`);
