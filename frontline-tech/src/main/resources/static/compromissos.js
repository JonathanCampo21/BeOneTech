// Compromissos da pessoa (escalas e reuniões em que ela está), com Vou / Não vou. Usado no Início e na tela do Frontline.
// Depende de /unidades.js e compromissos.css.
(function () {
  const MESES = ['Jan', 'Fev', 'Mar', 'Abr', 'Mai', 'Jun', 'Jul', 'Ago', 'Set', 'Out', 'Nov', 'Dez'];
  const nomeDoMes = data => { const m = new Date(data + 'T12:00').toLocaleDateString('pt-BR', { month: 'long' }); return m[0].toUpperCase() + m.slice(1); };
  const esc = t => String(t ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const areaDe = e => chaveNormalizada(e.departamento || 'LOUVOR');

  /**
   * O que é com a pessoa, de todas as áreas; o que ela só precisa saber, só da área aberta.
   * Reunião marcada para várias áreas é um registro por área: para quem está em duas, é um compromisso só.
   */
  function agruparCompromissos(escalas, user, areaAberta) {
    const grupos = {};
    escalas.forEach(e => {
      const papel = papelNoEvento(user, e);
      if (papel !== 'CONFIRMA' && !(papel === 'CIENTE' && areaDe(e) === areaAberta)) return;
      const chave = tipoEvento(e.titulo) === 'CULTO' ? e.id : `${e.data}|${e.titulo}`;
      (grupos[chave] = grupos[chave] || []).push(e);
    });
    return Object.values(grupos).map(g => {
      const confirma = g.filter(e => papelNoEvento(user, e) === 'CONFIRMA');
      return (confirma.length ? confirma : g).sort((a, b) => (areaDe(b) === areaAberta) - (areaDe(a) === areaAberta));
    }).sort((a, b) => a[0].data.localeCompare(b[0].data));
  }

  /** Guarda a resposta em todas as áreas do mesmo compromisso. */
  async function enviarResposta(escalas, resposta) {
    try {
      const r = await Promise.all(escalas.map(e => fetch(`/api/escalas/${e.id}/presenca`, {
        method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ resposta }) })));
      if (!r.every(x => x.ok)) throw new Error(await r.find(x => !x.ok).text());
      return true;
    } catch (e) { console.error(e); notificar('Não foi possível guardar a sua resposta. Tente de novo.', { erro: true }); return false; }
  }

  function areaDeResposta(g, user, mudando) {
    if (papelNoEvento(user, g[0]) === 'CIENTE') return '<div class="resposta respondida"><span class="dito ciente"><i class="fas fa-eye" aria-hidden="true"></i> Só para você saber</span></div>';
    if (papelNoEvento(user, g[0]) === 'LIDERA') return '<div class="resposta respondida"><span class="dito ciente"><i class="fas fa-user-tie" aria-hidden="true"></i> Você conduz</span></div>';
    const r = g.some(e => respostaNaEscala(e, user.nome) === 'PENDENTE') ? 'PENDENTE' : respostaNaEscala(g[0], user.nome), vai = r === 'CONFIRMADO';
    if (r === 'PENDENTE' || mudando) return `<div class="resposta">
      <button type="button" class="btn-rsvp yes" data-resposta="CONFIRMADO"><i class="fas fa-check" aria-hidden="true"></i> Vou</button>
      <button type="button" class="btn-rsvp no" data-resposta="RECUSADO"><i class="fas fa-times" aria-hidden="true"></i> Não vou</button></div>`;
    return `<div class="resposta respondida"><span class="dito ${vai ? 'sim' : 'nao'}"><i class="fas ${vai ? 'fa-check' : 'fa-times'}" aria-hidden="true"></i> ${vai ? 'Você vai' : 'Você não vai'}</span>
      <button type="button" class="mudar">Mudar</button></div>`;
  }

  /** Desenha os compromissos em "lista" (porMes: com o nome do mês antes de cada grupo) e devolve quantos esperam resposta.
   *  todas: todas as escalas, para dizer o nível inteiro que a reunião chama (a pessoa só tem as áreas dela).
   *  verDetalhes(escala, clique) abre o evento; recarregar() roda depois de responder. */
  function mostrarCompromissos(lista, resumo, grupos, { user, verDetalhes, recarregar, porMes, todas }) {
    const pendentes = grupos.filter(g => papelNoEvento(user, g[0]) === 'CONFIRMA' && g.some(e => respostaNaEscala(e, user.nome) === 'PENDENTE')).length;
    resumo.innerHTML = pendentes
      ? `<strong class="espera">${pendentes === 1 ? '1 compromisso espera' : pendentes + ' compromissos esperam'} a sua resposta.</strong>`
      : 'Escalas e reuniões em que você está, de todas as suas áreas.';

    lista.innerHTML = grupos.length ? `<div class="compromissos">${grupos.map((g, i) => {
      const e = g[0], tipo = tipoEvento(e.titulo), [, mes, dia] = e.data.split('-');
      const funcoes = funcoesNoEvento(user, e);
      const onde = g.map(x => configDe(areaDe(x))).map(c => `${c.nome} · ${c.unidadeNome}`);
      const oQue = tipo === 'CULTO' ? (funcoes.length ? `Você: <strong>${esc(funcoes.join(', '))}</strong>` : 'Você está na escala')
        : 'Reunião · ' + esc(nivelDaReuniao(mesmaReuniao(todas || g, e)));
      const mudouMes = porMes && (!i || grupos[i - 1][0].data.slice(0, 7) !== e.data.slice(0, 7));
      return `${mudouMes ? `<h3 class="mes">${nomeDoMes(e.data)}</h3>` : ''}<article class="compromisso un-${unidadeDe(areaDe(e))}" data-i="${i}">
        <div class="quando"><b>${dia}</b><span>${MESES[Number(mes) - 1]}</span></div>
        <div><h4>${esc(tituloLimpo(e.titulo))}</h4><p>${oQue}<br>${esc(onde.length > 2 ? onde.length + ' áreas' : onde.join(' e '))}</p>
          <button type="button" class="ver">Ver detalhes</button></div>
        ${areaDeResposta(g, user)}
      </article>`;
    }).join('')}</div>` : '';

    lista.onclick = async ev => {
      const b = ev.target.closest('button'), cartao = ev.target.closest('.compromisso');
      if (!b || !cartao) return;
      const g = grupos[cartao.dataset.i];
      if (b.classList.contains('ver')) return verDetalhes(g[0], ev);
      if (b.classList.contains('mudar')) {
        cartao.querySelector('.resposta').outerHTML = areaDeResposta(g, user, true);
        return cartao.querySelector('.resposta button').focus();
      }
      if (!b.dataset.resposta) return;
      const botoes = b.parentElement.querySelectorAll('button');
      botoes.forEach(x => { x.disabled = true; });
      if (await enviarResposta(g, b.dataset.resposta)) recarregar();
      else botoes.forEach(x => { x.disabled = false; });
    };
    return pendentes;
  }

  Object.assign(window, { agruparCompromissos, mostrarCompromissos, enviarResposta });
})();
