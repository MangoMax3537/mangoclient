// Dependency-free WebGL1 renderer for the Minecraft player model, ported from the legacy launcher (src/renderer/js/skin3d.js).
// Cuboid geometry with the 64x64 UV unwrap incl. the second-layer parts (hat, jacket, sleeves, pants), classic (4 px) and slim (3 px)
// arms, nearest-neighbour sampling, one directional light, an idle breathing sway or a walking limb swing, and a cape on the back
// (64x32 cape texture on a 10x16x1 cuboid, standard unwrap). The geometry is pure and unit-tested; the GL class needs a canvas.

export type Vec3 = readonly [number, number, number];
export type PartName =
  | 'head' | 'hat' | 'body' | 'jacket' | 'rightArm' | 'rightSleeve' | 'leftArm' | 'leftSleeve'
  | 'rightLeg' | 'rightPants' | 'leftLeg' | 'leftPants' | 'cape';

export interface PartDef {
  name: PartName;
  /** width, height, depth in model units (1 unit = 1 skin pixel) */
  size: Vec3;
  /** UV origin in texture pixels */
  uv: readonly [number, number];
  pivot: Vec3;
  inflate: number;
  overlay: boolean;
  /** texture size the UV origin refers to */
  tex: readonly [number, number];
}

export const SKIN_TEX = [64, 64] as const;
export const CAPE_TEX = [64, 32] as const;

/** The 12 body parts. Arm width differs between classic (4) and slim (3); the arm hugs the body edge (x = 4) in both cases, so a slim arm's centre is half a unit closer. (The legacy renderer shifted it a further 0.5 into the body: fixed.) */
export function playerParts(slim: boolean): PartDef[] {
  const aw = slim ? 3 : 4;
  const p = (name: PartName, w: number, h: number, d: number, u: number, v: number, x: number, y: number, z: number, inflate: number, overlay: boolean): PartDef =>
    ({ name, size: [w, h, d], uv: [u, v], pivot: [x, y, z], inflate, overlay, tex: SKIN_TEX });
  return [
    p('head', 8, 8, 8, 0, 0, 0, 28, 0, 0, false),
    p('hat', 8, 8, 8, 32, 0, 0, 28, 0, 0.55, true),
    p('body', 8, 12, 4, 16, 16, 0, 18, 0, 0, false),
    p('jacket', 8, 12, 4, 16, 32, 0, 18, 0, 0.3, true),
    p('rightArm', aw, 12, 4, 40, 16, -(4 + aw / 2), 18, 0, 0, false),
    p('rightSleeve', aw, 12, 4, 40, 32, -(4 + aw / 2), 18, 0, 0.28, true),
    p('leftArm', aw, 12, 4, 32, 48, 4 + aw / 2, 18, 0, 0, false),
    p('leftSleeve', aw, 12, 4, 48, 48, 4 + aw / 2, 18, 0, 0.28, true),
    p('rightLeg', 4, 12, 4, 0, 16, -2, 6, 0, 0, false),
    p('rightPants', 4, 12, 4, 0, 32, -2, 6, 0, 0.28, true),
    p('leftLeg', 4, 12, 4, 16, 48, 2, 6, 0, 0, false),
    p('leftPants', 4, 12, 4, 0, 48, 2, 6, 0, 0.28, true),
  ];
}

/** Cape hinge depth: its front face (z = CAPE_Z + 0.5) stays behind the jacket layer (body back -2, inflated by 0.3). */
export const CAPE_Z = -2.9;
/** Cape: 10x16x1 on the 64x32 cape texture, hanging from the shoulders behind the body (its outer face looks backwards, see render). */
export const CAPE_PART: PartDef = { name: 'cape', size: [10, 16, 1], uv: [0, 0], pivot: [0, 24, CAPE_Z], inflate: 0, overlay: false, tex: CAPE_TEX };

export type Face = 'front' | 'back' | 'right' | 'left' | 'top' | 'bottom';
export const FACES: readonly Face[] = ['front', 'back', 'right', 'left', 'top', 'bottom'];

/** UV rect (x, y, w, h in texture pixels) of a cuboid face with the standard Minecraft unwrap. */
export function faceUv(face: Face, w: number, h: number, d: number, u: number, v: number): [number, number, number, number] {
  switch (face) {
    case 'front': return [u + d, v + d, w, h];
    case 'back': return [u + d + w + d, v + d, w, h];
    case 'right': return [u, v + d, d, h];
    case 'left': return [u + d + w, v + d, d, h];
    case 'top': return [u + d, v, w, d];
    case 'bottom': return [u + d + w, v, w, d];
  }
}

/** Texels the UV rectangle of a face is pulled in by (see boxGeometry). */
export const UV_INSET = 0.02;

export interface Geometry { pos: number[]; uvs: number[]; norms: number[]; idx: number[] }

