#!/usr/bin/env node
/*
 * Builds every cosmetic texture MangoClient ships from the sources in
 * tools/cosmetics, with resvg. One file (or two) per cosmetic, so each can be
 * designed on its own:
 *
 *   Any source may use <image href="{{MANGO_LOGO}}" .../> for the MangoClient
 *   logo (assets/brand/icon.png, 512x512 pixel art).
 *
 *   cosmetics/capes/<id>.svg   viewBox="0 0 160 256": the outside of the cape,
 *                              top at the shoulders. The root <svg> carries
 *                              data-inner="#rrggbb", the colour of the side
 *                              against the back and of the edges.
 *   cosmetics/wings/<id>.svg   viewBox="0 0 256 256": the player's LEFT wing seen
 *                              from behind, transparent around it. It is fixed
 *                              to the back at about (0, 32) and reaches out to
 *                              the right; the right wing is its mirror image.
 *                              x 128 is the joint: the outer half is a second
 *                              panel, hinged there, that folds as the wing beats.
 *   cosmetics/hats/<id>.json   the hat's boxes (see CosmeticModels.java), and
 *   cosmetics/hats/<id>.svg    its texture, viewBox = the json's textureSize,
 *                              painted in the boxes' UV layout.
 *
 * Out, under src/main/resources/assets/mangoconfig:
 *   textures/cosmetics/capes/<id>.png   1024x512, the 64x32 cape layout at 16x
 *                                       (cape and elytra both)
 *   textures/cosmetics/wings/<id>.png   1024x512, four 8x16 wing faces at 16x
 *   textures/cosmetics/hats/<id>.png    the hat texture at 16 px per unit
 *   cosmetics/hats/<id>.json            the hat model, as the mod reads it
 *   textures/cosmetics/preview/*.png    256x256 cards for the wardrobe; a hat's
 *                                       is a 3D render of its real model
 *
 *   NODE_PATH=<dir with @resvg/resvg-js> node generate-cosmetics.js [cape:mango wings:angel hat:crown ...]
 */
const fs = require('fs');
const path = require('path');
const { Resvg } = require('@resvg/resvg-js');

const SRC = path.join(__dirname, 'cosmetics');
const RES = path.join(__dirname, '../src/main/resources/assets/mangoconfig');
const TEX = path.join(RES, 'textures/cosmetics');
for (const d of ['capes', 'wings', 'hats', 'preview']) fs.mkdirSync(path.join(TEX, d), { recursive: true });
fs.mkdirSync(path.join(RES, 'cosmetics/hats'), { recursive: true });

const uri = (png) => 'data:image/png;base64,' + Buffer.from(png).toString('base64');
// The MangoClient logo (512x512 pixel art), for sources that write href="{{MANGO_LOGO}}".
const LOGO = uri(fs.readFileSync(path.join(__dirname, '../../assets/brand/icon.png')));
const render = (svg, width) => new Resvg(svg.replaceAll('{{MANGO_LOGO}}', LOGO), { fitTo: { mode: 'width', value: width } }).render().asPng();
const write = (file, png) => fs.writeFileSync(file, png);

// --- capes --------------------------------------------------------------------

function cape(id) {
  const svg = fs.readFileSync(path.join(SRC, 'capes', id + '.svg'), 'utf8');
  const inner = /data-inner="(#[0-9a-fA-F]{3,8})"/.exec(svg)?.[1] ?? '#202020';
  const art = uri(render(svg, 320));
  // 64x32 units at 16x. Cape box uv(0,0) 10x16x1: outside face at (1,1).
  // Elytra box uv(22,0) 10x20x2: outside faces at (24,2) and (36,2).
  const tex = `<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="512" viewBox="0 0 1024 512">
    <rect x="0" y="0" width="352" height="272" fill="${inner}"/>
    <image href="${art}" x="16" y="16" width="160" height="256" preserveAspectRatio="none"/>
    <rect x="352" y="0" width="384" height="352" fill="${inner}"/>
    <image href="${art}" x="384" y="32" width="160" height="320" preserveAspectRatio="none"/>
    <image href="${art}" x="576" y="32" width="160" height="320" preserveAspectRatio="none"/>
  </svg>`;
  write(path.join(TEX, 'capes', id + '.png'), render(tex, 1024));
  const preview = `<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256">
    <defs><clipPath id="c"><rect x="56" y="12" width="144" height="230" rx="12"/></clipPath>
    <filter id="s" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="0" dy="5" stdDeviation="6" flood-color="#000" flood-opacity="0.45"/></filter></defs>
    <g filter="url(#s)"><g clip-path="url(#c)"><image href="${art}" x="56" y="12" width="144" height="230" preserveAspectRatio="none"/></g></g>
  </svg>`;
  write(path.join(TEX, 'preview', 'cape_' + id + '.png'), render(preview, 256));
}

