package com.kyra2214.multbox.providers.venice

/**
 * Metadata-only DOM inspection. It intentionally excludes message text, cookies,
 * input values, account identifiers and other user content.
 */
object VeniceDomProbe {
    val script: String = """
        (function () {
          const main = document.querySelector('main');
          const candidates = Array.from(document.querySelectorAll(
            'main [data-testid], main article, main [role="article"], main [role="log"]'
          )).slice(0, 100);
          const testIds = Array.from(new Set(
            Array.from(document.querySelectorAll('[data-testid]'))
              .map((node) => node.getAttribute('data-testid'))
              .filter(Boolean)
          )).slice(0, 100);
          return JSON.stringify({
            url: location.href,
            title: document.title,
            mainPresent: Boolean(main),
            testIds: testIds,
            candidates: candidates.map((node) => ({
              tag: node.tagName.toLowerCase(),
              testId: node.getAttribute('data-testid'),
              role: node.getAttribute('role'),
              className: typeof node.className === 'string' ? node.className.slice(0, 160) : '',
              ariaLabel: node.getAttribute('aria-label'),
              textLength: (node.innerText || '').length,
              childCount: node.children.length
            }))
          });
        })();
    """.trimIndent()
}
