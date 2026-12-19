import { untrack } from 'svelte';
import { api as defaultApi, inTauri, toAppError, type Api, type Unlisten } from './api';
import { NavHistory, type NavSnapshot } from './history';
import { INITIAL_WIN, type WinState } from './titlebar';
import { currentPlatform, type Platform } from './platform';
import { classifyLoginError, isAllowedExternalUrl, type LoginErrorInfo } from './auth';
import { runSteps, type RunStep } from './install';
import { SERVER_SORTS, joinPlan, type ServerSort } from './serverList';
import { listenDropped } from './drop';
import { DEFAULT_LANG, hasKey, plural, translate, type Key, type Lang, type PluralKey, type Vars } from './i18n';
import type {
  AppState, BlockIconsStatus, Config, ConfigPatch, ProfilePatch, PanoramaSet, InstallProgressEvent, LaunchProgressEvent, LaunchState, LogLevel, ProfileView, ProjectHit, ProjectType, PublicAccount,
  RamLimitsView, ServerEntry, ServerStatus, UpdateInfo, UpdateStatus,
} from './types';

export const CONSOLE_CAP = 800;

export const LAUNCH_STAGES = ['preparing', 'java', 'loader', 'downloading', 'account', 'launching', 'running'] as const;
export type Stage = (typeof LAUNCH_STAGES)[number];

export interface ConsoleLine { id: number; line: string; level: LogLevel }
export interface LaunchInfo {
  state: LaunchState | 'idle';
  progress: LaunchProgressEvent | null;
  /** 0..1 within the current stage, from launch:progress: the "java" stage (Java download) and the "downloading" stage. */
  downloadFraction: number;
}

export const app = $state({
  ready: false,
  version: '',
  config: null as Config | null,
  profiles: [] as ProfileView[],
  accounts: [] as PublicAccount[],
  totalRamMb: 0,
  defaultRamMb: 4096,
  ramLimits: { minMb: 1024, maxMb: 8192, totalMb: 16384 } as RamLimitsView,
  rootDir: '',
  /** Running as a Linux AppImage: the setup and Settings offer the menu entry. */
  desktopIntegrationAvailable: false,
  error: null as { code: string; message: string } | null,
});

export const launches = $state<Record<string, LaunchInfo>>({});
/** Stop was pressed and the instance has not reported stopped yet: the button says so at once. */
export const stopping = $state<Record<string, boolean>>({});
export const consoles = $state<Record<string, ConsoleLine[]>>({});
export type View = 'home' | 'library' | 'discover' | 'servers' | 'skins' | 'stats' | 'settings' | 'profile';
export type ProfileTab = 'overview' | 'mods' | 'shaders' | 'resourcepacks' | 'datapacks' | 'media' | 'backups' | 'logs' | 'settings';
/** The profile tab that lists a content type (a modpack has none: it is an instance of its own). */
export const tabForType = (type: ProjectType): ProfileTab =>
  type === 'shader' ? 'shaders' : type === 'resourcepack' ? 'resourcepacks' : type === 'datapack' ? 'datapacks' : type === 'mod' ? 'mods' : 'overview';
export const nav = $state({
  view: 'home' as View, newProfile: false, accounts: false,
  /** "Create new instance for this": New profile opens with a compatible loader/version and starts the install afterwards. */
  newProfilePrefill: null as { name?: string; loader?: ProfileView['loader']; mcVersion?: string; then?: FlowProject } | null,
  /** Profile page target and tab. */
  profileId: null as string | null, profileTab: 'overview' as ProfileTab,
  /** Discover scope: the profile content is installed into (null = no scope), and the initial project type. */
  discoverProfile: null as string | null, discoverType: 'mod' as ProjectType,
  /** A project to open in Discover's side panel once it shows (from a creator's profile elsewhere). */
  discoverHit: null as ProjectHit | null,
  /** Instance whose icon / background picker is open (mounted once in App). */
  iconPicker: null as string | null, backgroundPicker: null as string | null,
  /** The Mods tab picks this up once as its search text (crash cause "related mods" link there). */
  contentQuery: null as string | null,
  /** Where the profile page was opened from: its back button goes there (Home or the Library). */
  profileFrom: 'library' as 'home' | 'library',
});
export const openIconPicker = (id: string): void => { nav.iconPicker = id; };
export const openBackgroundPicker = (id: string): void => { nav.backgroundPicker = id; };

