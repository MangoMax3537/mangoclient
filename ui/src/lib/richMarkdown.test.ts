// @vitest-environment jsdom
import { describe, expect, it } from 'vitest';
import { renderMarkdown } from './richMarkdown';

describe('project body markdown', () => {
  it('renders GitHub tables, headings, lists and emphasis', () => {
    const html = renderMarkdown('# T\n\n| A | B |\n|---|---|\n| 1 | **2** |\n\n- x\n- *y*');
    expect(html).toContain('<table>');
    expect(html).toContain('<th>A</th>');
    expect(html).toContain('<strong>2</strong>');
    expect(html).toContain('<h1>T</h1>');
    expect(html).toContain('<em>y</em>');
  });
  it('drops scripts, handlers, styles and iframes', () => {
    const html = renderMarkdown('<script>alert(1)</script><img src="mangoimg://icon/x" onerror="alert(1)"><iframe src="https://x"></iframe><p style="color:red" onclick="x()">t</p>');
    expect(html).not.toMatch(/script|onerror|onclick|iframe|style=/);
    expect(html).toContain('<p>t</p>');
  });
  it('keeps only images on the launcher protocol', () => {
    const html = renderMarkdown('![a](mangoimg://icon/abc) ![b](https://i.imgur.com/x.png) <img src="http://mangoimg.localhost/icon/q">');
    expect(html).toContain('src="mangoimg://icon/abc"');
    expect(html).toContain('src="http://mangoimg.localhost/icon/q"');
    expect(html).not.toContain('imgur');
  });
  it('links keep an http(s) href only, never javascript:', () => {
    const html = renderMarkdown('[ok](https://modrinth.com) [bad](javascript:alert(1))');
    expect(html).toContain('href="https://modrinth.com"');
    expect(html).not.toContain('javascript');
  });
});
