// The loading screen's wallpaper (index.html #splash): the background the launcher showed last (remembered by App.svelte), else one of the
// bundled wallpapers at random. Set by script (the window's CSP allows no inline script in index.html), faded in once it has loaded.
import { wallpapers } from './wallpapers';

export const SPLASH_KEY = 'mango.splashBackground';

/** Remembers the image the launcher shows, for the next start's loading screen. */
export function rememberSplashWallpaper(url: string): void {
  try { localStorage.setItem(SPLASH_KEY, url); } catch { /* storage off: the next start picks one at random */ }
}

export function showSplashWallpaper(doc: Document = document): void {
  const wall = doc.querySelector<HTMLElement>('#splash .wall');
  if (!wall) return;
  let url: string | null = null;
  try { url = localStorage.getItem(SPLASH_KEY); } catch { url = null; }
  const pick = () => (wallpapers.length ? wallpapers[Math.floor(Math.random() * wallpapers.length)].url : null);
  const show = (u: string | null, retry: boolean) => {
    if (!u) return;
    const img = new Image();
    img.onload = () => { wall.style.setProperty('--splash-bg', `url("${u}")`); wall.classList.add('on'); };
    // a remembered image gone (an update renamed the bundled files, a custom background deleted): one of ours instead
    img.onerror = () => { if (retry) show(pick(), false); };
    img.src = u;
  };
  show(url ?? pick(), url !== null);
}