/* ---- Part 6 + 7: block gallery and panoramas ---- */
export const blocks = $state({ status: null as BlockIconsStatus | null, requested: false });
/** `undefined` = not asked yet, `null` = nothing extracted yet. */
export const panoramas = $state<Record<string, PanoramaSet | null | undefined>>({});
const panoramaAsked = new Set<string>();
export async function loadPanorama(id: string, force = false): Promise<void> {
  if (!force && panoramaAsked.has(id)) return;
  panoramaAsked.add(id);
  try { panoramas[id] = await currentApi.panoramaForProfile({ id }); } catch { panoramas[id] = null; }
}
export function applyBlocksStatus(s: BlockIconsStatus): void {
  const wasReady = blocks.status?.state === 'ready';
  blocks.status = s;
  if (s.state === 'ready' && !wasReady) void refresh(); // `autoBlock` is filled in once the gallery is ready
}
/** Starts the extraction silently once per session (when the app has instances and the gallery is missing). */
export async function prepareBlocks(force = false): Promise<void> {
  try {
    blocks.requested = true;
    applyBlocksStatus(await currentApi.blockIconsPrepare(force ? { force } : {}));
  } catch (e) {
    const err = toAppError(e);
    blocks.status = { state: 'error', mcVersion: null, blocks: [], errorCode: err.code };
  }
}
async function initBlocks(): Promise<void> {
  try { applyBlocksStatus(await currentApi.blockIconsStatus()); } catch { return; }
  if (app.profiles.length && blocks.status?.state === 'missing' && !blocks.requested) await prepareBlocks();
}

export function openProfile(id: string, tab: ProfileTab = 'overview'): void {
  if (nav.view !== 'profile') nav.profileFrom = nav.view === 'home' ? 'home' : 'library';
  nav.profileId = id; nav.profileTab = tab; nav.view = 'profile';
}
export function openDiscover(profileId: string | null = null, type: ProjectType = 'mod'): void {
  nav.discoverProfile = profileId;
  nav.discoverType = type; nav.view = 'discover';
}

/* ---- navigation history (back / forward): main views, profile page + tab, discover scope. Dialogs are never recorded. ---- */
export const navHistory = new NavHistory();
export const hist = $state({ back: false, forward: false });
const syncHist = (): void => { hist.back = navHistory.canBack; hist.forward = navHistory.canForward; };
const snapshotNav = (): NavSnapshot => ({ view: nav.view, profileId: nav.profileId, profileTab: nav.profileTab, discoverProfile: nav.discoverProfile, discoverType: nav.discoverType });
/** Records the current restorable state (a no-op when it equals the current entry). */
export const recordNav = (): void => { navHistory.record(snapshotNav()); syncHist(); };
// Records every change of the restorable fields once per tick (openProfile sets three fields at once = one entry).
$effect.root(() => {
  $effect(() => {
    void snapshotNav();
    untrack(recordNav);
  });
});
function applyNav(s: NavSnapshot): void {
  nav.view = s.view as View;
  if (s.view === 'profile') { nav.profileId = s.profileId; nav.profileTab = s.profileTab as ProfileTab; }
  if (s.view === 'discover') { nav.discoverProfile = s.discoverProfile; nav.discoverType = s.discoverType as ProjectType; }
  nav.accounts = false;
}
const stillValid = (s: NavSnapshot): boolean => s.view !== 'profile' || app.profiles.some((p) => p.id === s.profileId);
export function navBack(): boolean { const s = navHistory.back(stillValid); syncHist(); if (s) applyNav(s); return !!s; }
export function navForward(): boolean { const s = navHistory.forward(stillValid); syncHist(); if (s) applyNav(s); return !!s; }
export const goView = (v: View): void => { if (v === 'discover') openDiscover(); else nav.view = v; };

/* ---- shell: platform, window state, transient UI (shortcut sheet, stop confirm) ---- */
export const platform: Platform = currentPlatform(inTauri());
export const win = $state<WinState>({ ...INITIAL_WIN });
export const ui = $state({
  /** The first-run tour (arrows that point at the rail) is showing. */
  tour: false,
  /** The keyboard shortcut sheet is open. */
  shortcuts: false,
  /** Instance whose game the user asked to stop with the keyboard (a confirm is shown first). */
  confirmStop: null as string | null,
  /** Instance whose rename dialog is open (Library, Home, rail menus; F2 on a page without a title to edit). */
  rename: null as string | null,
  /** The profile page edits its title in place for this instance. */
  renameInline: null as string | null,
  /** Instance whose delete confirmation is open (from a context menu). */
  confirmDelete: null as string | null,
  /** UI preference (localStorage): Home crossfades through the background pool while the instance background is `auto`. */
  cycleBackgrounds: true,
});
const CYCLE_KEY = 'mango-cycle-bg';
try { ui.cycleBackgrounds = globalThis.localStorage?.getItem(CYCLE_KEY) !== '0'; } catch { /* storage may be unavailable */ }
export function setCycleBackgrounds(on: boolean): void {
  ui.cycleBackgrounds = on;
  try { globalThis.localStorage?.setItem(CYCLE_KEY, on ? '1' : '0'); } catch { /* ignore */ }
}

/** Bumped per account when its skin or capes changed (`skin:updated`); the Skins page reloads on it. */
export const skinRev = $state<Record<string, number>>({});

/* ---- panorama pool (one extracted set per installed version) ---- */
export const panoramaPool = $state({ sets: [] as PanoramaSet[], loaded: false });
export async function loadPanoramaPool(): Promise<void> {
  try { panoramaPool.sets = await currentApi.panoramaPool(); } catch { /* keep the previous pool */ }
  panoramaPool.loaded = true;
}

