import { describe, expect, it } from 'vitest';
import { compactUuid, isValidCode, linkVerdict, normalizeCode } from './teamLink';

describe('team panel link code', () => {
  it('normalises case, spaces and dashes', () => {
    expect(normalizeCode(' k7qf-m2xa ')).toBe('K7QFM2XA');
    expect(normalizeCode('K7QF M2XA')).toBe('K7QFM2XA');
  });
  it('accepts only 8 characters of the code alphabet', () => {
    for (const ok of ['K7QF-M2XA', 'k7qfm2xa', 'ABCD-EFGH']) expect(isValidCode(ok), ok).toBe(true);
    for (const bad of ['', 'K7QF-M2X', 'K7QF-M2XAB', 'K7QF-M2X0', 'K7QF-M2X1', 'K7QF-M2XO', 'K7QF-M2XI', 'K7QF_M2XA']) expect(isValidCode(bad), bad).toBe(false);
  });
});

describe('linkVerdict', () => {
  const uuid = '0123456789abcdef0123456789abcdef';
  it('allows only the account the code was made for', () => {
    expect(linkVerdict({ uuid }, { uuid: '01234567-89AB-cdef-0123-456789abcdef', type: 'microsoft' })).toBe('ok');
    expect(linkVerdict({ uuid }, { uuid: 'fedcba98-7654-3210-fedc-ba9876543210', type: 'microsoft' })).toBe('wrongAccount');
  });
  it('refuses offline accounts and no account', () => {
    expect(linkVerdict({ uuid }, { uuid, type: 'offline' })).toBe('offline');
    expect(linkVerdict({ uuid }, null)).toBe('offline');
  });
  it('compacts uuids', () => {
    expect(compactUuid('01234567-89AB-cdef-0123-456789abcdef')).toBe(uuid);
  });
});
