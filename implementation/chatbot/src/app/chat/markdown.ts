import { Marked } from 'marked';

const escapeHtml = (s: string) =>
  s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

/**
 * Markdown der Modelle → HTML. Rohes HTML wird als Text angezeigt, Bilder werden
 * nicht geladen: Eine Bildadresse könnte Inhalte an fremde Server übertragen.
 * Das Ergebnis läuft zusätzlich durch den Sanitizer von Angular ([innerHTML]).
 */
const marked = new Marked({
  gfm: true,
  breaks: true,
  async: false,
  renderer: {
    html: ({ text }) => escapeHtml(text),
    image: ({ text }) => `<em>[Bild blockiert${text ? ': ' + escapeHtml(text) : ''}]</em>`,
    link({ href, tokens }) {
      const label = this.parser.parseInline(tokens);
      return /^https?:\/\//i.test(href)
        ? `<a href="${escapeHtml(href)}" title="${escapeHtml(href)}" target="_blank" rel="noopener noreferrer">${label}</a>`
        : label;
    },
  },
});

export function renderMarkdown(source: string): string {
  return marked.parse(source) as string;
}
