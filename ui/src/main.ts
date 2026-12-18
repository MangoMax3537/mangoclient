import './app.css';
import { mount } from 'svelte';
import App from './App.svelte';
import ConsoleWindow from './components/ConsoleWindow.svelte';
import { installInputModality } from './lib/inputModality';
import { installSpinner } from './lib/spinner';
import { showSplashWallpaper } from './lib/splashWallpaper';

// focus rings only while the keyboard is really used (never after a mouse click)
installInputModality();
// refresh arrows and loading circles turn everywhere, also inside notched popovers
installSpinner();

// the loading screen's wallpaper (index.html): the one the launcher showed last, as early as a script can set it
showSplashWallpaper();

// The game console runs in its own window (same bundle, `?console=<profile id>`); everything else is the launcher.
const q = new URLSearchParams(location.search);
const consoleOf = q.get('console');
if (consoleOf) {
  const l = q.get('lang');
  document.title = q.get('name') ?? 'Console';
  // the loading splash (index.html) belongs to the launcher window; the console has nothing to wait for
  document.getElementById('splash')?.remove();
  mount(ConsoleWindow, { target: document.getElementById('app')!, props: { profileId: consoleOf, language: l === 'en' ? 'en' : 'de' } });
} else {
  mount(App, { target: document.getElementById('app')! });
}

// Dev only: lets the browser console and the visual checks jump to any state (tree-shaken from production builds).
if (import.meta.env.DEV) {
  void import('./lib/stores.svelte').then((m) => { (window as unknown as { __dev: unknown }).__dev = m; });
}
