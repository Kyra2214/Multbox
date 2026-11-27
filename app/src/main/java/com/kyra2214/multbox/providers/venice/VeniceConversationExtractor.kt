package com.kyra2214.multbox.providers.venice

object VeniceConversationExtractor {
    val script: String = """
        (function () {
          const markerOf = (element) => [
            element.getAttribute('data-testid') || '',
            element.getAttribute('data-message-id') || '',
            element.getAttribute('role') || '',
            element.getAttribute('aria-label') || '',
            typeof element.className === 'string' ? element.className : ''
          ].join(' ').toLowerCase();

          const isMessageCandidate = (element) => {
            const marker = markerOf(element);
            return marker.includes('message') || marker.includes('chat-turn') ||
              Boolean(element.getAttribute('data-message-id'));
          };

          const allCandidates = Array.from(
            document.querySelectorAll('[data-testid], [data-message-id], [class*="message"]')
          ).filter((element) => {
            if (!isMessageCandidate(element)) return false;
            if (element.getAttribute('aria-hidden') === 'true') return false;
            const style = window.getComputedStyle(element);
            return style.display !== 'none' && style.visibility !== 'hidden' &&
              (element.innerText || '').trim().length > 0;
          });

          const candidates = allCandidates.filter((element) => {
            const nested = Array.from(element.querySelectorAll('[data-testid], [data-message-id], [class*="message"]'))
              .some((child) => isMessageCandidate(child) &&
                (child.innerText || '').trim().length > 0);
            return !nested;
          });

          const tick = String.fromCharCode(96);
          const fence = tick.repeat(3);
          const normalize = (value) => (value || '').split(String.fromCharCode(160)).join(' ');

          function toMarkdown(root) {
            function render(node) {
              if (node.nodeType === Node.TEXT_NODE) return normalize(node.nodeValue);
              if (node.nodeType !== Node.ELEMENT_NODE) return '';
              const element = node;
              const tag = element.tagName;
              if (['SCRIPT', 'STYLE', 'BUTTON', 'INPUT', 'TEXTAREA', 'SVG'].includes(tag)) return '';
              if (element.isContentEditable || element.getAttribute('aria-hidden') === 'true') return '';
              if (tag === 'PRE') {
                const code = element.querySelector('code');
                const content = (code || element).textContent || '';
                return '\n\n' + fence + '\n' + content.replace(/\n+$/, '') + '\n' + fence + '\n\n';
              }
              if (tag === 'BR') return '\n';
              const children = Array.from(element.childNodes).map(render).join('');
              const value = children.trim();
              if (!value) return '';
              if (/^H[1-6]$/.test(tag)) return '\n\n' + '#'.repeat(Number(tag.substring(1))) + ' ' + value + '\n\n';
              if (tag === 'P' || tag === 'DIV' || tag === 'SECTION') return '\n\n' + value + '\n\n';
              if (tag === 'STRONG' || tag === 'B') return '**' + value + '**';
              if (tag === 'EM' || tag === 'I') return '*' + value + '*';
              if (tag === 'CODE') return tick + value.replaceAll(tick, String.fromCharCode(92) + tick) + tick;
              if (tag === 'A') return element.href ? '[' + value + '](' + element.href + ')' : value;
              if (tag === 'BLOCKQUOTE') return '\n\n' + value.split('\n').map((line) => '> ' + line).join('\n') + '\n\n';
              if (tag === 'LI') return value;
              if (tag === 'UL') return '\n' + Array.from(element.children).map((item) => '- ' + render(item).trim()).join('\n') + '\n';
              if (tag === 'OL') return '\n' + Array.from(element.children).map((item, index) => (index + 1) + '. ' + render(item).trim()).join('\n') + '\n';
              if (tag === 'TH' || tag === 'TD') return value.replace(/\|/g, '\\|');
              if (tag === 'TABLE') {
                const rows = Array.from(element.querySelectorAll('tr')).map((row) => {
                  const cells = Array.from(row.children).map((cell) => normalize(cell.innerText).trim());
                  return '| ' + cells.join(' | ') + ' |';
                });
                if (rows.length > 1) rows.splice(1, 0, '| ' + rows[0].split('|').slice(1, -1).map(() => '---').join(' | ') + ' |');
                return '\n\n' + rows.join('\n') + '\n\n';
              }
              return children;
            }
            return render(root).replace(/\n{3,}/g, '\n\n').trim();
          }

          const messages = candidates.map((element, index) => {
            let ancestor = element;
            let marker = '';
            for (let depth = 0; ancestor && depth < 4; depth++, ancestor = ancestor.parentElement) {
              marker += ' ' + markerOf(ancestor);
            }
            const lower = marker.toLowerCase();
            let role = 'UNKNOWN';
            if (lower.includes('user')) role = 'USER';
            else if (lower.includes('assistant') || lower.includes('bot')) role = 'ASSISTANT';
            const content = toMarkdown(element);
            return {
              id: element.getAttribute('data-message-id') ||
                element.getAttribute('data-testid') + '-' + index,
              role: role,
              contentMarkdown: content,
              order: index,
              sourceMarker: marker.trim(),
              timestampEpochMillis: null
            };
          }).filter((message) => message.contentMarkdown.length > 0);

          const warnings = [];
          if (messages.length === 0) warnings.push('Nenhum elemento de mensagem foi reconhecido pelo extrator heurístico.');
          if (messages.some((message) => message.role === 'UNKNOWN')) {
            warnings.push('Uma ou mais mensagens não tiveram o autor identificado.');
          }
          const unique = [];
          const seen = new Set();
          messages.forEach((message) => {
            const key = message.role + '|' + message.contentMarkdown;
            if (!seen.has(key)) {
              seen.add(key);
              unique.push(message);
            }
          });

          return JSON.stringify({
            title: document.title,
            url: location.href,
            capturedAt: Date.now(),
            messages: unique,
            warnings: warnings
          });
        })();
    """.trimIndent()
}
