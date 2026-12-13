// Avisos no celular (Web Push). Preenche cada <div data-avisos="convite|ajuste">:
// "convite" só aparece enquanto este aparelho não tem avisos; "ajuste" (Meu perfil) aparece sempre, para ligar e desligar.
(function () {
  const suporta = 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;
  const iphone = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  const usuario = JSON.parse(localStorage.getItem('usuario') || 'null');
  if (!usuario || String(usuario.cargo).toUpperCase() === 'CONVIDADO') return;

  const api = (caminho, metodo, corpo) => fetch('/api/avisos' + caminho, {
    method: metodo || 'GET', body: corpo && JSON.stringify(corpo),
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + localStorage.getItem('token') },
  }).then(r => { if (!r.ok) throw new Error('avisos ' + r.status); return r; });

  const inscricao = async () => {
    const sw = await navigator.serviceWorker.getRegistration();
    return sw ? sw.pushManager.getSubscription() : null;
  };
  const bytes = b64 => Uint8Array.from(atob(b64.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0));

  async function ligar() {
    // Primeiro a permissão: o iPhone só aceita o pedido logo depois do toque
    if (await Notification.requestPermission() !== 'granted') return;
    const { chave } = await (await api('/chave')).json();
    const sw = await navigator.serviceWorker.ready, opcoes = { userVisibleOnly: true, applicationServerKey: bytes(chave) };
    const sub = await sw.pushManager.subscribe(opcoes).catch(async () => {
      const velha = await sw.pushManager.getSubscription(); // inscrição feita com outra chave
      if (velha) await velha.unsubscribe();
      return sw.pushManager.subscribe(opcoes);
    });
    await api('/aparelho', 'POST', sub);
    sessionStorage.setItem('avisosConferidos', usuario.id);
  }
  async function desligar() {
    const sub = await inscricao();
    if (!sub) return;
    await api('/aparelho', 'DELETE', { endpoint: sub.endpoint });
    await sub.unsubscribe();
  }
  const depois = () => { document.cookie = 'avisosDepois=1; max-age=1209600; path=/; samesite=lax'; }; // 14 dias; cookie porque o Sair limpa o localStorage

  function tela(ligado) {
    if (!suporta) return iphone
      ? ['Receba avisos no iPhone', 'Abra este site no Safari, toque em Compartilhar e depois em “Adicionar à Tela de Início”. Entre pelo ícone novo e ative os avisos aqui. Precisa do iOS 16.4 ou mais novo.']
      : ['Avisos no celular', 'Este navegador não recebe avisos. No Android, abra o site pelo Chrome.'];
    if (Notification.permission === 'denied')
      return ['Avisos bloqueados', 'Este aparelho está bloqueando os avisos do Frontline. Libere as notificações deste site nas configurações do navegador ou do celular e volte aqui.'];
    return ligado
      ? ['Avisos ligados neste aparelho', 'Você fica sabendo quando entra numa escala ou reunião e recebe um lembrete na véspera.', 'Desligar avisos', desligar]
      : ['Receba avisos no celular', 'Saiba na hora quando entrar numa escala ou reunião e receba um lembrete na véspera.', 'Ativar avisos', ligar];
  }

  async function mostrar() {
    const ligado = suporta && Notification.permission === 'granted' && !!await inscricao();
    const [titulo, texto, botao, acao] = tela(ligado);
    document.querySelectorAll('[data-avisos]').forEach(el => {
      const convite = el.dataset.avisos === 'convite';
      el.hidden = convite && (ligado || document.cookie.includes('avisosDepois=1') || (!botao && !iphone));
      if (el.hidden) return;
      el.className = 'avisos';
      el.innerHTML = `<i class="fas ${ligado ? 'fa-bell' : botao || iphone ? 'fa-bell' : 'fa-bell-slash'}" aria-hidden="true"></i>
        <div><h3>${titulo}</h3><p>${texto}</p><p class="avisos-erro" role="alert" hidden></p></div>
        <div class="avisos-botoes">${botao ? `<button type="button" class="avisos-ligar${ligado ? ' leve' : ''}">${botao}</button>` : ''}
        ${convite ? '<button type="button" class="avisos-depois leve">Agora não</button>' : ''}</div>`;
      const b = el.querySelector('.avisos-ligar'), d = el.querySelector('.avisos-depois');
      if (d) d.onclick = () => { depois(); mostrar(); };
      if (b) b.onclick = async () => {
        b.disabled = true; b.textContent = ligado ? 'Desligando…' : 'Ativando…';
        try { await acao(); await mostrar(); }
        catch (e) {
          console.error(e);
          b.disabled = false; b.textContent = botao;
          const erro = el.querySelector('.avisos-erro');
          erro.textContent = 'Não deu certo agora. Confira a internet e tente de novo.';
          erro.hidden = false;
        }
      };
    });
  }

  document.addEventListener('DOMContentLoaded', async () => {
    mostrar();
    // Outra pessoa entrou neste aparelho: os avisos passam a ser dela
    if (!suporta || sessionStorage.getItem('avisosConferidos') === String(usuario.id)) return;
    const sub = await inscricao();
    if (sub) api('/aparelho', 'POST', sub).then(() => sessionStorage.setItem('avisosConferidos', usuario.id)).catch(() => {});
  });
})();
