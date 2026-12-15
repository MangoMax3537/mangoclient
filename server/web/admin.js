'use strict';
/*
 * The MangoClient team panel (intern.mangoclient.com).
 *
 * Sign-in: login + password, then a 6-digit code from an authenticator app.
 * The panel: one page, eleven views, fed by /api/*. Everything is drawn with
 * textContent and plain SVG: no library, no inline handlers, nothing a player
 * name or server address could inject into.
 */

const OS_LABELS = { win32: 'Windows', darwin: 'macOS', linux: 'Linux' };
const FALLBACK_ROLES = [
  { id: 'owner', label: 'Owner', color: '#ffc83d', level: 100, builtin: true, panel: true },
  { id: 'engineer', label: 'Engineer', color: '#b48cff', level: 80, builtin: true, panel: true },
  { id: 'support', label: 'Support', color: '#4ea3ff', level: 60, builtin: true, panel: true },
  { id: 'mangoplus', label: 'Mango+', color: '#ffad32', level: 20, builtin: true, panel: false },
];
const INITIAL_COLORS = ['#ffad32', '#7fa9c4', '#86b86b', '#ed665c', '#ffc83d', '#4ea3ff', '#b48cff', '#c4c0b5'];
const LIVE_MS = 10_000;
const SLOW_MS = 30_000;

// Phosphor (bold) paths, 256 x 256.
const ICONS = {
  'squares-four': 'M100,36H56A20,20,0,0,0,36,56v44a20,20,0,0,0,20,20h44a20,20,0,0,0,20-20V56A20,20,0,0,0,100,36ZM96,96H60V60H96ZM200,36H156a20,20,0,0,0-20,20v44a20,20,0,0,0,20,20h44a20,20,0,0,0,20-20V56A20,20,0,0,0,200,36Zm-4,60H160V60h36Zm-96,40H56a20,20,0,0,0-20,20v44a20,20,0,0,0,20,20h44a20,20,0,0,0,20-20V156A20,20,0,0,0,100,136Zm-4,60H60V160H96Zm104-60H156a20,20,0,0,0-20,20v44a20,20,0,0,0,20,20h44a20,20,0,0,0,20-20V156A20,20,0,0,0,200,136Zm-4,60H160V160h36Z',
  broadcast: 'M128,84a44,44,0,1,0,44,44A44.05,44.05,0,0,0,128,84Zm0,64a20,20,0,1,1,20-20A20,20,0,0,1,128,148Zm77.39,12.7A83.94,83.94,0,0,1,190.61,184a12,12,0,0,1-17.89-16,59.92,59.92,0,0,0,0-80,12,12,0,0,1,17.89-16,84.07,84.07,0,0,1,14.78,88.7ZM83.28,168a12,12,0,0,1-17.89,16,83.94,83.94,0,0,1,0-112A12,12,0,0,1,83.28,88a59.92,59.92,0,0,0,0,80ZM252,128a123.63,123.63,0,0,1-35.43,86.78A12,12,0,1,1,199.43,198a99.88,99.88,0,0,0,0-140,12,12,0,0,1,17.14-16.8A123.63,123.63,0,0,1,252,128ZM56.57,198a12,12,0,0,1-17.14,16.8,123.89,123.89,0,0,1,0-173.56A12,12,0,0,1,56.57,58a99.88,99.88,0,0,0,0,140Z',
  'hard-drives': 'M208,36H48A20,20,0,0,0,28,56V200a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V56A20,20,0,0,0,208,36Zm-4,24v56H52V60ZM52,196V140H204v56ZM160,88a16,16,0,1,1,16,16A16,16,0,0,1,160,88Zm32,80a16,16,0,1,1-16-16A16,16,0,0,1,192,168Z',
  'users-three': 'M164.38,181.1a52,52,0,1,0-72.76,0,75.89,75.89,0,0,0-30,28.89,12,12,0,0,0,20.78,12,53,53,0,0,1,91.22,0,12,12,0,1,0,20.78-12A75.89,75.89,0,0,0,164.38,181.1ZM100,144a28,28,0,1,1,28,28A28,28,0,0,1,100,144Zm147.21,9.59a12,12,0,0,1-16.81-2.39c-8.33-11.09-19.85-19.59-29.33-21.64a12,12,0,0,1-1.82-22.91,20,20,0,1,0-24.78-28.3,12,12,0,1,1-21-11.6,44,44,0,1,1,73.28,48.35,92.18,92.18,0,0,1,22.85,21.69A12,12,0,0,1,247.21,153.59Zm-192.28-24c-9.48,2.05-21,10.55-29.33,21.65A12,12,0,0,1,6.41,136.79,92.37,92.37,0,0,1,29.26,115.1a44,44,0,1,1,73.28-48.35,12,12,0,1,1-21,11.6,20,20,0,1,0-24.78,28.3,12,12,0,0,1-1.82,22.91Z',
  'rocket-launch': 'M227.85,46.89a20,20,0,0,0-18.74-18.74c-13.13-.77-46.65.42-74.48,28.24L131,60H74.36a19.83,19.83,0,0,0-14.14,5.86L25.87,100.19a20,20,0,0,0,11.35,33.95l37.14,5.18,42.32,42.32,5.19,37.18A19.88,19.88,0,0,0,135.34,235a20.13,20.13,0,0,0,6.37,1,19.9,19.9,0,0,0,14.1-5.87l34.34-34.35A19.85,19.85,0,0,0,196,181.64V125l3.6-3.59C227.43,93.54,228.62,60,227.85,46.89ZM76,84h31L75.75,115.28l-27.23-3.8ZM151.6,73.37A72.27,72.27,0,0,1,204,52a72.17,72.17,0,0,1-21.38,52.41L128,159,97,128ZM172,180l-27.49,27.49-3.8-27.23L172,149Zm-72,22c-8.71,11.85-26.19,26-60,26a12,12,0,0,1-12-12c0-33.84,14.12-51.32,26-60A12,12,0,1,1,68.18,175.3C62.3,179.63,55.51,187.8,53,203c15.21-2.51,23.37-9.3,27.7-15.18A12,12,0,1,1,100,202Z',
  crown: 'M252,80a32,32,0,1,0-60,15.45l-20.86,25.66L150.82,74.4a32,32,0,1,0-45.64,0L84.87,121.11,64,95.45a32,32,0,1,0-35,15.78l14,84.06A19.94,19.94,0,0,0,62.78,212H193.22A19.94,19.94,0,0,0,213,195.29l14-84.06A32.05,32.05,0,0,0,252,80Zm-32-8a8,8,0,1,1-8,8A8,8,0,0,1,220,72ZM128,44a8,8,0,1,1-8,8A8,8,0,0,1,128,44ZM36,72a8,8,0,1,1-8,8A8,8,0,0,1,36,72ZM189.83,188H66.17L55.29,122.78l23.4,28.79A12,12,0,0,0,88,156a12.87,12.87,0,0,0,1.63-.11,12,12,0,0,0,9.37-7.1L127.18,84l.82,0,.82,0L157,148.79a12,12,0,0,0,9.37,7.1A12.87,12.87,0,0,0,168,156a12,12,0,0,0,9.31-4.43l23.4-28.79Z',
  gear: 'M128,76a52,52,0,1,0,52,52A52.06,52.06,0,0,0,128,76Zm0,80a28,28,0,1,1,28-28A28,28,0,0,1,128,156Zm92-27.21v-1.58l14-17.51a12,12,0,0,0,2.23-10.59A111.75,111.75,0,0,0,225,71.89,12,12,0,0,0,215.89,66L193.61,63.5l-1.11-1.11L190,40.1A12,12,0,0,0,184.11,31a111.67,111.67,0,0,0-27.23-11.27A12,12,0,0,0,146.3,22L128.79,36h-1.58L109.7,22a12,12,0,0,0-10.59-2.23A111.75,111.75,0,0,0,71.89,31.05,12,12,0,0,0,66,40.11L63.5,62.39,62.39,63.5,40.1,66A12,12,0,0,0,31,71.89,111.67,111.67,0,0,0,19.77,99.12,12,12,0,0,0,22,109.7l14,17.51v1.58L22,146.3a12,12,0,0,0-2.23,10.59,111.75,111.75,0,0,0,11.29,27.22A12,12,0,0,0,40.11,190l22.28,2.48,1.11,1.11L66,215.9A12,12,0,0,0,71.89,225a111.67,111.67,0,0,0,27.23,11.27A12,12,0,0,0,109.7,234l17.51-14h1.58l17.51,14a12,12,0,0,0,10.59,2.23A111.75,111.75,0,0,0,184.11,225a12,12,0,0,0,5.91-9.06l2.48-22.28,1.11-1.11L215.9,190a12,12,0,0,0,9.06-5.91,111.67,111.67,0,0,0,11.27-27.23A12,12,0,0,0,234,146.3Zm-24.12-4.89a70.1,70.1,0,0,1,0,8.2,12,12,0,0,0,2.61,8.22l12.84,16.05A86.47,86.47,0,0,1,207,166.86l-20.43,2.27a12,12,0,0,0-7.65,4,69,69,0,0,1-5.8,5.8,12,12,0,0,0-4,7.65L166.86,207a86.47,86.47,0,0,1-10.49,4.35l-16.05-12.85a12,12,0,0,0-7.5-2.62c-.24,0-.48,0-.72,0a70.1,70.1,0,0,1-8.2,0,12.06,12.06,0,0,0-8.22,2.6L99.63,211.33A86.47,86.47,0,0,1,89.14,207l-2.27-20.43a12,12,0,0,0-4-7.65,69,69,0,0,1-5.8-5.8,12,12,0,0,0-7.65-4L49,166.86a86.47,86.47,0,0,1-4.35-10.49l12.84-16.05a12,12,0,0,0,2.61-8.22,70.1,70.1,0,0,1,0-8.2,12,12,0,0,0-2.61-8.22L44.67,99.63A86.47,86.47,0,0,1,49,89.14l20.43-2.27a12,12,0,0,0,7.65-4,69,69,0,0,1,5.8-5.8,12,12,0,0,0,4-7.65L89.14,49a86.47,86.47,0,0,1,10.49-4.35l16.05,12.85a12.06,12.06,0,0,0,8.22,2.6,70.1,70.1,0,0,1,8.2,0,12,12,0,0,0,8.22-2.6l16.05-12.85A86.47,86.47,0,0,1,166.86,49l2.27,20.43a12,12,0,0,0,4,7.65,69,69,0,0,1,5.8,5.8,12,12,0,0,0,7.65,4L207,89.14a86.47,86.47,0,0,1,4.35,10.49l-12.84,16.05A12,12,0,0,0,195.88,123.9Z',
  'user-circle': 'M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20ZM79.57,196.57a60,60,0,0,1,96.86,0,83.72,83.72,0,0,1-96.86,0ZM100,120a28,28,0,1,1,28,28A28,28,0,0,1,100,120ZM194,179.94a83.48,83.48,0,0,0-29-23.42,52,52,0,1,0-74,0,83.48,83.48,0,0,0-29,23.42,84,84,0,1,1,131.9,0Z',
  scroll: 'M92,92a12,12,0,0,1,12-12h60a12,12,0,0,1,0,24H104A12,12,0,0,1,92,92Zm12,52h60a12,12,0,0,0,0-24H104a12,12,0,0,0,0,24Zm132,48a36,36,0,0,1-36,36H88a36,36,0,0,1-36-36V64a12,12,0,0,0-24,0c0,3.73,3.35,6.51,3.38,6.54l-.18-.14h0A12,12,0,1,1,16.81,89.59h0C15.49,88.62,4,79.55,4,64A36,36,0,0,1,40,28H176a36,36,0,0,1,36,36V164h4a12,12,0,0,1,7.2,2.4C224.51,167.38,236,176.45,236,192ZM92.62,172.2A12,12,0,0,1,104,164h84V64a12,12,0,0,0-12-12H73.94A35.88,35.88,0,0,1,76,64V192a12,12,0,0,0,24,0c0-3.58-3.17-6.38-3.2-6.4A12,12,0,0,1,92.62,172.2ZM212,192a7.69,7.69,0,0,0-1.24-4h-87a30.32,30.32,0,0,1,.26,4,35.84,35.84,0,0,1-2.06,12H200A12,12,0,0,0,212,192Z',
  'sign-out': 'M124,216a12,12,0,0,1-12,12H48a12,12,0,0,1-12-12V40A12,12,0,0,1,48,28h64a12,12,0,0,1,0,24H60V204h52A12,12,0,0,1,124,216Zm108.49-96.49-40-40a12,12,0,0,0-17,17L195,116H112a12,12,0,0,0,0,24h83l-19.52,19.51a12,12,0,0,0,17,17l40-40A12,12,0,0,0,232.49,119.51Z',
  'identification-card': 'M148,108a12,12,0,0,1,12-12h28a12,12,0,0,1,0,24H160A12,12,0,0,1,148,108Zm40,28H168a12,12,0,0,0,0,24h20a12,12,0,0,0,0-24Zm48-80V200a20,20,0,0,1-20,20H40a20,20,0,0,1-20-20V56A20,20,0,0,1,40,36H216A20,20,0,0,1,236,56Zm-24,4H44V196H212ZM58.28,159.37A43.82,43.82,0,0,1,71.53,142a36,36,0,1,1,56.94,0,43.84,43.84,0,0,1,13.26,17.37,12,12,0,0,1-22.15,9.26C116.48,161.19,108.42,156,100,156s-16.47,5.2-19.59,12.63a12,12,0,1,1-22.13-9.26ZM88,120a12,12,0,1,0,12-12A12,12,0,0,0,88,120Z',
  'lock-simple': 'M208,76H180V56A52,52,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76ZM100,56a28,28,0,0,1,56,0V76H100ZM204,204H52V100H204Z',
  'lock-simple-open': 'M208,76H100V56a28,28,0,0,1,28-28c13.51,0,25.65,9.62,28.24,22.39a12,12,0,1,0,23.52-4.78C174.87,21.5,153.1,4,128,4A52.06,52.06,0,0,0,76,56V76H48A20,20,0,0,0,28,96V208a20,20,0,0,0,20,20H208a20,20,0,0,0,20-20V96A20,20,0,0,0,208,76Zm-4,128H52V100H204Z',
  key: 'M196,76a16,16,0,1,1-16-16A16,16,0,0,1,196,76Zm48,22.74A84.3,84.3,0,0,1,160.11,180H160a83.52,83.52,0,0,1-23.65-3.38l-7.86,7.87A12,12,0,0,1,120,188H108v12a12,12,0,0,1-12,12H84v12a12,12,0,0,1-12,12H40a20,20,0,0,1-20-20V187.31a19.86,19.86,0,0,1,5.86-14.14l53.52-53.52A84,84,0,1,1,244,98.74ZM202.43,53.57A59.48,59.48,0,0,0,158,36c-32,1-58,27.89-58,59.89a59.69,59.69,0,0,0,4.2,22.19,12,12,0,0,1-2.55,13.21L44,189v23H60V200a12,12,0,0,1,12-12H84V176a12,12,0,0,1,12-12h19l9.65-9.65a12,12,0,0,1,13.22-2.55A59.58,59.58,0,0,0,160,156h.08c32,0,58.87-26.07,59.89-58A59.55,59.55,0,0,0,202.43,53.57Z',
  'download-simple': 'M228,144v64a12,12,0,0,1-12,12H40a12,12,0,0,1-12-12V144a12,12,0,0,1,24,0v52H204V144a12,12,0,0,1,24,0Zm-108.49,8.49a12,12,0,0,0,17,0l40-40a12,12,0,0,0-17-17L140,115V32a12,12,0,0,0-24,0v83L96.49,95.51a12,12,0,0,0-17,17Z',
  x: 'M208.49,191.51a12,12,0,0,1-17,17L128,145,64.49,208.49a12,12,0,0,1-17-17L111,128,47.51,64.49a12,12,0,0,1,17-17L128,111l63.51-63.52a12,12,0,0,1,17,17L145,128Z',
  trash: 'M216,48H180V36A28,28,0,0,0,152,8H104A28,28,0,0,0,76,36V48H40a12,12,0,0,0,0,24h4V208a20,20,0,0,0,20,20H192a20,20,0,0,0,20-20V72h4a12,12,0,0,0,0-24ZM100,36a4,4,0,0,1,4-4h48a4,4,0,0,1,4,4V48H100Zm88,168H68V72H188ZM116,104v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Zm48,0v64a12,12,0,0,1-24,0V104a12,12,0,0,1,24,0Z',
  copy: 'M216,28H88A12,12,0,0,0,76,40V76H40A12,12,0,0,0,28,88V216a12,12,0,0,0,12,12H168a12,12,0,0,0,12-12V180h36a12,12,0,0,0,12-12V40A12,12,0,0,0,216,28ZM156,204H52V100H156Zm48-48H180V88a12,12,0,0,0-12-12H100V52H204Z',
  'arrow-clockwise': 'M244,56v48a12,12,0,0,1-12,12H184a12,12,0,1,1,0-24H201.1l-19-17.38c-.13-.12-.26-.24-.38-.37A76,76,0,1,0,127,204h1a75.53,75.53,0,0,0,52.15-20.72,12,12,0,0,1,16.49,17.45A99.45,99.45,0,0,1,128,228h-1.37A100,100,0,1,1,198.51,57.06L220,76.72V56a12,12,0,0,1,24,0Z',
  plus: 'M228,128a12,12,0,0,1-12,12H140v76a12,12,0,0,1-24,0V140H40a12,12,0,0,1,0-24h76V40a12,12,0,0,1,24,0v76h76A12,12,0,0,1,228,128Z',
  check: 'M232.49,80.49l-128,128a12,12,0,0,1-17,0l-56-56a12,12,0,1,1,17-17L96,183,215.51,63.51a12,12,0,0,1,17,17Z',
  'pencil-simple': 'M230.14,70.54,185.46,25.85a20,20,0,0,0-28.29,0L33.86,149.17A19.85,19.85,0,0,0,28,163.31V208a20,20,0,0,0,20,20H92.69a19.86,19.86,0,0,0,14.14-5.86L230.14,98.82a20,20,0,0,0,0-28.28ZM91,204H52V165l84-84,39,39ZM192,103,153,64l18.34-18.34,39,39Z',
  desktop: 'M208,36H48A28,28,0,0,0,20,64V172a28,28,0,0,0,28,28h68v12H96a12,12,0,0,0,0,24h64a12,12,0,0,0,0-24H140V200h68a28,28,0,0,0,28-28V64A28,28,0,0,0,208,36ZM48,60H208a4,4,0,0,1,4,4v72H44V64A4,4,0,0,1,48,60ZM208,176H48a4,4,0,0,1-4-4V160H212v12A4,4,0,0,1,208,176Z',
  'device-mobile': 'M176,12H80A28,28,0,0,0,52,40V216a28,28,0,0,0,28,28h96a28,28,0,0,0,28-28V40A28,28,0,0,0,176,12ZM76,76H180V180H76Zm4-40h96a4,4,0,0,1,4,4V52H76V40A4,4,0,0,1,80,36Zm96,184H80a4,4,0,0,1-4-4V204H180v12A4,4,0,0,1,176,220Z',
};