/* ---- install flow (picker, dependency dialog, modpack dialog, update preview) ---- */
export interface FlowProject { projectId: string; title: string; type: ProjectType; iconUrl: string | null; loaders?: string[]; gameVersions?: string[] }
export type FlowRequest =
  | { kind: 'content'; project: FlowProject; versionId?: string; /** Skips the instance picker. */ scopeProfileId?: string | null; update?: boolean }
  | { kind: 'modpack'; project: FlowProject; versionId?: string }
  | { kind: 'updates'; profileId: string; infos: UpdateInfo[] }
  | { kind: 'run'; runId: number };
export const flow = $state<{ req: FlowRequest | null }>({ req: null });
export const startInstall = (req: FlowRequest): void => { flow.req = req; };
export const closeFlow = (): void => {
  const r = flow.req;
  if (r?.kind === 'run') { const run = runs.find((x) => x.id === r.runId); if (run) run.watching = false; }
  flow.req = null;
};

const LAST_KEY = 'mango.lastInstallProfile';
export const prefs = $state({ lastInstallProfile: null as string | null });
try { prefs.lastInstallProfile = globalThis.localStorage?.getItem(LAST_KEY) ?? null; } catch { /* storage may be unavailable */ }
export function rememberInstallProfile(id: string): void {
  prefs.lastInstallProfile = id;
  try { globalThis.localStorage?.setItem(LAST_KEY, id); } catch { /* ignore */ }
}

/** A running or finished install job list. Lives in the store so it survives closing the dialog (background install). */
export interface RunJob extends RunStep { status: 'queued' | 'running' | 'done' | 'error'; error?: string }
export interface InstallRun {
  id: number; kind: 'content' | 'update' | 'modpack'; title: string; iconUrl: string | null; jobs: RunJob[]; finished: boolean;
  /** The run dialog is open (controls whether finishing navigates). */
  watching: boolean;
  /** Modpack result: the new profile. */
  profileId?: string;
}
export const runs = $state<InstallRun[]>([]);
let runId = 0;

/* ---- toasts ---- */
export interface Toast { id: number; text: string; kind: 'info' | 'ok' | 'error'; /** One follow-up button (opens a panel, navigates ...). */ action?: { label: string; run: () => void }; /** How often this same message came while it was showing: shown as (2), (3) ... */ count?: number }
export const toasts = $state<Toast[]>([]);
let toastId = 0;
const toastTimers = new Map<number, ReturnType<typeof setTimeout>>();
/** The launcher shows no info or success notifications (the UI itself shows what happened: a switched toggle, a new version, a filled
 *  list). Only errors are reported, so a failure never goes unnoticed. */
export function toast(text: string, kind: Toast['kind'] = 'info', ms = 4500, action?: Toast['action']): void {
  if (kind !== 'error') return;
  // the same message again does not stack: the one showing counts up and stays for another full time
  const same = toasts.find((x) => x.text === text && x.kind === kind);
  if (same) {
    same.count = (same.count ?? 1) + 1;
    clearTimeout(toastTimers.get(same.id));
    toastTimers.set(same.id, setTimeout(() => dismissToast(same.id), ms));
    return;
  }
  const id = ++toastId;
  toasts.push(action ? { id, text, kind, action } : { id, text, kind });
  toastTimers.set(id, setTimeout(() => dismissToast(id), ms));
}
export function dismissToast(id: number): void {
  clearTimeout(toastTimers.get(id)); toastTimers.delete(id);
  const i = toasts.findIndex((x) => x.id === id);
  if (i >= 0) toasts.splice(i, 1);
}

/* ---- part 3 state: Microsoft login ---- */
export const auth = $state({
  /** The login window is open (or the request is in flight). */
  signingIn: false,
  error: null as LoginErrorInfo | null,
  /** Set when game_launch failed with needsRelogin; the dialog retries this launch after a successful login. */
  relogin: null as { profileId: string; quickJoin?: string; /** Retried after the login instead of a launch (the Skins page). */ retry?: () => void } | null,
  /** The "login lasts only this session" notice was dismissed (in memory only, so it returns next start). */
  noticeDismissed: false,
  refreshing: {} as Record<string, boolean>,
});
/** True when some account's login is memory-only because no system keystore exists. */
export const keystoreMissing = (): boolean => app.accounts.some((a) => a.credentialsPersisted === false);
export const accountNeedsLogin = (a: PublicAccount): boolean => a.type === 'microsoft' && (a.needsRelogin || a.expired);

/* ---- part 2 state ---- */
const SORT_KEY = 'mango-server-sort';
function readServerSort(): ServerSort {
  try { const v = globalThis.localStorage?.getItem(SORT_KEY); return (SERVER_SORTS as readonly (string | null | undefined)[]).includes(v) ? (v as ServerSort) : 'manual'; } catch { return 'manual'; }
}
/** `join`: the server whose "choose an instance" dialog is open. */
export const servers = $state({ list: [] as ServerEntry[], status: {} as Record<string, ServerStatus>, loaded: false, pinging: false, sort: readServerSort(), join: null as ServerEntry | null });
export function setServerSort(s: ServerSort): void {
  servers.sort = s;
  try { globalThis.localStorage?.setItem(SORT_KEY, s); } catch { /* ignore */ }
}
/** Running installs keyed by projectId (modpacks have no profile yet, so projectId is the only stable key). */
export const installs = $state<Record<string, InstallProgressEvent>>({});
/** Bumped when a profile's content folder changed on disk; content views watch it. */
/** Modrinth project id of Fabric API, installed into every new Fabric instance. */
export const FABRIC_API_ID = 'P7dR8mSH';
export const contentRev = $state<Record<string, number>>({});
/** `checkedAt`: when a check last finished (ms), so the settings can say when "up to date" was found. */
export const updates = $state({ status: { state: 'idle' } as UpdateStatus, overlay: false, installing: false, checkedAt: null as number | null });

