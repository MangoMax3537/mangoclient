import { afterEach, describe, expect, it, vi } from 'vitest';
import { installSpinner } from './spinner';

describe('spinner', () => {
  let stop = () => {};
  afterEach(() => { stop(); vi.unstubAllGlobals(); document.body.innerHTML = ''; });
  it('turns every .spin element from script and sets it straight again when it stops', async () => {
    const frames: FrameRequestCallback[] = [];
    vi.stubGlobal('requestAnimationFrame', (f: FrameRequestCallback) => { frames.push(f); return frames.length; });
    vi.stubGlobal('cancelAnimationFrame', () => {});
    document.body.innerHTML = '<span id="s" class="spin"></span>';
    stop = installSpinner();
    frames.shift()?.(250);
    const s = document.getElementById('s')!;
    expect(s.style.transform).toBe('rotate(90deg)');
    s.classList.remove('spin');
    await Promise.resolve(); await new Promise((r) => setTimeout(r, 0));
    frames.shift()?.(500);
    expect(s.style.transform).toBe('');
  });
});