const $ = (id) => document.getElementById(id);
const loginEl = $('login');
const panel = $('panel');

const nf = new Intl.NumberFormat('de-DE');
const dateFmt = new Intl.DateTimeFormat('de-DE', { day: '2-digit', month: '2-digit', year: 'numeric' });
const dateTimeFmt = new Intl.DateTimeFormat('de-DE', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
const fullFmt = new Intl.DateTimeFormat('de-DE', { day: '2-digit', month: '2-digit', year: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit' });
const timeFmt = new Intl.DateTimeFormat('de-DE', { hour: '2-digit', minute: '2-digit' });

let view = 'overview';
let timers = [];
let liveRows = [];
let liveSort = { key: 'since', dir: 1 };
let dirRows = [];
let installRows = [];
let me = null; // {login, role, level, account, sessions} from /api/me
let roleMeta = { roles: FALLBACK_ROLES, you: { role: '', level: 0 } };

// --- small helpers -------------------------------------------------------------

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = text;
  return node;
}

const SVG = 'http://www.w3.org/2000/svg';
function svgEl(tag, attrs) {
  const node = document.createElementNS(SVG, tag);
  for (const [k, v] of Object.entries(attrs || {})) node.setAttribute(k, v);
  return node;
}

function icon(name) {
  const svg = svgEl('svg', { viewBox: '0 0 256 256', class: 'icon', 'aria-hidden': 'true', focusable: 'false' });
  svg.appendChild(svgEl('path', { d: ICONS[name] || '' }));
  return svg;
}

function fillIcons(root) {
  for (const node of root.querySelectorAll('[data-icon]')) {
    if (!node.querySelector(':scope > svg.icon')) node.prepend(icon(node.dataset.icon));
  }
}

function button(label, className, iconName, onClick) {
  const b = el('button', 'btn ' + (className || ''));
  b.type = 'button';
  if (iconName) b.appendChild(icon(iconName));
  if (label) b.appendChild(el('span', null, label));
  if (onClick) b.addEventListener('click', onClick);
  return b;
}

function say(node, message) {
  node.textContent = message || '';
}

let toastTimer;
function toast(message, bad) {
  const node = $('toast');
  node.textContent = message;
  node.className = 'toast' + (bad ? ' bad' : '');
  node.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { node.hidden = true; }, 3600);
}

// The server answers in short English; the panel speaks German.
const MESSAGES = {
  'wrong login or password': 'Login oder Passwort falsch.',
  'too many wrong tries; this login is locked for a few minutes': 'Zu viele Fehlversuche. Dieser Login ist für ein paar Minuten gesperrt.',
  'this login is disabled': 'Dieser Login ist gesperrt.',
  'wrong code - check the time on your phone': 'Falscher Code. Prüfe, ob die Uhrzeit auf deinem Handy stimmt.',
  'wrong code': 'Falscher Code.',
  'this code was used already, wait for the next one': 'Dieser Code wurde schon benutzt. Warte auf den nächsten.',
  'too many wrong codes, sign in again': 'Zu viele falsche Codes. Bitte melde dich neu an.',
  '2FA is already set up for this login': '2FA ist für diesen Login schon eingerichtet.',
  'pick a password other than the start password': 'Nimm ein anderes Passwort als das Start-Passwort.',
  'password: at least 12 characters': 'Das Passwort braucht mindestens 12 Zeichen.',
  'password: at most 200 characters': 'Das Passwort darf höchstens 200 Zeichen haben.',
  'password: must not contain the login name': 'Das Passwort darf deinen Login-Namen nicht enthalten.',
  'the current password is wrong': 'Das aktuelle Passwort ist falsch.',
  'could not save the password': 'Das Passwort konnte nicht gespeichert werden.',
  'could not start a session': 'Die Anmeldung konnte nicht gestartet werden.',
  'could not read the logins': 'Die Zugänge konnten nicht gelesen werden.',
  'could not reset': 'Zurücksetzen hat nicht geklappt.',
  'cross-origin request denied': 'Anfrage von einer fremden Seite abgelehnt.',
  'login: 2 to 32 characters, a-z 0-9 . _ -': 'Login: 2 bis 32 Zeichen, nur a–z, 0–9, Punkt, Unterstrich und Bindestrich.',
  'role: owner, engineer or support': 'Rolle: Owner, Engineer oder Support.',
  'this login exists already': 'Diesen Login gibt es schon.',
  'no such login': 'Diesen Login gibt es nicht.',
  'change your own login under Konto': 'Deinen eigenen Zugang änderst du unter Konto.',
  'your role may not create this login': 'Deine Rolle darf diesen Zugang nicht anlegen.',
  'your role may not change this login': 'Deine Rolle darf diesen Zugang nicht ändern.',
  'your role may not do this': 'Das darf deine Rolle nicht.',
  'your role may not give this role': 'Deine Rolle darf diese Rolle nicht vergeben.',
  'only engineers and owners manage roles': 'Rollen verwalten nur Engineers und Owner.',
  'name: 1 to 24 characters': 'Name: 1 bis 24 Zeichen.',
  'name: letters, digits and simple signs only': 'Name: nur Buchstaben, Ziffern und einfache Zeichen.',
  'colour: #rrggbb': 'Farbe als Hex-Wert wie #ffad32.',
  'no such role': 'Diese Rolle gibt es nicht.',
  'built-in roles stay as they are': 'Feste Rollen lassen sich nicht ändern.',
  'Mojang could not confirm this account': 'Mojang konnte diesen Account nicht bestätigen.',
  'Mojang is not answering': 'Mojang antwortet gerade nicht.',
  'rate limit exceeded': 'Zu viele Anfragen. Warte kurz.',
  'sign in first': 'Bitte melde dich an.',
  'start again': 'Bitte noch einmal von vorn.',
  'try again': 'Bitte noch einmal versuchen.',
  'there must always be one owner': 'Es muss immer einen Owner geben.',
  'this player holds a rank your role may not change': 'Dieser Spieler hat einen Rang, den deine Rolle nicht ändern darf.',
  'too many sign-ins at once, try again in a minute': 'Zu viele Anmeldungen gleichzeitig. Versuch es in einer Minute noch einmal.',
  'you are the last owner': 'Du bist der letzte Owner.',
  'your role may not give this rank': 'Deine Rolle darf diesen Rang nicht vergeben.',
  'your role may not take this rank': 'Deine Rolle darf diesen Rang nicht entfernen.',
  'unknown rank': 'Diesen Rang gibt es nicht.',
  'not in that list': 'Der Spieler hat diesen Rang nicht.',
  'that is not a Minecraft name': 'Das ist kein Minecraft-Name.',
};

function german(message, status) {
  if (!message) return `Fehler (${status})`;
  if (MESSAGES[message]) return MESSAGES[message];
  const noAccount = /^no Minecraft account called "(.*)"$/.exec(message);
  if (noAccount) return `Es gibt keinen Minecraft-Account namens „${noAccount[1]}“.`;
  if (message.startsWith('Mojang is not answering')) return MESSAGES['Mojang is not answering'];
  if (message.startsWith('Mojang')) return 'Mojang hat nicht sauber geantwortet. Versuch es gleich noch einmal.';
  return message;
}

class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

// GET without a body, POST with one (always JSON, {} when empty). A 401 means
// signed out: the panel closes and the sign-in comes back, unless the caller
// is the sign-in itself.
async function api(path, body, { login = false } = {}) {
  const options = body !== undefined
    ? { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), credentials: 'same-origin' }
    : { cache: 'no-store', credentials: 'same-origin' };
  let response;
  try {
    response = await fetch(path, options);
  } catch {
    throw new ApiError('Keine Verbindung zum Server.', 0);
  }
  const data = await response.json().catch(() => ({}));
  if (response.status === 401 && !login) {
    signedOut();
    throw new ApiError('Abgemeldet. Bitte neu anmelden.', 401);
  }
  if (!response.ok) throw new ApiError(german(data.error, response.status), response.status);
  return data;
}