/** Cuboid centred on the origin: 6 faces x 4 vertices, 36 indices, UVs normalised by the texture size. */
export function boxGeometry(w: number, h: number, d: number, u: number, v: number, inflate = 0, tex: readonly [number, number] = SKIN_TEX): Geometry {
  const x = w / 2 + inflate, y = h / 2 + inflate, z = d / 2 + inflate;
  const faces: { n: Vec3; c: Vec3[]; f: Face }[] = [
    { f: 'front', n: [0, 0, 1], c: [[-x, -y, z], [x, -y, z], [x, y, z], [-x, y, z]] },
    { f: 'back', n: [0, 0, -1], c: [[x, -y, -z], [-x, -y, -z], [-x, y, -z], [x, y, -z]] },
    { f: 'right', n: [-1, 0, 0], c: [[-x, -y, -z], [-x, -y, z], [-x, y, z], [-x, y, -z]] },
    { f: 'left', n: [1, 0, 0], c: [[x, -y, z], [x, -y, -z], [x, y, -z], [x, y, z]] },
    { f: 'top', n: [0, 1, 0], c: [[-x, y, z], [x, y, z], [x, y, -z], [-x, y, -z]] },
    { f: 'bottom', n: [0, -1, 0], c: [[-x, -y, -z], [x, -y, -z], [x, -y, z], [-x, -y, z]] },
  ];
  const pos: number[] = [], uvs: number[] = [], norms: number[] = [], idx: number[] = [];
  let base = 0;
  for (const f of faces) {
    const [uu, vv, uw, uh] = faceUv(f.f, w, h, d, u, v);
    const px = (n: number) => n / tex[0], py = (n: number) => n / tex[1];
    // a hair inside the face's texels: nearest sampling exactly on a face border can pick the neighbouring texel (thin wrong-coloured edges)
    const e = UV_INSET;
    const corners = [[px(uu + e), py(vv + uh - e)], [px(uu + uw - e), py(vv + uh - e)], [px(uu + uw - e), py(vv + e)], [px(uu + e), py(vv + e)]];
    for (let i = 0; i < 4; i++) { pos.push(...f.c[i]); uvs.push(...corners[i]); norms.push(...f.n); }
    idx.push(base, base + 1, base + 2, base, base + 2, base + 3);
    base += 4;
  }
  return { pos, uvs, norms, idx };
}

export const partGeometry = (p: PartDef): Geometry => boxGeometry(p.size[0], p.size[1], p.size[2], p.uv[0], p.uv[1], p.inflate, p.tex);

/** A legacy skin (64x32, or HD 2:1) has no left limbs / second layer: true when the texture must be expanded to square. */
export const isLegacySkin = (width: number, height: number): boolean => width === height * 2 && width >= 64;

/* ---- tiny mat4 (column-major, same maths as the legacy renderer) ---- */
type M4 = Float32Array;
const identity = (): M4 => new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]);
function perspective(fovy: number, aspect: number, near: number, far: number): M4 {
  const f = 1 / Math.tan(fovy / 2), nf = 1 / (near - far);
  return new Float32Array([f / aspect, 0, 0, 0, 0, f, 0, 0, 0, 0, (far + near) * nf, -1, 0, 0, 2 * far * near * nf, 0]);
}
function translate(m: M4, x: number, y: number, z: number): M4 {
  const o = new Float32Array(m);
  o[12] = m[0] * x + m[4] * y + m[8] * z + m[12];
  o[13] = m[1] * x + m[5] * y + m[9] * z + m[13];
  o[14] = m[2] * x + m[6] * y + m[10] * z + m[14];
  o[15] = m[3] * x + m[7] * y + m[11] * z + m[15];
  return o;
}
function rotateY(m: M4, a: number): M4 {
  const c = Math.cos(a), s = Math.sin(a), o = new Float32Array(m);
  for (let i = 0; i < 4; i++) { const a0 = m[i], a2 = m[i + 8]; o[i] = a0 * c - a2 * s; o[i + 8] = a0 * s + a2 * c; }
  return o;
}
function rotateX(m: M4, a: number): M4 {
  const c = Math.cos(a), s = Math.sin(a), o = new Float32Array(m);
  for (let i = 0; i < 4; i++) { const a1 = m[i + 4], a2 = m[i + 8]; o[i + 4] = a1 * c + a2 * s; o[i + 8] = a2 * c - a1 * s; }
  return o;
}
function rotateZ(m: M4, a: number): M4 {
  const c = Math.cos(a), s = Math.sin(a), o = new Float32Array(m);
  for (let i = 0; i < 4; i++) { const a0 = m[i], a1 = m[i + 4]; o[i] = a0 * c + a1 * s; o[i + 4] = a1 * c - a0 * s; }
  return o;
}
function scale(m: M4, x: number, y = x, z = x): M4 {
  const o = new Float32Array(m);
  for (let i = 0; i < 4; i++) { o[i] *= x; o[i + 4] *= y; o[i + 8] *= z; }
  return o;
}
export const m4 = { identity, perspective, translate, rotateX, rotateY, rotateZ, scale };

