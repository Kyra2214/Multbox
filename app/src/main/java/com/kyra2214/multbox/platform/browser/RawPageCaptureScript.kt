package com.kyra2214.multbox.platform.browser

object RawPageCaptureScript {
    val source: String = """
        (function () {
          const root = document.querySelector('main, [role="main"]') || document.body;
          if (!root) {
            return JSON.stringify({
              title: document.title,
              url: location.href,
              capturedAt: Date.now(),
              rootFound: false,
              markdown: ''
            });
          }

          const skip = new Set([
            'SCRIPT', 'STYLE', 'NOSCRIPT', 'NAV', 'ASIDE', 'FOOTER',
            'BUTTON', 'INPUT', 'TEXTAREA', 'SELECT', 'SVG', 'FORM'
          ]);
          const tick = String.fromCharCode(96);
          const fence = tick.repeat(3);
          const normalizeInline = (value) => (value || '').split(String.fromCharCode(160)).join(' ').replace(new RegExp('[ ' + String.fromCharCode(9) + ']+', 'g'), ' ');
          const text = (value) => normalizeInline(value).trim();

          function render(node) {
            if (node.nodeType === Node.TEXT_NODE) return normalizeInline(node.nodeValue);
            if (node.nodeType !== Node.ELEMENT_NODE) return '';

            const element = node;
            const tag = element.tagName;
            if (skip.has(tag) || element.getAttribute('aria-hidden') === 'true') return '';
            if (element.isContentEditable || element.matches('[role="textbox"], [contenteditable="true"], [data-testid*="composer"]')) return '';
            const style = window.getComputedStyle(element);
            if (style.display === 'none' || style.visibility === 'hidden') return '';

            if (tag === 'PRE') {
              const code = element.querySelector('code');
              const languageClass = code ? (code.className || '') : '';
              const match = languageClass.match(/language-([\w+-]+)/);
              const language = match ? match[1] : '';
              const content = (code || element).textContent || '';
              return '\n\n' + fence + language + '\n' + content.replace(/\n+$/, '') + '\n' + fence + '\n\n';
            }

            if (tag === 'BR') return '\n';
            if (tag === 'IMG') {
              const alt = text(element.getAttribute('alt'));
              return alt ? '[' + alt + ']' : '';
            }

            const children = Array.from(element.childNodes).map(render).join('');
            const value = children.trim();
            if (!value) return '';

            if (/^H[1-6]$/.test(tag)) {
              const level = Number(tag.substring(1));
              return '\n\n' + '#'.repeat(level) + ' ' + value + '\n\n';
            }
            if (tag === 'P' || tag === 'DIV' || tag === 'SECTION' || tag === 'ARTICLE') {
              return '\n\n' + value + '\n\n';
            }
            if (tag === 'STRONG' || tag === 'B') return '**' + value + '**';
            if (tag === 'EM' || tag === 'I') return '*' + value + '*';
            if (tag === 'CODE') return tick + value.replaceAll(tick, String.fromCharCode(92) + tick) + tick;
            if (tag === 'A') {
              const href = element.href || '';
              return href ? '[' + value + '](' + href + ')' : value;
            }
            if (tag === 'BLOCKQUOTE') {
              return '\n\n' + value.split('\n').map((line) => '> ' + line).join('\n') + '\n\n';
            }
            if (tag === 'LI') return value;
            if (tag === 'UL') {
              return '\n' + Array.from(element.children).map((item) => '- ' + render(item).trim()).join('\n') + '\n';
            }
            if (tag === 'OL') {
              return '\n' + Array.from(element.children).map((item, index) => (index + 1) + '. ' + render(item).trim()).join('\n') + '\n';
            }
            if (tag === 'TH' || tag === 'TD') return value.replace(/\|/g, '\\|');
            if (tag === 'TR') {
              const cells = Array.from(element.children).map((cell) => render(cell).trim());
              return '| ' + cells.join(' | ') + ' |\n';
            }
            if (tag === 'TABLE') {
              const rows = Array.from(element.querySelectorAll('tr'));
              const renderedRows = rows.map((row) => {
                const cells = Array.from(row.children).map((cell) => text(cell.innerText));
                return '| ' + cells.join(' | ') + ' |';
              });
              if (renderedRows.length > 1) {
                renderedRows.splice(1, 0, '| ' + renderedRows[0].split('|').slice(1, -1).map(() => '---').join(' | ') + ' |');
              }
              return '\n\n' + renderedRows.join('\n') + '\n\n';
            }
            return children;
          }

          const markdown = render(root)
            .replace(/\n{3,}/g, '\n\n')
            .trim();

          return JSON.stringify({
            title: document.title,
            url: location.href,
            capturedAt: Date.now(),
            rootFound: true,
            markdown: markdown
          });
        })();
    """.trimIndent()
}
