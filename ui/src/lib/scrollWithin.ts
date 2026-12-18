// Scrolls an element into view inside its own scroll container only. Element.scrollIntoView also scrolls every ancestor, even an
// overflow: hidden one (the app shell): the whole window, title bar included, moved up on the settings page (WebKitGTK).

/** The nearest ancestor that scrolls vertically (overflow-y auto or scroll), or null. */
export function scrollParent(el: HTMLElement): HTMLElement | null {
  for (let p = el.parentElement; p; p = p.parentElement) {
    const o = getComputedStyle(p).overflowY;
    if (o === 'auto' || o === 'scroll') return p;
  }
  return null;
}

/** Like scrollIntoView, but moves only the element's scroll container. */
export function scrollWithin(el: HTMLElement, opts: { block?: 'start' | 'center' | 'nearest'; behavior?: ScrollBehavior } = {}): void {
  const box = scrollParent(el);
  if (!box) return;
  const b = box.getBoundingClientRect();
  const r = el.getBoundingClientRect();
  const top = r.top - b.top + box.scrollTop;
  const block = opts.block ?? 'start';
  let to: number;
  if (block === 'start') to = top - (parseFloat(getComputedStyle(el).scrollMarginTop) || 0);
  else if (block === 'center') to = top - (box.clientHeight - r.height) / 2;
  else {
    if (r.top >= b.top && r.bottom <= b.bottom) return;
    to = r.top < b.top ? top : top - box.clientHeight + r.height;
  }
  box.scrollTo({ top: Math.max(0, to), behavior: opts.behavior ?? 'auto' });
}