function setUpdateStatus(u: UpdateStatus): void {
  // a finished check: every check passes through 'checking', so a change of state marks a new one
  if ((u.state === 'current' || u.state === 'error') && (updates.status.state !== u.state || updates.checkedAt === null)) {
    updates.checkedAt = Date.now();
  }
  updates.status = u;
}

let lineId = 0;
let currentApi: Api = defaultApi;
let unlisteners: Unlisten[] = [];

export const lang = (): Lang => consoleWin.lang ?? app.config?.language ?? DEFAULT_LANG;
/** Reactive translate: reads the language rune, so templates re-render on change. */
export const t = (key: Key, vars?: Vars): string => translate(lang(), key, vars);
export const tp = (key: PluralKey, n: number, vars?: Vars): string => plural(lang(), key, n, vars);
export function errorText(e: unknown): string {
  const code = toAppError(e).code;
  // exact code, then its family (net.request -> err.net)
  for (const key of [`err.${code}`, `err.${code.split('.')[0]}`]) if (hasKey(lang(), key)) return translate(lang(), key);
  return translate(lang(), 'err.unknown');
}

/**
 * Join a server. The selected instance starts straight away when the server's version range says it fits; otherwise (does not fit, version
 * unknown, instance already running) the "choose an instance" dialog opens. Without an account nothing can start.
 */
/** `chooser: true` (the Server tab) always opens the instance chooser; Home quick join starts directly only when the selected instance fits. */
export function requestJoin(s: ServerEntry, opts: { chooser?: boolean } = {}): void {
  if (!app.accounts.length) { toast(translate(lang(), 'play.noAccount'), 'error'); return; }
  if (opts.chooser) { servers.join = s; return; }
  const plan = joinPlan(app.profiles, servers.status[s.id], selectedProfile()?.id ?? null, isBusy);
  if (plan.kind === 'direct') void launchJoin(plan.profileId, s);
  else servers.join = s;
}
/** Start `profileId` and quick-join `s` (the chosen or the selected instance), then show Home with the launch progress. */
export async function launchJoin(profileId: string, s: ServerEntry): Promise<void> {
  servers.join = null;
  nav.view = 'home';
  await actions.selectProfile(profileId);
  void actions.play(profileId, s.address);
}

export const selectedProfile = (): ProfileView | null =>
  app.profiles.find((p) => p.id === app.config?.selectedProfile) ?? app.profiles[0] ?? null;
export const selectedAccount = (): PublicAccount | null =>
  app.accounts.find((a) => a.uuid === app.config?.selectedAccount) ?? app.accounts[0] ?? null;

export function launchInfo(id: string): LaunchInfo {
  return launches[id] ?? { state: 'idle', progress: null, downloadFraction: 0 };
}
export const isBusy = (id: string): boolean => {
  const s = launchInfo(id).state;
  return s !== 'idle' && s !== 'stopped' && s !== 'crashed';
};
/** True while any game is starting or running (storage clearing is refused then). */
export const anyGameActive = (): boolean => Object.keys(launches).some((id) => isBusy(id));
export const isRunning = (id: string): boolean => launchInfo(id).state === 'running';

/** 0..1 across the staged bar. Downloading interpolates with progress events. */
export function stageProgress(info: LaunchInfo): number {
  if (info.state === 'idle' || info.state === 'stopped' || info.state === 'crashed') return 0;
  const i = LAUNCH_STAGES.indexOf(info.state as Stage);
  if (i < 0) return 0;
  if (info.state === 'running') return 1;
  const within = info.state === 'downloading' || info.state === 'java' ? info.downloadFraction : 0;
  return (i + within) / LAUNCH_STAGES.length;
}

export function applyState(profileId: string, state: LaunchState): void {
  if (state === 'stopped' || state === 'crashed' || state === 'preparing') delete stopping[profileId];
  const prev = launches[profileId];
  launches[profileId] = {
    state,
    progress: prev?.state === state ? prev.progress : null,
    downloadFraction: prev?.state === state ? prev.downloadFraction : 0,
  };
}

export function applyProgress(ev: LaunchProgressEvent): void {
  const prev = launches[ev.profileId] ?? { state: 'idle' as const, progress: null, downloadFraction: 0 };
  let f = prev.downloadFraction;
  if (ev.phase === 'client' || ev.phase === 'libraries' || ev.phase === 'assets') {
    const idx = { client: 0, libraries: 1, assets: 2 }[ev.phase];
    f = Math.max(f, (idx + (ev.total > 0 ? ev.done / ev.total : 1)) / 3);
  } else if (ev.phase === 'java') {
    // the Java runtime download (only while the instance is in the java stage)
    if (prev.state === 'java') f = ev.total > 0 ? ev.done / ev.total : f;
  } else if (ev.phase === 'done') f = 1;
  launches[ev.profileId] = { ...prev, progress: ev, downloadFraction: Math.min(1, f) };
}

