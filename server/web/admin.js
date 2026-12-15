'use strict';
/*
 * The MangoClient team panel (intern.mangoclient.com), in German and English.
 *
 * Sign-in: login + password, then a 6-digit code from an authenticator app;
 * afterwards a Minecraft account is linked with a code typed into the launcher.
 * The panel: one page, ten views, fed by /api/*. Everything is drawn with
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
  'eye': 'M251,123.13c-.37-.81-9.13-20.26-28.48-39.61C196.63,57.67,164,44,128,44S59.37,57.67,33.51,83.52C14.16,102.87,5.4,122.32,5,123.13a12.08,12.08,0,0,0,0,9.75c.37.82,9.13,20.26,28.49,39.61C59.37,198.34,92,212,128,212s68.63-13.66,94.48-39.51c19.36-19.35,28.12-38.79,28.49-39.61A12.08,12.08,0,0,0,251,123.13Zm-46.06,33C183.47,177.27,157.59,188,128,188s-55.47-10.73-76.91-31.88A130.36,130.36,0,0,1,29.52,128,130.45,130.45,0,0,1,51.09,99.89C72.54,78.73,98.41,68,128,68s55.46,10.73,76.91,31.89A130.36,130.36,0,0,1,226.48,128,130.45,130.45,0,0,1,204.91,156.12ZM128,84a44,44,0,1,0,44,44A44.05,44.05,0,0,0,128,84Zm0,64a20,20,0,1,1,20-20A20,20,0,0,1,128,148Z',
  'eye-slash': 'M56.88,31.93A12,12,0,1,0,39.12,48.07l16,17.65C20.67,88.66,5.72,121.58,5,123.13a12.08,12.08,0,0,0,0,9.75c.37.82,9.13,20.26,28.49,39.61C59.37,198.34,92,212,128,212a131.34,131.34,0,0,0,51-10l20.09,22.1a12,12,0,0,0,17.76-16.14ZM128,188c-29.59,0-55.47-10.73-76.91-31.88A130.69,130.69,0,0,1,29.52,128c5.27-9.31,18.79-29.9,42-44.29l90.09,99.11A109.33,109.33,0,0,1,128,188Zm123-55.12c-.36.81-9,20-28,39.16a12,12,0,1,1-17-16.9A130.48,130.48,0,0,0,226.48,128a130.36,130.36,0,0,0-21.57-28.12C183.46,78.73,157.59,68,128,68c-3.35,0-6.7.14-10,.42a12,12,0,1,1-2-23.91c3.93-.34,8-.51,12-.51,36,0,68.63,13.67,94.49,39.52,19.35,19.35,28.11,38.8,28.48,39.61A12.08,12.08,0,0,1,251,132.88Z',
  'link': 'M117.18,188.74a12,12,0,0,1,0,17l-5.12,5.12A58.26,58.26,0,0,1,70.6,228h0A58.62,58.62,0,0,1,29.14,127.92L63.89,93.17a58.64,58.64,0,0,1,98.56,28.11,12,12,0,1,1-23.37,5.44,34.65,34.65,0,0,0-58.22-16.58L46.11,144.89A34.62,34.62,0,0,0,70.57,204h0a34.41,34.41,0,0,0,24.49-10.14l5.11-5.12A12,12,0,0,1,117.18,188.74ZM226.83,45.17a58.65,58.65,0,0,0-82.93,0l-5.11,5.11a12,12,0,0,0,17,17l5.12-5.12a34.63,34.63,0,1,1,49,49L175.1,145.86A34.39,34.39,0,0,1,150.61,156h0a34.63,34.63,0,0,1-33.69-26.72,12,12,0,0,0-23.38,5.44A58.64,58.64,0,0,0,150.56,180h.05a58.28,58.28,0,0,0,41.47-17.17l34.75-34.75a58.62,58.62,0,0,0,0-82.91Z',
  'link-break': 'M195.8,60.2a28,28,0,0,0-39.51-.09L144.68,72.28a12,12,0,1,1-17.36-16.56L139,43.43l.2-.2a52,52,0,0,1,73.54,73.54l-.2.2-12.29,11.71a12,12,0,0,1-16.56-17.36l12.17-11.61A28,28,0,0,0,195.8,60.2ZM111.32,183.72,99.71,195.89a28,28,0,0,1-39.6-39.6l12.17-11.61a12,12,0,0,0-16.56-17.36L43.43,139l-.2.2a52,52,0,0,0,73.54,73.54l.2-.2,11.71-12.29a12,12,0,1,0-17.36-16.56ZM216,148H192a12,12,0,0,0,0,24h24a12,12,0,0,0,0-24ZM40,108H64a12,12,0,0,0,0-24H40a12,12,0,0,0,0,24Zm120,72a12,12,0,0,0-12,12v24a12,12,0,0,0,24,0V192A12,12,0,0,0,160,180ZM96,76a12,12,0,0,0,12-12V40a12,12,0,0,0-24,0V64A12,12,0,0,0,96,76Z',
  'star': 'M243,96a20.33,20.33,0,0,0-17.74-14l-56.59-4.57L146.83,24.62a20.36,20.36,0,0,0-37.66,0L87.35,77.44,30.76,82A20.45,20.45,0,0,0,19.1,117.88l43.18,37.24-13.2,55.7A20.37,20.37,0,0,0,79.57,233L128,203.19,176.43,233a20.39,20.39,0,0,0,30.49-22.15l-13.2-55.7,43.18-37.24A20.43,20.43,0,0,0,243,96ZM172.53,141.7a12,12,0,0,0-3.84,11.86L181.58,208l-47.29-29.08a12,12,0,0,0-12.58,0L74.42,208l12.89-54.4a12,12,0,0,0-3.84-11.86L41.2,105.24l55.4-4.47a12,12,0,0,0,10.13-7.38L128,41.89l21.27,51.5a12,12,0,0,0,10.13,7.38l55.4,4.47Z',
};

// --- words ---------------------------------------------------------------------------------
//
// Every string the panel shows, in German and English. A value is a string with
// {name} slots, or a function for plurals. admin.html points at these keys with
// data-t (text), data-t-placeholder, data-t-title, data-t-aria-label and data-t-alt.

const I18N = {
  de: {
    'page.title': 'MangoClient Team-Panel',
    'page.signin': 'Anmelden · MangoClient Team-Panel',
    skip: 'Zum Inhalt',
    'brand.home': 'Zur Startseite',
    'lang.label': 'Sprache',
    copy: 'Kopieren',
    cancel: 'Abbrechen',
    ok: 'OK',
    done: 'Fertig',
    save: 'Speichern',
    create: 'Anlegen',
    remove: 'Entfernen',
    delete: 'Löschen',
    edit: 'Bearbeiten',
    unknown: 'Unbekannt',
    copied: 'Kopiert: {text}',
    'copy.failed': 'Kopieren nicht möglich',
    'net.down': 'Keine Verbindung zum Server.',
    'net.error': 'Fehler ({status})',
    'signed.out': 'Abgemeldet. Bitte melde dich neu an.',

    // sign-in
    'login.title': 'Team-Panel',
    'login.login': 'Login',
    'login.password': 'Passwort',
    'login.go': 'Anmelden',
    'pw.title': 'Eigenes Passwort',
    'pw.lede1': 'Erste Anmeldung als ',
    'pw.lede2': '. Wähl jetzt ein eigenes Passwort: mindestens 12 Zeichen, ohne deinen Login-Namen.',
    'pw.new': 'Neues Passwort',
    'pw.repeat': 'Passwort wiederholen',
    'pw.save': 'Passwort speichern',
    'pw.mismatch': 'Die beiden Passwörter sind nicht gleich.',
    'setup.title': '2FA einrichten',
    'setup.lede': 'Scanne den Code mit einer Authenticator-App, z. B. Google Authenticator, Aegis oder 1Password, und gib den 6-stelligen Code ein.',
    'setup.qr': 'QR-Code für die Authenticator-App',
    'setup.manual': 'Oder von Hand eingeben:',
    'code.label': '6-stelliger Code',
    'code.confirm': 'Bestätigen',
    'code.title': 'Bestätigen',
    'code.lede1': 'Gib den 6-stelligen Code aus deiner Authenticator-App ein (',
    'code.lede2': ').',
    'login.other': 'Anderer Login',

    // Minecraft account link
    'link.title': 'Minecraft-Account verknüpfen',
    'link.lede': 'Verknüpf deinen Minecraft-Account mit deinem Login. Dann zeigt das Panel deinen Kopf, und das Team sieht, wer du im Spiel bist.',
    'link.name': 'Minecraft-Name',
    'link.start': 'Code holen',
    'link.later': 'Später',
    'link.how': 'Öffne MangoClient mit diesem Account, geh zu Einstellungen → Accounts → Team-Panel und gib den Code ein.',
    'link.left': 'Gültig noch {time}',
    'link.wait': 'Warte auf den Launcher',
    'link.expired': 'Code abgelaufen.',
    'link.new': 'Neuer Code',
    'link.other': 'Anderer Account',
    'link.done': '{name} ist verknüpft.',
    'link.asking': 'Frage Mojang nach {name} …',
    'link.remind': 'Dein Login hat noch keinen Minecraft-Account.',
    'link.remindGo': 'Jetzt verknüpfen',
    'link.for': 'Code für {name}',

    // header + nav
    'head.logout': 'Abmelden',
    'head.menu': 'Menü',
    'nav.label': 'Bereiche',
    'nav.overview': 'Übersicht',
    'nav.live': 'Live',
    'nav.servers': 'Server',
    'nav.players': 'Alle Spieler',
    'nav.installs': 'Installs',
    'nav.ranks': 'Ränge',
    'nav.account': 'Konto',
    'nav.staff': 'Zugänge',
    'nav.audit': 'Protokoll',
    'nav.system': 'System',

    // overview
    'ov.title': 'Übersicht',
    'ov.updated': 'Stand {time}',
    'ov.history': 'Verlauf, 7 Tage',
    'ov.days': 'Spieler pro Tag, 30 Tage',
    'ov.activity': 'Aktive Installationen, 90 Tage',
    'ov.cohorts': 'Wer bleibt',
    'ov.cohortsNote': 'Installationen nach der Woche ihres ersten Starts. Zählt erst, wenn sie an einem zweiten Tag wieder offen waren.',
    'ov.weekFrom': 'Woche ab',
    'ov.new': 'Neu',
    'ov.secondDay': 'Zweiter Tag',
    'ov.week1': 'Nach 1 Woche',
    'ov.week4': 'Nach 4 Wochen',
    'ov.pending': 'läuft noch',
    'ov.byMC': 'Minecraft-Versionen (online)',
    'ov.byMod': 'MangoConfig-Versionen (online)',
    'ov.byServer': 'Server (online)',
    'ov.byLauncher': 'Launcher-Versionen (30 Tage)',
    'ov.byOS': 'Betriebssysteme (30 Tage)',
    'lg.inGame': 'Im Spiel',
    'lg.launchersOpen': 'Launcher offen',
    'lg.players': 'Spieler',
    'lg.launcher': 'Launcher',
    'lg.newInstalls': 'Neue Installs',
    'lg.month': 'Monat (30 Tage)',
    'lg.week': 'Woche',
    'lg.day': 'Tag',
    'tile.inGame': 'Jetzt im Spiel',
    'tile.inGame.foot': 'mit MangoConfig',
    'tile.launchersOpen': 'Launcher offen',
    'tile.launchersOpen.foot': 'gerade gestartet',
    'tile.installs': 'Installationen',
    'tile.total': 'insgesamt',
    'tile.activeMonth': 'Aktiv (30 Tage)',
    'tile.activeMonth.foot': 'Launcher geöffnet',
    'tile.playersEver': 'Spieler gesamt',
    'tile.playersEver.foot': 'je im Spiel gesehen',
    'tile.newPlayersWeek': 'Neue Spieler',
    'tile.newPlayersWeek.foot': 'letzte 7 Tage',
    'tile.sessions': 'Launcher-Sessions',
    'tile.playtime': 'Spielzeit gesamt',
    'tile.playtime.foot': 'seit Messbeginn',
    'bd.none': 'Keine Daten.',
    'bd.oldMod': 'unbekannt (alte Mod)',
    'bd.olderMod': 'älter als 1.10.1',
    'bd.unknownMenu': 'unbekannt / Menü',
    'chart.history': 'Verlauf der letzten 7 Tage',
    'chart.historyEmpty': 'Der Verlauf füllt sich alle 5 Minuten.',
    'chart.days': 'Spieler pro Tag, letzte 30 Tage',
    'chart.activity': 'Aktive Installationen, letzte 90 Tage',
    'chart.activityEmpty': 'Noch keine Tage gezählt.',
    'tip.inGame': '{n} im Spiel',
    'tip.launchers': '{n} Launcher',
    'tip.players': '{n} Spieler',
    'tip.dayRest': '{launchers} Launcher · {new} neu · Peak {peak}',
    'tip.month': '{n} im Monat',
    'tip.activityRest': '{week} in der Woche · {day} am Tag · {new} neu',

    // live, servers, players, installs
    'live.title': 'Online-Spieler',
    'live.filter': 'Filtern',
    'live.filterPh': 'Name, UUID oder Server filtern',
    'live.allServers': 'Alle Server',
    'live.allVersions': 'Alle Versionen',
    'live.mcVersion': 'Minecraft-Version',
    'live.empty': 'Gerade ist niemand mit MangoClient im Spiel.',
    'live.hint': 'Version und Server senden erst Spieler mit MangoConfig 1.10.1 oder neuer. Ältere Versionen erscheinen als „alt“.',
    'live.count': '{n} online',
    'live.countOf': '{n} von {total} online',
    'col.player': 'Spieler',
    'col.server': 'Server',
    'col.onlineSince': 'Online seit',
    'col.lastSignal': 'Letztes Signal',
    'col.status': 'Status',
    'col.lastServer': 'Letzter Server',
    'col.firstSeen': 'Zuerst gesehen',
    'col.lastSeen': 'Zuletzt gesehen',
    'col.sessions': 'Sessions',
    'col.playtime': 'Spielzeit',
    'col.rank': 'Rang',
    'col.installId': 'Install-ID',
    'col.version': 'Version',
    'col.os': 'OS',
    'col.firstOpen': 'Erste Öffnung',
    'col.lastOpen': 'Zuletzt offen',
    'col.onlineNow': 'Jetzt online',
    'col.playersTotal': 'Spieler gesamt',
    'csv.name': 'Name',
    'csv.online': 'Online',
    'csv.open': 'Offen',
    'csv.playtimeMin': 'Spielzeit (Min.)',
    'csv.file.online': 'mangoclient-online',
    'csv.file.players': 'mangoclient-spieler',
    yes: 'ja',
    no: 'nein',
    old: 'alt',
    singleplayer: 'Einzelspieler',
    'srv.unknown': 'unbekannt',
    'srv.menu': 'Menü / lädt',
    'srv.title': 'Server',
    'srv.sub': 'Wo MangoClient-Spieler gerade spielen',
    'srv.top': 'Meistbesucht (letzter Server je Spieler)',
    'srv.nobody': 'Gerade ist niemand online.',
    'srv.unknownMenu': 'Unbekannt / Menü',
    'srv.copyIp': 'IP kopieren',
    'srv.copyIpOf': 'IP {server} kopieren',
    'srv.noData': 'Noch keine Serverdaten (erst ab MangoConfig 1.10.1).',
    'uuid.copy': 'UUID kopieren',
    'dir.title': 'Alle Spieler',
    'dir.search': 'Suche',
    'dir.searchPh': 'Suche nach Name, UUID oder Server',
    'dir.shown': '{n} von {total} angezeigt',
    'dir.count': (v) => `${v.n} Spieler`,
    'dir.none': 'Niemand gefunden.',
    'dir.empty': 'Noch keine Spieler.',
    'rank.none': 'Kein Rang',
    'rank.of': 'Rang von {name}',
    'rank.nameUnknown': 'Name noch unbekannt',
    'rank.locked': 'Diesen Rang darf deine Rolle nicht ändern',
    'rank.now': '{name} ist jetzt {rank}.',
    'rank.gone': '{name} hat keinen Rang mehr.',
    'inst.title': 'Launcher-Installationen',
    'inst.filter': 'Filter',
    'inst.all': 'Alle',
    'inst.online': 'Gerade offen',
    'inst.month': 'Aktiv (30 Tage)',
    'inst.count': '{n} von {total}',
    'inst.none': 'Keine Installationen für diesen Filter.',
    'inst.open': 'offen',
    'inst.closed': 'zu',

    // ranks + roles
    'ranks.title': 'Ränge',
    'ranks.sub': 'Mango-Abzeichen im Spiel',
    'ranks.badge': 'Mango-Abzeichen im Spiel.',
    'ranks.readonly': 'Nur ansehen: deine Rolle darf diesen Rang nicht ändern.',
    'ranks.mcName': 'Minecraft-Name',
    'ranks.mcNameFor': 'Minecraft-Name für {rank}',
    'ranks.add': 'Hinzufügen',
    'ranks.nobody': 'Noch niemand.',
    'ranks.since': 'seit {date}',
    'ranks.remove': 'Rang entfernen',
    'ranks.removeOf': '{name} aus {rank} entfernen',
    'ranks.removeQ': '{name} entfernen?',
    'ranks.removeText': '{name} verliert den Rang {rank}.',
    'ranks.removed': '{name} entfernt.',
    'roles.title': 'Rollen',
    'roles.new': 'Neue Rolle',
    'roles.lede': 'Eigene Rollen stehen zwischen Support und Mango+. Support darf sie vergeben, Engineer und Owner legen sie an. Feste Rollen lassen sich nicht ändern.',
    'roles.fixed': 'fest',
    'roles.members': (v) => (v.n === 1 ? '1 Mitglied' : `${v.f} Mitglieder`),
    'roles.editOf': '{name} bearbeiten',
    'roles.deleteOf': '{name} löschen',
    'roles.namePh': 'Name der Rolle',
    'roles.pick': 'Farbe wählen',
    'roles.hex': 'Farbe als Hex-Wert',
    'roles.badHex': 'Die Farbe muss ein Hex-Wert wie #ffad32 sein.',
    'roles.saved': '{name} gespeichert.',
    'roles.created': 'Rolle {name} angelegt.',
    'roles.deleteQ': 'Rolle {name} löschen?',
    'roles.deleteSome': (v) => `${v.n === 1 ? '1 Spieler verliert' : `${v.f} Spieler verlieren`} diesen Rang. Das lässt sich nicht rückgängig machen.`,
    'roles.deleteNone': 'Niemand hat diese Rolle gerade. Das lässt sich nicht rückgängig machen.',
    'roles.deleted': 'Rolle {name} gelöscht.',

    // account
    'acc.title': 'Konto',
    'acc.yours': 'Dein Zugang',
    'acc.login': 'Login',
    'acc.role': 'Rolle',
    'acc.2fa': '2FA',
    'acc.2faOn': 'aktiv',
    'acc.2faOff': 'fehlt',
    'acc.lastLogin': 'Letzter Login',
    'acc.created': 'Angelegt',
    'acc.createdBy': '{date} von {who}',
    'acc.createdAt': '{date} {how}',
    'acc.mc': 'Minecraft-Accounts',
    'acc.mcLede': 'Accounts, die du im Launcher bestätigt hast. Der Haupt-Account ist dein Bild im Panel.',
    'acc.mcNone': 'Noch kein Account verknüpft.',
    'acc.mcLink': 'Account verknüpfen',
    'acc.mcMain': 'Haupt-Account',
    'acc.mcMakeMain': 'Als Haupt-Account',
    'acc.mcUnlink': 'Lösen',
    'acc.mcLinked': 'verknüpft {date}',
    'acc.mcUnlinkQ': '{name} lösen?',
    'acc.mcUnlinkText': '{name} ist danach nicht mehr mit deinem Login verknüpft. Du kannst ihn jederzeit wieder verknüpfen.',
    'acc.mcUnlinked': '{name} gelöst.',
    'acc.mcMainSet': '{name} ist jetzt dein Haupt-Account.',
    'acc.mcOpen': 'Offene Codes',
    'acc.pwTitle': 'Passwort ändern',
    'acc.pwLede': 'Danach werden alle anderen Geräte abgemeldet. Dieses Gerät bleibt angemeldet.',
    'acc.pwCurrent': 'Aktuelles Passwort',
    'acc.pwNew': 'Neues Passwort',
    'acc.pwRepeat': 'Neues Passwort wiederholen',
    'acc.pwCode': '2FA-Code',
    'acc.pwGo': 'Passwort ändern',
    'acc.pwMismatch': 'Die beiden neuen Passwörter sind nicht gleich.',
    'acc.pwDone': 'Passwort geändert. Alle anderen Geräte sind jetzt abgemeldet.',
    'acc.devices': 'Angemeldete Geräte',
    'acc.othersOut': 'Alle anderen abmelden',
    'acc.othersQ': 'Alle anderen Geräte abmelden?',
    'acc.othersText': 'Nur dieses Gerät bleibt angemeldet.',
    'acc.othersDone': 'Alle anderen Geräte abgemeldet.',
    'acc.thisDevice': 'dieses Gerät',
    'acc.session': '{ip} · aktiv {seen} · angemeldet {created}',
    'acc.ipUnknown': 'IP unbekannt',
    'acc.signOut': 'Abmelden',
    'acc.signedOutDev': '{name} abgemeldet.',
    'dev.on': '{browser} auf {os}',

    // staff
    'staff.title': 'Zugänge',
    'staff.sub': (v) => `${v.f} ${v.n === 1 ? 'Zugang' : 'Zugänge'} für das Team-Panel`,
    'staff.subStatic': 'Logins für das Team-Panel',
    'staff.login': 'Login',
    'staff.role': 'Rolle',
    'staff.status': 'Status',
    'staff.lastLogin': 'Letzter Login',
    'staff.createdBy': 'Angelegt von',
    'staff.actions': 'Aktionen',
    'staff.you': 'du',
    'staff.2faOn': '2FA aktiv',
    'staff.2faOff': '2FA fehlt',
    'staff.firstOpen': 'Erstanmeldung offen',
    'staff.locked': 'Gesperrt',
    'staff.never': 'noch nie',
    'staff.roleOf': 'Rolle von {name}',
    'staff.roleNow': '{name} ist jetzt {role}.',
    'staff.resetPw': 'Passwort zurücksetzen',
    'staff.resetPwOf': 'Passwort von {name} zurücksetzen',
    'staff.resetPwQ': 'Passwort von {name} zurücksetzen?',
    'staff.resetPwText': '{name} bekommt ein neues Start-Passwort und wird überall abgemeldet. Beim nächsten Login wählt {name} ein eigenes Passwort.',
    'staff.reset2fa': '2FA zurücksetzen',
    'staff.reset2faOf': '2FA von {name} zurücksetzen',
    'staff.reset2faQ': '2FA von {name} zurücksetzen?',
    'staff.reset2faText': 'Beim nächsten Login richtet {name} die Authenticator-App neu ein. Nimm das, wenn das Handy verloren gegangen ist.',
    'staff.reset2faDone': '2FA von {name} zurückgesetzt.',
    'staff.reset': 'Zurücksetzen',
    'staff.lock': 'Sperren',
    'staff.unlock': 'Entsperren',
    'staff.lockOf': '{name} sperren',
    'staff.unlockOf': '{name} entsperren',
    'staff.lockQ': '{name} sperren?',
    'staff.lockText': '{name} wird sofort überall abgemeldet und kann sich nicht mehr anmelden, bis du den Zugang wieder entsperrst.',
    'staff.lockDone': '{name} ist gesperrt.',
    'staff.unlockDone': '{name} ist wieder entsperrt.',
    'staff.deleteOf': 'Zugang {name} löschen',
    'staff.deleteQ': 'Zugang {name} löschen?',
    'staff.deleteText': '{name} wird abgemeldet und der Login verschwindet. Das lässt sich nicht rückgängig machen.',
    'staff.deleted': 'Zugang {name} gelöscht.',
    'staff.new': 'Neuer Zugang',
    'staff.newLede': 'Login aus 2 bis 32 Zeichen (a–z, 0–9, Punkt, Unterstrich, Bindestrich). Ohne Start-Passwort erzeugt der Server eines.',
    'staff.startPw': 'Start-Passwort (optional)',
    'staff.create': 'Zugang anlegen',
    'staff.created': 'Zugang {name} angelegt. Gib das Start-Passwort sicher weiter.',
    'secret.title': 'Start-Passwort',
    'secret.titleFor': 'Start-Passwort für {name}',
    'secret.newFor': 'Neues Start-Passwort für {name}',
    'secret.text': 'Gib dieses Start-Passwort sicher weiter. Beim ersten Login wählt die Person ein eigenes Passwort und richtet 2FA ein.',
    'secret.once': 'Es wird nur jetzt angezeigt.',

    // audit
    'audit.title': 'Protokoll',
    'audit.sub': '{n} Einträge, neueste zuerst',
    'audit.subStatic': 'Die letzten 300 Einträge',
    'audit.time': 'Zeit',
    'audit.who': 'Wer',
    'audit.action': 'Aktion',
    'audit.target': 'Betrifft',
    'audit.detail': 'Details',
    'audit.ip': 'IP',
    'audit.none': 'Noch keine Einträge.',
    'audit.self': 'sich selbst',
    'audit.allOthers': 'alle anderen Geräte',
    'audit.oneDevice': 'ein Gerät',
    'audit.fails': '{n}. Fehlversuch',
    'audit.members': '{n} Mitglieder',
    'act.rank.add': 'Rang vergeben',
    'act.rank.remove': 'Rang entfernt',
    'act.rank.set': 'Rang gesetzt (Server)',
    'act.login': 'Angemeldet',
    'act.login.password.failed': 'Falsches Passwort',
    'act.login.code.failed': 'Falscher 2FA-Code',
    'act.password.set': 'Eigenes Passwort gesetzt',
    'act.password.change': 'Passwort geändert',
    'act.password.change.failed': 'Passwort ändern fehlgeschlagen',
    'act.2fa.setup': '2FA eingerichtet',
    'act.sessions.revoke': 'Sitzungen beendet',
    'act.logout': 'Abgemeldet',
    'act.staff.create': 'Zugang angelegt',
    'act.staff.reset-password': 'Passwort zurückgesetzt',
    'act.staff.reset-2fa': '2FA zurückgesetzt',
    'act.staff.role': 'Rolle geändert',
    'act.staff.disable': 'Zugang gesperrt',
    'act.staff.enable': 'Zugang entsperrt',
    'act.staff.delete': 'Zugang gelöscht',
    'act.role.create': 'Rolle angelegt',
    'act.role.update': 'Rolle geändert',
    'act.role.delete': 'Rolle gelöscht',
    'act.mc.link': 'Minecraft-Account verknüpft',
    'act.mc.unlink': 'Minecraft-Account gelöst',
    'act.mc.main': 'Haupt-Account gewählt',
    'act.mc.link.wrong-account': 'Falscher Account beim Verknüpfen',

    // system
    'sys.title': 'System',
    'sys.links': 'Links',
    'sys.stats': 'Öffentliche Statistik auf mangoclient.com',
    'sys.uptime': 'Laufzeit',
    'sys.heap': 'Speicher (Heap)',
    'sys.goroutines': 'Goroutinen',
    'sys.sessions': 'Team-Sitzungen',
    'sys.active': 'aktiv',
    'sys.go': 'Go',
    'sys.since': 'seit {date}',
    'sys.fromSystem': '{mb} MB vom System',
    'sys.gc': '{n} GC-Läufe',

    // time
    'ago.now': 'gerade eben',
    'ago.min': 'vor {n} Min.',
    'ago.h': 'vor {n} Std.',
    'ago.d': (v) => (v.n === 1 ? 'vor 1 Tag' : `vor ${v.n} Tagen`),
    'dur.d': '{d} T {h} Std.',
    'dur.h': '{h} Std. {m} Min.',
    'dur.m': '{m} Min.',
  },

  en: {
    'page.title': 'MangoClient team panel',
    'page.signin': 'Sign in · MangoClient team panel',
    skip: 'Skip to content',
    'brand.home': 'To the website',
    'lang.label': 'Language',
    copy: 'Copy',
    cancel: 'Cancel',
    ok: 'OK',
    done: 'Done',
    save: 'Save',
    create: 'Create',
    remove: 'Remove',
    delete: 'Delete',
    edit: 'Edit',
    unknown: 'Unknown',
    copied: 'Copied: {text}',
    'copy.failed': 'Could not copy',
    'net.down': 'No connection to the server.',
    'net.error': 'Error ({status})',
    'signed.out': 'Signed out. Please sign in again.',

    'login.title': 'Team panel',
    'login.login': 'Login',
    'login.password': 'Password',
    'login.go': 'Sign in',
    'pw.title': 'Your own password',
    'pw.lede1': 'First sign-in as ',
    'pw.lede2': '. Pick your own password now: at least 12 characters, without your login name.',
    'pw.new': 'New password',
    'pw.repeat': 'Repeat password',
    'pw.save': 'Save password',
    'pw.mismatch': 'The two passwords are not the same.',
    'setup.title': 'Set up 2FA',
    'setup.lede': 'Scan the code with an authenticator app, e.g. Google Authenticator, Aegis or 1Password, and enter the 6-digit code.',
    'setup.qr': 'QR code for the authenticator app',
    'setup.manual': 'Or enter it by hand:',
    'code.label': '6-digit code',
    'code.confirm': 'Confirm',
    'code.title': 'Confirm',
    'code.lede1': 'Enter the 6-digit code from your authenticator app (',
    'code.lede2': ').',
    'login.other': 'Other login',

    'link.title': 'Link your Minecraft account',
    'link.lede': 'Link your Minecraft account to your login. The panel then shows your head, and the team sees who you are in game.',
    'link.name': 'Minecraft name',
    'link.start': 'Get code',
    'link.later': 'Later',
    'link.how': 'Open MangoClient with this account, go to Settings → Accounts → Team panel and enter the code.',
    'link.left': 'Valid for {time}',
    'link.wait': 'Waiting for the launcher',
    'link.expired': 'Code expired.',
    'link.new': 'New code',
    'link.other': 'Other account',
    'link.done': '{name} is linked.',
    'link.asking': 'Asking Mojang for {name} …',
    'link.remind': 'Your login has no Minecraft account yet.',
    'link.remindGo': 'Link now',
    'link.for': 'Code for {name}',

    'head.logout': 'Sign out',
    'head.menu': 'Menu',
    'nav.label': 'Sections',
    'nav.overview': 'Overview',
    'nav.live': 'Live',
    'nav.servers': 'Servers',
    'nav.players': 'All players',
    'nav.installs': 'Installs',
    'nav.ranks': 'Ranks',
    'nav.account': 'Account',
    'nav.staff': 'Logins',
    'nav.audit': 'Audit log',
    'nav.system': 'System',

    'ov.title': 'Overview',
    'ov.updated': 'As of {time}',
    'ov.history': 'Last 7 days',
    'ov.days': 'Players per day, 30 days',
    'ov.activity': 'Active installs, 90 days',
    'ov.cohorts': 'Who stays',
    'ov.cohortsNote': 'Installs by the week of their first start. They only count once they were open again on a second day.',
    'ov.weekFrom': 'Week of',
    'ov.new': 'New',
    'ov.secondDay': 'Second day',
    'ov.week1': 'After 1 week',
    'ov.week4': 'After 4 weeks',
    'ov.pending': 'still running',
    'ov.byMC': 'Minecraft versions (online)',
    'ov.byMod': 'MangoConfig versions (online)',
    'ov.byServer': 'Servers (online)',
    'ov.byLauncher': 'Launcher versions (30 days)',
    'ov.byOS': 'Operating systems (30 days)',
    'lg.inGame': 'In game',
    'lg.launchersOpen': 'Launcher open',
    'lg.players': 'Players',
    'lg.launcher': 'Launcher',
    'lg.newInstalls': 'New installs',
    'lg.month': 'Month (30 days)',
    'lg.week': 'Week',
    'lg.day': 'Day',
    'tile.inGame': 'In game now',
    'tile.inGame.foot': 'with MangoConfig',
    'tile.launchersOpen': 'Launcher open',
    'tile.launchersOpen.foot': 'just started',
    'tile.installs': 'Installs',
    'tile.total': 'in total',
    'tile.activeMonth': 'Active (30 days)',
    'tile.activeMonth.foot': 'launcher opened',
    'tile.playersEver': 'Players in total',
    'tile.playersEver.foot': 'ever seen in game',
    'tile.newPlayersWeek': 'New players',
    'tile.newPlayersWeek.foot': 'last 7 days',
    'tile.sessions': 'Launcher sessions',
    'tile.playtime': 'Total playtime',
    'tile.playtime.foot': 'since tracking began',
    'bd.none': 'No data.',
    'bd.oldMod': 'unknown (old mod)',
    'bd.olderMod': 'older than 1.10.1',
    'bd.unknownMenu': 'unknown / menu',
    'chart.history': 'The last 7 days',
    'chart.historyEmpty': 'The chart fills up every 5 minutes.',
    'chart.days': 'Players per day, last 30 days',
    'chart.activity': 'Active installs, last 90 days',
    'chart.activityEmpty': 'No days counted yet.',
    'tip.inGame': '{n} in game',
    'tip.launchers': '{n} launchers',
    'tip.players': '{n} players',
    'tip.dayRest': '{launchers} launchers · {new} new · peak {peak}',
    'tip.month': '{n} this month',
    'tip.activityRest': '{week} this week · {day} that day · {new} new',

    'live.title': 'Players online',
    'live.filter': 'Filter',
    'live.filterPh': 'Filter by name, UUID or server',
    'live.allServers': 'All servers',
    'live.allVersions': 'All versions',
    'live.mcVersion': 'Minecraft version',
    'live.empty': 'Nobody is in game with MangoClient right now.',
    'live.hint': 'Version and server are only sent by players on MangoConfig 1.10.1 or newer. Older versions show as “old”.',
    'live.count': '{n} online',
    'live.countOf': '{n} of {total} online',
    'col.player': 'Player',
    'col.server': 'Server',
    'col.onlineSince': 'Online since',
    'col.lastSignal': 'Last signal',
    'col.status': 'Status',
    'col.lastServer': 'Last server',
    'col.firstSeen': 'First seen',
    'col.lastSeen': 'Last seen',
    'col.sessions': 'Sessions',
    'col.playtime': 'Playtime',
    'col.rank': 'Rank',
    'col.installId': 'Install ID',
    'col.version': 'Version',
    'col.os': 'OS',
    'col.firstOpen': 'First opened',
    'col.lastOpen': 'Last open',
    'col.onlineNow': 'Online now',
    'col.playersTotal': 'Players in total',
    'csv.name': 'Name',
    'csv.online': 'Online',
    'csv.open': 'Open',
    'csv.playtimeMin': 'Playtime (min)',
    'csv.file.online': 'mangoclient-online',
    'csv.file.players': 'mangoclient-players',
    yes: 'yes',
    no: 'no',
    old: 'old',
    singleplayer: 'Singleplayer',
    'srv.unknown': 'unknown',
    'srv.menu': 'Menu / loading',
    'srv.title': 'Servers',
    'srv.sub': 'Where MangoClient players are playing right now',
    'srv.top': 'Most visited (last server per player)',
    'srv.nobody': 'Nobody is online right now.',
    'srv.unknownMenu': 'Unknown / menu',
    'srv.copyIp': 'Copy IP',
    'srv.copyIpOf': 'Copy IP {server}',
    'srv.noData': 'No server data yet (only from MangoConfig 1.10.1).',
    'uuid.copy': 'Copy UUID',
    'dir.title': 'All players',
    'dir.search': 'Search',
    'dir.searchPh': 'Search by name, UUID or server',
    'dir.shown': '{n} of {total} shown',
    'dir.count': (v) => `${v.n} ${v.raw === 1 ? 'player' : 'players'}`,
    'dir.none': 'Nobody found.',
    'dir.empty': 'No players yet.',
    'rank.none': 'No rank',
    'rank.of': 'Rank of {name}',
    'rank.nameUnknown': 'Name not known yet',
    'rank.locked': 'Your role may not change this rank',
    'rank.now': '{name} is now {rank}.',
    'rank.gone': '{name} has no rank any more.',
    'inst.title': 'Launcher installs',
    'inst.filter': 'Filter',
    'inst.all': 'All',
    'inst.online': 'Open right now',
    'inst.month': 'Active (30 days)',
    'inst.count': '{n} of {total}',
    'inst.none': 'No installs for this filter.',
    'inst.open': 'open',
    'inst.closed': 'closed',

    'ranks.title': 'Ranks',
    'ranks.sub': 'Mango badges in game',
    'ranks.badge': 'Mango badge in game.',
    'ranks.readonly': 'View only: your role may not change this rank.',
    'ranks.mcName': 'Minecraft name',
    'ranks.mcNameFor': 'Minecraft name for {rank}',
    'ranks.add': 'Add',
    'ranks.nobody': 'Nobody yet.',
    'ranks.since': 'since {date}',
    'ranks.remove': 'Remove rank',
    'ranks.removeOf': 'Remove {name} from {rank}',
    'ranks.removeQ': 'Remove {name}?',
    'ranks.removeText': '{name} loses the rank {rank}.',
    'ranks.removed': '{name} removed.',
    'roles.title': 'Roles',
    'roles.new': 'New role',
    'roles.lede': 'Custom roles sit between Support and Mango+. Support may give them, Engineer and Owner create them. Built-in roles cannot be changed.',
    'roles.fixed': 'built-in',
    'roles.members': (v) => (v.n === 1 ? '1 member' : `${v.f} members`),
    'roles.editOf': 'Edit {name}',
    'roles.deleteOf': 'Delete {name}',
    'roles.namePh': 'Role name',
    'roles.pick': 'Pick a colour',
    'roles.hex': 'Colour as hex value',
    'roles.badHex': 'The colour must be a hex value like #ffad32.',
    'roles.saved': '{name} saved.',
    'roles.created': 'Role {name} created.',
    'roles.deleteQ': 'Delete role {name}?',
    'roles.deleteSome': (v) => `${v.n === 1 ? '1 player loses' : `${v.f} players lose`} this rank. This cannot be undone.`,
    'roles.deleteNone': 'Nobody has this role right now. This cannot be undone.',
    'roles.deleted': 'Role {name} deleted.',

    'acc.title': 'Account',
    'acc.yours': 'Your login',
    'acc.login': 'Login',
    'acc.role': 'Role',
    'acc.2fa': '2FA',
    'acc.2faOn': 'on',
    'acc.2faOff': 'missing',
    'acc.lastLogin': 'Last sign-in',
    'acc.created': 'Created',
    'acc.createdBy': '{date} by {who}',
    'acc.createdAt': '{date} {how}',
    'acc.mc': 'Minecraft accounts',
    'acc.mcLede': 'Accounts you confirmed in the launcher. The main account is your picture in the panel.',
    'acc.mcNone': 'No account linked yet.',
    'acc.mcLink': 'Link account',
    'acc.mcMain': 'Main account',
    'acc.mcMakeMain': 'Make main account',
    'acc.mcUnlink': 'Unlink',
    'acc.mcLinked': 'linked {date}',
    'acc.mcUnlinkQ': 'Unlink {name}?',
    'acc.mcUnlinkText': '{name} will no longer be linked to your login. You can link it again at any time.',
    'acc.mcUnlinked': '{name} unlinked.',
    'acc.mcMainSet': '{name} is now your main account.',
    'acc.mcOpen': 'Open codes',
    'acc.pwTitle': 'Change password',
    'acc.pwLede': 'All other devices are signed out afterwards. This device stays signed in.',
    'acc.pwCurrent': 'Current password',
    'acc.pwNew': 'New password',
    'acc.pwRepeat': 'Repeat new password',
    'acc.pwCode': '2FA code',
    'acc.pwGo': 'Change password',
    'acc.pwMismatch': 'The two new passwords are not the same.',
    'acc.pwDone': 'Password changed. All other devices are signed out now.',
    'acc.devices': 'Signed-in devices',
    'acc.othersOut': 'Sign out all others',
    'acc.othersQ': 'Sign out all other devices?',
    'acc.othersText': 'Only this device stays signed in.',
    'acc.othersDone': 'All other devices signed out.',
    'acc.thisDevice': 'this device',
    'acc.session': '{ip} · active {seen} · signed in {created}',
    'acc.ipUnknown': 'IP unknown',
    'acc.signOut': 'Sign out',
    'acc.signedOutDev': '{name} signed out.',
    'dev.on': '{browser} on {os}',

    'staff.title': 'Logins',
    'staff.sub': (v) => `${v.f} ${v.n === 1 ? 'login' : 'logins'} for the team panel`,
    'staff.subStatic': 'Logins for the team panel',
    'staff.login': 'Login',
    'staff.role': 'Role',
    'staff.status': 'Status',
    'staff.lastLogin': 'Last sign-in',
    'staff.createdBy': 'Created by',
    'staff.actions': 'Actions',
    'staff.you': 'you',
    'staff.2faOn': '2FA on',
    'staff.2faOff': '2FA missing',
    'staff.firstOpen': 'First sign-in pending',
    'staff.locked': 'Locked',
    'staff.never': 'never',
    'staff.roleOf': 'Role of {name}',
    'staff.roleNow': '{name} is now {role}.',
    'staff.resetPw': 'Reset password',
    'staff.resetPwOf': 'Reset the password of {name}',
    'staff.resetPwQ': 'Reset the password of {name}?',
    'staff.resetPwText': '{name} gets a new start password and is signed out everywhere. At the next sign-in {name} picks their own password.',
    'staff.reset2fa': 'Reset 2FA',
    'staff.reset2faOf': 'Reset 2FA of {name}',
    'staff.reset2faQ': 'Reset 2FA of {name}?',
    'staff.reset2faText': 'At the next sign-in {name} sets up the authenticator app again. Use this when the phone is lost.',
    'staff.reset2faDone': '2FA of {name} reset.',
    'staff.reset': 'Reset',
    'staff.lock': 'Lock',
    'staff.unlock': 'Unlock',
    'staff.lockOf': 'Lock {name}',
    'staff.unlockOf': 'Unlock {name}',
    'staff.lockQ': 'Lock {name}?',
    'staff.lockText': '{name} is signed out everywhere right away and cannot sign in until you unlock the login again.',
    'staff.lockDone': '{name} is locked.',
    'staff.unlockDone': '{name} is unlocked again.',
    'staff.deleteOf': 'Delete login {name}',
    'staff.deleteQ': 'Delete login {name}?',
    'staff.deleteText': '{name} is signed out and the login is gone. This cannot be undone.',
    'staff.deleted': 'Login {name} deleted.',
    'staff.new': 'New login',
    'staff.newLede': 'Login of 2 to 32 characters (a–z, 0–9, dot, underscore, hyphen). Without a start password the server makes one.',
    'staff.startPw': 'Start password (optional)',
    'staff.create': 'Create login',
    'staff.created': 'Login {name} created. Pass the start password on safely.',
    'secret.title': 'Start password',
    'secret.titleFor': 'Start password for {name}',
    'secret.newFor': 'New start password for {name}',
    'secret.text': 'Pass this start password on safely. At the first sign-in the person picks their own password and sets up 2FA.',
    'secret.once': 'It is only shown now.',

    'audit.title': 'Audit log',
    'audit.sub': '{n} entries, newest first',
    'audit.subStatic': 'The last 300 entries',
    'audit.time': 'Time',
    'audit.who': 'Who',
    'audit.action': 'Action',
    'audit.target': 'Target',
    'audit.detail': 'Details',
    'audit.ip': 'IP',
    'audit.none': 'No entries yet.',
    'audit.self': 'themselves',
    'audit.allOthers': 'all other devices',
    'audit.oneDevice': 'one device',
    'audit.fails': 'failed try {n}',
    'audit.members': '{n} members',
    'act.rank.add': 'Rank given',
    'act.rank.remove': 'Rank removed',
    'act.rank.set': 'Rank set (server)',
    'act.login': 'Signed in',
    'act.login.password.failed': 'Wrong password',
    'act.login.code.failed': 'Wrong 2FA code',
    'act.password.set': 'Own password set',
    'act.password.change': 'Password changed',
    'act.password.change.failed': 'Password change failed',
    'act.2fa.setup': '2FA set up',
    'act.sessions.revoke': 'Sessions ended',
    'act.logout': 'Signed out',
    'act.staff.create': 'Login created',
    'act.staff.reset-password': 'Password reset',
    'act.staff.reset-2fa': '2FA reset',
    'act.staff.role': 'Role changed',
    'act.staff.disable': 'Login locked',
    'act.staff.enable': 'Login unlocked',
    'act.staff.delete': 'Login deleted',
    'act.role.create': 'Role created',
    'act.role.update': 'Role changed',
    'act.role.delete': 'Role deleted',
    'act.mc.link': 'Minecraft account linked',
    'act.mc.unlink': 'Minecraft account unlinked',
    'act.mc.main': 'Main account picked',
    'act.mc.link.wrong-account': 'Wrong account while linking',

    'sys.title': 'System',
    'sys.links': 'Links',
    'sys.stats': 'Public stats on mangoclient.com',
    'sys.uptime': 'Uptime',
    'sys.heap': 'Memory (heap)',
    'sys.goroutines': 'Goroutines',
    'sys.sessions': 'Team sessions',
    'sys.active': 'active',
    'sys.go': 'Go',
    'sys.since': 'since {date}',
    'sys.fromSystem': '{mb} MB from the system',
    'sys.gc': '{n} GC runs',

    'ago.now': 'just now',
    'ago.min': '{n} min ago',
    'ago.h': '{n} h ago',
    'ago.d': (v) => (v.n === 1 ? '1 day ago' : `${v.n} days ago`),
    'dur.d': '{d} d {h} h',
    'dur.h': '{h} h {m} min',
    'dur.m': '{m} min',
  },
};

const LANG_KEY = 'mango-panel-lang';
let lang = (() => {
  let saved = '';
  try { saved = localStorage.getItem(LANG_KEY) || ''; } catch { /* private mode */ }
  if (saved === 'de' || saved === 'en') return saved;
  return /^de\b/i.test(navigator.language || '') ? 'de' : 'en';
})();