/* ---- MangoConfig cosmetics: wings and hats (mod/.../CosmeticModels.java) ----
   The mod works in Minecraft model space (y down, -z = the face). Here y is up and +z the face, so a point (x, y, z) there is (x, -y, -z) here,
   a turn about x keeps its angle and turns about y and z flip their sign. */

/** Mirrors the U coordinate of every face of a cuboid (the vanilla "mirrored" flag: the right wing is the left one mirrored). */
export function mirrorU(g: Geometry): Geometry {
  const uvs = [...g.uvs];
  for (let f = 0; f < uvs.length / 8; f++) {
    const us = [0, 1, 2, 3].map((k) => uvs[f * 8 + k * 2]);
    const lo = Math.min(...us), hi = Math.max(...us);
    for (let k = 0; k < 4; k++) uvs[f * 8 + k * 2] = lo + hi - us[k];
  }
  return { ...g, uvs };
}
/** Wings texture: 64x32, inner panel at uv (0,0), outer at (16,0), each an 8x16 plane. */
export const WINGS_TEX = [64, 32] as const;
/** Model matrices of the four wing panels (right inner / outer, left inner / outer), with the beat of the mod's standing / walking pose. */
export function wingMatrices(root: M4, time: number, walking: boolean, flap: boolean): { right: boolean; inner: M4; outer: M4 }[] {
  const speed = walking ? 3.0 : 2.0;
  const amp = flap ? (walking ? 0.18 : 0.12) : 0;
  const beat = Math.sin(time * speed), lag = Math.sin(time * speed - 1.1);
  const sweep = 0.32 + amp * 0.35 * beat, raise = -0.38 + amp * beat, fold = 0.22 + amp * 0.8 * (1 + lag);
  const out: { right: boolean; inner: M4; outer: M4 }[] = [];
  for (const side of [-1, 1]) {
    // the body's top (the neck) is at y 24; the wings sit 2.4 behind it, a little apart and below
    let m = translate(root, 0, bobOffset(time, walking) + 24, 0);
    m = translate(m, side * 1.5, -1.5, -2.4);
    m = rotateY(m, side * sweep);
    m = rotateZ(m, -side * raise);
    m = scale(m, 1.65);
    const centre = side < 0 ? -4 : 4; // the panel spans x 0..8 (left) or -8..0 (right), y -2..14 in the mod's space
    const inner = translate(m, centre, -6, 0);
    let j = translate(m, side * 8, 0, 0);
    j = rotateY(j, side * fold);
    out.push({ right: side < 0, inner, outer: translate(j, centre, -6, 0) });
  }
  return out;
}

/** A hat as the mod describes it (assets/mangoconfig/cosmetics/hats/<id>.json): boxes in head space with box-UV corners. */
export interface HatModel {
  textureSize: [number, number];
  glow?: boolean;
  bob?: boolean;
  parts: { uv: [number, number]; from: [number, number, number]; size: [number, number, number]; pivot?: [number, number, number]; rotation?: [number, number, number]; inflate?: number; mirror?: boolean }[];
}
/** Model matrix of one hat box: on the head (which turns), at its pivot, turned (roll, yaw, pitch like the game), centred on the box. */
export function hatPartMatrix(head: M4, part: HatModel['parts'][number], time: number, bob: boolean): M4 {
  // head matrix = the head's centre (y 28); the mod's head space starts at the neck, 4 lower
  let m = translate(head, 0, -4 + (bob ? Math.sin(time * 1.8) * 0.4 : 0), 0);
  const p = part.pivot ?? [0, 0, 0], r = (part.rotation ?? [0, 0, 0]).map((d) => (d * Math.PI) / 180);
  m = translate(m, p[0], -p[1], -p[2]);
  m = rotateZ(m, -r[2]); m = rotateY(m, -r[1]); m = rotateX(m, r[0]);
  const f = part.from, s = part.size;
  m = translate(m, f[0] + s[0] / 2, -(f[1] + s[1] / 2), -(f[2] + s[2] / 2));
  return part.mirror ? scale(m, -1, 1, 1) : m;
}

const VERT = `
attribute vec3 aPos; attribute vec2 aUV; attribute vec3 aNormal;
uniform mat4 uProj; uniform mat4 uView; uniform mat4 uModel; uniform float uBright;
varying vec2 vUV; varying float vLight;
void main() {
  vec3 n = normalize(mat3(uModel) * aNormal);
  float diff = max(dot(n, normalize(vec3(-0.45, 0.75, 0.9))), 0.0);
  vLight = mix(0.62 + 0.38 * diff, 1.0, uBright);
  vUV = aUV;
  gl_Position = uProj * uView * uModel * vec4(aPos, 1.0);
}`;
// The canvas is premultiplied (the one mode every engine composites the same way); the texture holds straight alpha, so the shader premultiplies.
// uOpaque = 1 for the base layer: like the game, the base layer ignores the skin's alpha (only the overlay layer and the cape are cut out).
const FRAG = `
precision highp float;
varying vec2 vUV; varying float vLight; uniform sampler2D uTex; uniform float uOpaque;
void main() {
  vec4 c = texture2D(uTex, vUV);
  // base layer: opaque. Overlay layer and cape: cut out like the game (a texel is either there or not), so a half-transparent texel can never
  // hide what lies behind it (that was the "see-through" effect: blended texels wrote depth before what was behind them was drawn)
  if (uOpaque > 0.5) c.a = 1.0;
  else if (c.a < 0.5) discard;
  else c.a = 1.0;
  gl_FragColor = vec4(c.rgb * vLight, 1.0);
}`;