/** The console window (a second webview) mirrors these buffers: lib/consoleWindow.ts hooks in here, the stores know nothing about windows. */
export const consoleHooks: { line?: (profileId: string, l: ConsoleLine) => void; clear?: (profileId: string) => void } = {};
/** Set only inside the console window: the language the main window had when it opened it (the window has no config of its own). */
export const consoleWin = $state<{ lang: Lang | null }>({ lang: null });

export function pushLog(profileId: string, line: string, level: LogLevel): void {
  const buf = consoles[profileId] ?? (consoles[profileId] = []);
  const entry: ConsoleLine = { id: ++lineId, line, level };
  buf.push(entry);
  if (buf.length > CONSOLE_CAP) buf.splice(0, buf.length - CONSOLE_CAP);
  consoleHooks.line?.(profileId, entry);
}
export function clearConsole(profileId: string): void {
  consoles[profileId] = [];
  consoleHooks.clear?.(profileId);
}

function applyAppState(s: AppState): void {
  app.version = s.version;
  app.config = s.config;
  app.profiles = s.profiles;
  app.accounts = s.accounts;
  app.totalRamMb = s.totalRamMb;
  app.defaultRamMb = s.defaultRamMb;
  app.ramLimits = s.ramLimits;
  app.rootDir = s.rootDir;
  app.desktopIntegrationAvailable = !!s.desktopIntegrationAvailable;
  for (const id of s.running) if (!isBusy(id)) applyState(id, 'running');
}

export async function init(api: Api = defaultApi): Promise<void> {
  for (const u of unlisteners) u();
  unlisteners = [];
  currentApi = api;
  unlisteners = await Promise.all([
    api.listen('launch:state', (e) => { applyState(e.profileId, e.state); if (e.state === 'crashed') for (const h of eventHooks.crashed) h(e.profileId); }),
    listenDropped(api, (e) => { for (const h of eventHooks.dropped) h(e.paths); }),
    api.listen('launch:progress', applyProgress),
    api.listen('launch:log', (e) => pushLog(e.profileId, e.line, e.level)),
    api.listen('launch:notice', (e) => { if (hasKey('en', `notice.${e.code}`)) toast(t(`notice.${e.code}` as Key), 'info', 7000); }),
    api.listen('install:progress', applyInstallProgress),
    api.listen('servers:pinged', applyPinged),
    api.listen('update:status', setUpdateStatus),
    api.listen('content:changed', (e) => { contentRev[e.profileId] = (contentRev[e.profileId] ?? 0) + 1; }),
    api.listen('accounts:changed', () => { void refreshAccounts(); }),
    api.listen('blocks:status', applyBlocksStatus),
    api.listen('panorama:ready', (e) => { if (e.profileId) void loadPanorama(e.profileId, true); }),
    api.listen('skin:updated', (e) => { skinRev[e.uuid] = (skinRev[e.uuid] ?? 0) + 1; void refreshAccounts(); }),
    api.listen('window:state', (e) => { Object.assign(win, e); }),
  ]);
  void api.windowIsMaximized().then((m) => { win.maximized = !!m; }, () => {});
  try {
    applyAppState(await api.appState());
    app.error = null;
    api.updateStatus().then(setUpdateStatus, () => {});
  } catch (e) {
    const err = toAppError(e);
    app.error = { code: err.code, message: err.message };
  }
  app.ready = true;
  void initBlocks();
}

export function applyInstallProgress(e: InstallProgressEvent): void {
  if (e.done >= e.total) delete installs[e.projectId];
  else installs[e.projectId] = e;
}
export function applyPinged(s: ServerStatus): void {
  servers.status[s.id] = s;
}

export const getApi = (): Api => currentApi;

/**
 * Subscriptions of modules that must not be imported by the store (they import it): the crash offer and the file-drop handling live in
 * portability.svelte.ts and register here. Called from the event listeners set up by `init`.
 */
export const eventHooks = { crashed: [] as ((profileId: string) => void)[], dropped: [] as ((paths: string[]) => void)[] };

