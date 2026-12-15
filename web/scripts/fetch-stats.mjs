// Reads the public numbers and the staff list from the presence service and writes src/data/stats.json, the state the stats
// page shows before its first live poll (and if the service cannot be reached). Also stores the head of every ranked player in
// public/assets/heads, so the page never loads images from another site.
import { writeFileSync, mkdirSync, existsSync } from 'node:fs';

const API = 'https://stats.mangoclient.com';
const get = async (path) => {
  const res = await fetch(API + path, { headers: { 'User-Agent': 'mangoclient-website-build' } });
  if (!res.ok) throw new Error(`${path} answered ${res.status}`);
  return res.json();
};
const [stats, ranks] = await Promise.all([get('/v1/stats'), get('/v1/ranks')]);
writeFileSync(new URL('../src/data/stats.json', import.meta.url), JSON.stringify({ stats, ranks, at: new Date().toISOString() }, null, 2) + '\n');

const dir = new URL('../public/assets/heads/', import.meta.url);
mkdirSync(dir, { recursive: true });
let fetched = 0;
for (const list of Object.values(ranks.ranks)) {
  for (const m of list) {
    const file = new URL(`${m.uuid}.png`, dir);
    if (existsSync(file)) continue;
    const res = await fetch(`https://mc-heads.net/avatar/${m.uuid}/64`, { headers: { 'User-Agent': 'mangoclient-website-build' } });
    if (!res.ok) continue;
    writeFileSync(file, Buffer.from(await res.arrayBuffer()));
    fetched++;
  }
}
console.log(`stats: ${stats.installs} installs, ${Object.values(ranks.ranks).flat().length} ranked players, ${fetched} new heads`);