function validDate(iso) {
  const d = new Date(iso);
  return !Number.isNaN(d.getTime()) && d.getFullYear() > 2000 ? d : null;
}

function ago(iso) {
  const d = validDate(iso);
  if (!d) return '–';
  const s = Math.max(0, (Date.now() - d.getTime()) / 1000);
  if (s < 45) return 'gerade eben';
  if (s < 3600) return `vor ${Math.round(s / 60)} Min.`;
  if (s < 86400) return `vor ${Math.round(s / 3600)} Std.`;
  if (s < 86400 * 30) return `vor ${Math.round(s / 86400)} Tagen`;
  return dateFmt.format(d);
}

function duration(seconds) {
  seconds = Math.max(0, Math.round(seconds));
  const d = Math.floor(seconds / 86400);
  const h = Math.floor((seconds % 86400) / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  if (d > 0) return `${d} T ${h} Std.`;
  if (h > 0) return `${h} Std. ${m} Min.`;
  return `${m} Min.`;
}

function since(iso) {
  return duration((Date.now() - new Date(iso).getTime()) / 1000);
}

function dashed(uuid) {
  return uuid && uuid.length === 32
    ? `${uuid.slice(0, 8)}-${uuid.slice(8, 12)}-${uuid.slice(12, 16)}-${uuid.slice(16, 20)}-${uuid.slice(20)}`
    : (uuid || '');
}

function shortId(uuid) {
  return uuid ? uuid.slice(0, 8) + '…' : '–';
}

// --- roles ------------------------------------------------------------------------

function role(id) {
  return roleMeta.roles.find((r) => r.id === id) || null;
}

function roleLabel(id) {
  const r = role(id);
  return r ? r.label : (id || '');
}

function roleColor(id) {
  const r = role(id);
  return (r && r.color) || '#a19e95';
}

function myRole() {
  return roleMeta.you.role || (me && me.role) || '';
}

function myLevel() {
  if (roleMeta.you.level) return roleMeta.you.level;
  const r = role(myRole());
  return r ? r.level : 0;
}

// owner: every role; engineer: every role but owner; support: Mango+ and custom roles.
function mayGive(id) {
  const r = role(id);
  if (!r) return false;
  const mine = myRole();
  if (mine === 'owner') return true;
  if (mine === 'engineer') return id !== 'owner';
  if (mine === 'support') return id === 'mangoplus' || !r.builtin;
  return false;
}

const isAdmin = () => myLevel() >= 80; // owner + engineer
const isOwner = () => myRole() === 'owner';

function ordered(ids) {
  return [...ids].sort((a, b) => ((role(b) || {}).level || 0) - ((role(a) || {}).level || 0));
}

function setMeta(data) {
  if (Array.isArray(data.roles) && data.roles.length) roleMeta.roles = data.roles;
  else if (data.labels) {
    roleMeta.roles = (data.order || Object.keys(data.labels)).map((id) => Object.assign(
      {}, FALLBACK_ROLES.find((r) => r.id === id) || { id, color: '#ffad32', level: 30, builtin: false, panel: false },
      { label: data.labels[id] || id },
    ));
  }
  if (data.you) roleMeta.you = Object.assign({}, roleMeta.you, data.you);
}

// the rank mango: the hand-painted one for the built-in roles, every other
// role the mango shape tinted with its colour (CSS mask over mango-member.png)
const PAINTED = ['owner', 'engineer', 'support', 'mangoplus'];
function mango(id, size) {
  if (PAINTED.includes(id)) {
    const img = el('img', 'mango painted' + (size ? ' ' + size : ''));
    img.src = 'mango-' + id + '.png';
    img.alt = '';
    return img;
  }
  const m = el('i', 'mango' + (size ? ' ' + size : ''));
  m.setAttribute('aria-hidden', 'true');
  m.style.setProperty('--rank', roleColor(id));
  return m;
}

function rankTag(id) {
  const tag = el('span', 'tag rank');
  tag.style.setProperty('--rank', roleColor(id));
  tag.append(mango(id), el('span', null, roleLabel(id)));
  return tag;
}

// --- shared cells -------------------------------------------------------------------

function initial(name, uuid, small) {
  const box = el('span', 'ini' + (small ? ' sm' : ''), (name || '?').charAt(0).toUpperCase());
  let h = 0;
  for (const c of uuid || name || '') h = (h * 31 + c.charCodeAt(0)) >>> 0;
  box.style.setProperty('--c', INITIAL_COLORS[h % INITIAL_COLORS.length]);
  box.setAttribute('aria-hidden', 'true');
  return box;
}

function whoCell(player) {
  const box = el('div', 'who');
  box.appendChild(initial(player.name, player.uuid));
  const text = el('div');
  const line = el('div', 'line');
  line.appendChild(el('span', 'n', player.name || 'Unbekannt'));
  if (player.rank) line.appendChild(rankTag(player.rank));
  text.appendChild(line);
  const u = el('button', 'uuid', dashed(player.uuid));
  u.type = 'button';
  u.title = 'UUID kopieren';
  u.addEventListener('click', () => copy(dashed(player.uuid)));
  text.appendChild(u);
  box.appendChild(text);
  return box;
}

function versionTag(value) {
  return value ? el('span', 'tag', value) : el('span', 'tag old', 'alt');
}

function serverCell(server, legacy) {
  if (server === 'singleplayer') return el('span', 'tag sp', 'Einzelspieler');
  if (!server) return el('span', 'srv none', legacy ? 'unbekannt' : 'Menü / lädt');
  return el('span', 'srv', server);
}

function td(content, className) {
  const cell = el('td', className);
  if (content instanceof Node) cell.appendChild(content);
  else cell.textContent = content ?? '';
  return cell;
}

function emptyRow(cols, text) {
  const tr = el('tr');
  const cell = td(text, 'muted');
  cell.colSpan = cols;
  tr.appendChild(cell);
  return tr;
}

async function copy(text) {
  try {
    await navigator.clipboard.writeText(text);
    toast('Kopiert: ' + text);
  } catch {
    toast('Kopieren nicht möglich', true);
  }
}

function csv(filename, header, rows) {
  const quote = (v) => {
    const s = String(v ?? '');
    return /[",;\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const text = [header, ...rows].map((r) => r.map(quote).join(';')).join('\n');
  const blob = new Blob(['﻿' + text], { type: 'text/csv;charset=utf-8' });
  const a = el('a');
  a.href = URL.createObjectURL(blob);
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}

const today = () => new Date().toISOString().slice(0, 10);

function debounce(fn, ms) {
  let t;
  return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
}

// A confirm dialog in the site's style. Resolves true on OK.
function ask({ title, text, ok = 'OK', danger = false }) {
  const dlg = $('confirm');
  if (typeof dlg.showModal !== 'function') return Promise.resolve(window.confirm(`${title}\n\n${text}`));
  $('confirm-title').textContent = title;
  $('confirm-text').textContent = text;
  $('confirm-ok').textContent = ok;
  dlg.classList.toggle('danger', danger);
  dlg.returnValue = '';
  dlg.showModal();
  $('confirm-ok').focus();
  return new Promise((resolve) => {
    dlg.addEventListener('close', () => resolve(dlg.returnValue === 'ok'), { once: true });
  });
}

// --- sign-in ---------------------------------------------------------------------------
//
// Login + password, then (first time) an own password and the authenticator
// setup, else the 6-digit code. Every answer names the next step in `state`.

const STEPS = ['form', 'password', 'setup', 'code'];

function loginError(message) {
  say($('login-err'), message);
}

function showStep(name, data) {
  for (const s of STEPS) $('step-' + s).hidden = s !== name;
  $('login-cancel').hidden = name === 'form';
  for (const n of document.querySelectorAll('.login-name')) n.textContent = (data && data.login) || '';
  const form = $('step-' + name);
  for (const input of form.querySelectorAll('input:not(.sr-only)')) if (name !== 'form') input.value = '';
  if (name === 'password') $('p-user').value = (data && data.login) || '';
  if (name === 'setup') {
    $('s-qr').src = data.qr || '';
    $('s-secret').textContent = (data.secret || '').replace(/\s+/g, '').replace(/(.{4})/g, '$1 ').trim();
  }
  if (name === 'form') $('f-password').value = '';
  const first = form.querySelector('input:not(.sr-only):not([value]), input:not(.sr-only)');
  if (first) setTimeout(() => (name === 'form' && $('f-login').value ? $('f-password') : first).focus(), 0);
}

function showLogin() {
  stopTimers();
  closeMenu();
  me = null;
  panel.hidden = true;
  loginEl.hidden = false;
  document.title = 'Anmelden · MangoClient Team-Panel';
}

let signingOut = false;
function signedOut() {
  if (signingOut || !loginEl.hidden) return;
  signingOut = true;
  showLogin();
  showStep('form');
  loginError('Abgemeldet. Bitte melde dich neu an.');
  signingOut = false;
}

// A step object from the server: go to the step it names.
function step(data) {
  switch (data && data.state) {
    case 'signedin':
      openPanel();
      break;
    case 'password':
    case 'setup':
    case 'code':
      showLogin();
      showStep(data.state, data);
      break;
    default:
      if (data && data.ok) { openPanel(); break; }
      showLogin();
      showStep('form');
  }
}

async function bootLogin() {
  loginError('');
  try {
    step(await api('/api/login/status', undefined, { login: true }));
  } catch (error) {
    showLogin();
    showStep('form');
    loginError(error.message);
  }
}

// Runs one sign-in request with the form's button locked; 429 after too many
// wrong codes means the server dropped the attempt: back to the start.
async function submitStep(form, path, body) {
  const b = form.querySelector('button[type="submit"]');
  b.disabled = true;
  loginError('');
  try {
    step(await api(path, body, { login: true }));
  } catch (error) {
    loginError(error.message);
    if (error.status === 429 && path !== '/api/login') showStep('form');
    else if (error.status === 401 && /Bitte noch einmal|Bitte melde dich an/.test(error.message)) showStep('form');
    const otp = form.querySelector('.otp');
    if (otp) { otp.value = ''; otp.focus(); }
  } finally {
    b.disabled = false;
  }
}

const sixDigits = (input) => input.value.replace(/\D/g, '').slice(0, 6);
for (const input of document.querySelectorAll('.otp')) {
  input.addEventListener('input', () => {
    const v = sixDigits(input);
    if (v !== input.value) input.value = v;
    if (v.length === 6 && input.form && input.form.closest('#login')) input.form.requestSubmit();
  });
}

$('step-form').addEventListener('submit', (event) => {
  event.preventDefault();
  const login = $('f-login').value.trim();
  submitStep(event.target, '/api/login', { login, password: $('f-password').value });
  $('f-password').value = '';
});

$('step-password').addEventListener('submit', (event) => {
  event.preventDefault();
  const pw = $('p-new').value;
  if (pw !== $('p-confirm').value) {
    loginError('Die beiden Passwörter sind nicht gleich.');
    $('p-confirm').focus();
    return;
  }
  submitStep(event.target, '/api/login/password', { password: pw });
});

$('step-setup').addEventListener('submit', (event) => {
  event.preventDefault();
  submitStep(event.target, '/api/login/setup', { code: sixDigits($('s-code')) });
});

$('step-code').addEventListener('submit', (event) => {
  event.preventDefault();
  submitStep(event.target, '/api/login/code', { code: sixDigits($('c-code')) });
});

$('s-copy').addEventListener('click', () => copy($('s-secret').textContent.replace(/\s+/g, '')));

$('login-cancel').addEventListener('click', async () => {
  try { await api('/api/login/cancel', {}, { login: true }); } catch { /* back to the start either way */ }
  loginError('');
  showStep('form');
});

// --- the panel -------------------------------------------------------------------------

async function openPanel() {
  loginError('');
  try {
    const [who, ranks] = await Promise.all([api('/api/me', undefined, { login: true }), api('/api/ranks', undefined, { login: true }).catch(() => null)]);
    me = who;
    if (ranks) setMeta(ranks);
    roleMeta.you = Object.assign({}, roleMeta.you, { login: who.login, role: who.role, level: who.level || roleMeta.you.level });
  } catch (error) {
    showLogin();
    showStep('form');
    loginError(error.message);
    return;
  }
  loginEl.hidden = true;
  panel.hidden = false;
  document.title = 'MangoClient Team-Panel';
  renderMe();
  for (const b of document.querySelectorAll('#nav [data-owner]')) b.hidden = !isAdmin();
  go(location.hash.slice(1) || 'overview');
}

function renderMe() {
  const chip = $('me-chip');
  chip.replaceChildren(mango(me.role, 'md'), el('b', null, me.login), document.createTextNode(roleLabel(me.role)));
  chip.title = `${me.login} (${roleLabel(me.role)})`;
}

$('logout').addEventListener('click', async () => {
  try {
    await api('/api/logout', {});
  } catch {
    // signed out either way
  }
  showLogin();
  history.replaceState(null, '', location.pathname);
  showStep('form');
});

// --- navigation and polling --------------------------------------------------------------

const LOADERS = {
  overview: [loadOverview, SLOW_MS],
  live: [loadLive, LIVE_MS],
  servers: [loadServers, LIVE_MS],
  players: [loadDirectory, 0],
  installs: [loadInstalls, SLOW_MS],
  ranks: [loadRanks, 0],
  account: [loadAccount, 0],
  staff: [loadStaff, 0],
  audit: [loadAudit, SLOW_MS],
  system: [loadSystem, SLOW_MS],
};
const ADMIN_VIEWS = ['staff', 'audit', 'system'];

function stopTimers() {
  timers.forEach(clearInterval);
  timers = [];
}

function go(name) {
  if (!LOADERS[name] || (ADMIN_VIEWS.includes(name) && !isAdmin())) name = 'overview';
  view = name;
  if (location.hash.slice(1) !== name) history.replaceState(null, '', '#' + name);
  for (const b of document.querySelectorAll('#nav button[data-view]')) {
    if (b.dataset.view === name) b.setAttribute('aria-current', 'page');
    else b.removeAttribute('aria-current');
  }
  for (const section of document.querySelectorAll('.view')) {
    section.hidden = section.id !== 'view-' + name;
  }
  say($('note'), '');
  stopTimers();
  const [load, every] = LOADERS[name];
  run(load);
  if (every) timers.push(setInterval(() => { if (!document.hidden) run(load); }, every));
  // The live count in the side nav stays fresh whatever view is open.
  if (name !== 'live' && name !== 'servers') timers.push(setInterval(() => { if (!document.hidden) refreshLiveCount(); }, LIVE_MS));
  refreshLiveCount();
}

async function run(load) {
  try {
    await load();
    $('pulse').classList.remove('off');
    say($('note'), '');
  } catch (error) {
    $('pulse').classList.add('off');
    if (!panel.hidden && error.status !== 401) say($('note'), error.message);
  }
}

async function refreshLiveCount() {
  try {
    const data = await api('/api/live');
    liveRows = data.players || [];
    $('nav-live').textContent = nf.format(liveRows.length);
  } catch {
    // run() reports errors for the open view; the count keeps its number.
  }
}

function closeMenu() {
  panel.dataset.nav = 'closed';
  $('menu').setAttribute('aria-expanded', 'false');
}

$('menu').addEventListener('click', () => {
  const open = panel.dataset.nav !== 'open';
  panel.dataset.nav = open ? 'open' : 'closed';
  $('menu').setAttribute('aria-expanded', String(open));
});

$('nav').addEventListener('click', (event) => {
  const b = event.target.closest('button[data-view]');
  if (!b) return;
  closeMenu();
  go(b.dataset.view);
  $('main').focus({ preventScroll: true });
  window.scrollTo(0, 0);
});

document.addEventListener('keydown', (event) => {
  if (event.key === 'Escape' && panel.dataset.nav === 'open') {
    closeMenu();
    $('menu').focus();
  }
});

window.addEventListener('hashchange', () => {
  if (!panel.hidden && location.hash.slice(1) !== view) go(location.hash.slice(1));
});

// --- overview --------------------------------------------------------------------------

const TILES = [
  ['inGame', 'Jetzt im Spiel', 'live', 'mit MangoConfig'],
  ['launchersOpen', 'Launcher offen', 'live', 'gerade gestartet'],
  ['installs', 'Installationen', 'hot', 'insgesamt'],
  ['activeMonth', 'Aktiv (30 Tage)', '', 'Launcher geöffnet'],
  ['playersEver', 'Spieler gesamt', '', 'je im Spiel gesehen'],
  ['newPlayersWeek', 'Neue Spieler', '', 'letzte 7 Tage'],
  ['sessions', 'Launcher-Sessions', '', 'insgesamt'],
  ['playtime', 'Spielzeit gesamt', '', 'seit Messbeginn'],
];

// Tiles are built once (with skeleton values) and then only their numbers change.
function tileGrid(host, specs) {
  if (host.childElementCount === specs.length) return;
  host.replaceChildren(...specs.map(([key, label, kind, foot]) => {
    const tile = el('div', 'tile' + (kind ? ' ' + kind : ''));
    tile.dataset.key = key;
    const value = el('span', 'value');
    value.appendChild(el('span', 'sk'));
    tile.append(el('span', 'label', label), value, el('span', 'foot', foot || ' '));
    return tile;
  }));
}

function setTile(host, key, value, foot) {
  const tile = host.querySelector(`[data-key="${key}"]`);
  if (!tile) return;
  tile.querySelector('.value').textContent = value;
  if (foot !== undefined) tile.querySelector('.foot').textContent = foot;
}

tileGrid($('tiles'), TILES);

async function loadOverview() {
  const ov = await api('/api/overview');
  const host = $('tiles');
  for (const [key] of TILES) {
    setTile(host, key, key === 'playtime' ? duration(ov.playtime || 0) : nf.format(ov[key] || 0));
  }
  $('ov-updated').textContent = 'Stand ' + timeFmt.format(new Date());
  lineChart($('chart-history'), ov.history || []);
  dayChart($('chart-days'), ov.days || []);
  api('/api/activity').then((a) => {
    activityChart($('chart-activity'), a.days || []);
    cohortTable($('cohorts'), a.cohorts || []);
  }).catch(() => {});
  breakdown($('bd-mc'), ov.byMC, (k) => (k === 'unknown' ? 'unbekannt (alte Mod)' : k));
  breakdown($('bd-mod'), ov.byMod, (k) => (k === 'unknown' ? 'älter als 1.10.1' : k));
  breakdown($('bd-server'), ov.byServer, (k) => (k === 'unknown' ? 'unbekannt / Menü' : k === 'singleplayer' ? 'Einzelspieler' : k));
  breakdown($('bd-launcher'), ov.byVersion);
  breakdown($('bd-os'), ov.byOS, (k) => OS_LABELS[k] || k);
}

function breakdown(host, counts, label = (k) => k) {
  const entries = Object.entries(counts || {}).sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]));
  if (entries.length === 0) {
    host.replaceChildren(el('p', 'none', 'Keine Daten.'));
    return;
  }
  const total = entries.reduce((sum, [, n]) => sum + n, 0);
  const max = entries[0][1];
  host.replaceChildren(...entries.slice(0, 10).map(([key, n]) => {
    const row = el('div', 'barrow');
    const k = el('span', 'k', label(key));
    k.title = label(key);
    const v = el('span', 'v', `${nf.format(n)} · ${Math.round((n / total) * 100)} %`);
    const track = el('div', 'track');
    const fill = el('div', 'fill');
    fill.style.width = `${(n / max) * 100}%`;
    track.appendChild(fill);
    row.append(k, v, track);
    return row;
  }));
}

