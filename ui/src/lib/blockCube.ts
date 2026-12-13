// Draws an isometric block from its three face textures onto a 2D canvas, texel by texel: every texel becomes the exact parallelogram
// it covers on the cube, so faces are never stretched, cut or blurred, edges meet without seams and the pixel art stays crisp at any
// size. Shading is Minecraft's: top 100 %, left 80 %, right 60 %. A texture that cannot be read back (a tainted image) is drawn with an
// affine drawImage instead, which is still exact in shape.

export type Face = 'top' | 'left' | 'right';
export type FaceSource = CanvasImageSource & { width: number; height: number };

const SHADE: Record<Face, number> = { top: 1, left: 0.8, right: 0.6 };

/** Edge length `a` of the cube for a box of `w`×`h` px: `fit` = share of the shorter side the hexagon's width takes. */
export function cubeGeometry(w: number, h: number, fit: number, lift = 0) {
  const a = (Math.min(w, h) * fit) / Math.sqrt(3);
  const hw = (a * Math.sqrt(3)) / 2; // half the hexagon's width
  const x0 = w / 2 - hw;
  const y0 = h / 2 - a - lift * a; // the hexagon is 2a tall, centred (`lift` raises it a little over its shadow)
  return { a, hw, x0, y0 };
}

/** Origin, u axis and v axis (whole face) of each face, in canvas px. */
export function faceAxes(g: ReturnType<typeof cubeGeometry>): Record<Face, { o: [number, number]; u: [number, number]; v: [number, number] }> {
  const { a, hw, x0, y0 } = g;
  return {
    top: { o: [x0, y0 + a / 2], u: [hw, -a / 2], v: [hw, a / 2] },
    left: { o: [x0, y0 + a / 2], u: [hw, a / 2], v: [0, a] },
    right: { o: [x0 + hw, y0 + a], u: [hw, -a / 2], v: [0, a] },
  };
}

function pixels(img: FaceSource): ImageData | null {
  try {
    const c = document.createElement('canvas');
    c.width = img.width; c.height = img.height;
    const x = c.getContext('2d', { willReadFrequently: true });
    if (!x) return null;
    x.drawImage(img, 0, 0);
    return x.getImageData(0, 0, c.width, c.height);
  } catch { return null; } // tainted
}

export function drawCube(ctx: CanvasRenderingContext2D, w: number, h: number, fit: number, lift: number, faces: Record<Face, FaceSource>): void {
  ctx.clearRect(0, 0, w, h);
  const axes = faceAxes(cubeGeometry(w, h, fit, lift));
  for (const f of ['top', 'left', 'right'] as const) {
    const img = faces[f];
    const { o, u, v } = axes[f];
    const data = pixels(img);
    const s = SHADE[f];
    if (!data) {
      ctx.save();
      ctx.imageSmoothingEnabled = false;
      ctx.setTransform(u[0] / img.width, u[1] / img.width, v[0] / img.height, v[1] / img.height, o[0], o[1]);
      ctx.drawImage(img, 0, 0);
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.fillStyle = `rgba(0,0,0,${1 - s})`;
      ctx.beginPath(); ctx.moveTo(o[0], o[1]); ctx.lineTo(o[0] + u[0], o[1] + u[1]); ctx.lineTo(o[0] + u[0] + v[0], o[1] + u[1] + v[1]); ctx.lineTo(o[0] + v[0], o[1] + v[1]); ctx.closePath(); ctx.fill();
      ctx.restore();
      continue;
    }
    const tw = data.width, th = data.height;
    const du: [number, number] = [u[0] / tw, u[1] / tw], dv: [number, number] = [v[0] / th, v[1] / th];
    ctx.lineWidth = 0.6; ctx.lineJoin = 'miter';
    for (let ty = 0; ty < th; ty++) {
      for (let tx = 0; tx < tw; tx++) {
        const i = (ty * tw + tx) * 4;
        const al = data.data[i + 3];
        if (al === 0) continue;
        const col = `rgba(${Math.round(data.data[i] * s)},${Math.round(data.data[i + 1] * s)},${Math.round(data.data[i + 2] * s)},${al / 255})`;
        const px = o[0] + du[0] * tx + dv[0] * ty, py = o[1] + du[1] * tx + dv[1] * ty;
        ctx.beginPath();
        ctx.moveTo(px, py);
        ctx.lineTo(px + du[0], py + du[1]);
        ctx.lineTo(px + du[0] + dv[0], py + du[1] + dv[1]);
        ctx.lineTo(px + dv[0], py + dv[1]);
        ctx.closePath();
        ctx.fillStyle = col; ctx.fill();
        // a hairline of the same colour closes the anti-aliased gaps between neighbouring texels (opaque texels only)
        if (al === 255) { ctx.strokeStyle = col; ctx.stroke(); }
      }
    }
  }
}