/** Starts sequential install_apply steps in the background; progress is read from `installs`, state from the returned run. */
export function startContentRun(kind: 'content' | 'update', title: string, iconUrl: string | null, steps: RunStep[], watching = true): InstallRun {
  const run: InstallRun = { id: ++runId, kind, title, iconUrl, jobs: steps.map((s) => ({ ...s, status: 'queued' as const })), finished: false, watching };
  runs.push(run);
  const live = runs[runs.length - 1];
  // updates of one instance run together in one backend call: all downloads at the same time, the list written once
  if (kind === 'update' && steps.length > 0 && steps.every((x) => x.profileId === steps[0].profileId)) {
    for (const j of live.jobs) j.status = 'running';
    void currentApi.installApplyMany({ profileId: steps[0].profileId, steps: steps.map((x) => ({ projectId: x.projectId, versionId: x.versionId ?? null })) })
      .then((r) => { for (const j of live.jobs) { const bad = r.failed.includes(j.projectId); j.status = bad ? 'error' : 'done'; if (bad) j.error = 'install_failed'; } return r.failed.length; },
        (e) => { for (const j of live.jobs) { j.status = 'error'; j.error = toAppError(e).code; } return live.jobs.length; })
      .then(async (bad) => {
        live.finished = true;
        contentRev[steps[0].profileId] = (contentRev[steps[0].profileId] ?? 0) + 1;
        await refresh();
        if (bad) toast(t('flow.done.partial', { ok: steps.length - bad, total: steps.length, name: title }), 'error', 9000);
      });
    return live;
  }
  void runSteps(currentApi, steps, {
    onStart: (i) => { live.jobs[i].status = 'running'; },
    onResult: (i, r) => { live.jobs[i].status = r.ok ? 'done' : 'error'; if (!r.ok) live.jobs[i].error = r.code; },
  }).then(async (results) => {
    live.finished = true;
    for (const r of results) if (r.ok) contentRev[r.step.profileId] = (contentRev[r.step.profileId] ?? 0) + 1;
    await refresh();
    const ok = results.filter((r) => r.ok).length;
    const bad = results.length - ok;
    if (!bad) toast(kind === 'update' ? tp('flow.done.updated', ok, { name: title }) : tp('flow.done.installed', ok, { name: title }), 'ok');
    else if (ok) toast(t('flow.done.partial', { ok, total: results.length, name: title }), 'error', 9000);
    else toast(errorText({ code: results[0]?.code ?? 'unknown' }), 'error', 9000);
  });
  return live;
}

/** Creates a profile from a modpack in the background; resolves with the new profile (or null on failure). */
export async function startModpackRun(
  project: FlowProject, name: string, versionId: string | undefined, watching = true,
): Promise<{ run: InstallRun; done: Promise<ProfileView | null> }> {
  const step: RunStep = { profileId: '', projectId: project.projectId, versionId, include: [], title: name };
  const run: InstallRun = { id: ++runId, kind: 'modpack', title: name, iconUrl: project.iconUrl, jobs: [{ ...step, status: 'running' as const }], finished: false, watching };
  runs.push(run);
  const live = runs[runs.length - 1];
  const done = (async () => {
    try {
      const p = await currentApi.modpackInstall({ projectId: project.projectId, name, ...(versionId ? { versionId } : {}) });
      live.jobs[0].status = 'done'; live.profileId = p.id; live.jobs[0].profileId = p.id;
      await actions.addProfile(p);
      live.finished = true;
      toast(t('discover.packInstalled', { name: p.name }), 'ok');
      if (live.watching) { flow.req = null; openProfile(p.id, 'mods'); }
      return p;
    } catch (e) {
      live.jobs[0].status = 'error'; live.jobs[0].error = toAppError(e).code; live.finished = true;
      toast(errorText(e), 'error', 9000);
      return null;
    }
  })();
  return { run: live, done };
}

export function resetStores(): void {
  app.ready = false; app.config = null; app.profiles = []; app.accounts = []; app.error = null;
  for (const k of Object.keys(launches)) delete launches[k];
  for (const k of Object.keys(consoles)) delete consoles[k];
  nav.view = 'home'; nav.newProfile = false; nav.newProfilePrefill = null; nav.accounts = false; nav.profileId = null; nav.profileTab = 'overview';
  nav.discoverProfile = null; nav.discoverType = 'mod'; nav.iconPicker = null; nav.backgroundPicker = null; nav.contentQuery = null; nav.profileFrom = 'library';
  navHistory.clear(); syncHist(); ui.shortcuts = false; ui.confirmStop = null; ui.rename = null; ui.renameInline = null; ui.confirmDelete = null;
  blocks.status = null; blocks.requested = false; panoramaAsked.clear(); panoramaPool.sets = []; panoramaPool.loaded = false;
  for (const k of Object.keys(skinRev)) delete skinRev[k];
  for (const k of Object.keys(panoramas)) delete panoramas[k];
  toasts.length = 0; servers.list = []; servers.status = {}; servers.loaded = false; servers.pinging = false; servers.join = null;
  for (const k of Object.keys(installs)) delete installs[k];
  for (const k of Object.keys(contentRev)) delete contentRev[k];
  runs.length = 0; flow.req = null;
  updates.status = { state: 'idle' }; updates.overlay = false; updates.installing = false; updates.checkedAt = null;
  auth.signingIn = false; auth.error = null; auth.relogin = null; auth.noticeDismissed = false;
  for (const k of Object.keys(auth.refreshing)) delete auth.refreshing[k];
}

