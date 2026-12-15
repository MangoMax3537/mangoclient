// Reads the latest published GitHub release of MangoClient and writes data/release.json: version, date and every asset with its real
// size. The site never hard-codes a size or a file name; run this before a build (CI does), the file is committed as the last known state.
import { writeFileSync } from 'node:fs';

const REPO = 'MangoMax3537/mangoclient';
const res = await fetch(`https://api.github.com/repos/${REPO}/releases/latest`, { headers: { Accept: 'application/vnd.github+json', 'User-Agent': 'mangoclient-website-build' } });
if (!res.ok) throw new Error(`GitHub answered ${res.status}`);
const r = await res.json();
const assets = r.assets.map((a) => ({ name: a.name, size: a.size, url: a.browser_download_url }));
const find = (re) => assets.find((a) => re.test(a.name)) ?? null;
const builds = [
  { id: 'windows', os: 'windows', arch: 'x64', kind: 'exe', asset: find(/_x64-setup\.exe$/) },
  { id: 'mac-arm', os: 'mac', arch: 'arm64', kind: 'dmg', asset: find(/_aarch64\.dmg$/) },
  { id: 'mac-intel', os: 'mac', arch: 'x64', kind: 'dmg', asset: find(/_x64\.dmg$/) },
  { id: 'linux-appimage', os: 'linux', arch: 'x64', kind: 'appimage', asset: find(/_amd64\.AppImage$/) },
  { id: 'linux-deb', os: 'linux', arch: 'x64', kind: 'deb', asset: find(/_amd64\.deb$/) },
].filter((b) => b.asset);
const out = { version: r.tag_name.replace(/^v/, ''), tag: r.tag_name, published: r.published_at, url: r.html_url, builds, checksums: find(/SHA256SUMS/) };
writeFileSync(new URL('../src/data/release.json', import.meta.url), JSON.stringify(out, null, 2) + '\n');
console.log(`release ${out.version}: ${builds.length} builds`);
