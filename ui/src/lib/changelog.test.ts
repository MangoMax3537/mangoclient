import { describe, expect, it } from 'vitest';
import { releaseNotes } from './changelog';

const CL = `### MangoClient 2.2.1\n\n- Fix A\n\n### MangoClient 2.2.0\n\n- Ships MangoConfig 1.13.0\n\n### MangoConfig 1.13.0\n\n- Menu\n\n### MangoClient 2.1.1\n\n- Old\n`;

describe('release notes', () => {
  it('picks the running version', () => {
    expect(releaseNotes('2.2.1', CL)).toEqual([{ title: 'MangoClient 2.2.1', body: '- Fix A' }]);
  });
  it('adds the MangoConfig section that follows it', () => {
    expect(releaseNotes('2.2.0', CL).map((n) => n.title)).toEqual(['MangoClient 2.2.0', 'MangoConfig 1.13.0']);
  });
  it('falls back to the newest MangoClient section for an unknown version', () => {
    expect(releaseNotes('9.9.9', CL)[0].title).toBe('MangoClient 2.2.1');
  });
});
