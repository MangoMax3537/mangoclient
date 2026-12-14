// Every `.spin` element (the turning refresh arrows and loading circles) is rotated from script, one full turn per second.
// WebKitGTK does not repaint a CSS transform animation inside an ancestor with a clip-path (our notched popovers and dialogs): the
// computed style turns, the pixels stay put. Writing the transform every frame repaints everywhere. The loop runs only while some
// `.spin` element exists, and not at all under reduced motion (like every other animation, see app.css).

const TURN_MS = 1000;

export function installSpinner(root: Document = document): () => void {
  if (typeof window === 'undefined' || typeof requestAnimationFrame === 'undefined') return () => {};
  const live = root.getElementsByClassName('spin');
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)');
  let raf = 0;
  // elements turned so far: once they lose `.spin` they are set straight again
  const turned = new Set<HTMLElement>();
  const straighten = () => {
    for (const el of turned) if (!el.classList.contains('spin')) { el.style.transform = ''; turned.delete(el); }
  };
  const frame = (now: number) => {
    raf = 0;
    straighten();
    if (!live.length || reduce?.matches) return;
    const deg = ((now % TURN_MS) / TURN_MS) * 360;
    for (let i = 0; i < live.length; i++) {
      const el = live[i] as HTMLElement;
      el.style.transform = `rotate(${deg.toFixed(1)}deg)`;
      turned.add(el);
    }
    raf = requestAnimationFrame(frame);
  };
  const wake = () => { straighten(); if (!raf && live.length && !reduce?.matches) raf = requestAnimationFrame(frame); };
  const mo = new MutationObserver(wake);
  mo.observe(root.documentElement, { subtree: true, childList: true, attributes: true, attributeFilter: ['class'] });
  wake();
  return () => { mo.disconnect(); if (raf) cancelAnimationFrame(raf); };
}
