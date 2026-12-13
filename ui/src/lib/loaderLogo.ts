// Official loader logos, dropped into src/assets/loaders/ as <loader>.svg or <loader>.png (see ATTRIBUTIONS.md). Missing ones return null.
import type { Component } from 'svelte';
import LoaderIcon from '../components/LoaderIcon.svelte';

const files = import.meta.glob('../assets/loaders/*.{svg,png}', { eager: true, query: '?url', import: 'default' }) as Record<string, string>;

export function loaderLogo(loader: string): string | null {
  for (const [path, url] of Object.entries(files)) if (path.replace(/^.*\//, '').replace(/\.\w+$/, '') === loader) return url;
  return null;
}

/** Display name: "NeoForge", "Fabric", or the localized "Vanilla". */
export const loaderTitle = (l: string, vanilla: string): string => (l === 'vanilla' ? vanilla : l === 'neoforge' ? 'NeoForge' : l ? l[0].toUpperCase() + l.slice(1) : l);

// A loader's icon as a component for menus and dropdowns (they render `<icon size weight />`).
const cache = new Map<string, Component<any>>(); // eslint-disable-line @typescript-eslint/no-explicit-any
export function loaderIconFor(loader: string): Component<any> { // eslint-disable-line @typescript-eslint/no-explicit-any
  let c = cache.get(loader);
  if (!c) {
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    c = ((anchor: any, props: any) => (LoaderIcon as any)(anchor, { get size() { return props.size; }, loader })) as Component<any>;
    cache.set(loader, c);
  }
  return c;
}