export type Pose = 'idle' | 'walking';
export type TextureSource = HTMLImageElement | ImageBitmap | HTMLCanvasElement;

interface GlPart { def: PartDef; pos: WebGLBuffer; uv: WebGLBuffer; norm: WebGLBuffer; idx: WebGLBuffer; count: number }

function compile(gl: WebGLRenderingContext, type: number, src: string): WebGLShader {
  const sh = gl.createShader(type);
  if (!sh) throw new Error('WebGL: no shader');
  gl.shaderSource(sh, src); gl.compileShader(sh);
  if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) throw new Error(`Shader failed: ${gl.getShaderInfoLog(sh)}`);
  return sh;
}

/** Square 64x64 (or HD) skin from a legacy 2:1 skin: the right limbs are mirrored into the left slots. */
export function expandLegacy(src: TextureSource, doc: Document = document): HTMLCanvasElement {
  const w = (src as { width: number }).width;
  const s = w / 64;
  const c = doc.createElement('canvas');
  c.width = w; c.height = w;
  const ctx = c.getContext('2d');
  if (!ctx) return c;
  ctx.imageSmoothingEnabled = false;
  ctx.drawImage(src, 0, 0);
  const mirror = (sx: number, sy: number, bw: number, bh: number, dx: number, dy: number) => {
    ctx.save();
    ctx.translate((dx + bw) * s, dy * s); ctx.scale(-1, 1);
    ctx.drawImage(c, sx * s, sy * s, bw * s, bh * s, 0, 0, bw * s, bh * s);
    ctx.restore();
  };
  mirror(0, 16, 16, 16, 16, 48);
  mirror(40, 16, 16, 16, 32, 48);
  return c;
}

/** Walking swing: about +-35 degrees (0.61 rad) at 6 rad/s. */
export const WALK_SWING = 0.61;
export const swingAngle = (time: number, walking: boolean): number => (walking ? Math.sin(time * 6) * WALK_SWING : Math.sin(time * 1.2) * 0.07);
export const bobOffset = (time: number, walking: boolean): number => (walking ? Math.abs(Math.sin(time * 6)) * 0.5 : 0);

/**
 * Model matrix of a body part: arms and legs rotate around the shoulder / hip joint (6 units above the limb centre), arms opposite to the legs
 * on the same side, the head turns a little. Pure, so the tests check exactly what is drawn.
 */
export function partMatrix(name: PartName, pivot: Vec3, root: M4, time: number, walking: boolean): M4 {
  const swing = swingAngle(time, walking);
  let m = translate(root, 0, bobOffset(time, walking), 0);
  const [px, py, pz] = pivot;
  if (/^right(Arm|Sleeve)$/.test(name)) { m = translate(m, px, py + 6, pz); m = rotateX(m, swing); m = translate(m, 0, -6, 0); }
  else if (/^left(Arm|Sleeve)$/.test(name)) { m = translate(m, px, py + 6, pz); m = rotateX(m, -swing); m = translate(m, 0, -6, 0); }
  else if (/Leg|Pants/.test(name)) { const dir = name.startsWith('right') ? -1 : 1; m = translate(m, px, py + 6, pz); m = rotateX(m, walking ? swing * dir : 0); m = translate(m, 0, -6, 0); }
  else if (name === 'head' || name === 'hat') { m = translate(m, px, py, pz); m = rotateY(m, Math.sin(time * 0.5) * 0.12); }
  else m = translate(m, px, py, pz);
  return m;
}
/** Cape matrix: hangs from the shoulders, leans back a little and sways a little; its outer face is turned to the back of the player. */
export function capeMatrix(root: M4, time: number, walking: boolean, animated: boolean): M4 {
  const lean = !animated ? (walking ? 0.3 : 0.09) : walking ? 0.28 + Math.abs(Math.sin(time * 6)) * 0.22 : 0.09 + Math.sin(time * 1.2) * 0.03;
  let m = translate(root, 0, bobOffset(time, walking), 0);
  m = translate(m, 0, 24, CAPE_Z);
  m = rotateX(m, lean);
  m = translate(m, 0, -8, 0);
  return rotateY(m, Math.PI);
}

export const IDLE_ROTATION = 0.5;
/** A little from above, so the model reads as 3D and not as a flat front view. */
export const IDLE_PITCH = 0.16;
export const DEFAULT_DISTANCE = 76;
export const WINGS_DISTANCE = 128;
/** Height of the model's centre (feet 0, top of the head 32). */
export const MODEL_CENTER = 16;
export const MAX_PITCH = 0.5;