const locale = () => (lang === 'de' ? 'de-DE' : 'en-GB');

// t('key', {slot: value}): the word in the chosen language, German as the fallback.
function t(key, vars) {
  const v = I18N[lang][key] ?? I18N.de[key] ?? key;
  if (typeof v === 'function') return v(vars || {});
  return vars ? v.replace(/\{(\w+)\}/g, (m, k) => (vars[k] ?? m)) : v;
}

let nf;
let dateFmt;
let dateTimeFmt;
let fullFmt;
let timeFmt;
function makeFormats() {
  const l = locale();
  nf = new Intl.NumberFormat(l);
  dateFmt = new Intl.DateTimeFormat(l, { day: '2-digit', month: '2-digit', year: 'numeric' });
  dateTimeFmt = new Intl.DateTimeFormat(l, { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
  fullFmt = new Intl.DateTimeFormat(l, { day: '2-digit', month: '2-digit', year: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit' });
  timeFmt = new Intl.DateTimeFormat(l, { hour: '2-digit', minute: '2-digit' });
}
makeFormats();

// Puts the words into the static page (data-t and friends).
function applyI18n(root = document) {
  document.documentElement.lang = lang;
  for (const node of root.querySelectorAll('[data-t]')) node.textContent = t(node.dataset.t);
  for (const [attr, prop] of [['data-t-placeholder', 'placeholder'], ['data-t-title', 'title'], ['data-t-aria-label', 'aria-label'], ['data-t-alt', 'alt']]) {
    for (const node of root.querySelectorAll(`[${attr}]`)) node.setAttribute(prop, t(node.getAttribute(attr)));
  }
  for (const b of document.querySelectorAll('.lang-switch button')) b.setAttribute('aria-pressed', String(b.dataset.lang === lang));
}

// sign-in pauses, held sign-ins from a new country, and the country database credit
Object.assign(I18N.de, {
  'chk.len': 'Mindestens 12 Zeichen',
  'chk.login': 'Enthält nicht deinen Login-Namen',
  'chk.same': 'Beide Eingaben gleich',
  'chk.ok': 'erfüllt',
  'chk.no': 'noch nicht erfüllt',
  'setup.lost': 'Verlierst du dein Handy, kann ein Owner oder Engineer 2FA für dich zurücksetzen.',
  'login.forgot': 'Passwort vergessen? Ein Owner oder Engineer kann es zurücksetzen.',
  'ind.1': 'Schritt 1 von 3 · Passwort',
  'ind.2': 'Schritt 2 von 3 · 2FA',
  'ind.3': 'Schritt 3 von 3 · Minecraft-Account',
  'pw.show': 'Passwort anzeigen',
  'pw.hide': 'Passwort verbergen',
  'by.env': 'bei der Einrichtung',
  'by.shell': 'auf dem Server',
  'lock.wait': 'Zu viele Fehlversuche. Versuche es in {time} erneut.',
  'lock.over': 'Jetzt wieder möglich.',
  'held.title': 'Anmeldung angehalten',
  'held.text': 'Anmeldung aus einem neuen Land ({country}), zu deinem Schutz angehalten. Ein Owner oder Engineer muss das im Team-Panel freigeben.',
  'held.textNoCountry': 'Anmeldung aus einem neuen Land, zu deinem Schutz angehalten. Ein Owner oder Engineer muss das im Team-Panel freigeben.',
  'held.back': 'Zurück',
  'geo.banner': (v) => (v.n === 1 ? '1 Anmeldung wartet auf Freigabe.' : `${v.f} Anmeldungen warten auf Freigabe.`),
  'geo.show': 'Ansehen',
  'geo.title': 'Anmeldungen aus neuen Ländern',
  'geo.lede': 'Passwort und 2FA-Code waren richtig, aber das Land ist neu für diesen Login. Gib nur frei, wenn du weißt, dass die Person dort ist.',
  'geo.line': 'IP {ip} · {at} · bisher: {known}',
  'geo.allow': 'Freigeben',
  'geo.refuse': 'Abweisen',
  'geo.refuseQ': 'Anmeldung von {name} abweisen?',
  'geo.refuseText': 'Abweisen sperrt den Login. Nur wenn diese Anmeldung nicht von {name} war.',
  'geo.allowed': '{country} für {name} freigegeben.',
  'geo.refused': '{name} abgewiesen und gesperrt.',
  'act.login.new-country': 'Anmeldung aus neuem Land angehalten',
  'act.geo.allow': 'Neues Land freigegeben',
  'act.geo.refuse': 'Neues Land abgewiesen (Login gesperrt)',
  credit: 'IP-Länder: DB-IP.com (CC BY 4.0)',
});
Object.assign(I18N.en, {
  'chk.len': 'At least 12 characters',
  'chk.login': 'Does not contain your login name',
  'chk.same': 'Both entries match',
  'chk.ok': 'done',
  'chk.no': 'not yet',
  'setup.lost': 'If you lose your phone, an Owner or Engineer can reset 2FA for you.',
  'login.forgot': 'Forgot your password? An Owner or Engineer can reset it.',
  'ind.1': 'Step 1 of 3 · Password',
  'ind.2': 'Step 2 of 3 · 2FA',
  'ind.3': 'Step 3 of 3 · Minecraft account',
  'pw.show': 'Show password',
  'pw.hide': 'Hide password',
  'by.env': 'at setup',
  'by.shell': 'on the server',
  'lock.wait': 'Too many wrong tries. Try again in {time}.',
  'lock.over': 'You can try again now.',
  'held.title': 'Sign-in on hold',
  'held.text': 'Sign-in from a new country ({country}), held for your protection. An Owner or Engineer has to approve it in the team panel.',
  'held.textNoCountry': 'Sign-in from a new country, held for your protection. An Owner or Engineer has to approve it in the team panel.',
  'held.back': 'Back',
  'geo.banner': (v) => (v.n === 1 ? '1 sign-in is waiting for approval.' : `${v.f} sign-ins are waiting for approval.`),
  'geo.show': 'Show',
  'geo.title': 'Sign-ins from new countries',
  'geo.lede': 'Password and 2FA code were right, but the country is new for this login. Only approve when you know the person is there.',
  'geo.line': 'IP {ip} · {at} · so far: {known}',
  'geo.allow': 'Approve',
  'geo.refuse': 'Refuse',
  'geo.refuseQ': 'Refuse the sign-in of {name}?',
  'geo.refuseText': 'Refusing locks the login. Only if this sign-in was not {name}.',
  'geo.allowed': '{country} approved for {name}.',
  'geo.refused': '{name} refused and locked.',
  'act.login.new-country': 'Sign-in from a new country held',
  'act.geo.allow': 'New country approved',
  'act.geo.refuse': 'New country refused (login locked)',
  credit: 'IP countries: DB-IP.com (CC BY 4.0)',
});

const $ = (id) => document.getElementById(id);
const loginEl = $('login');
const panel = $('panel');

let view = 'overview';
let timers = [];
let liveRows = [];
let liveSort = { key: 'since', dir: 1 };
let dirRows = [];
let installRows = [];
let me = null; // {login, role, level, account, sessions, accounts, main, needsLink} from /api/me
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

// an icon-only button with a tooltip and a name for screen readers
function iconButton(iconName, className, title, aria, onClick) {
  const b = button('', className, iconName, onClick);
  b.title = title;
  b.setAttribute('aria-label', aria || title);
  return b;
}

function say(node, message) {
  node.textContent = message || '';
}

let toastTimer;
// a "working…" toast: the returned function takes it away again (if nothing replaced it)
function working(message) {
  toast(message);
  const node = $('toast');
  return () => {
    if (node.textContent === message && !node.classList.contains('bad')) {
      clearTimeout(toastTimer);
      node.hidden = true;
    }
  };
}

function toast(message, bad) {
  const node = $('toast');
  node.textContent = message;
  node.className = 'toast' + (bad ? ' bad' : '');
  node.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { node.hidden = true; }, 3600);
}

// The server answers in short English: German words for it, and a tidier
// English sentence where the raw one reads badly.
const MESSAGES_DE = {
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
  'no Minecraft account has this name': 'Es gibt keinen Minecraft-Account mit diesem Namen.',
  'this account is linked already': 'Dieser Account ist schon verknüpft.',
  'this account is linked to another login': 'Dieser Account ist mit einem anderen Login verknüpft.',
  'this account is linked to a login already': 'Dieser Account ist schon mit einem Login verknüpft.',
  'at most 8 linked accounts': 'Höchstens 8 verknüpfte Accounts.',
  'finish or wait for the open codes first': 'Schließ erst die offenen Codes ab oder warte, bis sie ablaufen.',
  'no such linked account': 'Diesen verknüpften Account gibt es nicht.',
  'this panel login cannot link accounts': 'Dieser Login kann keine Accounts verknüpfen.',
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
  'someone else has to decide about your own sign-in': 'Über deine eigene Anmeldung muss jemand anderes entscheiden.',
  'your role may not decide about this login': 'Deine Rolle darf über diesen Login nicht entscheiden.',
  'no such hold': 'Diese Anmeldung wartet nicht mehr.',
  'could not read the holds': 'Die wartenden Anmeldungen konnten nicht gelesen werden.',
  'held: a sign-in from a new country waits for approval': 'Anmeldung aus einem neuen Land, wartet auf Freigabe.',
  'too many wrong tries, try again later': 'Zu viele Fehlversuche. Versuche es später erneut.',
};
const MESSAGES_EN = {
  'wrong code - check the time on your phone': 'Wrong code. Check the time on your phone.',
  'too many wrong tries; this login is locked for a few minutes': 'Too many wrong tries. This login is locked for a few minutes.',
  'login: 2 to 32 characters, a-z 0-9 . _ -': 'Login: 2 to 32 characters, only a–z, 0–9, dot, underscore and hyphen.',
  'change your own login under Konto': 'Change your own login under Account.',
  'colour: #rrggbb': 'Colour: a hex value like #ffad32.',
  'held: a sign-in from a new country waits for approval': 'Sign-in from a new country, waiting for approval.',
};

function serverText(message, status) {
  if (!message) return t('net.error', { status });
  if (lang === 'de') {
    if (MESSAGES_DE[message]) return MESSAGES_DE[message];
    const noAccount = /^no Minecraft account called "(.*)"$/.exec(message);
    if (noAccount) return `Es gibt keinen Minecraft-Account namens „${noAccount[1]}“.`;
    if (message.startsWith('Mojang is not answering')) return MESSAGES_DE['Mojang is not answering'];
    if (message.startsWith('Mojang')) return 'Mojang hat nicht sauber geantwortet. Versuch es gleich noch einmal.';
    return message;
  }
  if (MESSAGES_EN[message]) return MESSAGES_EN[message];
  const s = message.charAt(0).toUpperCase() + message.slice(1);
  return /[.!?]$/.test(s) ? s : s + '.';
}

class ApiError extends Error {
  constructor(message, status, raw, data) {
    super(message);
    this.status = status;
    this.raw = raw || '';
    this.data = data || {};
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
    throw new ApiError(t('net.down'), 0);
  }
  const data = await response.json().catch(() => ({}));
  if (response.status === 401 && !login) {
    signedOut();
    throw new ApiError(t('signed.out'), 401, data.error);
  }
  if (!response.ok) throw new ApiError(serverText(data.error, response.status), response.status, data.error, data);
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
  if (s < 45) return t('ago.now');
  if (s < 3600) return t('ago.min', { n: Math.round(s / 60) });
  if (s < 86400) return t('ago.h', { n: Math.round(s / 3600) });
  if (s < 86400 * 30) return t('ago.d', { n: Math.round(s / 86400) });
  return dateFmt.format(d);
}

function duration(seconds) {
  seconds = Math.max(0, Math.round(seconds));
  const d = Math.floor(seconds / 86400);
  const h = Math.floor((seconds % 86400) / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  if (d > 0) return t('dur.d', { d, h });
  if (h > 0) return t('dur.h', { h, m });
  return t('dur.m', { m });
}

function since(iso) {
  return duration((Date.now() - new Date(iso).getTime()) / 1000);
}

// 4:59 style (1:04:59 past an hour)
function clock(ms) {
  const s = Math.max(0, Math.ceil(ms / 1000));
  const pad = (n) => String(n).padStart(2, '0');
  if (s >= 3600) return `${Math.floor(s / 3600)}:${pad(Math.floor((s % 3600) / 60))}:${pad(s % 60)}`;
  return `${Math.floor(s / 60)}:${pad(s % 60)}`;
}

function dashed(uuid) {
  return uuid && uuid.length === 32
    ? `${uuid.slice(0, 8)}-${uuid.slice(8, 12)}-${uuid.slice(12, 16)}-${uuid.slice(16, 20)}-${uuid.slice(20)}`
    : (uuid || '');
}

function shortId(uuid) {
  return uuid ? uuid.slice(0, 8) + '…' : '–';
}

const shortDay = (iso) => new Date(iso + 'T12:00:00Z').toLocaleDateString(locale(), { weekday: 'short', day: '2-digit', month: '2-digit' });
const dayMonth = (iso) => new Date(iso + 'T12:00:00Z').toLocaleDateString(locale(), { day: '2-digit', month: '2-digit' });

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

// A Minecraft head from the server (cut from the skin and cached there); a
// coloured initial when Mojang has none.
const noHead = new Set();
function head(uuid, name, size) {
  if (!uuid || noHead.has(uuid)) return initial(name, uuid, size === 'sm');
  const img = el('img', 'head' + (size ? ' ' + size : ''));
  img.alt = '';
  img.width = 64;
  img.height = 64;
  img.decoding = 'async';
  img.addEventListener('error', () => {
    noHead.add(uuid);
    img.replaceWith(initial(name, uuid, size === 'sm'));
  }, { once: true });
  img.src = `/api/head/${uuid}.png`;
  return img;
}

function whoCell(player) {
  const box = el('div', 'who');
  box.appendChild(initial(player.name, player.uuid));
  const text = el('div');
  const line = el('div', 'line');
  line.appendChild(el('span', 'n', player.name || t('unknown')));
  if (player.rank) line.appendChild(rankTag(player.rank));
  text.appendChild(line);
  const u = el('button', 'uuid', dashed(player.uuid));
  u.type = 'button';
  u.title = t('uuid.copy');
  u.addEventListener('click', () => copy(dashed(player.uuid)));
  text.appendChild(u);
  box.appendChild(text);
  return box;
}

function versionTag(value) {
  return value ? el('span', 'tag', value) : el('span', 'tag old', t('old'));
}

function serverCell(server, legacy) {
  if (server === 'singleplayer') return el('span', 'tag sp', t('singleplayer'));
  if (!server) return el('span', 'srv none', legacy ? t('srv.unknown') : t('srv.menu'));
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
    toast(t('copied', { text }));
  } catch {
    toast(t('copy.failed'), true);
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
  let timer;
  return (...args) => { clearTimeout(timer); timer = setTimeout(() => fn(...args), ms); };
}

// A confirm dialog in the site's style. Resolves true on OK.
function ask({ title, text, ok, danger = false }) {
  const dlg = $('confirm');
  if (typeof dlg.showModal !== 'function') return Promise.resolve(window.confirm(`${title}\n\n${text}`));
  $('confirm-title').textContent = title;
  $('confirm-text').textContent = text;
  $('confirm-ok').textContent = ok || t('ok');
  dlg.classList.toggle('danger', danger);
  dlg.returnValue = '';
  dlg.showModal();
  $('confirm-ok').focus();
  return new Promise((resolve) => {
    dlg.addEventListener('close', () => resolve(dlg.returnValue === 'ok'), { once: true });
  });
}

// Countdowns: every element with data-expires shows the time left and calls its
// onExpire once. One ticker for the whole page.
const countdowns = new Set();
function countdown(node, expires, onExpire) {
  node.dataset.expires = String(new Date(expires).getTime() || Date.now());
  node._onExpire = onExpire;
  countdowns.add(node);
  tickCountdowns();
  return node;
}
function tickCountdowns() {
  for (const node of countdowns) {
    // not on the page yet: wait for it; taken off the page again: forget it
    if (!node.isConnected) { if (node._shown) countdowns.delete(node); continue; }
    node._shown = true;
    const left = Number(node.dataset.expires) - Date.now();
    node.textContent = t('link.left', { time: clock(left) });
    if (left <= 0) {
      countdowns.delete(node);
      if (node._onExpire) node._onExpire();
    }
  }
}
setInterval(tickCountdowns, 1000);

// --- sign-in ---------------------------------------------------------------------------
//
// Login + password, then (first time) an own password and the authenticator
// setup, else the 6-digit code. Every answer names the next step in `state`.
// After that, a login without a Minecraft account is asked to link one.

const STEPS = ['form', 'password', 'setup', 'code', 'link', 'held'];
let currentStep = 'form';

function loginError(message) {
  say($('login-err'), message);
}

function showStep(name, data) {
  currentStep = name;
  for (const s of STEPS) $('step-' + s).hidden = s !== name;
  $('login-cancel').hidden = !['password', 'setup', 'code'].includes(name);
  if (name !== 'link') stopLinkPoll();
  for (const n of document.querySelectorAll('.login-name')) n.textContent = (data && data.login) || '';
  const form = $('step-' + name);
  for (const input of form.querySelectorAll('input:not(.sr-only)')) if (name !== 'form') input.value = '';
  if (name === 'password') {
    $('p-user').value = (data && data.login) || '';
    setFirstLogin(true);
    checkNewPassword();
  }
  $('ind-setup').hidden = !firstLogin();
  resetEyes(form);
  if (name === 'setup') {
    $('s-qr').src = data.qr || '';
    $('s-secret').textContent = (data.secret || '').replace(/\s+/g, '').replace(/(.{4})/g, '$1 ').trim();
  }
  if (name === 'form') $('f-password').value = '';
  const first = form.querySelector('input:not(.sr-only)');
  if (first) setTimeout(() => (name === 'form' && $('f-login').value ? $('f-password') : first).focus(), 0);
}

// First sign-in (own password, 2FA, Minecraft account) shows "Schritt x von 3".
function firstLogin() {
  try { return sessionStorage.getItem('mango-first-login') === '1'; } catch { return false; }
}
function setFirstLogin(on) {
  try {
    if (on) sessionStorage.setItem('mango-first-login', '1');
    else sessionStorage.removeItem('mango-first-login');
  } catch { /* private mode */ }
}

// A live checklist under new-password fields: each rule turns green as it is
// met, and the button waits until all are.
function pwChecklist(host, field, confirm, loginOf, submit) {
  const rules = [
    ['chk.len', () => field.value.length >= 12],
    ['chk.login', () => {
      const login = (loginOf() || '').trim().toLowerCase();
      return field.value.length > 0 && (!login || !field.value.toLowerCase().includes(login));
    }],
    ['chk.same', () => field.value.length > 0 && field.value === confirm.value],
  ];
  const items = rules.map(([key]) => {
    const li = el('li');
    const mark = el('span', 'chk-mark');
    mark.appendChild(icon('check'));
    const state = el('span', 'sr-only');
    li.append(mark, el('span', null, t(key)), state);
    li.lastChild.previousSibling.dataset.t = key;
    return li;
  });
  host.replaceChildren(...items);
  const update = () => {
    let all = true;
    rules.forEach(([, test], i) => {
      const ok = test();
      all = all && ok;
      items[i].classList.toggle('ok', ok);
      items[i].lastChild.textContent = ', ' + t(ok ? 'chk.ok' : 'chk.no');
    });
    submit.disabled = !all;
    return all;
  };
  field.addEventListener('input', update);
  confirm.addEventListener('input', update);
  update();
  return update;
}

// Show / hide for every password field.
function addEyes(root) {
  for (const input of root.querySelectorAll('input[type="password"]:not(.sr-only)')) {
    if (input.parentElement.classList.contains('pw-wrap')) continue;
    const wrap = el('span', 'pw-wrap');
    input.replaceWith(wrap);
    const eye = el('button', 'eye');
    eye.type = 'button';
    wrap.append(input, eye);
    const set = (shown) => {
      input.type = shown ? 'text' : 'password';
      eye.setAttribute('aria-pressed', String(shown));
      eye.dataset.tAriaLabel = shown ? 'pw.hide' : 'pw.show';
      eye.setAttribute('aria-label', t(eye.dataset.tAriaLabel));
      eye.replaceChildren(icon(shown ? 'eye-slash' : 'eye'));
    };
    eye._set = set;
    eye.addEventListener('click', () => set(input.type === 'password'));
    set(false);
  }
}
function resetEyes(root) {
  for (const eye of root.querySelectorAll('.pw-wrap .eye')) eye._set(false);
}

function showLogin() {
  stopTimers();
  stopGeo();
  closeMenu();
  panel.hidden = true;
  loginEl.hidden = false;
  document.title = t('page.signin');
}

let signingOut = false;
function signedOut() {
  if (signingOut || (!loginEl.hidden && currentStep !== 'link')) return;
  signingOut = true;
  me = null;
  showLogin();
  showStep('form');
  loginError(t('signed.out'));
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
    const next = await api(path, body, { login: true });
    // a fresh sign-in asks for the Minecraft account again, even after an earlier "Später"
    if (next.ok || next.state === 'signedin') clearLater();
    step(next);
  } catch (error) {
    const data = error.data || {};
    if (error.status === 429 && data.retryAfter) {
      if (path !== '/api/login') showStep('form');
      startLock(data.retryAfter);
      return;
    }
    if (error.status === 403 && (error.raw || '').startsWith('held:')) {
      showHeld(data.country || '');
      return;
    }
    loginError(error.message);
    if (error.status === 429 && path !== '/api/login') showStep('form');
    else if (error.status === 401 && ['start again', 'sign in first'].includes(error.raw)) showStep('form');
    const otp = form.querySelector('.otp');
    if (otp) { otp.value = ''; otp.focus(); }
  } finally {
    b.disabled = false;
    if (form.id === 'step-password') checkNewPassword();
    applyLock();
  }
}

// After too many wrong tries the server pauses the login (20 min, then longer):
// a live countdown, and the sign-in button waits with it.
let lockUntil = 0;
let lockTimer = 0;
function startLock(seconds) {
  lockUntil = Date.now() + seconds * 1000;
  clearInterval(lockTimer);
  lockTimer = setInterval(tickLock, 1000);
  tickLock();
}
function tickLock() {
  const left = lockUntil - Date.now();
  if (left <= 0) {
    clearInterval(lockTimer);
    lockUntil = 0;
    loginError(t('lock.over'));
  } else {
    loginError(t('lock.wait', { time: clock(left) }));
  }
  applyLock();
}
function applyLock() {
  $('f-go').disabled = lockUntil > Date.now();
}

// A right password and code from a country this login never used: held until
// an Owner or Engineer approves it.
let heldCountry = '';
function showHeld(country) {
  heldCountry = country;
  showLogin();
  showStep('held');
  loginError('');
  $('held-text').textContent = country ? t('held.text', { country: countryName(country) }) : t('held.textNoCountry');
}

$('held-back').addEventListener('click', async () => {
  try { await api('/api/login/cancel', {}, { login: true }); } catch { /* back to the start either way */ }
  showStep('form');
});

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

const checkNewPassword = pwChecklist($('p-check'), $('p-new'), $('p-confirm'), () => $('p-user').value, $('step-password').querySelector('button[type="submit"]'));

$('step-password').addEventListener('submit', (event) => {
  event.preventDefault();
  const pw = $('p-new').value;
  if (!checkNewPassword()) return;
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

// --- Minecraft account link ---------------------------------------------------------------
//
// A name gives a code (XXXX-XXXX) bound to that account; typed into the
// launcher signed in as that account, it links the account to this login.

// the name field: Minecraft name -> code
function linkForm(onStart, onError) {
  const form = el('form', 'link-form');
  const label = el('label', 'lbl');
  const input = el('input');
  input.type = 'text';
  input.maxLength = 16;
  input.required = true;
  input.autocomplete = 'off';
  input.spellcheck = false;
  input.autocapitalize = 'none';
  label.append(el('span', null, t('link.name')), input);
  const go = button(t('link.start'), 'accent', 'link');
  go.type = 'submit';
  form.append(label, go);
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const name = input.value.trim();
    if (!name) return;
    go.disabled = true;
    try {
      await onStart(name);
    } catch (error) {
      onError(error.message);
      input.focus();
    } finally {
      go.disabled = false;
    }
  });
  setTimeout(() => input.focus(), 0);
  return form;
}

// one open code: the account's head and name, the code big, the time left
function codeCard(p, { onCancel, onRenew }) {
  const card = el('div', 'link-card');
  const who = el('div', 'link-who');
  const name = el('div');
  name.append(el('b', null, p.name), el('span', null, t('link.for', { name: p.name })));
  who.append(head(p.uuid, p.name, 'md'), name);

  const box = el('div', 'code-box');
  box.append(el('output', 'code-big', p.code), iconButton('copy', 'ghost small', t('copy'), null, () => copy(p.code)));

  const how = el('p', 'link-how', t('link.how'));
  const foot = el('div', 'link-foot');
  const wait = el('span', 'waiting');
  wait.append(el('i'), document.createTextNode(t('link.wait')));
  const left = el('span', 'code-left');
  foot.append(wait, left);

  const expired = el('div', 'expired');
  expired.hidden = true;
  expired.append(el('p', null, t('link.expired')), button(t('link.new'), 'accent small', 'arrow-clockwise', () => onRenew(p.name)));

  const acts = el('div', 'link-acts');
  acts.appendChild(button(onCancel.label || t('cancel'), 'ghost small', null, () => onCancel(p)));

  countdown(left, p.expires, () => {
    box.hidden = true;
    how.hidden = true;
    foot.hidden = true;
    expired.hidden = false;
  });
  card.append(who, box, how, foot, expired, acts);
  return card;
}

let linkPoll = 0;
function stopLinkPoll() {
  clearInterval(linkPoll);
  linkPoll = 0;
}

// the full step right after sign-in
async function showLinkStep() {
  showLogin();
  showStep('link');
  $('ind-link').hidden = !firstLogin();
  loginError('');
  say($('link-done'), '');
  let data = { accounts: [], pending: [] };
  try { data = await api('/api/me/links'); } catch (error) { loginError(error.message); }
  if ((data.accounts || []).length) { enterPanel(); return; }
  renderLinkStep(data.pending || []);
  stopLinkPoll();
  linkPoll = setInterval(pollLinkStep, 3000);
}

let linkPending = [];
function renderLinkStep(pending) {
  linkPending = pending;
  const host = $('link-host');
  $('link-lede').hidden = pending.length > 0;
  const start = async (name) => {
    const done = working(t('link.asking', { name }));
    try {
      const p = await api('/api/me/links', { action: 'start', name });
      loginError('');
      renderLinkStep([p]);
    } finally {
      done();
    }
  };
  if (pending.length) {
    const cancel = async (p) => {
      try { await api('/api/me/links', { action: 'cancel', uuid: p.uuid }); } catch { /* gone either way */ }
      renderLinkStep([]);
    };
    cancel.label = t('link.other');
    host.replaceChildren(codeCard(pending[0], {
      onCancel: cancel,
      onRenew: (name) => start(name).catch((error) => loginError(error.message)),
    }));
  } else {
    host.replaceChildren(linkForm(start, loginError));
  }
}

async function pollLinkStep() {
  if (document.hidden || currentStep !== 'link') return;
  try {
    const data = await api('/api/me/links');
    const linked = (data.accounts || [])[0];
    if (linked) {
      stopLinkPoll();
      $('link-host').replaceChildren();
      say($('link-done'), t('link.done', { name: linked.name }));
      setTimeout(() => openPanel(), 1200);
    }
  } catch {
    // the next poll tries again
  }
}

$('link-later').addEventListener('click', () => {
  try { sessionStorage.setItem('mango-link-later', '1'); } catch { /* private mode */ }
  stopLinkPoll();
  enterPanel();
});

$('link-remind-go').addEventListener('click', () => {
  try { sessionStorage.removeItem('mango-link-later'); } catch { /* private mode */ }
  showLinkStep();
});

document.addEventListener('visibilitychange', () => {
  if (!document.hidden && linkPoll) pollLinkStep();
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
  let later = false;
  try { later = sessionStorage.getItem('mango-link-later') === '1'; } catch { /* private mode */ }
  if (me.needsLink && !later) showLinkStep();
  else enterPanel();
}

function enterPanel() {
  stopLinkPoll();
  setFirstLogin(false);
  loginEl.hidden = true;
  panel.hidden = false;
  document.title = t('page.title');
  renderMe();
  for (const b of document.querySelectorAll('#nav [data-owner]')) b.hidden = !isAdmin();
  startGeo();
  go(location.hash.slice(1) || 'overview');
}

function mainAccount() {
  if (!me || !me.main) return null;
  return (me.accounts || []).find((a) => a.uuid === me.main) || { uuid: me.main, name: '' };
}

function renderMe() {
  if (!me) return;
  const chip = $('me-chip');
  const main = mainAccount();
  const pic = main ? head(main.uuid, main.name || me.login, 'sm') : mango(me.role, 'md');
  chip.replaceChildren(pic, el('b', null, me.login));
  if (main) chip.appendChild(mango(me.role));
  chip.appendChild(el('span', 'me-role', roleLabel(me.role)));
  chip.title = `${me.login} (${roleLabel(me.role)})` + (main && main.name ? ` · ${main.name}` : '');
  $('link-remind').hidden = !me.needsLink;
}

function clearLater() {
  try { sessionStorage.removeItem('mango-link-later'); } catch { /* private mode */ }
}

$('logout').addEventListener('click', async () => {
  clearLater();
  try {
    await api('/api/logout', {});
  } catch {
    // signed out either way
  }
  me = null;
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
  ['inGame', 'tile.inGame', 'live', 'tile.inGame.foot'],
  ['launchersOpen', 'tile.launchersOpen', 'live', 'tile.launchersOpen.foot'],
  ['installs', 'tile.installs', 'hot', 'tile.total'],
  ['activeMonth', 'tile.activeMonth', '', 'tile.activeMonth.foot'],
  ['playersEver', 'tile.playersEver', '', 'tile.playersEver.foot'],
  ['newPlayersWeek', 'tile.newPlayersWeek', '', 'tile.newPlayersWeek.foot'],
  ['sessions', 'tile.sessions', '', 'tile.total'],
  ['playtime', 'tile.playtime', '', 'tile.playtime.foot'],
];

// Tiles are built once (with skeleton values) and then only their numbers change.
function tileGrid(host, specs) {
  if (host.childElementCount === specs.length) return;
  host.replaceChildren(...specs.map(([key, label, kind, foot]) => {
    const tile = el('div', 'tile' + (kind ? ' ' + kind : ''));
    tile.dataset.key = key;
    const value = el('span', 'value');
    value.appendChild(el('span', 'sk'));
    const l = el('span', 'label', t(label));
    l.dataset.t = label;
    const f = el('span', 'foot', foot ? t(foot) : ' ');
    if (foot) f.dataset.t = foot;
    tile.append(l, value, f);
    return tile;
  }));
}

function setTile(host, key, value, foot) {
  const tile = host.querySelector(`[data-key="${key}"]`);
  if (!tile) return;
  tile.querySelector('.value').textContent = value;
  if (foot !== undefined) {
    const f = tile.querySelector('.foot');
    delete f.dataset.t;
    f.textContent = foot;
  }
}

tileGrid($('tiles'), TILES);

async function loadOverview() {
  const ov = await api('/api/overview');
  const host = $('tiles');
  for (const [key] of TILES) {
    setTile(host, key, key === 'playtime' ? duration(ov.playtime || 0) : nf.format(ov[key] || 0));
  }
  $('ov-updated').textContent = t('ov.updated', { time: timeFmt.format(new Date()) });
  lineChart($('chart-history'), ov.history || []);
  dayChart($('chart-days'), ov.days || []);
  api('/api/activity').then((a) => {
    activityChart($('chart-activity'), a.days || []);
    cohortTable($('cohorts'), a.cohorts || []);
  }).catch(() => {});
  breakdown($('bd-mc'), ov.byMC, (k) => (k === 'unknown' ? t('bd.oldMod') : k));
  breakdown($('bd-mod'), ov.byMod, (k) => (k === 'unknown' ? t('bd.olderMod') : k));
  breakdown($('bd-server'), ov.byServer, (k) => (k === 'unknown' ? t('bd.unknownMenu') : k === 'singleplayer' ? t('singleplayer') : k));
  breakdown($('bd-launcher'), ov.byVersion);
  breakdown($('bd-os'), ov.byOS, (k) => OS_LABELS[k] || k);
}

function breakdown(host, counts, label = (k) => k) {
  const entries = Object.entries(counts || {}).sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]));
  if (entries.length === 0) {
    host.replaceChildren(el('p', 'none', t('bd.none')));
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
  const node = svgEl('text', { x: f.w / 2, y: f.h / 2, 'text-anchor': 'middle', class: 'nodata' });
  node.textContent = text;
  f.svg.appendChild(node);
}

function lineChart(host, samples) {
  const f = frame(host);
  f.svg.setAttribute('aria-label', t('chart.history'));
  if (samples.length < 2) {
    yAxis(f, 4);
    noData(f, t('chart.historyEmpty'));
    return;
  }
  const t0 = new Date(samples[0].t).getTime();
  const t1 = new Date(samples[samples.length - 1].t).getTime();
  const max = niceMax(Math.max(...samples.map((s) => Math.max(s.inGame, s.launchers))));
  const x = (v) => f.pad.l + ((v - t0) / Math.max(1, t1 - t0)) * f.iw;
  const y = (v) => f.pad.t + f.ih - (v / max) * f.ih;
  const axis = yAxis(f, max);

  const day = new Date(t0);
  day.setHours(24, 0, 0, 0);
  for (; day.getTime() <= t1; day.setDate(day.getDate() + 1)) {
    const label = svgEl('text', { x: x(day.getTime()), y: f.h - 6, 'text-anchor': 'middle' });
    label.textContent = day.toLocaleDateString(locale(), { weekday: 'short', day: '2-digit' });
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
      el('b', null, t('tip.inGame', { n: nf.format(best[1].inGame) })),
      document.createTextNode(' · ' + t('tip.launchers', { n: nf.format(best[1].launchers) })),
    );
    tip.style.left = `${(best[0] / f.w) * rect.width}px`;
    tip.style.top = `${(y(best[1].inGame) / f.h) * rect.height}px`;
    tip.hidden = false;
  };
  host.onmouseleave = () => { tip.hidden = true; hover.setAttribute('visibility', 'hidden'); };
}

function dayChart(host, days) {
  const f = frame(host);
  f.svg.setAttribute('aria-label', t('chart.days'));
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
      tip.replaceChildren(
        document.createTextNode(shortDay(d.day) + ' · '),
        el('b', null, t('tip.players', { n: nf.format(d.players) })),
        document.createTextNode(' · ' + t('tip.dayRest', { launchers: nf.format(d.launchers), new: nf.format(d.new), peak: nf.format(d.peak) })),
      );
      tip.style.left = `${((f.pad.l + i * slot + slot / 2) / f.w) * rect.width}px`;
      tip.style.top = `${(y(Math.max(d.players, d.launchers)) / f.h) * rect.height}px`;
      tip.hidden = false;
    });
    g.appendChild(hit);
    f.svg.appendChild(g);
    if (i % 5 === 4 || i === days.length - 1) {
      const label = svgEl('text', { x: f.pad.l + i * slot + slot / 2, y: f.h - 6, 'text-anchor': 'middle' });
      label.textContent = dayMonth(d.day);
      axis.appendChild(label);
    }
  });
  host.onmouseleave = () => { tip.hidden = true; };
}

