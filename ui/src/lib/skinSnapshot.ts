// 3D thumbnails of skins (the library cards): one hidden WebGL renderer draws every skin once at a slight side angle into a PNG, which the card
// shows as a plain image. One context for all cards (browsers allow only a handful), snapshots one after the other, cached per skin and model.
import { SkinRenderer, webglAvailable } from './skin3d';
import { glSafe, loadTexture } from './skinTexture';

let renderer: SkinRenderer | null = null;
const cache = new Map<string, string>();
let queue: Promise<unknown> = Promise.resolve();

/** Crops the just-drawn frame to the figure (a turned figure is not centred in its frame: one arm reaches further out), with an even margin.
 *  The rectangle comes from the geometry (SkinRenderer.projectedBounds), not from reading pixels back. */
function centred(src: HTMLCanvasElement, b: { x0: number; y0: number; x1: number; y1: number } | null): string {
  if (!b || b.x1 <= b.x0 || b.y1 <= b.y0) return src.toDataURL('image/png');
  const pad = 6, bw = b.x1 - b.x0, bh = b.y1 - b.y0;
  const out = document.createElement('canvas');
  out.width = bw + pad * 2; out.height = bh + pad * 2;
  const ctx = out.getContext('2d');
  if (!ctx) return src.toDataURL('image/png');
  ctx.drawImage(src, b.x0, b.y0, bw, bh, pad, pad, bw, bh);
  return out.toDataURL('image/png');
}

/** PNG data URL of the skin in 3D, or null when WebGL is not there or the image does not load (the card keeps its flat figure). */
export function skinSnapshot(url: string, slim: boolean): Promise<string | null> {
  const key = `${slim ? 's' : 'c'}:${url}`;
  const hit = cache.get(key);
  if (hit) return Promise.resolve(hit);
  const job = queue.then(async () => {
    try {
      if (typeof document === 'undefined' || !webglAvailable()) return null;
      // the same loader as the big viewer (CORS image for the launcher's image protocol): a plain <img> from another origin taints the
      // canvas and WebGL refuses it, which left the cards flat in the app
      const tex = await loadTexture(url, { allowPlain: false });
      if (!glSafe(tex)) return null;
      const img = tex.source;
      if (!renderer) {
        renderer = new SkinRenderer(document.createElement('canvas'), { slim });
        renderer.setActive(false);
      }
      renderer.setSlim(slim);
      renderer.setCape(null);
      renderer.setSkin(img);
      renderer.snapshot(240, 300);
      const png = centred(renderer.canvas, renderer.lastBounds);
      cache.set(key, png);
      return png;
    } catch { return null; }
  });
  queue = job;
  return job;
}
