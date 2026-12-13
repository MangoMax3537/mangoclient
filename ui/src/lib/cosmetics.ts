// MangoConfig cosmetics for the launcher: the catalogue (same ids and names as mod/.../Cosmetics.java), and the bundled images and hat models
// taken straight from the mod's resources (vite alias @cosmetics), so the launcher's preview always matches what the game draws.
import type { HatModel } from './skin3d';

export type CosmeticSlot = 'cape' | 'wings' | 'hat';
export interface CosmeticItem { slot: CosmeticSlot; id: string; name: string }

export const COSMETICS: CosmeticItem[] = [
  { slot: 'cape', id: 'mango', name: 'Mango' }, { slot: 'cape', id: 'sunset', name: 'Sunset' }, { slot: 'cape', id: 'midnight', name: 'Midnight' },
  { slot: 'cape', id: 'aurora', name: 'Aurora' }, { slot: 'cape', id: 'ocean', name: 'Ocean' }, { slot: 'cape', id: 'sakura', name: 'Sakura' },
  { slot: 'cape', id: 'ember', name: 'Ember' }, { slot: 'cape', id: 'forest', name: 'Forest' }, { slot: 'cape', id: 'plus', name: 'Mango+' },
  { slot: 'cape', id: 'staff', name: 'Staff' },
  { slot: 'wings', id: 'angel', name: 'Angel' }, { slot: 'wings', id: 'demon', name: 'Demon' }, { slot: 'wings', id: 'butterfly', name: 'Butterfly' },
  { slot: 'wings', id: 'phoenix', name: 'Phoenix' }, { slot: 'wings', id: 'crystal', name: 'Crystal' },
  { slot: 'hat', id: 'crown', name: 'Crown' }, { slot: 'hat', id: 'tophat', name: 'Top Hat' }, { slot: 'hat', id: 'halo', name: 'Halo' },
  { slot: 'hat', id: 'horns', name: 'Horns' }, { slot: 'hat', id: 'mango', name: 'Mango' },
];
/** Wings that light themselves in the game (drawn at full brightness). */
export const GLOWING_WINGS = new Set(['phoenix', 'crystal']);

const urls = (m: Record<string, string>) => Object.fromEntries(Object.entries(m).map(([k, v]) => [(k.split('/').pop() ?? k).replace(/\.png$/, ''), v]));
const previews = urls(import.meta.glob('@cosmetics/textures/cosmetics/preview/*.png', { eager: true, query: '?url', import: 'default' }) as Record<string, string>);
const capes = urls(import.meta.glob('@cosmetics/textures/cosmetics/capes/*.png', { eager: true, query: '?url', import: 'default' }) as Record<string, string>);
const wings = urls(import.meta.glob('@cosmetics/textures/cosmetics/wings/*.png', { eager: true, query: '?url', import: 'default' }) as Record<string, string>);
const hats = urls(import.meta.glob('@cosmetics/textures/cosmetics/hats/*.png', { eager: true, query: '?url', import: 'default' }) as Record<string, string>);
const hatModels = Object.fromEntries(Object.entries(import.meta.glob('@cosmetics/cosmetics/hats/*.json', { eager: true, import: 'default' }) as Record<string, HatModel>)
  .map(([k, v]) => [(k.split('/').pop() ?? k).replace(/\.json$/, ''), v]));

/** The square picture of an item (the mod's own preview). */
export const previewUrl = (slot: CosmeticSlot, id: string): string | null => previews[`${slot}_${id}`] ?? null;
/** The texture the 3D preview draws. */
export const textureUrl = (slot: CosmeticSlot, id: string): string | null => (slot === 'cape' ? capes : slot === 'wings' ? wings : hats)[id] ?? null;
export const hatModel = (id: string): HatModel | null => hatModels[id] ?? null;