/* ---- actions (thin wrappers; logic stays in Rust) ---- */
async function guard<T>(fn: () => Promise<T>): Promise<T | undefined> {
  try { return await fn(); } catch (e) {
    const err = toAppError(e);
    app.error = { code: err.code, message: err.message };
    return undefined;
  }
}
export const actions = {
  async setConfig(patch: ConfigPatch) {
    if (app.config) Object.assign(app.config, patch); // optimistic
    const c = await guard(() => currentApi.configSet({ patch }));
    if (c) app.config = c;
    // the default heap changed: instances that follow it have a new effective value (only the backend knows it)
    if (c && 'ram' in patch) {
      const s = await guard(() => currentApi.appState());
      if (s) for (const p of app.profiles) { const n = s.profiles.find((x) => x.id === p.id); if (n) { p.effectiveRamMb = n.effectiveRamMb; p.ramSource = n.ramSource; } }
    }
  },
  async selectProfile(id: string) {
    const c = await guard(() => currentApi.profileSelect({ id }));
    if (c) app.config = c;
  },
  async selectAccount(uuid: string) {
    const c = await guard(() => currentApi.accountSelect({ uuid }));
    if (c) app.config = c;
  },
  async addOffline(name: string) {
    const a = await currentApi.accountAddOffline({ name }); // caller handles validation error
    app.accounts = [...app.accounts, a];
    if (!app.config?.selectedAccount) await actions.selectAccount(a.uuid);
    return a;
  },
  async removeAccount(uuid: string) {
    await guard(() => currentApi.accountRemove({ uuid }));
    await refresh();
  },
  /**
   * Opens the Microsoft login. Resolves the signed-in account, `null` when the user cancelled (silent), or `undefined` on a
   * failure (then `auth.error` holds a localized, classified error).
   */
  async signInMicrosoft(): Promise<PublicAccount | null | undefined> {
    if (auth.signingIn) return undefined;
    auth.signingIn = true; auth.error = null;
    try {
      const a = await currentApi.accountSignInMicrosoft();
      if (!a) return null;
      app.accounts = app.accounts.some((x) => x.uuid === a.uuid) ? app.accounts.map((x) => (x.uuid === a.uuid ? a : x)) : [...app.accounts, a];
      await actions.selectAccount(a.uuid);
      return a;
    } catch (e) {
      auth.error = classifyLoginError(e);
      return undefined;
    } finally {
      auth.signingIn = false;
    }
  },
  async refreshAccount(uuid: string) {
    auth.refreshing[uuid] = true;
    try {
      const a = await currentApi.accountRefresh({ uuid });
      app.accounts = app.accounts.map((x) => (x.uuid === uuid ? a : x));
      return a;
    } catch (e) {
      // A dead refresh token is not a failure to report, the card just switches to "Sign in again".
      await refreshAccounts();
      if (!toAppError(e).needsRelogin) toast(errorText(e), 'error');
      return undefined;
    } finally {
      delete auth.refreshing[uuid];
    }
  },
  /** Login from the "session expired" dialog; on success the failed launch is retried automatically. */
  async reloginAndRetry() {
    const pending = auth.relogin;
    if (!pending) return;
    const a = await actions.signInMicrosoft();
    if (!a || auth.relogin !== pending) return; // cancelled, failed (error stays visible) or dialog closed meanwhile
    auth.relogin = null;
    if (pending.retry) pending.retry(); else await actions.play(pending.profileId, pending.quickJoin);
  },
  openExternal(url: string) {
    if (!isAllowedExternalUrl(url)) return Promise.resolve();
    return currentApi.openExternal({ url }).catch(() => {});
  },
  async createProfile(a: { name: string; mcVersion: string; loader: ProfileView['loader']; loaderVersion?: string | null }, extra: ProfilePatch) {
    let p = await currentApi.profileCreate(a);
    if (Object.keys(extra).length) p = await currentApi.profileUpdate({ id: p.id, patch: extra });
    app.profiles = [...app.profiles, p];
    await actions.selectProfile(p.id);
    // a Fabric instance comes with Fabric API (almost every Fabric mod needs it): installed in the background, newest build for its
    // version, listed in its mods like any other; a failure only shows as an error toast
    if (p.loader === 'fabric') {
      void currentApi.installApply({ projectId: FABRIC_API_ID, versionId: null, profileId: p.id, include: [] })
        .then(() => { contentRev[p.id] = (contentRev[p.id] ?? 0) + 1; })
        .catch((e) => toast(errorText(e), 'error'));
    }
    return p;
  },
  async play(id: string, quickJoin?: string) {
    clearConsole(id);
    applyState(id, 'preparing');
    try {
      await currentApi.gameLaunch(quickJoin ? { profileId: id, quickJoin } : { profileId: id });
    } catch (e) {
      const err = toAppError(e);
      // Stop pressed while the instance was still being prepared: not an error
      if (err.code === 'launch_cancelled') { applyState(id, 'stopped'); return; }
      if (err.needsRelogin) {
        applyState(id, 'stopped');
        auth.error = null;
        auth.relogin = quickJoin ? { profileId: id, quickJoin } : { profileId: id };
        return;
      }
      app.error = { code: err.code, message: err.message };
      applyState(id, 'crashed');
    }
  },
  async updateProfile(id: string, patch: ProfilePatch) {
    const p = await currentApi.profileUpdate({ id, patch }); // caller handles errors
    app.profiles = app.profiles.map((x) => (x.id === id ? p : x));
    return p;
  },
  /** Part 6 + 7 commands: the returned view replaces the profile in the list. */
  async applyView(p: ProfileView) { app.profiles = app.profiles.map((x) => (x.id === p.id ? p : x)); return p; },
  async setIconBlock(id: string, block: string) { return actions.applyView(await currentApi.profileIconSetBlock({ id, block })); },
  async setIconImage(id: string, filePath: string) { return actions.applyView(await currentApi.profileIconSetImage({ id, filePath })); },
  async clearIcon(id: string) { return actions.applyView(await currentApi.profileIconClear({ id })); },
  async setBackgroundScreenshot(id: string, name: string) { return actions.applyView(await currentApi.profileBackgroundSetScreenshot({ id, name })); },
  async setBackgroundImage(id: string, filePath: string) { return actions.applyView(await currentApi.profileBackgroundSetImage({ id, filePath })); },
  /** Back to `auto`; also resets dim and blur. */
  async clearBackground(id: string, none = false) {
    return actions.applyView(await currentApi.profileBackgroundClear(none ? { id, none } : { id }));
  },
  /** Persisted kinds: auto, none, panorama, or a bundled wallpaper (its file stem). dim and blur are kept. */
  async setBackgroundKind(id: string, kind: 'auto' | 'none' | 'panorama' | 'wallpaper', wallpaper?: string) {
    const p = await actions.applyView(await currentApi.profileBackgroundSetKind(kind === 'wallpaper' ? { id, kind, wallpaper } : { id, kind }));
    if (kind === 'panorama') void loadPanorama(id, true);
    return p;
  },
  /** dim 0..1, blur 0..24 px; an absent field stays unchanged. */
  async setBackgroundStyle(id: string, style: { dim?: number; blur?: number }) {
    return actions.applyView(await currentApi.profileBackgroundSetStyle({ id, ...style }));
  },
  async useModpackLogo(id: string) { return actions.applyView(await currentApi.profileIconUseModpackLogo({ id })); },
  async deleteProfile(id: string) {
    await currentApi.profileDelete({ id });
    await refresh();
    if (nav.profileId === id) { nav.profileId = null; nav.view = 'library'; }
  },
  async addProfile(p: ProfileView) {
    app.profiles = [...app.profiles.filter((x) => x.id !== p.id), p];
    await actions.selectProfile(p.id);
  },
  async loadServers(force = false) {
    if (servers.loaded && !force) return;
    const l = await guard(() => currentApi.serversList());
    if (!l) return;
    servers.list = l; servers.loaded = true;
    await actions.pingServers();
  },
  async pingServers() {
    servers.pinging = true;
    await guard(() => currentApi.serversPingAll());
    setTimeout(() => { servers.pinging = false; }, 2500);
  },
  /** Add / edit / star / remove return the whole list; added servers are pinged at once. Errors are thrown to the dialog or button that asked. */
  async serverAdd(name: string, address: string) { servers.list = await currentApi.serversAdd({ name, address }); void actions.pingServers(); },
  async serverUpdate(id: string, name: string, address?: string) { servers.list = await currentApi.serversUpdate({ id, name, ...(address !== undefined ? { address } : {}) }); void actions.pingServers(); },
  async serverRemove(id: string) { servers.list = await currentApi.serversRemove({ id }); delete servers.status[id]; },
  async serverStar(id: string, starred: boolean) { servers.list = await currentApi.serversStar({ id, starred }); },
  async updateCheck() {
    const u = await guard(() => currentApi.updateCheck());
    if (u) { setUpdateStatus(u); updates.checkedAt = Date.now(); }
  },
  async updateInstall() {
    updates.installing = true;
    const ok = await guard(() => currentApi.updateInstall());
    if (!ok) { updates.installing = false; updates.overlay = false; }
  },
  async stop(id: string) {
    stopping[id] = true;
    const acted = await guard(() => currentApi.gameStop({ profileId: id }));
    if (!acted) delete stopping[id];
  },
};

