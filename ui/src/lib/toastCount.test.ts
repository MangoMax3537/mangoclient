import { afterEach, describe, expect, it, vi } from 'vitest';
import { dismissToast, toast, toasts } from './stores.svelte';

describe('toasts', () => {
  afterEach(() => { for (const x of [...toasts]) dismissToast(x.id); vi.useRealTimers(); });
  it('the same error does not stack: it counts (2), (3)', () => {
    vi.useFakeTimers();
    toast('Boom', 'error'); toast('Boom', 'error'); toast('Boom', 'error'); toast('Other', 'error');
    expect(toasts.map((x) => [x.text, x.count ?? 1])).toEqual([['Boom', 3], ['Other', 1]]);
  });
  it('a repeat keeps the message up for another full time', () => {
    vi.useFakeTimers();
    toast('Boom', 'error', 1000);
    vi.advanceTimersByTime(800); toast('Boom', 'error', 1000);
    vi.advanceTimersByTime(800);
    expect(toasts.length).toBe(1);
    vi.advanceTimersByTime(300);
    expect(toasts.length).toBe(0);
  });
});
