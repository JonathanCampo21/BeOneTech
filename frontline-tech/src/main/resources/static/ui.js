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
        if (document.querySelector('dialog[open]')) return; // a pergunta aberta cuida do próprio teclado
        if ((e.key === 'Enter' || e.key === ' ') && alvo.getAttribute?.('role') === 'button' && alvo.tagName !== 'BUTTON') {
            e.preventDefault();
            alvo.click();
            return;
        }
        if (e.key === 'Tab') {
            // Com uma janela aberta, o Tab circula só dentro dela
            const j = janelaAberta(), itens = j ? focaveis(j) : [];
            if (!itens.length) return;
            const [primeiro, ultimo] = [itens[0], itens[itens.length - 1]];
            if (!j.contains(alvo) || alvo === (e.shiftKey ? primeiro : ultimo)) { e.preventDefault(); (e.shiftKey ? ultimo : primeiro).focus(); }
            return;
        }
        if (e.key !== 'Escape') return;
        const recado = document.querySelector('.recados > :last-child');
        if (recado) { recado.remove(); return; }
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

    // Janelas por cima (escala, louvor, histórico, foto, reunião). Abertas: com .active, com opacidade 1 posta pela tela
    // (as de escala e louvor), ou o fundo .janela-fundo à mostra (Visão geral)
    const janelaAberta = () => [...document.querySelectorAll('[class*="-modal"], .janela-fundo')]
        .filter(j => getComputedStyle(j).display !== 'none' && (j.matches('.active, .janela-fundo') || j.style.opacity === '1')).pop();
    const focaveis = j => [...j.querySelectorAll('a[href], button, input, select, textarea, [tabindex]:not([tabindex="-1"])')].filter(x => !x.disabled && x.getClientRects().length);

    document.addEventListener('DOMContentLoaded', () => {
        // Ao abrir, o foco entra na janela; ao fechar, volta para quem abriu (se a tela não cuidou disso)
        let aberta = null, antes = null;
        new MutationObserver(() => {
            const j = janelaAberta() || null;
            if (j === aberta) return;
            if (j && !aberta) antes = j.contains(document.activeElement) ? null : document.activeElement;
            if (j && !j.contains(document.activeElement)) focaveis(j)[0]?.focus();
            if (!j && antes && document.contains(antes) && (!document.activeElement || document.activeElement === document.body || aberta.contains(document.activeElement))) antes.focus();
            aberta = j;
        }).observe(document.body, { subtree: true, attributes: true, attributeFilter: ['class', 'style'] });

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

        // Trocar de opção na barra: o destaque passa para a opção tocada e a tela sai suave antes de abrir a próxima
        document.addEventListener('click', e => {
            const a = e.target.closest?.('.sidebar a[href]');
            const href = a?.getAttribute('href') || '';
            if (!a || e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey || a.target === '_blank' || a.classList.contains('btn-sair') || /^(#|javascript:)/.test(href)) return;
            document.querySelectorAll('.sidebar a.active').forEach(x => { if (x !== a) { x.classList.remove('active'); x.removeAttribute('aria-current'); } });
            a.classList.add('active');
            if (e.defaultPrevented) return; // o auth.js já faz a saída nas telas antigas
            if ('onpagereveal' in window) return; // aqui o navegador passa de uma tela à outra com o menu parado (marcas.css)
            e.preventDefault();
            const calmo = matchMedia('(prefers-reduced-motion: reduce)').matches;
            document.querySelector('.main-content, .pagina')?.classList.add('saindo');
            setTimeout(() => { location.href = a.href; }, calmo ? 0 : 180);
        });
        // Voltar pelo navegador reabre a tela guardada: sem a saída presa
        window.addEventListener('pageshow', ev => { if (ev.persisted) document.querySelectorAll('.saindo').forEach(x => x.classList.remove('saindo')); });

        // Marca no menu a página atual (várias telas não marcavam nenhuma)
        const pagina = location.pathname.split('/').pop() || 'login.html';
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

// Bloco que abre e fecha dentro da página: cresce ao abrir, recolhe mais rápido ao fechar (quem pede menos movimento não vê).
// Ao fechar, depois() roda no fim; se o bloco foi aberto de novo no meio do caminho, não roda.
// Troca de mês: o mês novo entra do lado da seta tocada (dir 1 = próximo, -1 = anterior). Toques rápidos recomeçam do zero.
window.deslizarMes = function (els, dir) {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    els.filter(Boolean).forEach(el => {
        el.getAnimations().forEach(a => a.cancel());
        el.animate([{ opacity: 0, transform: `translateX(${dir * 18}px)` }, { opacity: 1, transform: 'none' }],
                   { duration: 240, easing: 'cubic-bezier(.16, 1, .3, 1)' });
    });
};

window.revelar = function (el, abrir, depois) {
    el.dataset.revelado = abrir ? 's' : 'n';
    el.getAnimations().forEach(a => a.cancel());
    const fim = () => { if (!abrir && el.dataset.revelado === 'n' && depois) depois(); };
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return fim();
    const fechado = { height: '0px', paddingTop: '0px', paddingBottom: '0px', marginTop: '0px', marginBottom: '0px', borderTopWidth: '0px', borderBottomWidth: '0px', opacity: 0 };
    el.style.overflow = 'hidden';
    const a = el.animate([abrir ? { ...fechado, offset: 0 } : { ...fechado, offset: 1 }],
        abrir ? { duration: 260, easing: 'cubic-bezier(.16,1,.3,1)' } : { duration: 170, easing: 'cubic-bezier(.4,0,1,1)' });
    a.finished.then(fim, () => {}).finally(() => { el.style.overflow = ''; });
};

const semMovimento = () => matchMedia('(prefers-reduced-motion: reduce)').matches;

// Recado no pé da tela, com a letra e a cor da marca. O de erro fica até a pessoa fechar; os outros somem sozinhos.
// { erro: true, campo: 'id do campo a corrigir', desfazer: função, naProxima: true (aparece na tela que abrir a seguir) }
window.notificar = function (texto, { erro, campo, desfazer, naProxima } = {}) {
    if (naProxima) return sessionStorage.setItem('recado', texto);
    let caixa = document.querySelector('.recados');
    if (!caixa) document.body.append(caixa = Object.assign(document.createElement('div'), { className: 'recados' }));
    caixa.querySelectorAll('.erro').forEach(r => r.remove()); // o recado novo já conta como ficou
    const recado = Object.assign(document.createElement('div'), { className: 'recado-tela' + (erro ? ' erro' : '') });
    recado.setAttribute('role', erro ? 'alert' : 'status');
    recado.innerHTML = `<i class="fas ${erro ? 'fa-circle-exclamation' : 'fa-check'}" aria-hidden="true"></i><p></p>${desfazer ? '<button type="button" class="desfazer">Desfazer</button>' : ''}<button type="button" class="fechar-recado" aria-label="Fechar aviso"><i class="fas fa-times" aria-hidden="true"></i></button>`;
    caixa.append(recado);
    recado.querySelector('p').textContent = texto; // depois de entrar na tela, para o leitor de tela anunciar
    recado.querySelector('.fechar-recado').onclick = () => recado.remove();
    if (desfazer) recado.querySelector('.desfazer').onclick = () => { recado.remove(); desfazer(); };
    if (campo) document.getElementById(campo)?.focus();
    if (erro) return;
    let relogio;
    const contar = () => { clearTimeout(relogio); relogio = setTimeout(() => recado.remove(), desfazer ? 8000 : 5000); };
    // Com o mouse ou o teclado no recado, ele espera
    ['pointerenter', 'focusin'].forEach(q => recado.addEventListener(q, () => clearTimeout(relogio)));
    ['pointerleave', 'focusout'].forEach(q => recado.addEventListener(q, contar));
    contar();
};
document.addEventListener('DOMContentLoaded', () => {
    const texto = sessionStorage.getItem('recado');
    if (texto) { sessionStorage.removeItem('recado'); notificar(texto); }
});

// Pergunta antes do que não tem volta: if (!await perguntar({ titulo, texto, sim: 'Apagar louvor', nao: 'Manter' })) return;
// O foco começa na resposta que não muda nada; Esc é o mesmo que ela.
window.perguntar = ({ titulo, texto = '', sim, nao = 'Cancelar', perigo = true }) => new Promise(responder => {
    const d = Object.assign(document.createElement('dialog'), { className: 'pergunta' });
    d.innerHTML = '<form method="dialog"><h2 id="perguntaTitulo"></h2><p></p><div><button value="nao" autofocus></button><button value="sim"></button></div></form>';
    d.setAttribute('aria-labelledby', 'perguntaTitulo');
    d.querySelector('h2').textContent = titulo;
    d.querySelector('p').textContent = texto;
    d.querySelector('p').hidden = !texto;
    d.querySelector('[value=nao]').textContent = nao;
    d.querySelector('[value=sim]').textContent = sim;
    d.querySelector('[value=sim]').classList.toggle('perigo', perigo);
    d.addEventListener('close', () => { d.remove(); responder(d.returnValue === 'sim'); });
    document.body.append(d);
    d.showModal();
});

// Janela de detalhes (escala, louvor): o cartão tocado cresce e vira a janela. Sem suporte, ela cresce do meio.
window.mostrarJanela = function (janela, fundo, clique) {
    const cartao = clique?.target?.closest?.('.escala-musica-item, .louvor-card, .escala-card, .escala-mini-card, .compromisso');
    const abrir = () => {
        Object.assign(janela.style, { transform: 'translate(-50%, -50%) scale(1)', opacity: '1' });
        fundo.classList.add('active');
    };
    Object.assign(janela.style, { left: '50%', top: '50%', transformOrigin: 'center', transform: 'translate(-50%, -50%) scale(0)' });
    if (!cartao || !document.startViewTransition || semMovimento()) return setTimeout(abrir, 10);
    const raiz = document.documentElement;
    raiz.classList.add('abrindo');
    cartao.style.viewTransitionName = 'janela';
    const vez = mostrarJanela.vez = document.startViewTransition(() => {
        cartao.style.viewTransitionName = '';
        janela.style.viewTransitionName = 'janela';
        abrir();
    });
    vez.ready.catch(() => {}); // outro toque no meio interrompe só o movimento
    vez.finished.finally(() => {
        janela.style.viewTransitionName = '';
        if (mostrarJanela.vez === vez) raiz.classList.remove('abrindo');
    });
};

// Encostou no link, o navegador já busca a próxima página (só a página, sem rodar nada dela). Quem não conhece, ignora.
if (HTMLScriptElement.supports?.('speculationrules')) {
    document.head.append(Object.assign(document.createElement('script'), { type: 'speculationrules', textContent: JSON.stringify({
        prefetch: [{ where: { and: [{ href_matches: '/*.html' }, { not: { href_matches: '/login.html' } }] }, eagerness: 'moderate' }],
    }) }));
}

// App instalável (PWA): registra o service worker
if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}));
}
