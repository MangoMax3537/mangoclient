// Full Markdown (GitHub flavour: tables, task lists, strikethrough) and the HTML Modrinth allows in project bodies, rendered for the project
// window. The source is untrusted, so the HTML that `marked` produces is sanitized with DOMPurify against a small allow-list:
//   - no scripts, styles, iframes, forms or event handlers; only structural / text tags and a few presentational attributes
//   - images only through the launcher's own image protocol (the backend rewrites Modrinth CDN images to it); any other image is dropped,
//     so the webview never contacts a third-party host
//   - links stay inert in the page: the window opens them through the backend's external-URL allow-list (see `openLink`)
import { marked } from 'marked';
import DOMPurify from 'dompurify';
import { servesSchemeOnLocalhost, toLocalhostImg } from './imgScheme';

// the same platform check as the API layer (lib/api.ts): Windows / Android webviews serve the scheme as http(s)://mangoimg.localhost
const localhostImg = typeof navigator !== 'undefined' && servesSchemeOnLocalhost(navigator.userAgent);
const httpsPage = typeof location !== 'undefined' && location.protocol === 'https:';

const TAGS = ['h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'p', 'br', 'hr', 'ul', 'ol', 'li', 'strong', 'b', 'em', 'i', 'u', 'del', 's', 'code', 'pre',
  'blockquote', 'table', 'thead', 'tbody', 'tfoot', 'tr', 'th', 'td', 'a', 'img', 'details', 'summary', 'center', 'div', 'span', 'sub', 'sup',
  'kbd', 'mark', 'input'];
const ATTRS = ['href', 'src', 'alt', 'title', 'align', 'width', 'height', 'colspan', 'rowspan', 'open', 'type', 'checked', 'disabled'];

/** Images the launcher may show: its own protocol (raw, or as the platform's localhost form). */
export const ownImage = (src: string): boolean => /^mangoimg:\/\//.test(src) || /^https?:\/\/mangoimg\.localhost\//.test(src);

let hooked = false;
function hook(): void {
  if (hooked) return;
  hooked = true;
  DOMPurify.addHook('afterSanitizeAttributes', (node) => {
    const el = node as Element;
    if (el.tagName === 'IMG') {
      const src = el.getAttribute('src') ?? '';
      if (!ownImage(src)) { el.remove(); return; }
      // the response mapping only rewrites whole strings; an image inside the body text gets the platform's form here
      if (localhostImg) el.setAttribute('src', toLocalhostImg(src, httpsPage));
      el.setAttribute('loading', 'lazy');
      el.setAttribute('decoding', 'async');
    }
    if (el.tagName === 'A') {
      const href = el.getAttribute('href') ?? '';
      if (!/^https?:\/\//i.test(href)) el.removeAttribute('href');
      el.removeAttribute('target');
    }
    // task-list checkboxes only, and never editable
    if (el.tagName === 'INPUT') {
      if (el.getAttribute('type') !== 'checkbox') { el.remove(); return; }
      el.setAttribute('disabled', '');
    }
  });
}

/** Markdown (with inline HTML) -> sanitized HTML string. Never throws; an empty string for empty input. */
export function renderMarkdown(src: string): string {
  if (!src.trim()) return '';
  hook();
  const html = marked.parse(src, { gfm: true, breaks: false, async: false }) as string;
  return DOMPurify.sanitize(html, { ALLOWED_TAGS: TAGS, ALLOWED_ATTR: ATTRS, ALLOW_DATA_ATTR: false, ALLOWED_URI_REGEXP: /^(?:https?:|mangoimg:)/i });
}