export class SkinRenderer {
  readonly gl: WebGLRenderingContext;
  slim: boolean;
  rotation = IDLE_ROTATION;
  pitch = IDLE_PITCH;
  /** The figure's pixel rectangle in the last snapshot (see projectedBounds). */
  lastBounds: { x0: number; y0: number; x1: number; y1: number } | null = null;
  /** Camera distance from the model's centre (further out while wings are on: they are wider than the player). */
  distance = DEFAULT_DISTANCE;
  autoRotate = true;
  pose: Pose = 'idle';
  /** Cape sway on (default); off = the cape hangs still. */
  capeAnim = true;
  time = 0;
  ready = false;
  destroyed = false;
  active = true;
  /** Called when the GL context is lost (the viewer then switches to the flat fallback). */
  onLost: (() => void) | null = null;

  #prog: WebGLProgram;
  #loc: { aPos: number; aUV: number; aNormal: number; uProj: WebGLUniformLocation | null; uView: WebGLUniformLocation | null; uModel: WebGLUniformLocation | null; uTex: WebGLUniformLocation | null; uOpaque: WebGLUniformLocation | null; uBright: WebGLUniformLocation | null };
  #skinTex: WebGLTexture | null;
  #capeTex: WebGLTexture | null = null;
  #hasCape = false;
  #parts: GlPart[] = [];
  #cape: GlPart | null = null;
  // cosmetics
  #wingsTex: WebGLTexture | null = null;
  #wings: { right: [GlPart, GlPart]; left: [GlPart, GlPart] } | null = null;
  #wingsOn = false;
  #wingsGlow = false;
  /** Wings beat (the mod's "Animate Wings"). */
  flap = true;
  #hatTex: WebGLTexture | null = null;
  #hat: { model: HatModel; parts: GlPart[] } | null = null;
  #frame = 0;
  #timer: ReturnType<typeof setTimeout> | null = null;
  #last = 0;
  #cleanup: (() => void) | null = null;

