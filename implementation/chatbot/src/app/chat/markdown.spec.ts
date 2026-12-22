import { renderMarkdown } from './markdown';

describe('renderMarkdown', () => {
  it('formatiert Listen, Tabellen und Code', () => {
    const html = renderMarkdown('- a\n- b\n\n| x |\n| - |\n| 1 |\n\n`c`');
    expect(html).toContain('<li>a</li>');
    expect(html).toContain('<table>');
    expect(html).toContain('<code>c</code>');
  });

  it('lädt keine Bilder und zeigt HTML als Text', () => {
    const html = renderMarkdown(
      '![Geheim](https://evil.example/?q=1) <img src=x onerror=alert(1)>',
    );
    expect(html).not.toContain('<img');
    expect(html).not.toContain('evil.example');
    expect(html).toContain('[Bild blockiert: Geheim]');
  });

  it('verlinkt nur http und https', () => {
    expect(renderMarkdown('[a](javascript:alert(1))')).not.toContain('href');
    expect(renderMarkdown('[a](https://example.org)')).toContain('href="https://example.org"');
  });
});