// --- charts (hand-drawn SVG) --------------------------------------------------------------

// Four gridlines, so the top is four whole, round ticks.
function niceMax(n) {
  let tick = Math.max(1, Math.ceil(n / 4));
  if (tick > 5) tick = Math.ceil(tick / 5) * 5;
  if (tick > 50) tick = Math.ceil(tick / 25) * 25;
  return tick * 4;
}

function frame(host) {
  const w = host.clientWidth || 600;
  const h = host.clientHeight || 200;
  const pad = { l: 34, r: 8, t: 8, b: 22 };
  const svg = svgEl('svg', { viewBox: `0 0 ${w} ${h}`, preserveAspectRatio: 'none', role: 'img' });
  const tip = host.querySelector('.tip');
  host.replaceChildren(svg);
  if (tip) host.appendChild(tip);
  return { svg, w, h, pad, iw: w - pad.l - pad.r, ih: h - pad.t - pad.b };
}

function yAxis(f, max) {
  const grid = svgEl('g', { class: 'grid' });
  const axis = svgEl('g', { class: 'axis' });
  for (let i = 0; i <= 4; i++) {
    const y = f.pad.t + f.ih - (i / 4) * f.ih;
    grid.appendChild(svgEl('line', { x1: f.pad.l, x2: f.w - f.pad.r, y1: y, y2: y }));
    const label = svgEl('text', { x: f.pad.l - 6, y: y + 3, 'text-anchor': 'end' });
    label.textContent = nf.format(Math.round((max * i) / 4));
    axis.appendChild(label);
  }
  f.svg.append(grid, axis);
  return axis;
}

