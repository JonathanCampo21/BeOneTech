// =========================================
// 1. VERIFICAÇÃO DE SEGURANÇA E TOKEN
// =========================================
const usuarioLogado = JSON.parse(localStorage.getItem('usuario'));
const tokenStr = localStorage.getItem('token');

if ((!usuarioLogado || !tokenStr) && !window.location.pathname.endsWith('login.html')) {
    window.location.href = 'login.html';
}

// =========================================
// 2. INTERCEPTADOR DE FETCH (A MÁGICA)
// =========================================
const originalFetch = window.fetch;
window.fetch = async function() {
    let [resource, config] = arguments;

    if (typeof resource === 'string' && resource.startsWith('/api') && !resource.includes('/api/auth/login')) {
        config = config || {};
        config.headers = config.headers || {};

        const crachaAtual = localStorage.getItem('token');
        if (crachaAtual) {
            config.headers['Authorization'] = 'Bearer ' + crachaAtual;
        }
    }

    const response = await originalFetch(resource, config);

    if (response.status === 401 || response.status === 403) {
        sair();
    }
    return response;
};

// =========================================
// 3. FUNÇÃO DE DESLOGAR (BOTÃO SAIR)
// =========================================
function sair() {
    localStorage.removeItem('usuario');
    localStorage.removeItem('token'); 
    window.location.href = 'login.html';
}

// =========================================
// 4. TRANSIÇÃO SUAVE ENTRE AS TELAS (FADE)
// =========================================
document.addEventListener("DOMContentLoaded", () => {
    const links = document.querySelectorAll('.sidebar a');
    const mainContent = document.querySelector('.main-content');

    links.forEach(link => {
        link.addEventListener('click', function(e) {
            if (this.getAttribute('href') === '#' || this.classList.contains('btn-sair') || this.classList.contains('active')) {
                return;
            }
            if ('onpagereveal' in window) return; // o navegador faz a passagem (marcas.css)

            e.preventDefault();
            const destino = this.href;

            if (mainContent) {
                mainContent.classList.add('saindo');
            }

            setTimeout(() => {
                window.location.href = destino;
            }, matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 180); // o tempo da saída (marcas.css)
        });
    });
});

// ====================================================================
// ---> LÓGICA CAMALEÃO: MULTI-DEPARTAMENTOS E BLINDAGEM DE CORES <---
// ====================================================================
// Marca da unidade no <html> já no carregamento (sem piscar o visual de outra marca)
document.documentElement.classList.add(configDe(localStorage.getItem('departamentoAtual') || 'BEONE:LOUVOR').marca);

