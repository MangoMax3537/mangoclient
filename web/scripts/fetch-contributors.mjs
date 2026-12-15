// Writes data/contributors.json and assets/contributors/<login>.png from the repository's GitHub contributors: real people only
// (no bots, no Claude), with their GitHub name, profile link and avatar (downloaded here, so the site loads nothing from GitHub).
import { writeFileSync, mkdirSync } from 'node:fs';

const REPO = 'MangoMax3537/mangoclient';
const H = { Accept: 'application/vnd.github+json', 'User-Agent': 'mangoclient-website-build' };
const get = async (url) => { const r = await fetch(url, { headers: H }); if (!r.ok) throw new Error(`${url}: ${r.status}`); return r; };
const list = await (await get(`https://api.github.com/repos/${REPO}/contributors?per_page=100`)).json();
const people = list.filter((c) => c.type === 'User' && !/\[bot\]$|^claude|anthropic/i.test(c.login));
const dir = new URL('../public/assets/contributors/', import.meta.url);
mkdirSync(dir, { recursive: true });
const out = [];
for (const c of people) {
  const u = await (await get(c.url)).json();
  const img = Buffer.from(await (await get(`${c.avatar_url}&s=160`)).arrayBuffer());
  writeFileSync(new URL(`${c.login}.jpg`, dir), img);
  out.push({ login: c.login, name: u.name || c.login, url: c.html_url, commits: c.contributions, avatar: `/assets/contributors/${c.login}.jpg` });
}
writeFileSync(new URL('../src/data/contributors.json', import.meta.url), JSON.stringify(out, null, 2) + '\n');
console.log(`contributors: ${out.map((c) => `${c.login} (${c.commits})`).join(', ')}`);
