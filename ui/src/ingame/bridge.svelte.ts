// The page and the game talk through two channels: the game calls window.mangoState(json) with the whole menu (after the page says
// it is ready and after every change), and the page sends actions as console.log('mango:' + JSON), which Chromium hands to the game.
export type OptionKind = 'bool' | 'range' | 'colour' | 'choice' | 'key' | 'section' | 'readout';
export interface OptionView {
  id: string; key?: string; kind: OptionKind; label: string; hint?: string;
  value?: boolean | number | string; min?: number; max?: number; step?: number; suffix?: string;
  values?: string[]; display?: string; changed?: boolean; listening?: boolean;
}
export interface EntryView { id: string; name: string; description: string; icon: string | null; enabled: boolean; hasSettings: boolean; changed: boolean; options: OptionView[] }
/** One row of Minecraft's own options (VanillaOptions.java): a sub heading, a switch, a choice, a slider (0 to 1000), something
 *  to open, or a link to another page of the options (the key binds). */
export interface VanillaRow {
  id?: string; kind: 'heading' | 'bool' | 'choice' | 'slider' | 'link' | 'page'; label: string; active?: boolean;
  value?: boolean; values?: string[]; index?: number; display?: string; progress?: number; page?: string; /** the difficulty lock: a row that locks the world's difficulty (asks first) */ lock?: boolean;
}
/** A page of the options: vanilla's own options screen's buttons, each one a card on the overview. */
export interface VanillaPage { id: string; title: string; icon: string; kind: 'options' | 'keys' | 'language' | 'link'; rows?: VanillaRow[]; link?: string }
export interface VanillaKey { id: string; label: string; key: string; changed: boolean; conflict: boolean; listening: boolean }
export interface VanillaLanguage { code: string; name: string; region: string; current: boolean }
export interface VanillaView { general: VanillaRow[]; pages: VanillaPage[]; keys: { title: string; rows: VanillaKey[] }[]; languages: VanillaLanguage[] }
export interface CategoryView { id: string; name: string; kind: 'grid' | 'rows' | 'wardrobe' | 'vanilla'; entries: EntryView[]; options: OptionView[] }
export type Slot = 'cape' | 'wings' | 'hat';
export interface SwitchAccount { uuid: string; name: string; kind: 'microsoft' | 'offline'; current: boolean }
export interface SwitcherView { accounts: SwitchAccount[]; busy: string; error: string; inWorld: boolean; open: boolean }
export interface LibrarySkinView { id: string; name: string; slim: boolean; url: string }
export interface CapeView { id: string; alias: string; url: string; active: boolean }
export interface AccountView {
  /** Loading the profile from Mojang; the controls wait. */
  loading: boolean;
  /** What is being saved right now: 'variant', 'cape' or 'upload'. */
  busy: string;
  /** A failure to show (already in the player's language). */
  error: string;
  slim: boolean;
  /** The skin as Mojang has it now (data URL), newer than the game's cached one after a change. */
  skin: string;
  capes: CapeView[];
}
export interface ItemView { slot: Slot; id: string; name: string; unlocked: boolean; need: string }
export interface MenuState {
  lang: 'de' | 'en';
  /** Minecraft's own options, once the game has read them (only while that page is open); null before. */
  vanilla?: VanillaView | null;
  /** Counts openings by the game's options button: each one shows the options overview. */
  settingsSeq?: number;
  player: string;
  /** file:// URL of the player's skin (64x64 or legacy 64x32), as the game has it. */
  skin: string;
  slim: boolean;
  /** CSS zoom: the page is laid out in real pixels, at the launcher's density for the window's height. */
  zoom: number;
  /** Minecraft version and instance id (the game folder's name): the launcher's wallpaper rule picks the same background. */
  mc: string;
  instance: string;
  /** The instance's background as the launcher has it (null: not known, the automatic one is used). `url` for an own image. */
  background: { kind: 'auto' | 'wallpaper' | 'panorama' | 'image' | 'none'; id?: string; url?: string; dim?: number; blur?: number } | null;
  category: number;
  categories: CategoryView[];
  cosmetics: { worn: Record<Slot, string>; items: ItemView[]; options: OptionView[]; library: LibrarySkinView[]; libraryAvailable: boolean; saving: boolean };
  /** The signed-in Microsoft account's skin and capes (Mojang's), as the game can change them; null for an offline account. */
  account: AccountView | null;
  /** The launcher's accounts, to sign the game in as another one; null when the launcher did not start the game. */
  switcher: SwitcherView | null;
}

export const menu = $state({ state: null as MenuState | null });

declare global {
  interface Window { mangoState?: (s: MenuState) => void }
}
window.mangoState = (s) => {
  if (s.zoom && document.documentElement.style.zoom !== String(s.zoom)) document.documentElement.style.zoom = String(s.zoom);
  menu.state = s;
};

export type Action =
  | { t: 'ready' } | { t: 'close' } | { t: 'page'; index: number }
  | { t: 'toggle'; entry: string } | { t: 'reset'; entry: string }
  | { t: 'set'; id: string; value: boolean | number | string } | { t: 'resetOption'; id: string } | { t: 'listen'; id: string }
  | { t: 'wear'; slot: Slot; id: string } | { t: 'editHud' }
  | { t: 'accounts'; open: boolean } | { t: 'switch'; uuid: string } | { t: 'librarySave' } | { t: 'libraryWear'; id: string } | { t: 'variant'; slim: boolean } | { t: 'mojangCape'; id: string } | { t: 'uploadSkin'; png: string; slim: boolean }
  | { t: 'vset'; id: string; value: boolean | number } | { t: 'vopen'; id: string }
  | { t: 'vlisten'; id: string } | { t: 'vresetKey'; id: string } | { t: 'vresetKeys' } | { t: 'vlang'; code: string };

export function send(a: Action): void {
  console.log('mango:' + JSON.stringify(a));
}