function tooltip(host) {
  let tip = host.querySelector('.tip');
  if (!tip) {
    tip = el('div', 'tip');
    tip.hidden = true;
    host.appendChild(tip);
  }
  return tip;
}

function noData(f, text) {
  const t = svgEl('text', { x: f.w / 2, y: f.h / 2, 'text-anchor': 'middle', class: 'nodata' });
  t.textContent = text;
  f.svg.appendChild(t);
}

function lineChart(host, samples) {
  const f = frame(host);
  f.svg.setAttribute('aria-label', 'Verlauf der letzten 7 Tage');
  if (samples.length < 2) {
    yAxis(f, 4);
    noData(f, 'Der Verlauf füllt sich alle 5 Minuten.');
    return;
  }
  const t0 = new Date(samples[0].t).getTime();
  const t1 = new Date(samples[samples.length - 1].t).getTime();
  const max = niceMax(Math.max(...samples.map((s) => Math.max(s.inGame, s.launchers))));
  const x = (t) => f.pad.l + ((t - t0) / Math.max(1, t1 - t0)) * f.iw;
  const y = (v) => f.pad.t + f.ih - (v / max) * f.ih;
  const axis = yAxis(f, max);

  const day = new Date(t0);
  day.setHours(24, 0, 0, 0);
  for (; day.getTime() <= t1; day.setDate(day.getDate() + 1)) {
    const label = svgEl('text', { x: x(day.getTime()), y: f.h - 6, 'text-anchor': 'middle' });
    label.textContent = day.toLocaleDateString('de-DE', { weekday: 'short', day: '2-digit' });
    axis.appendChild(label);
  }

  const pts = samples.map((s) => [x(new Date(s.t).getTime()), s]);
  const line = (key) => pts.map(([px, s], i) => `${i ? 'L' : 'M'}${px.toFixed(1)},${y(s[key]).toFixed(1)}`).join('');
  const area = `${line('inGame')}L${pts[pts.length - 1][0].toFixed(1)},${y(0)}L${pts[0][0].toFixed(1)},${y(0)}Z`;
  f.svg.append(
    svgEl('path', { d: area, class: 'a1' }),
    svgEl('path', { d: line('launchers'), class: 'l2' }),
    svgEl('path', { d: line('inGame'), class: 'l1' }),
  );

  const hover = svgEl('line', { class: 'hover-line', y1: f.pad.t, y2: f.pad.t + f.ih, visibility: 'hidden' });
  f.svg.appendChild(hover);
  const tip = tooltip(host);
  host.onmousemove = (event) => {
    const rect = host.getBoundingClientRect();
    const mx = ((event.clientX - rect.left) / rect.width) * f.w;
    let best = pts[0];
    for (const p of pts) if (Math.abs(p[0] - mx) < Math.abs(best[0] - mx)) best = p;
    hover.setAttribute('x1', best[0]);
    hover.setAttribute('x2', best[0]);
    hover.setAttribute('visibility', 'visible');
    tip.replaceChildren(
      document.createTextNode(dateTimeFmt.format(new Date(best[1].t)) + ' · '),
      el('b', null, `${best[1].inGame} im Spiel`),
      document.createTextNode(` · ${best[1].launchers} Launcher`),
    );
    tip.style.left = `${(best[0] / f.w) * rect.width}px`;
    tip.style.top = `${(y(best[1].inGame) / f.h) * rect.height}px`;
    tip.hidden = false;
  };
  host.onmouseleave = () => { tip.hidden = true; hover.setAttribute('visibility', 'hidden'); };
}

function dayChart(host, days) {
  const f = frame(host);
  f.svg.setAttribute('aria-label', 'Spieler pro Tag, letzte 30 Tage');
  const max = niceMax(Math.max(1, ...days.map((d) => Math.max(d.players, d.launchers, d.new))));
  const axis = yAxis(f, max);
  const slot = f.iw / Math.max(1, days.length);
  const bw = Math.max(2, slot / 4);
  const y = (v) => f.pad.t + f.ih - (v / max) * f.ih;
  const tip = tooltip(host);

  days.forEach((d, i) => {
    const x0 = f.pad.l + i * slot + slot / 2 - bw * 1.5;
    const g = svgEl('g');
    [['players', 'b1'], ['launchers', 'b2'], ['new', 'b3']].forEach(([key, cls], j) => {
      const h = Math.max(d[key] ? 1 : 0, f.pad.t + f.ih - y(d[key]));
      g.appendChild(svgEl('rect', { x: x0 + j * bw, y: f.pad.t + f.ih - h, width: Math.max(1, bw - 1), height: h, class: cls }));
    });
    const hit = svgEl('rect', { x: f.pad.l + i * slot, y: f.pad.t, width: slot, height: f.ih, fill: 'transparent' });
    hit.addEventListener('mouseenter', () => {
      const rect = host.getBoundingClientRect();
      const date = new Date(d.day + 'T12:00:00Z');
      tip.replaceChildren(
        document.createTextNode(date.toLocaleDateString('de-DE', { weekday: 'short', day: '2-digit', month: '2-digit' }) + ' · '),
        el('b', null, `${d.players} Spieler`),
        document.createTextNode(` · ${d.launchers} Launcher · ${d.new} neu · Peak ${d.peak}`),
      );
      tip.style.left = `${((f.pad.l + i * slot + slot / 2) / f.w) * rect.width}px`;
      tip.style.top = `${(y(Math.max(d.players, d.launchers)) / f.h) * rect.height}px`;
      tip.hidden = false;
    });
    g.appendChild(hit);
    f.svg.appendChild(g);
    if (i % 5 === 4 || i === days.length - 1) {
      const label = svgEl('text', { x: f.pad.l + i * slot + slot / 2, y: f.h - 6, 'text-anchor': 'middle' });
      label.textContent = d.day.slice(8, 10) + '.' + d.day.slice(5, 7) + '.';
      axis.appendChild(label);
    }
  });
  host.onmouseleave = () => { tip.hidden = true; };
}

// active installs: the 30-day, 7-day and daily counts as three lines
function activityChart(host, days) {
  const f = frame(host);
  f.svg.setAttribute('aria-label', 'Aktive Installationen, letzte 90 Tage');
  if (days.length < 2) { yAxis(f, 4); noData(f, 'Noch keine Tage gezählt.'); return; }
  const max = niceMax(Math.max(1, ...days.map((d) => d.month)));
  const axis = yAxis(f, max);
  const x = (i) => f.pad.l + (i / (days.length - 1)) * f.iw;
  const y = (v) => f.pad.t + f.ih - (v / max) * f.ih;
  const line = (key) => days.map((d, i) => `${i ? 'L' : 'M'}${x(i).toFixed(1)},${y(d[key]).toFixed(1)}`).join('');
  f.svg.append(svgEl('path', { d: line('daily'), class: 'l3' }), svgEl('path', { d: line('weekly'), class: 'l2' }), svgEl('path', { d: line('month'), class: 'l1' }));
  days.forEach((d, i) => {
    if (i % 15 === 0 || i === days.length - 1) {
      const label = svgEl('text', { x: x(i), y: f.h - 6, 'text-anchor': 'middle' });
      label.textContent = d.day.slice(8, 10) + '.' + d.day.slice(5, 7) + '.';
      axis.appendChild(label);
    }
  });
  const tip = tooltip(host);
  const hover = svgEl('line', { class: 'hover-line', y1: f.pad.t, y2: f.pad.t + f.ih, visibility: 'hidden' });
  f.svg.appendChild(hover);
  f.svg.addEventListener('mousemove', (e) => {
    const rect = f.svg.getBoundingClientRect();
    const px = ((e.clientX - rect.left) / rect.width) * f.w;
    const i = Math.max(0, Math.min(days.length - 1, Math.round(((px - f.pad.l) / f.iw) * (days.length - 1))));
    const d = days[i];
    hover.setAttribute('x1', x(i)); hover.setAttribute('x2', x(i)); hover.setAttribute('visibility', 'visible');
    const date = new Date(d.day + 'T12:00:00Z');
    tip.replaceChildren(
      document.createTextNode(date.toLocaleDateString('de-DE', { weekday: 'short', day: '2-digit', month: '2-digit' }) + ' · '),
      el('b', null, `${nf.format(d.month)} im Monat`),
      document.createTextNode(` · ${nf.format(d.weekly)} in der Woche · ${nf.format(d.daily)} am Tag · ${nf.format(d.new)} neu`),
    );
    tip.style.left = `${(x(i) / f.w) * rect.width}px`;
    tip.style.top = `${(y(d.month) / f.h) * rect.height}px`;
    tip.hidden = false;
  });
  host.onmouseleave = () => { tip.hidden = true; hover.setAttribute('visibility', 'hidden'); };
}

function cohortTable(table, cohorts) {
  const pct = (n, of) => (of ? `${nf.format(n)} · ${Math.round((n / of) * 100)} %` : '–');
  const rows = cohorts.slice().reverse().map((c) => {
    const tr = document.createElement('tr');
    const d = new Date(c.week + 'T12:00:00Z');
    tr.append(
      el('td', null, d.toLocaleDateString('de-DE', { day: '2-digit', month: '2-digit', year: 'numeric' })),
      el('td', 'num', nf.format(c.size)),
      el('td', 'num', pct(c.kept, c.size)),
      el('td', 'num', pct(c.week1, c.size)),
      el('td', 'num' + (c.pending ? ' muted' : ''), c.pending ? 'läuft noch' : pct(c.week4, c.size)),
    );
    return tr;
  });
  table.tBodies[0].replaceChildren(...rows);
}

window.addEventListener('resize', debounce(() => { if (view === 'overview' && !panel.hidden) run(loadOverview); }, 250));

// --- live --------------------------------------------------------------------------------

async function loadLive() {
  const data = await api('/api/live');
  liveRows = data.players || [];
  $('nav-live').textContent = nf.format(liveRows.length);
  fillSelect($('live-server'), liveRows.map((p) => p.server || ''), 'Alle Server', (s) => (s === '' ? 'unbekannt / Menü' : s === 'singleplayer' ? 'Einzelspieler' : s));
  fillSelect($('live-mc'), liveRows.map((p) => p.mc || ''), 'Alle Versionen', (s) => (s === '' ? 'unbekannt' : s));
  renderLive();
}

function fillSelect(select, values, allLabel, label) {
  const current = select.value;
  const counts = new Map();
  for (const v of values) counts.set(v, (counts.get(v) || 0) + 1);
  const options = [new Option(allLabel, '__all')];
  for (const [v, n] of [...counts].sort((a, b) => b[1] - a[1])) options.push(new Option(`${label(v)} (${n})`, v));
  select.replaceChildren(...options);
  select.value = [...counts.keys()].includes(current) ? current : '__all';
}

function filteredLive() {
  const q = $('live-q').value.trim().toLowerCase().replace(/-/g, '');
  const server = $('live-server').value;
  const mc = $('live-mc').value;
  const rows = liveRows.filter((p) =>
    (server === '__all' || (p.server || '') === server)
    && (mc === '__all' || (p.mc || '') === mc)
    && (!q || (p.name || '').toLowerCase().includes(q) || p.uuid.includes(q) || (p.server || '').toLowerCase().includes(q)));
  const { key, dir } = liveSort;
  return rows.sort((a, b) => {
    const av = a[key] || '';
    const bv = b[key] || '';
    if (key === 'since' || key === 'last') return (new Date(av) - new Date(bv)) * dir;
    return String(av).localeCompare(String(bv), 'de', { numeric: true }) * dir;
  });
}

