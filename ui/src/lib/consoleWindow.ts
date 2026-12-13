// The game console lives in its own window. The console buffers are in the main window (they are fed by the launch events), so the two
// webviews talk over Tauri events: the main window answers a backlog request and forwards every new line; the console window can clear.
//   main -> console:  console:line {profileId, line}, console:clear {profileId}, console:backlog {profileId, lines}
//   console -> main:  console:request {profileId}, console:clear-request {profileId}
import { inTauri } from './api';
import { clearConsole, consoleHooks, consoleWin, consoles, lang, t, type ConsoleLine } from './stores.svelte';
import type { Lang } from './i18n';

export const consoleLabel = (profileId: string): string => `console-${profileId}`;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Main window: answers the console window and mirrors new lines to it. Returns a cleanup. */
export async function startConsoleBridge(): Promise<() => void> {
  if (!inTauri()) return () => {};
  const { emit, listen } = await import('@tauri-apps/api/event');
  consoleHooks.line = (profileId, l) => { void emit('console:line', { profileId, line: l }); };
  consoleHooks.clear = (profileId) => { void emit('console:clear', { profileId }); };
  const offs = await Promise.all([
    listen<{ profileId: string }>('console:request', (e) => {
      const profileId = e.payload.profileId;
      void emit('console:backlog', { profileId, lines: consoles[profileId] ?? [] });
    }),
    listen<{ profileId: string }>('console:clear-request', (e) => clearConsole(e.payload.profileId)),
  ]);
  return () => { consoleHooks.line = undefined; consoleHooks.clear = undefined; for (const o of offs) o(); };
}

/** Opens the console window of an instance, or brings it to the front when it is already open. */
export async function openConsole(profileId: string, name: string): Promise<void> {
  if (!UUID.test(profileId)) return;
  const q = new URLSearchParams({ console: profileId, lang: lang(), name });
  if (!inTauri()) { window.open(`${location.pathname}?${q}`, `mango-console-${profileId}`, 'popup,width=900,height=560'); return; }
  const { WebviewWindow } = await import('@tauri-apps/api/webviewWindow');
  const label = consoleLabel(profileId);
  const open = await WebviewWindow.getByLabel(label).catch(() => null);
  if (open) { await open.unminimize().catch(() => {}); await open.setFocus().catch(() => {}); return; }
  const win = new WebviewWindow(label, {
    url: `index.html?${q}`, title: `${t('console.title')}: ${name}`, width: 900, height: 560, minWidth: 480, minHeight: 260, center: true,
  });
  void win.once('tauri://error', (e) => console.warn('[console] window could not be opened', e.payload));
}

/** Console window: fills the local buffer from the main window (backlog first, then live lines). Returns a cleanup. */
export async function attachConsoleWindow(profileId: string, language: Lang): Promise<() => void> {
  consoleWin.lang = language;
  const { emit, listen } = await import('@tauri-apps/api/event');
  const mine = (e: { payload: { profileId: string } }) => e.payload.profileId === profileId;
  const offs = await Promise.all([
    listen<{ profileId: string; lines: ConsoleLine[] }>('console:backlog', (e) => { if (mine(e)) consoles[profileId] = e.payload.lines; }),
    listen<{ profileId: string; line: ConsoleLine }>('console:line', (e) => { if (mine(e)) (consoles[profileId] ??= []).push(e.payload.line); }),
    listen<{ profileId: string }>('console:clear', (e) => { if (mine(e)) consoles[profileId] = []; }),
  ]);
  void emit('console:request', { profileId });
  return () => { for (const o of offs) o(); };
}