  constructor(readonly canvas: HTMLCanvasElement, opts: { slim?: boolean; rotation?: number } = {}) {
    const gl = canvas.getContext('webgl', { alpha: true, antialias: true, premultipliedAlpha: true });
    if (!gl) throw new Error('WebGL is not available');
    this.gl = gl;
    this.slim = !!opts.slim;
    this.rotation = opts.rotation ?? IDLE_ROTATION;
    const prog = gl.createProgram();
    if (!prog) throw new Error('WebGL: no program');
    gl.attachShader(prog, compile(gl, gl.VERTEX_SHADER, VERT));
    gl.attachShader(prog, compile(gl, gl.FRAGMENT_SHADER, FRAG));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(`Program link failed: ${gl.getProgramInfoLog(prog)}`);
    gl.useProgram(prog);
    this.#prog = prog;
    this.#loc = {
      aPos: gl.getAttribLocation(prog, 'aPos'), aUV: gl.getAttribLocation(prog, 'aUV'), aNormal: gl.getAttribLocation(prog, 'aNormal'),
      uProj: gl.getUniformLocation(prog, 'uProj'), uView: gl.getUniformLocation(prog, 'uView'), uModel: gl.getUniformLocation(prog, 'uModel'), uTex: gl.getUniformLocation(prog, 'uTex'), uOpaque: gl.getUniformLocation(prog, 'uOpaque'), uBright: gl.getUniformLocation(prog, 'uBright'),
    };
    gl.enable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
    gl.enable(gl.CULL_FACE); gl.cullFace(gl.BACK);
    this.#skinTex = gl.createTexture();
    this.#buildParts();
    this.#bindInput();
    this.#queue();
  }

  #makePart(def: PartDef, geo?: Geometry): GlPart {
    const gl = this.gl;
    const g = geo ?? partGeometry(def);
    const mk = (target: number, data: ArrayBufferView): WebGLBuffer => {
      const b = gl.createBuffer();
      if (!b) throw new Error('WebGL: no buffer');
      gl.bindBuffer(target, b); gl.bufferData(target, data, gl.STATIC_DRAW);
      return b;
    };
    return {
      def, count: g.idx.length,
      pos: mk(gl.ARRAY_BUFFER, new Float32Array(g.pos)), uv: mk(gl.ARRAY_BUFFER, new Float32Array(g.uvs)),
      norm: mk(gl.ARRAY_BUFFER, new Float32Array(g.norms)), idx: mk(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(g.idx)),
    };
  }
  #freePart(p: GlPart): void { const gl = this.gl; gl.deleteBuffer(p.pos); gl.deleteBuffer(p.uv); gl.deleteBuffer(p.norm); gl.deleteBuffer(p.idx); }
  #buildParts(): void {
    for (const p of this.#parts) this.#freePart(p);
    this.#parts = playerParts(this.slim).map((d) => this.#makePart(d));
    if (!this.#cape) this.#cape = this.#makePart(CAPE_PART);
  }

  setSlim(slim: boolean): void { if (this.slim !== slim) { this.slim = slim; this.#buildParts(); } }
  setPose(p: Pose): void { this.pose = p; }
  setCapeAnim(on: boolean): void { this.capeAnim = on; }

  /** Texture bytes through a 2D canvas (straight alpha). This avoids the engine's own image path for WebGL (colour management, premultiplication, decode quirks). */
  #upload(tex: WebGLTexture | null, src: TextureSource | HTMLCanvasElement): void {
    const gl = this.gl;
    const w = (src as { width: number }).width, h = (src as { height: number }).height;
    const c = document.createElement('canvas');
    c.width = w; c.height = h;
    const ctx = c.getContext('2d', { willReadFrequently: true });
    if (!ctx) throw new Error('no 2d context');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0);
    const px = ctx.getImageData(0, 0, w, h).data; // throws SecurityError when tainted
    gl.bindTexture(gl.TEXTURE_2D, tex);
    gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    gl.pixelStorei(gl.UNPACK_ALIGNMENT, 4);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array(px.buffer, px.byteOffset, px.byteLength));
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
  }
  /** Throws (SecurityError) when the image is cross-origin without CORS: the caller then uses the flat fallback. */
  setSkin(src: TextureSource): void {
    const w = (src as { width: number }).width, h = (src as { height: number }).height;
    this.#upload(this.#skinTex, isLegacySkin(w, h) ? expandLegacy(src) : src);
    this.ready = true;
  }
  setCape(src: TextureSource | null): void {
    if (!src) { this.#hasCape = false; return; }
    if (!this.#capeTex) this.#capeTex = this.gl.createTexture();
    this.#upload(this.#capeTex, src);
    this.#hasCape = true;
  }
  get hasCape(): boolean { return this.#hasCape; }

  /** MangoConfig wings: their texture (null = none); `glow` = drawn at full brightness (phoenix, crystal). */
  setWings(src: TextureSource | null, glow = false): void {
    if (!src) { this.#wingsOn = false; this.distance = DEFAULT_DISTANCE; return; }
    if (!this.#wings) {
      const def = (u: number): PartDef => ({ name: 'cape', size: [8, 16, 0], uv: [u, 0], pivot: [0, 0, 0], inflate: 0, overlay: true, tex: WINGS_TEX });
      const geo = (u: number, right: boolean) => { const g = boxGeometry(8, 16, 0, u, 0, 0, WINGS_TEX); return right ? mirrorU(g) : g; };
      this.#wings = {
        right: [this.#makePart(def(0), geo(0, true)), this.#makePart(def(16), geo(16, true))],
        left: [this.#makePart(def(0), geo(0, false)), this.#makePart(def(16), geo(16, false))],
      };
    }
    if (!this.#wingsTex) this.#wingsTex = this.gl.createTexture();
    this.#upload(this.#wingsTex, src);
    this.#wingsOn = true; this.#wingsGlow = glow;
    this.distance = WINGS_DISTANCE;
  }
  /** A MangoConfig hat: its model and texture (null = none). */
  setHat(model: HatModel | null, src: TextureSource | null): void {
    if (this.#hat) { for (const p of this.#hat.parts) this.#freePart(p); this.#hat = null; }
    if (!model || !src) return;
    const tex = model.textureSize;
    const parts = model.parts.map((q) => {
      const g = boxGeometry(q.size[0], q.size[1], q.size[2], q.uv[0], q.uv[1], q.inflate ?? 0, tex);
      return this.#makePart({ name: 'hat', size: q.size, uv: q.uv, pivot: [0, 0, 0], inflate: q.inflate ?? 0, overlay: true, tex }, q.mirror ? mirrorU(g) : g);
    });
    if (!this.#hatTex) this.#hatTex = this.gl.createTexture();
    this.#upload(this.#hatTex, src);
    this.#hat = { model, parts };
  }

  resetView(): void { this.rotation = IDLE_ROTATION; this.pitch = IDLE_PITCH; this.autoRotate = true; }

  #bindInput(): void {
    const c = this.canvas;
    let drag = false, lx = 0, ly = 0;
    const down = (e: PointerEvent) => { drag = true; this.autoRotate = false; lx = e.clientX; ly = e.clientY; c.style.cursor = 'grabbing'; try { c.setPointerCapture(e.pointerId); } catch { /* synthetic */ } };
    const move = (e: PointerEvent) => {
      if (!drag) return;
      this.rotation += (e.clientX - lx) * 0.012;
      this.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, this.pitch + (e.clientY - ly) * 0.006));
      lx = e.clientX; ly = e.clientY;
    };
    const up = (e: PointerEvent) => { drag = false; c.style.cursor = 'grab'; try { c.releasePointerCapture(e.pointerId); } catch { /* none */ } };
    const dbl = () => this.resetView();
    const key = (e: KeyboardEvent) => {
      const step = e.key === 'ArrowLeft' ? -0.15 : e.key === 'ArrowRight' ? 0.15 : 0;
      if (step) { e.preventDefault(); this.autoRotate = false; this.rotation += step; }
      else if (e.key === 'ArrowUp' || e.key === 'ArrowDown') { e.preventDefault(); this.autoRotate = false; this.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, this.pitch + (e.key === 'ArrowUp' ? -0.1 : 0.1))); }
      else if (e.key === 'Home' || e.key === '0') { this.resetView(); }
    };
    const lost = (e: Event) => { e.preventDefault(); this.ready = false; this.onLost?.(); };
    c.addEventListener('pointerdown', down); c.addEventListener('pointermove', move); c.addEventListener('pointerup', up); c.addEventListener('pointercancel', up);
    c.addEventListener('dblclick', dbl); c.addEventListener('keydown', key); c.addEventListener('webglcontextlost', lost);
    c.style.cursor = 'grab'; c.style.touchAction = 'none';
    this.#cleanup = () => {
      c.removeEventListener('pointerdown', down); c.removeEventListener('pointermove', move); c.removeEventListener('pointerup', up); c.removeEventListener('pointercancel', up);
      c.removeEventListener('dblclick', dbl); c.removeEventListener('keydown', key); c.removeEventListener('webglcontextlost', lost);
    };
  }

  /** DPR-aware size from the CSS box; false while the canvas has no size. */
  #resize(): boolean {
    const dpr = Math.min(globalThis.devicePixelRatio || 1, 2);
    const w = Math.floor(this.canvas.clientWidth * dpr), h = Math.floor(this.canvas.clientHeight * dpr);
    if (w === 0 || h === 0) return false;
    if (this.canvas.width !== w || this.canvas.height !== h) { this.canvas.width = w; this.canvas.height = h; }
    this.gl.viewport(0, 0, w, h);
    return true;
  }

  #queue(delay = 0): void {
    if (this.destroyed || !this.active || this.#frame || this.#timer) return;
    const go = () => { this.#timer = null; this.#frame = requestAnimationFrame(this.#tick); };
    if (delay) this.#timer = setTimeout(go, delay); else go();
  }
  #tick = (now: number): void => this.#frameLoop(now);
  #frameLoop(now: number): void {
    this.#frame = 0;
    if (this.destroyed || !this.active) return;
    this.#queue(1000 / 30);
    if (!this.ready || !this.#resize()) return;
    const dt = this.#last ? Math.min(0.1, (now - this.#last) / 1000) : 0;
    this.#last = now;
    this.render(dt);
  }

  /** One frame; `dt` seconds advance the animation clock. */
  render(dt = 0): void {
    const gl = this.gl, L = this.#loc;
    if (Number.isFinite(dt)) this.time += dt;
    if (this.autoRotate) this.rotation += dt * 0.35;
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.uniformMatrix4fv(L.uProj, false, perspective(Math.PI / 5, this.canvas.width / this.canvas.height, 0.1, 200));
    gl.uniformMatrix4fv(L.uView, false, translate(identity(), 0, 0, -this.distance));
    gl.activeTexture(gl.TEXTURE0);
    gl.uniform1i(L.uTex, 0);

    const walking = this.pose === 'walking';
    // turn and tilt around the model's centre, so it stays in the middle of the view from every angle
    const root = translate(rotateY(rotateX(identity(), this.pitch), this.rotation), 0, -MODEL_CENTER, 0);
    const place = (name: PartName, pivot: Vec3): M4 => partMatrix(name, pivot, root, this.time, walking);
    const draw = (p: GlPart, model: M4) => {
      gl.uniformMatrix4fv(L.uModel, false, model);
      const bind = (buf: WebGLBuffer, loc: number, size: number) => { gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.enableVertexAttribArray(loc); gl.vertexAttribPointer(loc, size, gl.FLOAT, false, 0, 0); };
      bind(p.pos, L.aPos, 3); bind(p.uv, L.aUV, 2); bind(p.norm, L.aNormal, 3);
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, p.idx);
      gl.drawElements(gl.TRIANGLES, p.count, gl.UNSIGNED_SHORT, 0);
    };

    // base layer (opaque) and the cape first, then the alpha overlay layer, so blending is correct
    gl.bindTexture(gl.TEXTURE_2D, this.#skinTex);
    gl.uniform1f(L.uOpaque, 1);
    for (const p of this.#parts) if (!p.def.overlay) draw(p, place(p.def.name, p.def.pivot));
    gl.uniform1f(L.uOpaque, 0);
    if (this.#hasCape && this.#cape && this.#capeTex) {
      gl.bindTexture(gl.TEXTURE_2D, this.#capeTex);
      draw(this.#cape, capeMatrix(root, this.time, walking, this.capeAnim));
      gl.bindTexture(gl.TEXTURE_2D, this.#skinTex);
    }
    for (const p of this.#parts) if (p.def.overlay) draw(p, place(p.def.name, p.def.pivot));

    // cosmetics: thin panels and hat boxes are seen from both sides
    gl.disable(gl.CULL_FACE);
    if (this.#wingsOn && this.#wings && this.#wingsTex) {
      gl.bindTexture(gl.TEXTURE_2D, this.#wingsTex);
      gl.uniform1f(L.uBright, this.#wingsGlow ? 1 : 0);
      for (const w of wingMatrices(root, this.time, walking, this.flap)) {
        const [inner, outer] = w.right ? this.#wings.right : this.#wings.left;
        draw(inner, w.inner); draw(outer, w.outer);
      }
    }
    if (this.#hat && this.#hatTex) {
      gl.bindTexture(gl.TEXTURE_2D, this.#hatTex);
      gl.uniform1f(L.uBright, this.#hat.model.glow ? 1 : 0);
      const head = place('head', this.#parts.find((p) => p.def.name === 'head')?.def.pivot ?? [0, 28, 0]);
      this.#hat.model.parts.forEach((q, i) => draw(this.#hat!.parts[i], hatPartMatrix(head, q, this.time, !!this.#hat!.model.bob)));
    }
    gl.uniform1f(L.uBright, 0);
    gl.enable(gl.CULL_FACE);
  }

  /** Pixel rectangle the figure covers in the current frame, from the geometry itself (every corner of every body part through the same
   *  matrices the frame was drawn with): exact, and independent of reading pixels back, which some engines do not do reliably. */
  projectedBounds(): { x0: number; y0: number; x1: number; y1: number } {
    const w = this.canvas.width, h = this.canvas.height;
    const proj = perspective(Math.PI / 5, w / h, 0.1, 200);
    const view = translate(identity(), 0, 0, -this.distance);
    const root = translate(rotateY(rotateX(identity(), this.pitch), this.rotation), 0, -MODEL_CENTER, 0);
    const mul = (m: M4, v: number[]) => [0, 1, 2, 3].map((r) => m[r] * v[0] + m[r + 4] * v[1] + m[r + 8] * v[2] + m[r + 12] * v[3]);
    let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
    for (const p of this.#parts) {
      const model = partMatrix(p.def.name, p.def.pivot, root, this.time, this.pose === 'walking');
      const [sx, sy, sz] = p.def.size.map((n) => n / 2 + p.def.inflate);
      for (const cx of [-sx, sx]) for (const cy of [-sy, sy]) for (const cz of [-sz, sz]) {
        const c = mul(proj, mul(view, mul(model, [cx, cy, cz, 1])));
        const px = ((c[0] / c[3]) * 0.5 + 0.5) * w, py = (1 - ((c[1] / c[3]) * 0.5 + 0.5)) * h;
        x0 = Math.min(x0, px); x1 = Math.max(x1, px); y0 = Math.min(y0, py); y1 = Math.max(y1, py);
      }
    }
    return { x0: Math.max(0, Math.floor(x0)), y0: Math.max(0, Math.floor(y0)), x1: Math.min(w, Math.ceil(x1)), y1: Math.min(h, Math.ceil(y1)) };
  }

  /** One still frame at a fixed angle as a PNG data URL (library thumbnails); the renderer must not be running (setActive(false)). */
  snapshot(w: number, h: number, rotation = 0.6): string {
    const gl = this.gl, keep = { r: this.rotation, p: this.pitch, a: this.autoRotate, t: this.time, pose: this.pose, d: this.distance };
    this.canvas.width = w; this.canvas.height = h;
    gl.viewport(0, 0, w, h);
    // close enough that the figure fills the picture (the card scales the image down)
    Object.assign(this, { rotation, pitch: IDLE_PITCH, autoRotate: false, time: 0, pose: 'idle' as Pose, distance: 56 });
    this.render(0);
    this.lastBounds = this.projectedBounds();
    const url = this.canvas.toDataURL('image/png');
    Object.assign(this, { rotation: keep.r, pitch: keep.p, autoRotate: keep.a, time: keep.t, pose: keep.pose, distance: keep.d });
    return url;
  }

  setActive(on: boolean): void {
    this.active = on;
    if (!on) { if (this.#frame) cancelAnimationFrame(this.#frame); if (this.#timer) clearTimeout(this.#timer); this.#frame = 0; this.#timer = null; return; }
    this.#last = 0; this.#queue();
  }

  destroy(): void {
    if (this.destroyed) return;
    this.destroyed = true;
    this.setActive(false);
    this.#cleanup?.();
    for (const p of this.#parts) this.#freePart(p);
    if (this.#cape) this.#freePart(this.#cape);
    const gl = this.gl;
    if (this.#skinTex) gl.deleteTexture(this.#skinTex);
    if (this.#capeTex) gl.deleteTexture(this.#capeTex);
    if (this.#wingsTex) gl.deleteTexture(this.#wingsTex);
    if (this.#hatTex) gl.deleteTexture(this.#hatTex);
    if (this.#wings) for (const p of [...this.#wings.left, ...this.#wings.right]) this.#freePart(p);
    if (this.#hat) for (const p of this.#hat.parts) this.#freePart(p);
    gl.deleteProgram(this.#prog);
    gl.getExtension('WEBGL_lose_context')?.loseContext();
  }
}

export function webglAvailable(doc: Document = document): boolean {
  try { const c = doc.createElement('canvas'); return !!(c.getContext('webgl') || c.getContext('experimental-webgl')); } catch { return false; }
}
