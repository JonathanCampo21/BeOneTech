// =========================================
// 1. VERIFICAÇÃO DE SEGURANÇA E TOKEN
// =========================================
const usuarioLogado = JSON.parse(localStorage.getItem('usuario'));
const tokenStr = localStorage.getItem('token');

if ((!usuarioLogado || !tokenStr) && !window.location.pathname.endsWith('login.html') && !window.location.pathname.endsWith('index.html')) {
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

            e.preventDefault();
            const destino = this.href;

            if (mainContent) {
                mainContent.classList.add('saindo');
            }

            setTimeout(() => {
                window.location.href = destino;
            }, 150);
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

    // Área do Frontline: o menu volta para a tela de liderança (Início e ministério), sem as telas que são de unidade
    if (cfg.unidade === 'FRONTLINE') {
        document.querySelectorAll('#sidebar > a[href="inicio.html"]').forEach(a => {
            a.href = 'frontline.html';
            const area = document.createElement('a');
            area.href = 'frontline.html#ministerio';
            area.innerHTML = `<i class="fas ${cfg.icone}" aria-hidden="true"></i> ${cfg.nome}`;
            a.after(area);
        });
        document.querySelectorAll('#sidebar :is(a[href="dashboard.html"], a[href="louvores.html"], a[href="membros.html"])').forEach(a => a.remove());
    }

    // Sugestões fica no menu de quem lidera o ministério; os outros sugerem pelo Repertório
    if (userLogado.cargo !== 'CONVIDADO' && !ehLiderDe(userLogado, cfg.chave)) {
        document.querySelectorAll('.sidebar a[href="dashboard.html"]').forEach(link => { link.style.display = 'none'; });
    }

    if (cfg.ministerio !== 'LOUVOR') {
        document.querySelectorAll('.sidebar a').forEach(link => {
            const textoLink = link.innerText.toUpperCase();
            if (textoLink.includes('REPERTÓRIO') || textoLink.includes('SUGESTÕES')) link.style.display = 'none';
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
            alert("Modo Demonstração: O envio de mensagens está desabilitado."); 
            return false; 
        };
        
        const originalOpen = window.open;
        window.open = function(url, target, features) {
            if (url && (url.includes('whatsapp.com') || url.includes('wa.me'))) {
                alert('Modo Demonstração: O envio de mensagens está desabilitado.');
                return null;
            }
            return originalOpen(url, target, features);
        };
    }
});