// --- wings --------------------------------------------------------------------

function wings(id) {
  const svg = fs.readFileSync(path.join(SRC, 'wings', id + '.svg'), 'utf8');
  const art = uri(render(svg, 512));
  // Each wing is two hinged 8x16 planes (see CosmeticModels): the inner half of
  // the art (x 0-128) and the outer half (x 128-256), each with a front face and
  // a back face. 64x32 units at 16x: inner front, inner back, outer front, outer
  // back, side by side. Back faces run the other way, so they are mirrored.
  const face = (slot, half, flip) => {
    const x = slot * 128;
    const img = `<image href="${art}" x="${-half * 128}" y="0" width="256" height="256"/>`;
    const inner = flip ? `<g transform="translate(128 0) scale(-1 1)">${img}</g>` : img;
    return `<svg x="${x}" y="0" width="128" height="256" viewBox="0 0 128 256">${inner}</svg>`;
  };
  const tex = `<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="512" viewBox="0 0 1024 512">
    ${face(0, 0, false)}${face(1, 0, true)}${face(2, 1, false)}${face(3, 1, true)}
  </svg>`;
  write(path.join(TEX, 'wings', id + '.png'), render(tex, 1024));
  const preview = `<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256">
    <defs><filter id="s" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="0" dy="5" stdDeviation="7" flood-color="#000" flood-opacity="0.4"/></filter></defs>
    <g filter="url(#s)">
      <image href="${art}" x="128" y="44" width="124" height="124"/>
      <image href="${art}" x="-128" y="44" width="124" height="124" transform="scale(-1 1)"/>
    </g>
  </svg>`;
  write(path.join(TEX, 'preview', 'wings_' + id + '.png'), render(preview, 256));
}

// --- hats ---------------------------------------------------------------------

// Rotation as ModelPart applies it: the vector goes through X, then Y, then Z.
function rotate([x, y, z], [pitch, yaw, roll]) {
  const r = Math.PI / 180;
  const [cx, sx] = [Math.cos(pitch * r), Math.sin(pitch * r)];
  const [cy, sy] = [Math.cos(yaw * r), Math.sin(yaw * r)];
  const [cz, sz] = [Math.cos(roll * r), Math.sin(roll * r)];
  [y, z] = [y * cx - z * sx, y * sx + z * cx];
  [x, z] = [x * cy + z * sy, -x * sy + z * cy];
  [x, y] = [x * cz - y * sz, x * sz + y * cz];
  return [x, y, z];
}

// Box UV faces: [uv rect, corner at (u0,v0), corner at (u1,v0), corner at (u0,v1), outward normal, light].
// Model space: y down, -z is the face's front, +x the player's left.
function faces(u, v, [x0, y0, z0], [dx, dy, dz]) {
  const [x1, y1, z1] = [x0 + dx, y0 + dy, z0 + dz];
  return [
    [[u + dz, v + dz, dx, dy], [x0, y0, z0], [x1, y0, z0], [x0, y1, z0], [0, 0, -1], 0.86], // north: the front
    [[u + 2 * dz + dx, v + dz, dx, dy], [x1, y0, z1], [x0, y0, z1], [x1, y1, z1], [0, 0, 1], 0.86], // south: the back
    [[u, v + dz, dz, dy], [x0, y0, z1], [x0, y0, z0], [x0, y1, z1], [-1, 0, 0], 0.7], // the player's right
    [[u + dz + dx, v + dz, dz, dy], [x1, y0, z0], [x1, y0, z1], [x1, y1, z0], [1, 0, 0], 0.7], // the player's left
    [[u + dz, v, dx, dz], [x0, y0, z1], [x1, y0, z1], [x0, y0, z0], [0, -1, 0], 1.0], // top
    [[u + dz + dx, v, dx, dz], [x0, y1, z0], [x1, y1, z0], [x0, y1, z1], [0, 1, 0], 0.5], // bottom
  ];
}

// Orthographic, from in front, above, and the player's left.
const RX = [0.866, 0, 0.866];
const RY = [0.35, 0.95, -0.35];
const TOWARD = [0.8227, -0.6062, -0.8227];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];