/** Re-reads the account list (accounts:changed); keeps everything else untouched. */
export async function refreshAccounts(): Promise<void> {
  const s = await guard(() => currentApi.appState());
  if (!s) return;
  app.accounts = s.accounts;
  if (app.config) app.config.selectedAccount = s.config.selectedAccount;
}

/** Updates mods of one instance right away, all at the same time, in the background (no dialog, no progress window). */
export function startUpdates(profileId: string, list: { projectId: string; title: string; versionId?: string | null }[]): void {
  if (!list.length) return;
  startContentRun('update', list.length === 1 ? list[0].title : tp('flow.upd.items', list.length), null,
    list.map((x) => ({ profileId, projectId: x.projectId, versionId: x.versionId ?? undefined, include: [], title: x.title })), false);
}

/**
 * On every launcher start: checks every instance that has content for mod updates (one after the other, in the background, silently). The
 * backend keeps the result, so the Mods tabs show the update buttons and the "updates available" bar at once.
 */
export async function checkModUpdatesOnStart(): Promise<void> {
  for (const p of app.profiles.filter((x) => x.modCount > 0)) {
    try { await currentApi.contentCheckUpdates({ profileId: p.id }); } catch { /* offline or Modrinth unreachable: next start */ }
  }
}

export async function refresh(): Promise<void> {
  const s = await guard(() => currentApi.appState());
  if (s) applyAppState(s);
}
