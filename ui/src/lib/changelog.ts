// The release notes of the running version, from CHANGELOG.md (bundled at build time, nothing is fetched). A MangoClient section
// is followed by the MangoConfig section it ships, when there is one ("Ships MangoConfig 1.13.0 (below)").
import raw from '../../../CHANGELOG.md?raw';

export interface Notes { title: string; body: string }

export function releaseNotes(version: string, text: string = raw): Notes[] {
  const parts = text.split(/^### /m).slice(1).map((p) => {
    const nl = p.indexOf('\n');
    return { title: (nl < 0 ? p : p.slice(0, nl)).trim(), body: nl < 0 ? '' : p.slice(nl + 1).trim() };
  });
  let i = parts.findIndex((p) => p.title === `MangoClient ${version}`);
  if (i < 0) i = parts.findIndex((p) => p.title.startsWith('MangoClient '));
  if (i < 0) return [];
  const out = [parts[i]];
  for (let j = i + 1; j < parts.length && parts[j].title.startsWith('MangoConfig '); j++) out.push(parts[j]);
  return out;
}