function hatPreview(model, texPng, withHead) {
  const [tw, th] = model.textureSize;
  const quads = [];
  const add = (corners, normal, light, fill, rect) => {
    if (dot(normal, TOWARD) <= 1e-4) return;
    const [a, b, c] = corners;
    const centre = [(b[0] + c[0]) / 2, (b[1] + c[1]) / 2, (b[2] + c[2]) / 2];
    quads.push({ corners: corners.map(p => [dot(p, RX), dot(p, RY)]), light, fill, rect, depth: dot(centre, TOWARD) });
  };
  if (withHead) {
    for (const f of faces(0, 0, [-4, -8, -4], [8, 8, 8])) add([f[1], f[2], f[3]], f[4], f[5], '#7A808C', null);
  }
  for (const part of model.parts) {
    const pivot = part.pivot ?? [0, 0, 0];
    const rot = part.rotation ?? [0, 0, 0];
    const g = part.inflate ?? 0;
    const from = part.from.map(c => c - g);
    const size = part.size.map(c => c + 2 * g);
    const world = (p) => { const q = rotate(p, rot); return [q[0] + pivot[0], q[1] + pivot[1], q[2] + pivot[2]]; };
    const uvFaces = faces(part.uv[0], part.uv[1], part.from, part.size);
    const shapeFaces = faces(part.uv[0], part.uv[1], from, size);
    uvFaces.forEach((f, i) => {
      const s = shapeFaces[i];
      add([world(s[1]), world(s[2]), world(s[3])], rotate(f[4], rot), f[5], null, f[0]);
    });
  }
  quads.sort((a, b) => a.depth - b.depth);
  const pts = quads.flatMap(q => { const [a, b, c] = q.corners; return [a, b, c, [b[0] + c[0] - a[0], b[1] + c[1] - a[1]]]; });
  const minX = Math.min(...pts.map(p => p[0])), maxX = Math.max(...pts.map(p => p[0]));
  const minY = Math.min(...pts.map(p => p[1])), maxY = Math.max(...pts.map(p => p[1]));
  const s = Math.min(212 / (maxX - minX), 212 / (maxY - minY));
  const ox = 128 - (minX + maxX) / 2 * s, oy = 128 - (minY + maxY) / 2 * s;
  const P = (p) => [p[0] * s + ox, p[1] * s + oy];
  const tex = uri(texPng);
  let body = '';
  quads.forEach((q, i) => {
    const [a, b, c] = q.corners.map(P);
    const d = [b[0] + c[0] - a[0], b[1] + c[1] - a[1]];
    const poly = `${a} ${b} ${d} ${c}`;
    const shade = `<polygon points="${poly}" fill="#000" fill-opacity="${(1 - q.light).toFixed(2)}"/>`;
    if (q.fill) {
      body += `<polygon points="${poly}" fill="${q.fill}"/>${shade}`;
      return;
    }
    const [u0, v0, w, h] = q.rect;
    if (w <= 0 || h <= 0) return;
    const ma = (b[0] - a[0]) / w, mb = (b[1] - a[1]) / w, mc = (c[0] - a[0]) / h, md = (c[1] - a[1]) / h;
    const me = a[0] - ma * u0 - mc * v0, mf = a[1] - mb * u0 - md * v0;
    body += `<g transform="matrix(${ma} ${mb} ${mc} ${md} ${me} ${mf})">
        <clipPath id="q${i}"><rect x="${u0}" y="${v0}" width="${w}" height="${h}"/></clipPath>
        <use href="#tex" clip-path="url(#q${i})"/></g>${shade}`;
  });
  return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="256" height="256" viewBox="0 0 256 256">
    <defs><image id="tex" href="${tex}" x="0" y="0" width="${tw}" height="${th}" preserveAspectRatio="none"/></defs>${body}</svg>`;
}

function hat(id) {
  const model = JSON.parse(fs.readFileSync(path.join(SRC, 'hats', id + '.json'), 'utf8'));
  const [tw] = model.textureSize;
  const svg = fs.readFileSync(path.join(SRC, 'hats', id + '.svg'), 'utf8');
  const png = render(svg, tw * 16);
  write(path.join(TEX, 'hats', id + '.png'), png);
  fs.writeFileSync(path.join(RES, 'cosmetics/hats', id + '.json'), JSON.stringify(model, null, 2) + '\n');
  // The card shows the hat alone; the check render shows it on a head.
  write(path.join(TEX, 'preview', 'hat_' + id + '.png'), render(hatPreview(model, png, false), 256));
  if (process.env.HAT_CHECK) write(process.env.HAT_CHECK, render(hatPreview(model, png, true), 256));
}

// --- run ----------------------------------------------------------------------

const list = (dir, ext) => fs.readdirSync(path.join(SRC, dir)).filter(f => f.endsWith(ext)).map(f => f.slice(0, -ext.length));
const jobs = { cape, wings, hat };
const wanted = process.argv.slice(2);
const all = [...list('capes', '.svg').map(id => `cape:${id}`), ...list('wings', '.svg').map(id => `wings:${id}`),
  ...list('hats', '.json').map(id => `hat:${id}`)];
for (const job of wanted.length ? wanted : all) {
  const [kind, id] = job.split(':');
  jobs[kind](id);
  console.log('built ' + job);
}