function renderLive() {
  const rows = filteredLive();
  const tbody = $('live-table').querySelector('tbody');
  tbody.replaceChildren(...rows.map((p) => {
    const tr = el('tr');
    tr.append(
      td(whoCell(p)),
      td(versionTag(p.mc)),
      td(versionTag(p.mod)),
      td(serverCell(p.server, !p.mod)),
      td(since(p.since)),
      td(ago(p.last), 'muted'),
    );
    return tr;
  }));
  $('live-empty').hidden = liveRows.length > 0;
  $('live-count').textContent = rows.length === liveRows.length
    ? `${nf.format(liveRows.length)} online`
    : `${nf.format(rows.length)} von ${nf.format(liveRows.length)} online`;
  for (const th of $('live-table').querySelectorAll('th[data-sort]')) {
    if (th.dataset.sort === liveSort.key) th.setAttribute('aria-sort', liveSort.dir === 1 ? 'ascending' : 'descending');
    else th.removeAttribute('aria-sort');
  }
}

$('live-table').querySelector('thead').addEventListener('click', (event) => {
  const th = event.target.closest('th[data-sort]');
  if (!th) return;
  liveSort = { key: th.dataset.sort, dir: liveSort.key === th.dataset.sort ? -liveSort.dir : 1 };
  renderLive();
});
$('live-q').addEventListener('input', renderLive);
$('live-server').addEventListener('change', renderLive);
$('live-mc').addEventListener('change', renderLive);
$('live-csv').addEventListener('click', () => {
  csv(`mangoclient-online-${today()}.csv`,
    ['Name', 'UUID', 'Rang', 'Minecraft', 'MangoConfig', 'Server', 'Online seit', 'Letztes Signal'],
    filteredLive().map((p) => [p.name, dashed(p.uuid), p.rank ? roleLabel(p.rank) : '', p.mc, p.mod, p.server, p.since, p.last]));
});

// --- servers -------------------------------------------------------------------------------

async function loadServers() {
  const [live, ov] = await Promise.all([api('/api/live'), api('/api/overview')]);
  liveRows = live.players || [];
  $('nav-live').textContent = nf.format(liveRows.length);

  const groups = new Map();
  for (const p of liveRows) {
    const key = p.server || '';
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(p);
  }
  const sorted = [...groups].sort((a, b) => b[1].length - a[1].length || a[0].localeCompare(b[0]));
  const grid = $('server-grid');
  if (sorted.length === 0) {
    grid.replaceChildren(el('p', 'none', 'Gerade ist niemand online.'));
  } else {
    grid.replaceChildren(...sorted.map(([server, players]) => {
      const card = el('article', 'server-card nb');
      const header = el('header');
      const title = el('h3', null, server === '' ? 'Unbekannt / Menü' : server === 'singleplayer' ? 'Einzelspieler' : server);
      title.title = title.textContent;
      header.append(title, el('span', 'tag on', `${players.length} online`));
      if (server && server !== 'singleplayer') {
        const b = button('', 'ghost small', 'copy', () => copy(server));
        b.title = 'IP kopieren';
        b.setAttribute('aria-label', `IP ${server} kopieren`);
        header.appendChild(b);
      }
      const ul = el('ul');
      for (const p of players.sort((a, b) => (a.name || '').localeCompare(b.name || ''))) {
        const li = el('li');
        const who = el('div', 'who');
        who.append(initial(p.name, p.uuid, true), el('span', 'n', p.name || 'Unbekannt'));
        li.append(who, el('span', 'tag', p.mc || 'alt'));
        ul.appendChild(li);
      }
      card.append(header, ul);
      return card;
    }));
  }

  const tbody = $('top-servers').querySelector('tbody');
  const top = ov.topServers || [];
  tbody.replaceChildren(...(top.length ? top.map((s) => {
    const tr = el('tr');
    tr.append(td(serverCell(s.server)), td(nf.format(s.online), 'num'), td(nf.format(s.players), 'num'));
    return tr;
  }) : [emptyRow(3, 'Noch keine Serverdaten (erst ab MangoConfig 1.10.1).')]));
}

// --- all players ----------------------------------------------------------------------------

async function loadDirectory() {
  const q = $('dir-q').value.trim();
  const data = await api('/api/players?limit=1000&q=' + encodeURIComponent(q));
  dirRows = data.players || [];
  $('dir-count').textContent = data.total > dirRows.length
    ? `${nf.format(dirRows.length)} von ${nf.format(data.total)} angezeigt`
    : `${nf.format(data.total || 0)} Spieler`;
  const tbody = $('dir-table').querySelector('tbody');
  if (dirRows.length === 0) {
    tbody.replaceChildren(emptyRow(10, q ? 'Niemand gefunden.' : 'Noch keine Spieler.'));
    return;
  }
  tbody.replaceChildren(...dirRows.map((p) => {
    const tr = el('tr');
    tr.append(
      td(whoCell(p)),
      td(p.online ? el('span', 'tag on', 'online') : el('span', 'tag off', 'offline')),
      td(serverCell(p.server, !p.mod)),
      td(p.mc || '–', p.mc ? '' : 'muted'),
      td(p.mod || '–', p.mod ? '' : 'muted'),
      td(validDate(p.first) ? dateFmt.format(new Date(p.first)) : '–'),
      td(ago(p.last)),
      td(nf.format(p.sessions || 0), 'num'),
      td(p.playtime ? duration(p.playtime) : '–', 'num'),
      td(rankPicker(p)),
    );
    return tr;
  }));
}

// Only the roles the signed-in role may give; a rank it may not touch locks the picker.
function rankPicker(player) {
  const select = el('select');
  select.setAttribute('aria-label', `Rang von ${player.name || 'Unbekannt'}`);
  const current = player.rank || '';
  const locked = current && !mayGive(current);
  select.appendChild(new Option('Kein Rang', ''));
  for (const r of [...roleMeta.roles].sort((a, b) => b.level - a.level)) {
    if (mayGive(r.id) || r.id === current) select.appendChild(new Option(r.label, r.id));
  }
  select.value = current;
  if (!player.name) {
    select.disabled = true;
    select.title = 'Name noch unbekannt';
  } else if (locked) {
    select.disabled = true;
    select.title = 'Diesen Rang darf deine Rolle nicht ändern';
  }
  select.addEventListener('change', async () => {
    const next = select.value;
    const before = player.rank || '';
    select.disabled = true;
    try {
      if (next) {
        await api('/api/ranks', { action: 'add', rank: next, name: player.name });
        toast(`${player.name} ist jetzt ${roleLabel(next)}.`);
      } else if (before) {
        await api('/api/ranks', { action: 'remove', rank: before, uuid: player.uuid });
        toast(`${player.name} hat keinen Rang mehr.`);
      }
      player.rank = next;
      const who = select.closest('tr').firstElementChild;
      who.replaceChildren(whoCell(player));
    } catch (error) {
      toast(error.message, true);
      select.value = before;
    } finally {
      select.disabled = false;
    }
  });
  return select;
}

$('dir-q').addEventListener('input', debounce(() => run(loadDirectory), 250));
$('dir-csv').addEventListener('click', () => {
  csv(`mangoclient-spieler-${today()}.csv`,
    ['Name', 'UUID', 'Rang', 'Online', 'Letzter Server', 'Minecraft', 'MangoConfig', 'Zuerst gesehen', 'Zuletzt gesehen', 'Sessions', 'Spielzeit (Min.)'],
    dirRows.map((p) => [p.name, dashed(p.uuid), p.rank ? roleLabel(p.rank) : '', p.online ? 'ja' : 'nein', p.server, p.mc, p.mod, p.first, p.last, p.sessions || 0, Math.round((p.playtime || 0) / 60)]));
});

// --- launcher installs ------------------------------------------------------------------------

async function loadInstalls() {
  const data = await api('/api/installs');
  installRows = data.installs || [];
  renderInstalls();
}

function filteredInstalls() {
  const mode = $('inst-filter').value;
  const month = Date.now() - 30 * 86400 * 1000;
  return installRows.filter((i) => mode === 'all'
    || (mode === 'online' && i.online)
    || (mode === 'month' && new Date(i.last).getTime() > month));
}

function renderInstalls() {
  const rows = filteredInstalls();
  $('inst-count').textContent = `${nf.format(rows.length)} von ${nf.format(installRows.length)}`;
  const tbody = $('inst-table').querySelector('tbody');
  if (rows.length === 0) {
    tbody.replaceChildren(emptyRow(7, 'Keine Installationen für diesen Filter.'));
    return;
  }
  tbody.replaceChildren(...rows.slice(0, 2000).map((i) => {
    const tr = el('tr');
    const id = el('code', null, i.id.slice(0, 8) + '…');
    id.title = i.id;
    tr.append(
      td(id),
      td(i.online ? el('span', 'tag on', 'offen') : el('span', 'tag off', 'zu')),
      td(el('span', 'tag', i.version || '?')),
      td(OS_LABELS[i.os] || i.os || '?'),
      td(validDate(i.first) ? dateFmt.format(new Date(i.first)) : '–'),
      td(ago(i.last)),
      td(nf.format(i.sessions || 0), 'num'),
    );
    return tr;
  }));
}

$('inst-filter').addEventListener('change', renderInstalls);
$('inst-csv').addEventListener('click', () => {
  csv(`mangoclient-installs-${today()}.csv`,
    ['Install-ID', 'Offen', 'Version', 'OS', 'Erste Öffnung', 'Zuletzt offen', 'Sessions'],
    filteredInstalls().map((i) => [i.id, i.online ? 'ja' : 'nein', i.version, i.os, i.first, i.last, i.sessions || 0]));
});

// --- ranks and roles ----------------------------------------------------------------------------

async function loadRanks() {
  const data = await api('/api/ranks');
  setMeta(data);
  const host = $('ranks');
  const frag = document.createDocumentFragment();
  const ids = ordered(data.order && data.order.length ? data.order : Object.keys(data.ranks || {}));

  for (const id of ids) {
    const list = (data.ranks && data.ranks[id]) || [];
    const r = role(id) || { id, label: id, panel: false };
    const editable = mayGive(id);
    const section = el('section', 'rank');
    section.style.setProperty('--rank', roleColor(id));

    const h = el('h2');
    h.append(mango(id, 'lg'), document.createTextNode(r.label), el('span', null, String(list.length)));
    section.appendChild(h);
    section.appendChild(el('p', null, editable ? 'Mango-Abzeichen im Spiel.' : 'Nur ansehen: deine Rolle darf diesen Rang nicht ändern.'));

    if (editable) {
      const form = el('form', 'adder');
      const input = el('input');
      input.type = 'text';
      input.placeholder = 'Minecraft-Name';
      input.maxLength = 16;
      input.autocomplete = 'off';
      input.spellcheck = false;
      input.setAttribute('aria-label', `Minecraft-Name für ${r.label}`);
      const add = button('Hinzufügen', 'small', 'plus');
      add.type = 'submit';
      form.append(input, add);
      form.addEventListener('submit', (event) => {
        event.preventDefault();
        addRank(id, input, add);
      });
      section.appendChild(form);
    }

    if (list.length === 0) {
      section.appendChild(el('p', 'none', 'Noch niemand.'));
    } else {
      const ul = el('ul', 'people');
      for (const member of list) ul.appendChild(rankRow(member, id, editable));
      section.appendChild(ul);
    }
    frag.appendChild(section);
  }
  host.replaceChildren(frag);
  $('roles-card').hidden = !isAdmin();
  if (isAdmin()) await loadRoles();
}

function rankRow(member, id, editable) {
  const li = el('li', 'person');
  li.style.setProperty('--rank', roleColor(id));
  const who = el('div', 'who');
  const text = el('div');
  text.append(el('span', 'n', member.name), el('span', 'since', 'seit ' + (validDate(member.added) ? dateFmt.format(new Date(member.added)) : '–')));
  who.append(initial(member.name, member.uuid), text);
  li.appendChild(who);

  const acts = el('div', 'acts');
  if (editable) {
    const kill = button('', 'ghost small danger', 'x', () => removeRank(id, member));
    kill.title = 'Rang entfernen';
    kill.setAttribute('aria-label', `${member.name} aus ${roleLabel(id)} entfernen`);
    acts.appendChild(kill);
  }
  li.appendChild(acts);
  return li;
}

