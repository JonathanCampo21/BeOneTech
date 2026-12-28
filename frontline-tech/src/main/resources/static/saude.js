// Como a igreja está: os mesmos quadros no Frontline Global e na Visão geral. Os números vêm prontos de /api/saude.
(function () {
  const UN = { FRONTLINE: 'Frontline', BEONE: 'Be One', BASE: 'Base' };
  const marca = u => `<span class="un-${u}">${UN[u]}</span>`;
  const plural = (n, um, varios) => `${n} ${n === 1 ? um : varios}`;
  const mil = n => Number(n).toLocaleString('pt-BR');
  const diaMes = d => `${Number(d.slice(8))}/${d.slice(5, 7)}`;
  const MESES = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro'];
  const semBase = s => s.unidades.some(u => s.numeros[u].antes === null); // ainda não dá para comparar o público

  /** Em poucas palavras, sempre com ícone: a cor não vem sozinha. */
  function estado(s) {
    const n = s.alertas.length;
    const texto = { AJUDA: 'Precisa de ajuda', JUNTANDO: 'Ainda juntando dados', BEM: 'Vai bem' }[s.situacao]
      || (semBase(s) ? plural(n, 'ponto de atenção', 'pontos de atenção') : `Vai bem, com ${plural(n, 'atenção', 'atenções')}`);
    return { texto, icone: { AJUDA: 'fa-circle-exclamation', JUNTANDO: 'fa-hourglass-half' }[s.situacao] || 'fa-circle-check' };
  }

  function resposta(s) {
    const e = estado(s), falta = semBase(s) && `<p>${s.semanas.length ? 'Os números lançados já aparecem aqui. ' : ''}Os avisos sobre o público começam quando cada unidade tiver 6 cultos com relatório, para ter uma média para comparar.</p>`;
    const pontos = s.alertas.length > 1 ? `<ul>${s.alertas.map(a => `<li>${esc(a.texto)}</li>`).join('')}</ul>` : s.alertas.map(a => `<p>${esc(a.texto)}</p>`).join('');
    return `<section class="resposta ${s.situacao}"><i class="fas ${e.icone}" aria-hidden="true"></i><div><h2>${e.texto}</h2>${pontos}${falta || ''}`
      + `${s.situacao === 'BEM' ? '<p>O público está na média e as escalas estão em dia.</p>' : ''}</div></section>`;
  }

  /** Aparece assim que o SALT lança, sem esperar média nem a outra unidade. */
  const ultimoCulto = s => `<p class="ultimos"><b>Último culto</b>${s.unidades.map(u => { const c = s.ultimos[u];
    return `<span>${marca(u)} ${c ? `<b>${mil(c.pessoas)}</b> <small>em ${diaMes(c.data)}</small>` : '<small>Ainda sem relatório</small>'}</span>`; }).join('')}</p>`;

  function publico(s) {
    const n = s.numeros.FRONTLINE, dif = n.publico - n.antes;
    if (!s.semanas.length) return `<section class="quadro"><h2>Pessoas no culto</h2><p class="suave">O gráfico começa quando o SALT lançar o primeiro Relatório do culto.</p></section>`;
    const total = x => s.unidades.reduce((t, u) => t + (x.pessoas[u] || 0), 0), maior = Math.max(1, ...s.semanas.map(total));
    const mudou = n.antes === null ? '' : ` · <b class="${dif > 0 ? 'sobe' : dif < 0 ? 'desce' : ''}">${dif ? `<i class="fas fa-arrow-${dif > 0 ? 'up' : 'down'}" aria-hidden="true"></i> ` : ''}eram ${mil(n.antes)}</b>`;
    const falta = x => s.unidades.some(u => x.pessoas[u] === undefined);
    const colunas = s.semanas.map(x => `<div><b>${mil(total(x))}${falta(x) ? '*' : ''}</b>${[...s.unidades].reverse().filter(u => x.pessoas[u]).map(u => {
      const alto = Math.max(3, Math.round(x.pessoas[u] / maior * 170));
      return `<i class="${u}" style="height:${alto}px">${s.unidades.length > 1 && alto > 20 ? mil(x.pessoas[u]) : ''}</i>`; }).join('')}<small>${diaMes(x.data)}</small></div>`).join('');
    const lido = s.semanas.map(x => `${diaMes(x.data)}: ${s.unidades.map(u => `${UN[u]} ${x.pessoas[u] ?? 'sem relatório'}`).join(', ')}`).join('; ');
    return `<section class="quadro"><div class="cab"><div><h2>Pessoas no culto</h2>${n.publico === null ? '' : `<p class="num">${mil(n.publico)}</p><p class="suave">por semana, na média dos últimos cultos (até 3)${mudou}</p>`}</div>`
      + `<div class="legenda">${s.unidades.map(u => `<span class="un-${u}"><i></i>${UN[u]}</span>`).join('')}</div></div>${ultimoCulto(s)}`
      + `<div class="colunas" role="img" aria-label="Pessoas no culto por semana. ${lido}">${colunas}</div>${s.semanas.some(falta) ? '<p class="suave">* Falta o relatório de uma das unidades nesta semana.</p>' : ''}</section>`;
  }

  function tabela(s) {
    const cols = s.unidades.length > 1 ? ['FRONTLINE', ...s.unidades] : s.unidades;
    const linha = (nome, sobre, campo) => `<tr><th scope="row">${nome}<small>${sobre}</small></th>${cols.map(u => {
      const v = s.numeros[u][campo]; return `<td>${v === null ? '<span aria-label="Ainda sem dados">–</span>' : mil(v)}</td>`; }).join('')}</tr>`;
    return `<section class="quadro"><table><thead><tr><td><h2>${cols.length > 1 ? 'Lado a lado' : 'Em números'}</h2></td>${cols.map(u => `<th scope="col">${u === 'FRONTLINE' ? '<span class="geral">Frontline</span>' : marca(u)}</th>`).join('')}</tr></thead><tbody>`
      + linha('Pessoas no culto', 'média dos últimos cultos, até 3', 'publico') + linha('Pessoas servindo', 'média dos últimos cultos, até 3', 'servindo')
      + linha('Furam a escala', 'pessoas por culto, na média dos últimos 8', 'furamPorCulto') + linha('Pessoas para cada um que serve', 'mostra se a equipe dá conta', 'porVoluntario') + '</tbody></table></section>';
  }

  function furos(s) {
    if (!s.furos.length) return `<section class="quadro"><h3>Onde mais furam a escala</h3><p class="suave">${s.semanas.length ? 'Ninguém furou a escala nos últimos cultos.' : 'Aparece depois do primeiro relatório.'}</p></section>`;
    const nome = f => { const k = configDe(f.area); return `<span>${esc(k.nome)}${s.unidades.length > 1 ? ' ' + esc(k.unidadeNome) : ''}</span>`; };
    return `<section class="quadro"><h3>Onde mais furam a escala</h3><div class="furos">${s.furos.slice(0, 6).map(f =>
      `${nome(f)}<i class="${f.quantos === s.furos[0].quantos ? 'maior' : ''}" style="width:${f.quantos / s.furos[0].quantos * 100}%"></i><b>${f.quantos}</b>`).join('')}</div><p class="suave">Vezes nos cultos recentes, até 8.</p></section>`;
  }

  function servindo(s) {
    const sim = s.voluntarios - s.parados;
    const texto = !s.voluntarios ? 'Nenhum voluntário cadastrado nos ministérios.' : !s.parados ? `Todos os ${s.voluntarios} voluntários entraram em uma escala nos últimos 2 meses.`
      : `${sim} dos ${s.voluntarios} voluntários entraram em uma escala. ${s.parados === 1 ? 'O outro não entra' : `Os outros ${s.parados} não entram`} há 2 meses.`;
    return `<section class="quadro"><h3>Quem está servindo</h3>${s.voluntarios ? `<div class="partes" aria-hidden="true">${sim ? `<i style="flex:${sim}">${sim}</i>` : ''}${s.parados ? `<i class="parados" style="flex:${s.parados}">${s.parados}</i>` : ''}</div>` : ''}<p class="suave">${texto}</p></section>`;
  }

  /** Só destaque: não é aviso nem muda a situação da igreja. */
  function semLider(s) {
    if (!s.semLider.length) return '';
    const daUnidade = u => s.semLider.filter(a => unidadeDe(a) === u).map(a => `<li><i class="fas fa-user-slash" aria-hidden="true"></i>${esc(configDe(a).nome)}</li>`).join('');
    return `<section class="quadro sem-lider"><h3>${plural(s.semLider.length, 'ministério', 'ministérios')} sem líder</h3>${s.unidades.filter(daUnidade).map(u => `<div>${marca(u)}<ul>${daUnidade(u)}</ul></div>`).join('')}</section>`;
  }

  /** Sem nenhum relatório, a tabela só teria traços. */
  const saudeHtml = s => resposta(s) + publico(s) + (s.semanas.length ? tabela(s) : '') + semLider(s) + `<div class="dois">${furos(s)}${servindo(s)}</div>`;

  const SIT = { SERVIU: ['Serviu', 'fa-check'], FUROU: ['Furou', 'fa-xmark'], RECUSADO: ['Avisou que não ia', 'fa-comment'], CONFIRMADO: ['Vai', 'fa-check'], PENDENTE: ['Sem resposta', 'fa-clock'], SEM_RELATORIO: ['Sem relatório', 'fa-clock'] };

  function diaHtml(d, hoje, unidades) {
    const n = t => new Set(d.equipe.filter(p => p.situacao === t).map(p => nomeLimpo(p.nome))).size, partes = lista => lista.filter(Boolean).join(' · ');
    const lancadas = unidades.filter(u => d.pessoas[u] !== undefined), pessoas = new Set(d.equipe.map(p => nomeLimpo(p.nome))).size, futuro = d.data >= hoje && !lancadas.length;
    const titulo = lancadas.length ? `${plural(mil(lancadas.reduce((t, u) => t + d.pessoas[u], 0)), 'pessoa', 'pessoas')} no culto` : `${plural(pessoas, 'escalado', 'escalados')}`;
    const texto = futuro ? partes([`${n('CONFIRMADO')} ${n('CONFIRMADO') === 1 ? 'vai' : 'vão'}`, n('RECUSADO') && `${n('RECUSADO')} não ${n('RECUSADO') === 1 ? 'vai' : 'vão'}`, n('PENDENTE') && `${n('PENDENTE')} sem resposta`])
      : lancadas.length ? partes([d.equipe.length && plural(n('SERVIU'), 'serviu', 'serviram'), n('FUROU') && `${plural(n('FUROU'), 'furou', 'furaram')} a escala`, n('SEM_RELATORIO') && `${n('SEM_RELATORIO')} sem relatório`])
      : 'O relatório deste culto ainda não foi lançado.';
    const areas = [...new Set(d.equipe.map(p => p.area))];
    const equipe = areas.map(a => { const k = configDe(a); return `<h4>${esc(k.nome)} <span class="un-${unidadeDe(a)}">${esc(k.unidadeNome)}</span></h4><ul>${d.equipe.filter(p => p.area === a).map(p =>
      `<li><span>${esc(p.nome)}${p.funcao ? `<small>${esc(p.funcao)}</small>` : ''}</span><span class="sit ${p.situacao}"><i class="fas ${SIT[p.situacao][1]}" aria-hidden="true"></i>${SIT[p.situacao][0]}</span></li>`).join('')}</ul>`; }).join('');
    return `<article class="dia"><p class="data">${d.data.slice(8)}<small>${MESES[d.data.slice(5, 7) - 1]}</small></p><h3>${titulo}</h3><p class="suave">${texto}</p>`
      + `<div>${lancadas.length ? `<p class="por-unidade">${lancadas.map(u => `<span>${marca(u)}${mil(d.pessoas[u])}</span>`).join('')}</p>` : ''}`
      + `${equipe ? `<details class="equipe"><summary aria-label="Ver equipe de ${diaMes(d.data)}">Ver equipe</summary>${equipe}</details>` : ''}</div></article>`;
  }

  function diasHtml(dias, hoje, unidades) {
    const parte = (titulo, lista, vazio) => `<h2 class="parte">${titulo}</h2><section class="quadro">${lista.map(d => diaHtml(d, hoje, unidades)).join('') || `<p class="suave">${vazio}</p>`}</section>`;
    const passou = d => d.data < hoje || Object.keys(d.pessoas).length;
    return parte('Próximos', dias.filter(d => !passou(d)).reverse(), 'Nenhum culto com escala marcada.') + parte('Já aconteceram', dias.filter(passou), 'Nenhum culto nas últimas 8 semanas.');
  }

  /** Média de pessoas por culto nas últimas 8 semanas, já com o primeiro relatório. null = ainda sem nenhum. */
  function mediaPorCulto(s) {
    const cultos = s.semanas.flatMap(x => Object.values(x.pessoas));
    return cultos.length ? Math.round(cultos.reduce((t, n) => t + n, 0) / cultos.length) : null;
  }

  /** Barra de pesquisa do Frontline Global: cada palavra precisa estar no nome, no pastor ou no estado. A regional vem junto com as filiais dela. */
  function filtrarIgrejas(igrejas, { busca, situacao, tipo, regional, regiao }) {
    const palavras = nomeLimpo(busca).split(' ').filter(Boolean);
    return igrejas.filter(i => (!situacao || i.saude.situacao === situacao) && (!tipo || i.tipo === tipo) && (!regional || i.id === regional || i.regionalId === regional)
      && (!regiao || (REGIOES[regiao] || []).includes(i.estado)) && palavras.every(p => nomeLimpo([i.nome, ...i.pastores, i.estado].join(' ')).includes(p)));
  }

  Object.assign(window, { saudeHtml, mediaPorCulto, filtrarIgrejas, ultimoCulto, diasHtml, estadoDaIgreja: estado, nomeDaUnidade: u => UN[u] });
})();