// active installs: the 30-day, 7-day and daily counts as three lines
function activityChart(host, days) {
  const f = frame(host);
  f.svg.setAttribute('aria-label', t('chart.activity'));
  if (days.length < 2) { yAxis(f, 4); noData(f, t('chart.activityEmpty')); return; }
  const max = niceMax(Math.max(1, ...days.map((d) => d.month)));
  const axis = yAxis(f, max);
  const x = (i) => f.pad.l + (i / (days.length - 1)) * f.iw;
  const y = (v) => f.pad.t + f.ih - (v / max) * f.ih;
  const line = (key) => days.map((d, i) => `${i ? 'L' : 'M'}${x(i).toFixed(1)},${y(d[key]).toFixed(1)}`).join('');
  f.svg.append(svgEl('path', { d: line('daily'), class: 'l3' }), svgEl('path', { d: line('weekly'), class: 'l2' }), svgEl('path', { d: line('month'), class: 'l1' }));
  days.forEach((d, i) => {
    if (i % 15 === 0 || i === days.length - 1) {
      const label = svgEl('text', { x: x(i), y: f.h - 6, 'text-anchor': 'middle' });
      label.textContent = dayMonth(d.day);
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
    tip.replaceChildren(
      document.createTextNode(shortDay(d.day) + ' · '),
      el('b', null, t('tip.month', { n: nf.format(d.month) })),
      document.createTextNode(' · ' + t('tip.activityRest', { week: nf.format(d.weekly), day: nf.format(d.daily), new: nf.format(d.new) })),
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
    tr.append(
      el('td', null, dateFmt.format(new Date(c.week + 'T12:00:00Z'))),
      el('td', 'num', nf.format(c.size)),
      el('td', 'num', pct(c.kept, c.size)),
      el('td', 'num', pct(c.week1, c.size)),
      el('td', 'num' + (c.pending ? ' muted' : ''), c.pending ? t('ov.pending') : pct(c.week4, c.size)),
    );
    return tr;
  });
  table.tBodies[0].replaceChildren(...rows);
}

window.addEventListener('resize', debounce(() => { if (view === 'overview' && !panel.hidden) run(loadOverview); }, 250));

// --- live --------------------------------------------------------------------------------

const serverLabel = (s) => (s === '' ? t('bd.unknownMenu') : s === 'singleplayer' ? t('singleplayer') : s);

async function loadLive() {
  const data = await api('/api/live');
  liveRows = data.players || [];
  $('nav-live').textContent = nf.format(liveRows.length);
  fillSelect($('live-server'), liveRows.map((p) => p.server || ''), t('live.allServers'), serverLabel);
  fillSelect($('live-mc'), liveRows.map((p) => p.mc || ''), t('live.allVersions'), (s) => (s === '' ? t('srv.unknown') : s));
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
    return String(av).localeCompare(String(bv), lang, { numeric: true }) * dir;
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
    ? t('live.count', { n: nf.format(liveRows.length) })
    : t('live.countOf', { n: nf.format(rows.length), total: nf.format(liveRows.length) });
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
  csv(`${t('csv.file.online')}-${today()}.csv`,
    [t('csv.name'), 'UUID', t('col.rank'), 'Minecraft', 'MangoConfig', t('col.server'), t('col.onlineSince'), t('col.lastSignal')],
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
    grid.replaceChildren(el('p', 'none', t('srv.nobody')));
  } else {
    grid.replaceChildren(...sorted.map(([server, players]) => {
      const card = el('article', 'server-card nb');
      const header = el('header');
      const title = el('h3', null, server === '' ? t('srv.unknownMenu') : server === 'singleplayer' ? t('singleplayer') : server);
      title.title = title.textContent;
      header.append(title, el('span', 'tag on', t('live.count', { n: nf.format(players.length) })));
      if (server && server !== 'singleplayer') header.appendChild(iconButton('copy', 'ghost small', t('srv.copyIp'), t('srv.copyIpOf', { server }), () => copy(server)));
      const ul = el('ul');
      for (const p of players.sort((a, b) => (a.name || '').localeCompare(b.name || ''))) {
        const li = el('li');
        const who = el('div', 'who');
        who.append(initial(p.name, p.uuid, true), el('span', 'n', p.name || t('unknown')));
        li.append(who, el('span', 'tag', p.mc || t('old')));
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
  }) : [emptyRow(3, t('srv.noData'))]));
}

// --- all players ----------------------------------------------------------------------------

async function loadDirectory() {
  const q = $('dir-q').value.trim();
  const data = await api('/api/players?limit=1000&q=' + encodeURIComponent(q));
  dirRows = data.players || [];
  $('dir-count').textContent = data.total > dirRows.length
    ? t('dir.shown', { n: nf.format(dirRows.length), total: nf.format(data.total) })
    : t('dir.count', { n: nf.format(data.total || 0), raw: data.total || 0 });
  const tbody = $('dir-table').querySelector('tbody');
  if (dirRows.length === 0) {
    tbody.replaceChildren(emptyRow(10, q ? t('dir.none') : t('dir.empty')));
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
  select.setAttribute('aria-label', t('rank.of', { name: player.name || t('unknown') }));
  const current = player.rank || '';
  const locked = current && !mayGive(current);
  select.appendChild(new Option(t('rank.none'), ''));
  for (const r of [...roleMeta.roles].sort((a, b) => b.level - a.level)) {
    if (mayGive(r.id) || r.id === current) select.appendChild(new Option(r.label, r.id));
  }
  select.value = current;
  if (!player.name) {
    select.disabled = true;
    select.title = t('rank.nameUnknown');
  } else if (locked) {
    select.disabled = true;
    select.title = t('rank.locked');
  }
  select.addEventListener('change', async () => {
    const next = select.value;
    const before = player.rank || '';
    select.disabled = true;
    try {
      if (next) {
        await api('/api/ranks', { action: 'add', rank: next, name: player.name });
        toast(t('rank.now', { name: player.name, rank: roleLabel(next) }));
      } else if (before) {
        await api('/api/ranks', { action: 'remove', rank: before, uuid: player.uuid });
        toast(t('rank.gone', { name: player.name }));
      }
      player.rank = next;
      select.closest('tr').firstElementChild.replaceChildren(whoCell(player));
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
  csv(`${t('csv.file.players')}-${today()}.csv`,
    [t('csv.name'), 'UUID', t('col.rank'), t('csv.online'), t('col.lastServer'), 'Minecraft', 'MangoConfig', t('col.firstSeen'), t('col.lastSeen'), t('col.sessions'), t('csv.playtimeMin')],
    dirRows.map((p) => [p.name, dashed(p.uuid), p.rank ? roleLabel(p.rank) : '', p.online ? t('yes') : t('no'), p.server, p.mc, p.mod, p.first, p.last, p.sessions || 0, Math.round((p.playtime || 0) / 60)]));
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
  $('inst-count').textContent = t('inst.count', { n: nf.format(rows.length), total: nf.format(installRows.length) });
  const tbody = $('inst-table').querySelector('tbody');
  if (rows.length === 0) {
    tbody.replaceChildren(emptyRow(7, t('inst.none')));
    return;
  }
  tbody.replaceChildren(...rows.slice(0, 2000).map((i) => {
    const tr = el('tr');
    const id = el('code', null, i.id.slice(0, 8) + '…');
    id.title = i.id;
    tr.append(
      td(id),
      td(i.online ? el('span', 'tag on', t('inst.open')) : el('span', 'tag off', t('inst.closed'))),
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
    [t('col.installId'), t('csv.open'), t('col.version'), 'OS', t('col.firstOpen'), t('col.lastOpen'), t('col.sessions')],
    filteredInstalls().map((i) => [i.id, i.online ? t('yes') : t('no'), i.version, i.os, i.first, i.last, i.sessions || 0]));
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
    h.append(mango(id, 'lg'), document.createTextNode(r.label), el('span', null, nf.format(list.length)));
    section.appendChild(h);
    section.appendChild(el('p', null, editable ? t('ranks.badge') : t('ranks.readonly')));

    if (editable) {
      const form = el('form', 'adder');
      const input = el('input');
      input.type = 'text';
      input.placeholder = t('ranks.mcName');
      input.maxLength = 16;
      input.autocomplete = 'off';
      input.spellcheck = false;
      input.setAttribute('aria-label', t('ranks.mcNameFor', { rank: r.label }));
      const add = button(t('ranks.add'), 'small', 'plus');
      add.type = 'submit';
      form.append(input, add);
      form.addEventListener('submit', (event) => {
        event.preventDefault();
        addRank(id, input, add);
      });
      section.appendChild(form);
    }

    if (list.length === 0) {
      section.appendChild(el('p', 'none', t('ranks.nobody')));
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
  text.append(el('span', 'n', member.name), el('span', 'since', t('ranks.since', { date: validDate(member.added) ? dateFmt.format(new Date(member.added)) : '–' })));
  who.append(head(member.uuid, member.name), text);
  li.appendChild(who);

  const acts = el('div', 'acts');
  if (editable) {
    acts.appendChild(iconButton('x', 'ghost small danger', t('ranks.remove'), t('ranks.removeOf', { name: member.name, rank: roleLabel(id) }), () => removeRank(id, member)));
  }
  li.appendChild(acts);
  return li;
}

async function addRank(id, input, add) {
  const name = input.value.trim();
  if (!name) return;
  add.disabled = true;
  const done = working(t('link.asking', { name }));
  try {
    const data = await api('/api/ranks', { action: 'add', rank: id, name });
    input.value = '';
    done();
    toast(t('rank.now', { name: (data.member && data.member.name) || name, rank: roleLabel(id) }));
    await loadRanks();
  } catch (error) {
    toast(error.message, true);
  } finally {
    done();
    add.disabled = false;
  }
}

async function removeRank(id, member) {
  const ok = await ask({
    title: t('ranks.removeQ', { name: member.name }),
    text: t('ranks.removeText', { name: member.name, rank: roleLabel(id) }),
    ok: t('remove'),
    danger: true,
  });
  if (!ok) return;
  try {
    await api('/api/ranks', { action: 'remove', rank: id, uuid: member.uuid });
    toast(t('ranks.removed', { name: member.name }));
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
  if (r.builtin) title.appendChild(el('span', 'tag off', t('roles.fixed')));
  const n = r.members || 0;
  what.append(title, el('span', null, `${r.color} · ${t('roles.members', { n, f: nf.format(n) })}`));
  li.append(sw, what);
  if (!r.builtin) {
    const acts = el('div', 'acts');
    acts.append(
      iconButton('pencil-simple', 'ghost small', t('edit'), t('roles.editOf', { name: r.label }), () => renderRoles(r.id)),
      iconButton('trash', 'ghost small danger', t('delete'), t('roles.deleteOf', { name: r.label }), () => deleteRole(r)),
    );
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
  name.placeholder = t('roles.namePh');
  name.value = r ? r.label : '';
  name.setAttribute('aria-label', t('roles.namePh'));
  const start = (r && r.color) || '#ffad32';
  const picker = el('input');
  picker.type = 'color';
  picker.value = /^#[0-9a-f]{6}$/i.test(start) ? start.toLowerCase() : '#ffad32';
  picker.setAttribute('aria-label', t('roles.pick'));
  const hex = el('input', 'hex');
  hex.type = 'text';
  hex.maxLength = 7;
  hex.value = picker.value;
  hex.spellcheck = false;
  hex.setAttribute('aria-label', t('roles.hex'));
  const preview = mango('', 'lg');
  const paint = (c) => preview.style.setProperty('--rank', c);
  paint(picker.value);
  picker.addEventListener('input', () => { hex.value = picker.value; paint(picker.value); });
  hex.addEventListener('input', () => {
    let v = hex.value.trim();
    if (!v.startsWith('#')) v = '#' + v;
    if (/^#[0-9a-f]{6}$/i.test(v)) { picker.value = v.toLowerCase(); paint(v); }
  });
  const save = button(r ? t('save') : t('create'), 'accent small', 'check');
  save.type = 'submit';
  const cancel = button(t('cancel'), 'ghost small', null, () => renderRoles());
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
    if (!/^#[0-9a-f]{6}$/i.test(color)) { toast(t('roles.badHex'), true); hex.focus(); return; }
    save.disabled = true;
    try {
      if (r) await api('/api/roles', { action: 'update', id: r.id, label, color: color.toLowerCase() });
      else await api('/api/roles', { action: 'create', label, color: color.toLowerCase() });
      toast(r ? t('roles.saved', { name: label }) : t('roles.created', { name: label }));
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
    title: t('roles.deleteQ', { name: r.label }),
    text: n ? t('roles.deleteSome', { n, f: nf.format(n) }) : t('roles.deleteNone'),
    ok: t('delete'),
    danger: true,
  });
  if (!ok) return;
  try {
    await api('/api/roles', { action: 'delete', id: r.id });
    toast(t('roles.deleted', { name: r.label }));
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
  return { text: os ? t('dev.on', { browser, os }) : browser, mobile: /Android|iPhone|iPad|Mobile/.test(ua) };
}

// "env" and "shell" are the server itself, not a person
const SYSTEM_CREATORS = ['env', 'shell'];
const createdBy = (who) => (SYSTEM_CREATORS.includes(who) ? t('by.' + who) : who);

async function loadAccount() {
  const data = await api('/api/me');
  me = Object.assign({}, me, data);
  renderMe();
  const acc = data.account || {};
  $('acc-sub').textContent = `${data.login} · ${roleLabel(data.role)}`;
  $('pw-user').value = data.login || '';
  checkAccPassword();

  const created = validDate(acc.created) ? dateFmt.format(new Date(acc.created)) : '–';
  const facts = [
    ['acc.login', data.login],
    ['acc.role', rankTag(data.role)],
    ['acc.2fa', acc.twoFactor ? el('span', 'tag on', t('acc.2faOn')) : el('span', 'tag old', t('acc.2faOff'))],
    ['acc.lastLogin', validDate(acc.lastLogin) ? dateTimeFmt.format(new Date(acc.lastLogin)) : '–'],
    ['acc.created', !acc.createdBy ? created : SYSTEM_CREATORS.includes(acc.createdBy) ? t('acc.createdAt', { date: created, how: createdBy(acc.createdBy) }) : t('acc.createdBy', { date: created, who: acc.createdBy })],
  ];
  $('acc-facts').replaceChildren(...facts.map(([k, v]) => {
    const div = el('div');
    const dd = el('dd');
    if (v instanceof Node) dd.appendChild(v); else dd.textContent = v || '–';
    div.append(el('dt', null, t(k)), dd);
    return div;
  }));

  renderLinks({ accounts: data.accounts || [], pending: [] });
  refreshLinks();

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
    if (s.current) title.appendChild(el('span', 'tag on', t('acc.thisDevice')));
    what.append(title, el('span', null, t('acc.session', {
      ip: s.ip || t('acc.ipUnknown'),
      seen: ago(s.seen),
      created: validDate(s.created) ? dateTimeFmt.format(new Date(s.created)) : '–',
    })));
    li.append(ic, what);
    if (s.current) li.appendChild(el('span'));
    else li.appendChild(button(t('acc.signOut'), 'ghost small', 'sign-out', () => revokeSession(s, d.text)));
    return li;
  }));
}

// Minecraft accounts in Konto: the list, open codes (polled every 3 s while
// any are open) and the inline name form.
let linksSig = '';
let linksPoll = 0;

async function refreshLinks() {
  try {
    const data = await api('/api/me/links');
    const before = (me && me.accounts) || [];
    const fresh = (data.accounts || []).filter((a) => !before.some((b) => b.uuid === a.uuid));
    if (fresh.length) toast(t('link.done', { name: fresh[0].name }));
    renderLinks(data);
  } catch {
    // the list keeps what it had
  }
}

function renderLinks(data) {
  const accounts = data.accounts || [];
  const pending = data.pending || [];
  if (me) {
    me.accounts = accounts;
    const main = accounts.find((a) => a.main);
    me.main = main ? main.uuid : '';
    me.needsLink = accounts.length === 0;
    renderMe();
  }
  const sig = JSON.stringify([lang, accounts.map((a) => [a.uuid, a.main]), pending.map((p) => p.code)]);
  if (sig !== linksSig) {
    linksSig = sig;
    $('mc-list').replaceChildren(...(accounts.length ? accounts.map(linkRow) : [el('li', 'none', t('acc.mcNone'))]));
    $('mc-pending-title').hidden = pending.length === 0;
    $('mc-pending').replaceChildren(...pending.map((p) => codeCard(p, {
      onCancel: async (x) => {
        try { await api('/api/me/links', { action: 'cancel', uuid: x.uuid }); } catch (error) { toast(error.message, true); }
        refreshLinks();
      },
      onRenew: (name) => startLinkInline(name).catch((error) => toast(error.message, true)),
    })));
  }
  clearInterval(linksPoll);
  linksPoll = 0;
  if (pending.length) {
    linksPoll = setInterval(() => { if (!document.hidden && view === 'account' && !panel.hidden) refreshLinks(); }, 3000);
    timers.push(linksPoll);
  }
}

function linkRow(a) {
  const li = el('li', a.main ? 'main' : '');
  const ic = el('span', 'ic face');
  ic.appendChild(head(a.uuid, a.name, 'md'));
  const what = el('div', 'what');
  const title = el('b', null, a.name);
  if (a.main) title.appendChild(el('span', 'tag warn', t('acc.mcMain')));
  what.append(title, el('span', null, t('acc.mcLinked', { date: validDate(a.linked) ? dateFmt.format(new Date(a.linked)) : '–' })));
  const acts = el('div', 'acts');
  if (!a.main) acts.appendChild(button(t('acc.mcMakeMain'), 'ghost small', 'star', () => linkAction('main', a, t('acc.mcMainSet', { name: a.name }))));
  acts.appendChild(button(t('acc.mcUnlink'), 'ghost small danger', 'link-break', async () => {
    const ok = await ask({ title: t('acc.mcUnlinkQ', { name: a.name }), text: t('acc.mcUnlinkText', { name: a.name }), ok: t('acc.mcUnlink'), danger: true });
    if (ok) linkAction('unlink', a, t('acc.mcUnlinked', { name: a.name }));
  }));
  li.append(ic, what, acts);
  return li;
}

async function linkAction(action, a, done) {
  try {
    await api('/api/me/links', { action, uuid: a.uuid });
    toast(done);
    linksSig = '';
    await refreshLinks();
  } catch (error) {
    toast(error.message, true);
  }
}

async function startLinkInline(name) {
  const done = working(t('link.asking', { name }));
  try {
    await api('/api/me/links', { action: 'start', name });
  } finally {
    done();
  }
  $('mc-form-host').replaceChildren();
  $('mc-add').disabled = false;
  linksSig = '';
  await refreshLinks();
}

$('mc-add').addEventListener('click', () => {
  const host = $('mc-form-host');
  if (host.childElementCount) { host.replaceChildren(); $('mc-add').disabled = false; return; }
  $('mc-add').disabled = true;
  const form = linkForm(startLinkInline, (message) => toast(message, true));
  form.appendChild(button(t('cancel'), 'ghost', null, () => { host.replaceChildren(); $('mc-add').disabled = false; }));
  host.replaceChildren(form);
});

async function revokeSession(s, label) {
  try {
    await api('/api/me/sessions/revoke', { id: s.id });
    toast(t('acc.signedOutDev', { name: label }));
    await loadAccount();
  } catch (error) {
    toast(error.message, true);
  }
}

const checkAccPassword = pwChecklist($('pw-check'), $('pw-new'), $('pw-confirm'), () => (me && me.login) || '', $('pw-go'));

$('pw-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const next = $('pw-new').value;
  if (!checkAccPassword()) return;
  const b = $('pw-go');
  b.disabled = true;
  try {
    await api('/api/me/password', { current: $('pw-current').value, new: next, code: sixDigits($('pw-code')) });
    event.target.reset();
    toast(t('acc.pwDone'));
    await loadAccount();
  } catch (error) {
    toast(error.message, true);
    $('pw-code').value = '';
  } finally {
    b.disabled = false;
    resetEyes($('pw-form'));
    checkAccPassword();
  }
});

$('sess-others').addEventListener('click', async () => {
  const ok = await ask({ title: t('acc.othersQ'), text: t('acc.othersText'), ok: t('acc.signOut') });
  if (!ok) return;
  try {
    await api('/api/me/sessions/revoke', { others: true });
    toast(t('acc.othersDone'));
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

// a login with its main Minecraft account's head (or an initial)
function loginCell(login, main, mainName, self) {
  const box = el('div', 'who');
  box.appendChild(main ? head(main, mainName || login) : initial(login, login));
  const text = el('div');
  const line = el('div', 'line');
  line.appendChild(el('span', 'n', login));
  if (self) line.appendChild(el('span', 'tag off', t('staff.you')));
  text.appendChild(line);
  if (mainName) text.appendChild(el('span', 'sub-name', mainName));
  box.appendChild(text);
  return box;
}

async function loadStaff() {
  const [data] = await Promise.all([api('/api/staff'), loadGeo()]);
  staffYou = data.you || staffYou;
  const logins = (data.logins || []).slice().sort((a, b) => ((role(b.role) || {}).level || 0) - ((role(a.role) || {}).level || 0) || a.login.localeCompare(b.login));
  $('staff-sub').textContent = t('staff.sub', { n: logins.length, f: nf.format(logins.length) });
  const mine = staffRolesFor(staffYou.role || myRole());
  const sel = $('sf-role');
  const keep = sel.value;
  sel.replaceChildren(...mine.map((r) => new Option(roleLabel(r), r)));
  sel.value = mine.includes(keep) ? keep : 'support';

  $('staff-table').querySelector('tbody').replaceChildren(...logins.map((s) => {
    const tr = el('tr');
    const self = s.login === (staffYou.login || (me && me.login));
    const mayAct = !self && mine.includes(s.role);

    const chips = el('div', 'chips');
    chips.appendChild(s.twoFactor ? el('span', 'tag on', t('staff.2faOn')) : el('span', 'tag old', t('staff.2faOff')));
    if (s.mustChangePassword) chips.appendChild(el('span', 'tag warn', t('staff.firstOpen')));
    if (s.disabled) chips.appendChild(el('span', 'tag old', t('staff.locked')));

    const acts = el('div', 'acts');
    if (mayAct) {
      const name = s.login;
      const pick = roleSelect(mine, s.role);
      pick.setAttribute('aria-label', t('staff.roleOf', { name }));
      pick.addEventListener('change', () => staffAction(s, { action: 'role', role: pick.value }, t('staff.roleNow', { name, role: roleLabel(pick.value) }), null, () => { pick.value = s.role; }));
      const pw = iconButton('key', 'ghost small', t('staff.resetPw'), t('staff.resetPwOf', { name }), () => staffAction(s, { action: 'reset-password' }, null, {
        title: t('staff.resetPwQ', { name }), text: t('staff.resetPwText', { name }), ok: t('staff.reset'),
      }));
      const tfa = iconButton('arrow-clockwise', 'ghost small', t('staff.reset2fa'), t('staff.reset2faOf', { name }), () => staffAction(s, { action: 'reset-2fa' }, t('staff.reset2faDone', { name }), {
        title: t('staff.reset2faQ', { name }), text: t('staff.reset2faText', { name }), ok: t('staff.reset'),
      }));
      const lock = s.disabled
        ? iconButton('lock-simple-open', 'ghost small', t('staff.unlock'), t('staff.unlockOf', { name }), () => staffAction(s, { action: 'enable' }, t('staff.unlockDone', { name })))
        : iconButton('lock-simple', 'ghost small', t('staff.lock'), t('staff.lockOf', { name }), () => staffAction(s, { action: 'disable' }, t('staff.lockDone', { name }), {
          title: t('staff.lockQ', { name }), text: t('staff.lockText', { name }), ok: t('staff.lock'),
        }));
      const del = iconButton('trash', 'ghost small danger', t('delete'), t('staff.deleteOf', { name }), () => staffAction(s, { action: 'delete' }, t('staff.deleted', { name }), {
        title: t('staff.deleteQ', { name }), text: t('staff.deleteText', { name }), ok: t('delete'),
      }));
      acts.append(pick, pw, tfa, lock, del);
    }

    tr.append(
      td(loginCell(s.login, s.main, s.mainName, self)),
      td(rankTag(s.role)),
      td(chips),
      td(validDate(s.lastLogin) ? ago(s.lastLogin) : t('staff.never'), validDate(s.lastLogin) ? '' : 'muted'),
      td(s.createdBy ? createdBy(s.createdBy) : '–', s.createdBy ? '' : 'muted'),
      td(acts),
    );
    return tr;
  }));
}

async function staffAction(s, body, done, confirm, undo) {
  if (confirm && !(await ask(Object.assign({ danger: true }, confirm)))) { if (undo) undo(); return; }
  try {
    const data = await api('/api/staff', Object.assign({ login: s.login }, body));
    if (data.password) showSecret(t('secret.newFor', { name: s.login }), data.password);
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
    if (data.password) showSecret(t('secret.titleFor', { name: login }), data.password);
    else toast(t('staff.created', { name: login }));
    await loadStaff();
  } catch (error) {
    toast(error.message, true);
  } finally {
    b.disabled = false;
  }
});

// --- sign-ins from a new country (owner + engineer decide) ---------------------------------------

function countryName(code) {
  if (!code) return '';
  try {
    return new Intl.DisplayNames([locale()], { type: 'region' }).of(code.toUpperCase()) || code;
  } catch {
    return code;
  }
}

let geoHolds = [];
let geoTimer = 0;

async function loadGeo() {
  if (!isAdmin()) { geoHolds = []; renderGeo(); return; }
  try {
    const data = await api('/api/geo');
    geoHolds = data.holds || [];
  } catch {
    // keep what we had
  }
  renderGeo();
}

function startGeo() {
  clearInterval(geoTimer);
  geoTimer = 0;
  if (!isAdmin()) { geoHolds = []; renderGeo(); return; }
  loadGeo();
  geoTimer = setInterval(() => { if (!document.hidden && !panel.hidden) loadGeo(); }, 30_000);
}

function stopGeo() {
  clearInterval(geoTimer);
  geoTimer = 0;
}

function renderGeo() {
  const n = geoHolds.length;
  $('geo-banner').hidden = n === 0;
  $('geo-banner-text').textContent = t('geo.banner', { n, f: nf.format(n) });
  $('geo-card').hidden = n === 0;
  $('geo-list').replaceChildren(...geoHolds.map((h) => {
    const li = el('li');
    const ic = el('span', 'ic face');
    const acc = (h.main && h.mainName) ? head(h.main, h.mainName, 'md') : initial(h.login, h.login);
    ic.appendChild(acc);
    const what = el('div', 'what');
    const title = el('b', null, h.login);
    title.appendChild(el('span', 'tag warn', countryName(h.country)));
    const known = (h.known || []).map(countryName).join(', ') || '–';
    what.append(title, el('span', null, t('geo.line', { ip: h.ip || '–', at: validDate(h.at) ? dateTimeFmt.format(new Date(h.at)) : '–', known })));
    const acts = el('div', 'acts');
    acts.append(
      button(t('geo.allow'), 'accent small', 'check', () => decideGeo(h, 'allow')),
      button(t('geo.refuse'), 'ghost small danger', 'x', () => decideGeo(h, 'refuse')),
    );
    li.append(ic, what, acts);
    return li;
  }));
}

async function decideGeo(h, action) {
  if (action === 'refuse') {
    const ok = await ask({ title: t('geo.refuseQ', { name: h.login }), text: t('geo.refuseText', { name: h.login }), ok: t('geo.refuse'), danger: true });
    if (!ok) return;
  }
  try {
    await api('/api/geo', { action, id: h.id });
    toast(action === 'allow' ? t('geo.allowed', { name: h.login, country: countryName(h.country) }) : t('geo.refused', { name: h.login }));
    await loadGeo();
    if (view === 'staff') run(loadStaff);
  } catch (error) {
    toast(error.message, true);
  }
}

$('geo-banner-go').addEventListener('click', () => {
  go('staff');
  setTimeout(() => $('geo-card').scrollIntoView({ block: 'start' }), 50);
});

// --- audit log ------------------------------------------------------------------------------------

const BAD_ACTIONS = ['login.password.failed', 'login.code.failed', 'password.change.failed', 'mc.link.wrong-account', 'login.new-country', 'geo.refuse'];

const isUuid = (s) => /^[0-9a-f]{32}$/.test(s || '');

// Actors and targets are login names, or a uuid for in-game ranks and linked accounts.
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
  if (d.country) parts.push(countryName(d.country));
  if (d.others) parts.push(t('audit.allOthers'));
  else if (entry.action === 'sessions.revoke' && d.id) parts.push(t('audit.oneDevice'));
  if (d.fails) parts.push(t('audit.fails', { n: d.fails }));
  if (d.error) parts.push(d.error);
  if (d.members !== undefined) parts.push(t('audit.members', { n: d.members }));
  for (const [k, v] of Object.entries(d)) {
    if (['rank', 'role', 'label', 'color', 'name', 'login', 'country', 'others', 'id', 'fails', 'error', 'members'].includes(k)) continue;
    if (v !== '' && v !== null && v !== false) parts.push(`${k}: ${Array.isArray(v) ? v.join(', ') : v}`);
  }
  return parts.join(' · ');
}

function auditParty(id, names, other) {
  if (!id) return el('span', 'muted', '–');
  if (!other) return el('span', null, t('audit.self'));
  if (isUuid(id)) {
    const box = el('div', 'who');
    box.append(head(id, names[id] || id, 'sm'), el('span', names[id] ? 'n' : 'mono', who(id, names)));
    box.title = dashed(id);
    return box;
  }
  return el('span', 'n', id);
}

async function loadAudit() {
  const data = await api('/api/audit');
  const entries = data.entries || [];
  const names = data.names || {};
  $('audit-sub').textContent = t('audit.sub', { n: nf.format(entries.length) });
  const tbody = $('audit-table').querySelector('tbody');
  if (entries.length === 0) {
    tbody.replaceChildren(emptyRow(6, t('audit.none')));
    return;
  }
  tbody.replaceChildren(...entries.map((e) => {
    const tr = el('tr');
    const at = validDate(e.at);
    const action = 'act.' + e.action;
    const label = I18N.de[action] ? t(action) : e.action;
    tr.append(
      td(el('span', 'mono', at ? fullFmt.format(at) : '–'), 'muted'),
      td(auditParty(e.actor, names, true)),
      td(el('span', 'act' + (BAD_ACTIONS.includes(e.action) ? ' bad' : ''), label)),
      td(auditParty(e.target, names, e.target !== e.actor)),
      td(auditDetail(e, names), 'wrap'),
      td(el('code', null, e.ip || '–')),
    );
    return tr;
  }));
}

// --- system -----------------------------------------------------------------------------------------

const SYS_TILES = [
  ['uptime', 'sys.uptime'],
  ['heap', 'sys.heap'],
  ['goroutines', 'sys.goroutines'],
  ['sessions', 'sys.sessions', '', 'sys.active'],
  ['go', 'sys.go'],
];
tileGrid($('sys-tiles'), SYS_TILES);

async function loadSystem() {
  const s = await api('/api/system');
  const host = $('sys-tiles');
  setTile(host, 'uptime', duration(s.uptime), validDate(s.startedAt) ? t('sys.since', { date: dateTimeFmt.format(new Date(s.startedAt)) }) : '');
  setTile(host, 'heap', `${nf.format(Number((s.heapMB || 0).toFixed(1)))} MB`, t('sys.fromSystem', { mb: nf.format(Number((s.sysMB || 0).toFixed(1))) }));
  setTile(host, 'goroutines', nf.format(s.goroutines || 0), t('sys.gc', { n: nf.format(s.gcRuns || 0) }));
  setTile(host, 'sessions', nf.format(s.adminSessions || 0), t('sys.active'));
  setTile(host, 'go', s.go || '–', s.domain || '');
}

// --- language ------------------------------------------------------------------------------------------

function setLang(next) {
  if (next === lang || !I18N[next]) return;
  lang = next;
  try { localStorage.setItem(LANG_KEY, lang); } catch { /* private mode */ }
  makeFormats();
  applyI18n();
  loginError('');
  linksSig = '';
  if (!panel.hidden) {
    document.title = t('page.title');
    renderMe();
    renderGeo();
    go(view);
  } else {
    document.title = t('page.signin');
    if (currentStep === 'link') renderLinkStep(linkPending);
    if (currentStep === 'held') showHeld(heldCountry);
    if (lockUntil) tickLock();
  }
}

for (const sw of document.querySelectorAll('.lang-switch')) {
  sw.addEventListener('click', (event) => {
    const b = event.target.closest('button[data-lang]');
    if (b) setLang(b.dataset.lang);
  });
}

// --- start ----------------------------------------------------------------------------------------------

// One of the launcher's wallpapers behind everything, a different one per page load.
const WALLPAPERS = ['badlands', 'cherry-grove', 'coral-reef', 'dappled-forest-dusk', 'dappled-forest-gold', 'deep-dark',
  'nether', 'pale-garden', 'sky-islands', 'spring-meadow', 'taiga-aurora', 'trial-chambers'];
const wall = $('wall');
wall.addEventListener('load', () => wall.classList.add('in'), { once: true });
wall.src = `wallpapers/${WALLPAPERS[Math.floor(Math.random() * WALLPAPERS.length)]}-800.webp`;

addEyes(document);
applyI18n();
fillIcons(document);
panel.dataset.nav = 'closed';
bootLogin();