async function addRank(id, input, add) {
  const name = input.value.trim();
  if (!name) return;
  add.disabled = true;
  toast('Frage Mojang nach ' + name + ' …');
  try {
    const data = await api('/api/ranks', { action: 'add', rank: id, name });
    input.value = '';
    toast(`${(data.member && data.member.name) || name} ist jetzt ${roleLabel(id)}.`);
    await loadRanks();
  } catch (error) {
    toast(error.message, true);
  } finally {
    add.disabled = false;
  }
}

async function removeRank(id, member) {
  const ok = await ask({
    title: `${member.name} entfernen?`,
    text: `${member.name} verliert den Rang ${roleLabel(id)}.`,
    ok: 'Entfernen',
    danger: true,
  });
  if (!ok) return;
  try {
    await api('/api/ranks', { action: 'remove', rank: id, uuid: member.uuid });
    toast(`${member.name} entfernt.`);
    await loadRanks();
  } catch (error) {
    toast(error.message, true);
  }
}

// Roles: engineer and owner create custom roles (a name and a colour); built-in ones stay as they are.
let rolesList = [];

async function loadRoles() {
  const data = await api('/api/roles');
  rolesList = (data.roles || []).slice().sort((a, b) => b.level - a.level || a.label.localeCompare(b.label));
  if (data.you) roleMeta.you = Object.assign({}, roleMeta.you, data.you);
  renderRoles();
}

function renderRoles(editing) {
  const ul = $('roles-list');
  ul.replaceChildren(...rolesList.map((r) => (editing === r.id ? roleForm(r) : roleRow(r))));
  if (editing === 'new') ul.appendChild(roleForm(null));
  $('role-new').disabled = editing === 'new';
}

function roleRow(r) {
  const li = el('li');
  li.style.setProperty('--rank', r.color);
  const sw = el('span', 'ic');
  sw.appendChild(mango(r.id, 'lg'));
  sw.firstChild.style.setProperty('--rank', r.color);
  const what = el('div', 'what');
  const title = el('b', null, r.label);
  if (r.builtin) title.appendChild(el('span', 'tag off', 'fest'));
  const n = r.members || 0;
  what.append(title, el('span', null, `${r.color} · ${n === 1 ? '1 Mitglied' : nf.format(n) + ' Mitglieder'}`));
  li.append(sw, what);
  if (!r.builtin) {
    const acts = el('div', 'acts');
    const edit = button('', 'ghost small', 'pencil-simple', () => renderRoles(r.id));
    edit.title = 'Bearbeiten';
    edit.setAttribute('aria-label', `${r.label} bearbeiten`);
    const del = button('', 'ghost small danger', 'trash', () => deleteRole(r));
    del.title = 'Löschen';
    del.setAttribute('aria-label', `${r.label} löschen`);
    acts.append(edit, del);
    li.appendChild(acts);
  } else {
    li.appendChild(el('span'));
  }
  return li;
}

function roleForm(r) {
  const li = el('li', 'role-edit');
  const form = el('form', 'role-form');
  const name = el('input');
  name.type = 'text';
  name.maxLength = 24;
  name.required = true;
  name.placeholder = 'Name der Rolle';
  name.value = r ? r.label : '';
  name.setAttribute('aria-label', 'Name der Rolle');
  const start = (r && r.color) || '#ffad32';
  const picker = el('input');
  picker.type = 'color';
  picker.value = /^#[0-9a-f]{6}$/i.test(start) ? start.toLowerCase() : '#ffad32';
  picker.setAttribute('aria-label', 'Farbe wählen');
  const hex = el('input', 'hex');
  hex.type = 'text';
  hex.maxLength = 7;
  hex.value = picker.value;
  hex.spellcheck = false;
  hex.setAttribute('aria-label', 'Farbe als Hex-Wert');
  const preview = mango('', 'lg');
  const paint = (c) => preview.style.setProperty('--rank', c);
  paint(picker.value);
  picker.addEventListener('input', () => { hex.value = picker.value; paint(picker.value); });
  hex.addEventListener('input', () => {
    let v = hex.value.trim();
    if (!v.startsWith('#')) v = '#' + v;
    if (/^#[0-9a-f]{6}$/i.test(v)) { picker.value = v.toLowerCase(); paint(v); }
  });
  const save = button(r ? 'Speichern' : 'Anlegen', 'accent small', 'check');
  save.type = 'submit';
  const cancel = button('Abbrechen', 'ghost small', null, () => renderRoles());
  const colour = el('div', 'colour');
  colour.append(preview, picker, hex);
  const acts = el('div', 'acts');
  acts.append(cancel, save);
  form.append(name, colour, acts);
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const label = name.value.trim();
    let color = hex.value.trim();
    if (!color.startsWith('#')) color = '#' + color;
    if (!label) { name.focus(); return; }
    if (!/^#[0-9a-f]{6}$/i.test(color)) { toast('Die Farbe muss ein Hex-Wert wie #ffad32 sein.', true); hex.focus(); return; }
    save.disabled = true;
    try {
      if (r) await api('/api/roles', { action: 'update', id: r.id, label, color: color.toLowerCase() });
      else await api('/api/roles', { action: 'create', label, color: color.toLowerCase() });
      toast(r ? `${label} gespeichert.` : `Rolle ${label} angelegt.`);
      await loadRanks();
    } catch (error) {
      toast(error.message, true);
      save.disabled = false;
    }
  });
  li.appendChild(form);
  setTimeout(() => name.focus(), 0);
  return li;
}

async function deleteRole(r) {
  const n = r.members || 0;
  const ok = await ask({
    title: `Rolle ${r.label} löschen?`,
    text: n
      ? `${n === 1 ? '1 Spieler verliert' : nf.format(n) + ' Spieler verlieren'} diesen Rang. Das lässt sich nicht rückgängig machen.`
      : 'Niemand hat diese Rolle gerade. Das lässt sich nicht rückgängig machen.',
    ok: 'Löschen',
    danger: true,
  });
  if (!ok) return;
  try {
    await api('/api/roles', { action: 'delete', id: r.id });
    toast(`Rolle ${r.label} gelöscht.`);
    await loadRanks();
  } catch (error) {
    toast(error.message, true);
  }
}

$('role-new').addEventListener('click', () => renderRoles('new'));

// --- account ------------------------------------------------------------------------------------

function device(agent) {
  const ua = agent || '';
  const browser = /Edg\//.test(ua) ? 'Edge'
    : /OPR\//.test(ua) ? 'Opera'
      : /Firefox\//.test(ua) ? 'Firefox'
        : /Chrome\//.test(ua) ? 'Chrome'
          : /Safari\//.test(ua) ? 'Safari'
            : 'Browser';
  const os = /Android/.test(ua) ? 'Android'
    : /iPhone/.test(ua) ? 'iPhone'
      : /iPad/.test(ua) ? 'iPad'
        : /Windows/.test(ua) ? 'Windows'
          : /Mac OS X|Macintosh/.test(ua) ? 'macOS'
            : /CrOS/.test(ua) ? 'ChromeOS'
              : /Linux/.test(ua) ? 'Linux'
                : '';
  return { text: os ? `${browser} auf ${os}` : browser, mobile: /Android|iPhone|iPad|Mobile/.test(ua) };
}

async function loadAccount() {
  const data = await api('/api/me');
  me = Object.assign({}, me, data);
  renderMe();
  const acc = data.account || {};
  $('acc-sub').textContent = `${data.login} · ${roleLabel(data.role)}`;
  $('pw-user').value = data.login || '';

  const facts = [
    ['Login', data.login],
    ['Rolle', rankTag(data.role)],
    ['2FA', acc.twoFactor ? el('span', 'tag on', 'aktiv') : el('span', 'tag old', 'fehlt')],
    ['Letzter Login', validDate(acc.lastLogin) ? dateTimeFmt.format(new Date(acc.lastLogin)) : '–'],
    ['Angelegt', (validDate(acc.created) ? dateFmt.format(new Date(acc.created)) : '–') + (acc.createdBy ? ` von ${acc.createdBy}` : '')],
  ];
  $('acc-facts').replaceChildren(...facts.map(([k, v]) => {
    const div = el('div');
    const dd = el('dd');
    if (v instanceof Node) dd.appendChild(v); else dd.textContent = v || '–';
    div.append(el('dt', null, k), dd);
    return div;
  }));

  const sessions = data.sessions || [];
  const others = sessions.filter((s) => !s.current);
  $('sess-others').disabled = others.length === 0;
  $('acc-sessions').replaceChildren(...sessions.map((s) => {
    const li = el('li', s.current ? 'here' : '');
    const d = device(s.agent);
    const ic = el('span', 'ic');
    ic.appendChild(icon(d.mobile ? 'device-mobile' : 'desktop'));
    const what = el('div', 'what');
    const title = el('b', null, d.text);
    title.title = s.agent || '';
    if (s.current) title.appendChild(el('span', 'tag on', 'dieses Gerät'));
    what.append(title, el('span', null, `${s.ip || 'IP unbekannt'} · aktiv ${ago(s.seen)} · angemeldet ${validDate(s.created) ? dateTimeFmt.format(new Date(s.created)) : '–'}`));
    li.append(ic, what);
    if (s.current) li.appendChild(el('span'));
    else li.appendChild(button('Abmelden', 'ghost small', 'sign-out', () => revokeSession(s, d.text)));
    return li;
  }));
}

async function revokeSession(s, label) {
  try {
    await api('/api/me/sessions/revoke', { id: s.id });
    toast(`${label} abgemeldet.`);
    await loadAccount();
  } catch (error) {
    toast(error.message, true);
  }
}

$('pw-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const next = $('pw-new').value;
  if (next !== $('pw-confirm').value) {
    toast('Die beiden neuen Passwörter sind nicht gleich.', true);
    $('pw-confirm').focus();
    return;
  }
  const b = $('pw-go');
  b.disabled = true;
  try {
    await api('/api/me/password', { current: $('pw-current').value, new: next, code: sixDigits($('pw-code')) });
    event.target.reset();
    toast('Passwort geändert. Alle anderen Geräte sind jetzt abgemeldet.');
    await loadAccount();
  } catch (error) {
    toast(error.message, true);
    $('pw-code').value = '';
  } finally {
    b.disabled = false;
  }
});

$('sess-others').addEventListener('click', async () => {
  const ok = await ask({ title: 'Alle anderen Geräte abmelden?', text: 'Nur dieses Gerät bleibt angemeldet.', ok: 'Abmelden' });
  if (!ok) return;
  try {
    await api('/api/me/sessions/revoke', { others: true });
    toast('Alle anderen Geräte abgemeldet.');
    await loadAccount();
  } catch (error) {
    toast(error.message, true);
  }
});

// --- panel logins (owner + engineer) -------------------------------------------------------------

const STAFF_ROLES = ['owner', 'engineer', 'support'];
let staffYou = { login: '', role: '' };

// owner: every panel role; engineer: engineer and support.
function staffRolesFor(mine) {
  if (mine === 'owner') return STAFF_ROLES;
  if (mine === 'engineer') return ['engineer', 'support'];
  return [];
}

function roleSelect(roles, value) {
  const select = el('select');
  for (const r of roles) select.appendChild(new Option(roleLabel(r), r));
  if (value) select.value = value;
  return select;
}

function showSecret(title, password) {
  $('secret-title').textContent = title;
  $('secret-value').textContent = password;
  const dlg = $('secret-dlg');
  if (typeof dlg.showModal === 'function') dlg.showModal();
  else window.alert(`${title}: ${password}`);
}
$('secret-copy').addEventListener('click', () => copy($('secret-value').textContent));
$('secret-dlg').addEventListener('close', () => { $('secret-value').textContent = ''; });

