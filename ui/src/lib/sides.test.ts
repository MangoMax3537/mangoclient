import { describe, expect, it } from 'vitest';
import { sideOf } from './sides';

describe('client / server side', () => {
  it('client-sided = usable without the server having it', () => {
    expect(sideOf('required', 'unsupported')).toBe('client'); // Sodium
    expect(sideOf('required', 'optional')).toBe('client');
  });
  it('a mod the server must have and players use is needed on both sides (Vein Miner)', () => {
    expect(sideOf('optional', 'required')).toBe('both');
    expect(sideOf('required', 'required')).toBe('both');
  });
  it('server-only and either-side mods', () => {
    expect(sideOf('unsupported', 'required')).toBe('server');
    expect(sideOf('optional', 'optional')).toBe('either');
  });
  it('nothing known: no claim', () => {
    expect(sideOf(null, null)).toBeNull();
    expect(sideOf('unknown', 'unknown')).toBeNull();
  });
});