document.addEventListener("DOMContentLoaded", () => {
    // Catálogo e regras vêm de /unidades.js (configDe, cardsDoPortal...)
    const cfg = configDe(localStorage.getItem('departamentoAtual') || 'BEONE:LOUVOR');
    const userLogado = JSON.parse(localStorage.getItem('usuario')) || {};
    const badgeDept = document.getElementById('nomeDeptBadge');

    // Página de ministério sem acesso a ele (URL direta, aba antiga de outra unidade): volta ao Portal
    if (badgeDept && userLogado.nome && !cardsDoPortal(userLogado).includes(cfg.chave)) {
        window.location.replace('portal.html');
        return;
    }

    localStorage.setItem('departamentoAtual', cfg.chave);
    document.querySelectorAll('.marca-nome').forEach(el => { el.textContent = cfg.unidadeNome || 'Frontline'; });
    localStorage.setItem('corAtual', cfg.cor);

    if (badgeDept) {
        badgeDept.innerText = cfg.nome;
        badgeDept.style.color = cfg.cor;
    }

    // Área do Frontline: a barra é a mesma da tela do Frontline (frontline.html), não a da unidade
    const barra = document.getElementById('sidebar');
    if (cfg.unidade === 'FRONTLINE' && barra?.querySelector(':scope > a[href="inicio.html"]')) {
        montarBarraFrontline(barra, cfg, userLogado);
        // No celular, o topo mostra o mesmo logo F da barra
        document.querySelector('.mobile-header .marca-nome')?.replaceWith(Object.assign(document.createElement('span'), {
            className: 'marca-f', innerHTML: '<span class="f-marca" aria-hidden="true">F</span>frontline' }));
    } else if (barra?.querySelector(':scope > a[href="inicio.html"]')) {
        // SALT: quem lidera lança o Relatório do culto
        if (cfg.ministerio === 'SALT' && unidadesDoRelatorio(userLogado).includes(cfg.unidade)) {
            const relatorio = Object.assign(document.createElement('a'), { href: 'relatorio.html', innerHTML: '<i class="fas fa-clipboard-list"></i> Relatório do culto' });
            if (location.pathname.endsWith('/relatorio.html')) { relatorio.classList.add('active'); relatorio.setAttribute('aria-current', 'page'); }
            barra.querySelector(':scope > a[href="escalas.html"]')?.after(relatorio);
        }
        // Barra das unidades: Meu perfil escrito na barra (além da foto) e, para a chefia, Visão geral e Gestão, iguais em toda tela
        if (!barra.querySelector(':scope > a[href="perfil.html"]')) {
            const ultimo = [...barra.querySelectorAll(':scope > a')].filter(a => !a.classList.contains('btn-sair')).pop();
            const perfil = Object.assign(document.createElement('a'), { href: 'perfil.html', innerHTML: '<i class="fas fa-user"></i> Meu perfil' });
            if (location.pathname.endsWith('/perfil.html')) perfil.classList.add('active');
            ultimo.after(perfil);
        }
        itemAgenda(barra, userLogado);
        const cargo = String(userLogado.cargo).toUpperCase().trim();
        if (['DEV', 'ADMIN', 'PASTOR'].includes(cargo)) barra.querySelectorAll('#linkPastor, #linkAdmin').forEach(el => { el.classList.remove('admin-only'); el.style.display = 'flex'; });
        if (cargo === 'DEV') {
            barra.querySelector('#linkAdmin')?.after(Object.assign(document.createElement('a'), { href: 'igrejas.html', innerHTML: '<i class="fas fa-church"></i> Igrejas' }));
        }
    }

    if (cfg.ministerio !== 'LOUVOR') {
        document.querySelectorAll('.sidebar a').forEach(link => {
            const textoLink = link.innerText.toUpperCase();
            if (textoLink.includes('REPERTÓRIO')) link.style.display = 'none';
        });
    }
});

// ====================================================================
// ---> FUNÇÃO ATUALIZADA PARA O BOTÃO DE VOLTAR/SAIR <---
// ====================================================================
function sairSistema() {
    const user = JSON.parse(localStorage.getItem('usuario')) || {};
    
    if (user.cargo === 'PASTOR') {
        window.location.href = 'painel_pastor.html';
    } else if (cardsDoPortal(user).length > 1) {
        window.location.href = 'portal.html';
    } else {
        (m => { localStorage.clear(); if (m) localStorage.setItem('modoPortal', m); })(localStorage.getItem('modoPortal'));
        window.location.href = 'login.html';
    }
}

// ====================================================================
// ---> TRAVA DE SEGURANÇA E LIBERAÇÃO PRO CONVIDADO (SHOWCASE) <---
// ====================================================================
document.addEventListener("DOMContentLoaded", () => {
    const usrConvidado = JSON.parse(localStorage.getItem('usuario'));
    const cargoConv = usrConvidado ? String(usrConvidado.cargo).toUpperCase().trim() : '';

    if (cargoConv === 'CONVIDADO') {
        const style = document.createElement('style');
        style.innerHTML = `
            button[onclick*="salvar"], button[onclick*="Salvar"], 
            button[onclick*="excluir"], button[onclick*="Excluir"], 
            button[onclick*="deletar"], button[onclick*="Deletar"],
            button[onclick*="enviarZap"], .btn-icon[onclick*="prepararEdicao"],
            .btn-action.edit, .btn-action.delete, .btn-add-event,
            .fa-trash, .fa-trash-alt, .fa-edit, .fa-whatsapp,
            .btn-salvar, #btnNovaMusica, #btnNovoMembro {
                display: none !important;
            }
            
            a[href*="whatsapp"], a[href*="wa.me"] {
                pointer-events: none !important;
                opacity: 0.3 !important;
                filter: grayscale(100%);
            }

            /* 🔑 LIBERA O MENU LATERAL PARA O CONVIDADO VER TUDO! */
            #linkAdmin, #linkPastor {
                display: flex !important;
            }
        `;
        document.head.appendChild(style);

        window.enviarZap = function() { 
            notificar('Modo demonstração: o envio de mensagens está desligado.');
            return false; 
        };
        
        const originalOpen = window.open;
        window.open = function(url, target, features) {
            if (url && (url.includes('whatsapp.com') || url.includes('wa.me'))) {
                notificar('Modo demonstração: o envio de mensagens está desligado.');
                return null;
            }
            return originalOpen(url, target, features);
        };
    }
});