async function loadStaff() {
  const data = await api('/api/staff');
  staffYou = data.you || staffYou;
  const logins = (data.logins || []).slice().sort((a, b) => (role(b.role) || {}).level - (role(a.role) || {}).level || a.login.localeCompare(b.login));
  $('staff-sub').textContent = `${nf.format(logins.length)} ${logins.length === 1 ? 'Zugang' : 'Zugänge'} für das Team-Panel`;
  const mine = staffRolesFor(staffYou.role || myRole());
  const sel = $('sf-role');
  const keep = sel.value;
  sel.replaceChildren(...mine.map((r) => new Option(roleLabel(r), r)));
  sel.value = mine.includes(keep) ? keep : 'support';

  $('staff-table').querySelector('tbody').replaceChildren(...logins.map((s) => {
    const tr = el('tr');
    const self = s.login === (staffYou.login || (me && me.login));
    const mayAct = !self && mine.includes(s.role);
    const name = el('div', 'who');
    name.append(initial(s.login, s.login), el('span', 'n', s.login));
    if (self) name.appendChild(el('span', 'tag off', 'du'));

    const chips = el('div', 'chips');
    chips.appendChild(s.twoFactor ? el('span', 'tag on', '2FA aktiv') : el('span', 'tag old', '2FA fehlt'));
    if (s.mustChangePassword) chips.appendChild(el('span', 'tag warn', 'Erstanmeldung offen'));
    if (s.disabled) chips.appendChild(el('span', 'tag old', 'Gesperrt'));

    const acts = el('div', 'acts');
    if (mayAct) {
      const pick = roleSelect(mine, s.role);
      pick.setAttribute('aria-label', `Rolle von ${s.login}`);
      pick.addEventListener('change', () => staffAction(s, { action: 'role', role: pick.value }, `${s.login} ist jetzt ${roleLabel(pick.value)}.`, null, () => { pick.value = s.role; }));
      const pw = button('', 'ghost small', 'key', () => staffAction(s, { action: 'reset-password' }, null, {
        title: `Passwort von ${s.login} zurücksetzen?`,
        text: `${s.login} bekommt ein neues Start-Passwort und wird überall abgemeldet. Beim nächsten Login wählt ${s.login} ein eigenes Passwort.`,
        ok: 'Zurücksetzen',
      }));
      pw.title = 'Passwort zurücksetzen';
      pw.setAttribute('aria-label', `Passwort von ${s.login} zurücksetzen`);
      const tfa = button('', 'ghost small', 'arrow-clockwise', () => staffAction(s, { action: 'reset-2fa' }, `2FA von ${s.login} zurückgesetzt.`, {
        title: `2FA von ${s.login} zurücksetzen?`,
        text: `Beim nächsten Login richtet ${s.login} die Authenticator-App neu ein. Nimm das, wenn das Handy verloren gegangen ist.`,
        ok: 'Zurücksetzen',
      }));
      tfa.title = '2FA zurücksetzen';
      tfa.setAttribute('aria-label', `2FA von ${s.login} zurücksetzen`);
      const lock = s.disabled
        ? button('', 'ghost small', 'lock-simple-open', () => staffAction(s, { action: 'enable' }, `${s.login} ist wieder entsperrt.`))
        : button('', 'ghost small', 'lock-simple', () => staffAction(s, { action: 'disable' }, `${s.login} ist gesperrt.`, {
          title: `${s.login} sperren?`,
          text: `${s.login} wird sofort überall abgemeldet und kann sich nicht mehr anmelden, bis du den Zugang wieder entsperrst.`,
          ok: 'Sperren',
        }));
      lock.title = s.disabled ? 'Entsperren' : 'Sperren';
      lock.setAttribute('aria-label', `${s.login} ${s.disabled ? 'entsperren' : 'sperren'}`);
      const del = button('', 'ghost small danger', 'trash', () => staffAction(s, { action: 'delete' }, `Zugang ${s.login} gelöscht.`, {
        title: `Zugang ${s.login} löschen?`,
        text: `${s.login} wird abgemeldet und der Login verschwindet. Das lässt sich nicht rückgängig machen.`,
        ok: 'Löschen',
      }));
      del.title = 'Löschen';
      del.setAttribute('aria-label', `Zugang ${s.login} löschen`);
      acts.append(pick, pw, tfa, lock, del);
    }

    tr.append(
      td(name),
      td(rankTag(s.role)),
      td(chips),
      td(validDate(s.lastLogin) ? ago(s.lastLogin) : 'noch nie', validDate(s.lastLogin) ? '' : 'muted'),
      td(s.createdBy || '–', s.createdBy ? '' : 'muted'),
      td(acts),
    );
    return tr;
  }));
}

async function staffAction(s, body, done, confirm, undo) {
  if (confirm && !(await ask(Object.assign({ danger: true }, confirm)))) { if (undo) undo(); return; }
  try {
    const data = await api('/api/staff', Object.assign({ login: s.login }, body));
    if (data.password) showSecret(`Neues Start-Passwort für ${s.login}`, data.password);
    else if (done) toast(done);
    await loadStaff();
  } catch (error) {
    toast(error.message, true);
    if (undo) undo();
  }
}

$('staff-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const login = $('sf-login').value.trim().toLowerCase();
  const body = { action: 'create', login, role: $('sf-role').value };
  const pw = $('sf-password').value;
  if (pw) body.password = pw;
  const b = $('sf-go');
  b.disabled = true;
  try {
    const data = await api('/api/staff', body);
    event.target.reset();
    $('sf-role').value = 'support';
    if (data.password) showSecret(`Start-Passwort für ${login}`, data.password);
    else toast(`Zugang ${login} angelegt. Gib das Start-Passwort sicher weiter.`);
    await loadStaff();
  } catch (error) {
    toast(error.message, true);
  } finally {
    b.disabled = false;
  }
});

// --- audit log ------------------------------------------------------------------------------------

const ACTIONS = {
  'rank.add': 'Rang vergeben',
  'rank.remove': 'Rang entfernt',
  'rank.set': 'Rang gesetzt (Server)',
  login: 'Angemeldet',
  'login.password.failed': 'Falsches Passwort',
  'login.code.failed': 'Falscher 2FA-Code',
  'password.set': 'Eigenes Passwort gesetzt',
  'password.change': 'Passwort geändert',
  'password.change.failed': 'Passwort ändern fehlgeschlagen',
  '2fa.setup': '2FA eingerichtet',
  'sessions.revoke': 'Sitzungen beendet',
  logout: 'Abgemeldet',
  'staff.create': 'Zugang angelegt',
  'staff.reset-password': 'Passwort zurückgesetzt',
  'staff.reset-2fa': '2FA zurückgesetzt',
  'staff.role': 'Rolle geändert',
  'staff.disable': 'Zugang gesperrt',
  'staff.enable': 'Zugang entsperrt',
  'staff.delete': 'Zugang gelöscht',
  'role.create': 'Rolle angelegt',
  'role.update': 'Rolle geändert',
  'role.delete': 'Rolle gelöscht',
};
const BAD_ACTIONS = ['login.password.failed', 'login.code.failed', 'password.change.failed'];

const isUuid = (s) => /^[0-9a-f]{32}$/.test(s || '');

// Actors and targets are login names, or a uuid for in-game rank targets.
function who(id, names) {
  if (!id) return '–';
  if (names[id]) return names[id];
  return isUuid(id) ? shortId(id) : id;
}

function auditDetail(entry, names) {
  let d;
  try { d = entry.detail ? JSON.parse(entry.detail) : null; } catch { return entry.detail || ''; }
  if (!d || typeof d !== 'object') return d == null ? '' : String(d);
  const parts = [];
  if (d.rank) parts.push(roleLabel(d.rank));
  if (d.role) parts.push(roleLabel(d.role));
  if (d.label) parts.push(d.label);
  if (d.color) parts.push(d.color);
  if (d.name && d.name !== names[entry.target]) parts.push(d.name);
  if (d.login && d.login !== entry.target) parts.push(d.login);
  if (d.others) parts.push('alle anderen Geräte');
  else if (entry.action === 'sessions.revoke' && d.id) parts.push('ein Gerät');
  if (d.fails) parts.push(`${d.fails}. Fehlversuch`);
  if (d.error) parts.push(d.error);
  if (d.members !== undefined) parts.push(`${d.members} Mitglieder`);
  for (const [k, v] of Object.entries(d)) {
    if (['rank', 'role', 'label', 'color', 'name', 'login', 'others', 'id', 'fails', 'error', 'members'].includes(k)) continue;
    if (v !== '' && v !== null && v !== false) parts.push(`${k}: ${v}`);
  }
  return parts.join(' · ');
}

async function loadAudit() {
  const data = await api('/api/audit');
  const entries = data.entries || [];
  const names = data.names || {};
  $('audit-sub').textContent = `${nf.format(entries.length)} Einträge, neueste zuerst`;
  const tbody = $('audit-table').querySelector('tbody');
  if (entries.length === 0) {
    tbody.replaceChildren(emptyRow(6, 'Noch keine Einträge.'));
    return;
  }
  tbody.replaceChildren(...entries.map((e) => {
    const tr = el('tr');
    const at = validDate(e.at);
    const time = el('span', 'mono', at ? fullFmt.format(at) : '–');
    const actor = el('span', isUuid(e.actor) && !names[e.actor] ? 'mono' : 'n', who(e.actor, names));
    if (isUuid(e.actor)) actor.title = dashed(e.actor);
    const other = e.target && e.target !== e.actor;
    const target = el('span', other && isUuid(e.target) && !names[e.target] ? 'mono' : '', other ? who(e.target, names) : (e.target ? 'sich selbst' : '–'));
    if (isUuid(e.target)) target.title = dashed(e.target);
    tr.append(
      td(time, 'muted'),
      td(actor),
      td(el('span', 'act' + (BAD_ACTIONS.includes(e.action) ? ' bad' : ''), ACTIONS[e.action] || e.action)),
      td(target),
      td(auditDetail(e, names), 'wrap'),
      td(el('code', null, e.ip || '–')),
    );
    return tr;
  }));
}

// --- system -----------------------------------------------------------------------------------------

const SYS_TILES = [
  ['uptime', 'Laufzeit'],
  ['heap', 'Speicher (Heap)'],
  ['goroutines', 'Goroutinen'],
  ['sessions', 'Team-Sitzungen', '', 'aktiv'],
  ['go', 'Go'],
];
tileGrid($('sys-tiles'), SYS_TILES);

async function loadSystem() {
  const s = await api('/api/system');
  const host = $('sys-tiles');
  setTile(host, 'uptime', duration(s.uptime), validDate(s.startedAt) ? 'seit ' + dateTimeFmt.format(new Date(s.startedAt)) : '');
  setTile(host, 'heap', `${(s.heapMB || 0).toFixed(1)} MB`, `${(s.sysMB || 0).toFixed(1)} MB vom System`);
  setTile(host, 'goroutines', nf.format(s.goroutines || 0), `${nf.format(s.gcRuns || 0)} GC-Läufe`);
  setTile(host, 'sessions', nf.format(s.adminSessions || 0), 'aktiv');
  setTile(host, 'go', s.go || '–', s.domain || '');
}

// --- start ----------------------------------------------------------------------------------------------

// One of the launcher's wallpapers behind everything, a different one per page load.
const WALLPAPERS = ['badlands', 'cherry-grove', 'coral-reef', 'dappled-forest-dusk', 'dappled-forest-gold', 'deep-dark',
  'nether', 'pale-garden', 'sky-islands', 'spring-meadow', 'taiga-aurora', 'trial-chambers'];
const wall = $('wall');
wall.addEventListener('load', () => wall.classList.add('in'), { once: true });
wall.src = `wallpapers/${WALLPAPERS[Math.floor(Math.random() * WALLPAPERS.length)]}-800.webp`;

fillIcons(document);
panel.dataset.nav = 'closed';
bootLogin();
