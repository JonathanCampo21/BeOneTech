// Acessibilidade compartilhada por todas as telas: nomes para botões só com ícone,
// labels para campos sem label, teclado em elementos clicáveis e Esc para fechar menu/modais.
(function () {
    function rotular(raiz) {
        raiz.querySelectorAll('button, a').forEach(el => {
            if (el.textContent.trim() || el.hasAttribute('aria-label')) return;
            const nome = el.title || (el.querySelector('.fa-times, .fa-xmark') ? 'Fechar' : '');
            if (nome) el.setAttribute('aria-label', nome);
        });
        raiz.querySelectorAll('input:not([type=hidden]), select, textarea').forEach(el => {
            if (el.labels?.length || el.hasAttribute('aria-label')) return;
            const nome = el.placeholder || el.title;
            if (nome) el.setAttribute('aria-label', nome);
        });
        // div/span com onclick viram botões acessíveis por teclado
        raiz.querySelectorAll('[onclick]:not(button):not(a):not(input):not(select):not(label):not(.genie-overlay):not(.menu-overlay):not([class*="overlay"])').forEach(el => {
            if (el.hasAttribute('role')) return;
            el.setAttribute('role', 'button');
            el.tabIndex = 0;
        });
    }

    document.addEventListener('keydown', e => {
        const alvo = e.target;
        if ((e.key === 'Enter' || e.key === ' ') && alvo.getAttribute?.('role') === 'button' && alvo.tagName !== 'BUTTON') {
            e.preventDefault();
            alvo.click();
            return;
        }
        if (e.key !== 'Escape') return;
        const sidebar = document.getElementById('sidebar');
        if (sidebar?.classList.contains('active') && typeof window.toggleMenu === 'function') {
            window.toggleMenu();
            document.querySelector('.hamburger-btn')?.focus();
            return;
        }
        // Overlays fecham com clique nelas mesmas (event.target === this)
        const abertas = [...document.querySelectorAll('[class*="overlay"]')].filter(o => {
            if (o.id === 'overlay') return false;
            const cs = getComputedStyle(o);
            return cs.display !== 'none' && cs.visibility !== 'hidden' && cs.opacity !== '0' && cs.pointerEvents !== 'none';
        });
        abertas.pop()?.click();
    });

    document.addEventListener('DOMContentLoaded', () => {
        const sidebar = document.getElementById('sidebar');
        document.querySelectorAll('.hamburger-btn').forEach(b => {
            b.setAttribute('aria-label', 'Abrir menu');
            b.setAttribute('aria-controls', 'sidebar');
            b.setAttribute('aria-expanded', 'false');
        });
        if (sidebar) {
            new MutationObserver(() => {
                const aberto = sidebar.classList.contains('active');
                document.querySelectorAll('.hamburger-btn').forEach(b => {
                    b.setAttribute('aria-expanded', String(aberto));
                    b.setAttribute('aria-label', aberto ? 'Fechar menu' : 'Abrir menu');
                });
            }).observe(sidebar, { attributes: true, attributeFilter: ['class'] });
        }

        // Marca no menu a página atual (várias telas não marcavam nenhuma)
        const pagina = location.pathname.split('/').pop() || 'index.html';
        const atual = document.querySelector(`.sidebar a[href="${pagina}"]`);
        // A tela do Frontline já marca a área aberta: todas as áreas dela têm o mesmo endereço
        if (atual && !document.querySelector('.sidebar a[aria-current="page"]')) {
            document.querySelectorAll('.sidebar a.active').forEach(a => a.classList.remove('active'));
            atual.classList.add('active');
            atual.setAttribute('aria-current', 'page');
        }

        rotular(document);
        // Listas e modais são montados depois via innerHTML
        let pendente = false;
        new MutationObserver(() => {
            if (pendente) return;
            pendente = true;
            requestAnimationFrame(() => { pendente = false; rotular(document); });
        }).observe(document.body, { childList: true, subtree: true });
    });
})();

// App instalável (PWA): registra o service worker
if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}));
}
