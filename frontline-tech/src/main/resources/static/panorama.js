// Panorama das unidades: juntas (Be One e Base comparadas) ou uma de cada vez.
// Usado na tela do Frontline (por função) e na Visão geral (por ministério). Depende de /unidades.js.
(function () {
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const plural = (n, um, varios) => `${n} ${n === 1 ? um : varios}`;
  const separar = t => String(t || '').split(',').map(x => x.trim()).filter(Boolean);

  /** Líder do Frontline aparece na lista das duas unidades por liderar; só conta como pessoa de lá se tiver função. */
  const servem = (membros, area) => semRepetir((membros || []).filter(m => m.funcao || !ehLiderFrontline(m, area)));

  /** Cada pessoa uma vez, pelo nome: dois cadastros da mesma pessoa ("José" e "Jose ") viram um, com as funções somadas. */
  function semRepetir(membros) {
    const pessoas = {};
    membros.forEach(m => {
      const k = nomeLimpo(m.nome), ja = pessoas[k];
      pessoas[k] = ja ? { ...ja, funcao: [...new Set(separar(ja.funcao).concat(separar(m.funcao)))].join(', ') } : m;
    });
    return Object.values(pessoas);
  }

  /** Pessoas (sem repetir) de cada unidade e quantas estão nas duas. porUnidade: { BEONE: [membro], BASE: [membro] } */
  function dividir(porUnidade) {
    const onde = {};
    Object.entries(porUnidade).forEach(([u, ms]) => ms.forEach(m => (onde[nomeLimpo(m.nome)] = onde[nomeLimpo(m.nome)] || new Set()).add(u)));
    const r = { total: 0, duas: 0, so: {}, em: {} };
    Object.keys(porUnidade).forEach(u => { r.so[u] = r.em[u] = 0; });
    Object.values(onde).forEach(us => {
      r.total++;
      us.forEach(u => r.em[u]++);
      if (us.size > 1) r.duas++; else r.so[[...us][0]]++;
    });
    return r;
  }

  /** Uma linha por função. membros: { BEONE: [...], BASE: [...] }; o ministério é o mesmo nas unidades. */
  function linhasPorFuncao(ministerio, membros) {
    const unidades = Object.keys(membros), funcoes = [];
    const incluir = f => { if (!funcoes.includes(f)) funcoes.push(f); };
    unidades.forEach(u => configDe(u + ':' + ministerio).funcoes.forEach(incluir));
    unidades.forEach(u => membros[u].forEach(m => separar(m.funcao).forEach(incluir)));
    const linha = (nome, filtro) => ({ nome, un: Object.fromEntries(unidades.map(u => [u, { pessoas: membros[u].filter(filtro) }])) });
    const linhas = funcoes.map(f => linha(f, m => separar(m.funcao).includes(f)));
    const sem = linha('Sem função', m => !separar(m.funcao).length);
    return unidades.some(u => sem.un[u].pessoas.length) ? linhas.concat({ ...sem, resto: true }) : linhas;
  }

  /** Próximo culto da área e as respostas da equipe dele. O culto do Frontline vale para as duas unidades; no mesmo dia, o da unidade vem antes. */
  function proximoCulto(escalas, area, hoje) {
    const areaDe = x => chaveNormalizada(x.departamento || 'LOUVOR'), geral = 'FRONTLINE:' + ministerioDe(area);
    const e = escalas.filter(x => x.data >= hoje && tipoEvento(x.titulo) === 'CULTO' && [area, geral].includes(areaDe(x)))
      .sort((a, b) => a.data.localeCompare(b.data) || (areaDe(b) === area) - (areaDe(a) === area))[0];
    if (!e) return null;
    let conf = {};
    try { conf = JSON.parse(e.confirmacoes || '{}') || {}; } catch (x) { /* resposta com defeito conta como sem resposta */ }
    const nomes = equipeDe(e).map(p => p.nome).filter((n, i, t) => t.findIndex(x => nomeIgual(x, n)) === i);
    const r = { data: e.data, total: nomes.length, sim: 0, nao: 0, pend: 0 };
    if (areaDe(e) !== area) r.frontline = true;
    nomes.forEach(n => {
      const k = Object.keys(conf).find(c => nomeIgual(c, n));
      r[conf[k] === 'CONFIRMADO' ? 'sim' : conf[k] === 'RECUSADO' ? 'nao' : 'pend']++;
    });
    return r;
  }

  const diaMes = d => d.split('-').reverse().slice(0, 2).join('/');

  /** Barrinha e texto das respostas: vai, não vai e sem resposta. */
  function respostasHtml(p) {
    if (!p || !p.total) return '';
    const partes = [['sim', plural(p.sim, 'vai', 'vão')], ['nao', plural(p.nao, 'não vai', 'não vão')], ['pend', `${p.pend} sem resposta`]].filter(([k]) => p[k]);
    return `<span class="pan-resp" aria-hidden="true">${partes.map(([k]) => `<i class="${k}" style="flex-grow:${p[k]}"></i>`).join('')}</span>`
      + `<span class="pan-resp-txt">${partes.map(([, t]) => t).join(' · ')}</span>`;
  }

  /** Selo com a resposta de uma pessoa: o mesmo na equipe da escala e no painel do pastor. */
  function seloResposta(r) {
    const [classe, icone, texto] = { CONFIRMADO: ['sim', 'check', 'Vai'], RECUSADO: ['nao', 'times', 'Não vai'] }[r] || ['pend', 'clock', 'Sem resposta'];
    return `<span class="selo-resp ${classe}"><i class="fas fa-${icone}" aria-hidden="true"></i> ${texto}</span>`;
  }

  const MESES = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro'];
  const SEMANA = ['domingo', 'segunda', 'terça', 'quarta', 'quinta', 'sexta', 'sábado'];
  const diaPorExtenso = data => { const d = new Date(data + 'T12:00'); return `${SEMANA[d.getDay()]}, ${d.getDate()} de ${MESES[d.getMonth()]}`; };
  const areaDaEscala = e => chaveNormalizada(e.departamento || 'LOUVOR');
  const cultosDa = (escalas, unidade) => escalas.filter(e => e.data && tipoEvento(e.titulo) === 'CULTO'
    && (unidade === 'FRONTLINE' || [unidade, 'FRONTLINE'].includes(unidadeDe(areaDaEscala(e)))));

  /** Tudo do culto, de todos os ministérios. Junta pelo dia e pela unidade: cada líder escreve o título do seu jeito. O do Frontline vale para as duas. */
  function reunirCulto(escalas, data, unidade) {
    const delas = cultosDa(escalas, unidade).filter(e => e.data === data);
    const ordem = UNIDADES.flatMap(u => u.ministerios.map(m => u.chave + ':' + m.chave));
    const areas = delas.map(e => {
      const pessoas = [];
      equipeDe(e).forEach(p => {
        const ja = pessoas.find(x => nomeIgual(x.nome, p.nome));
        if (ja) ja.funcoes.push(p.funcao); else pessoas.push({ nome: p.nome, funcoes: [p.funcao].filter(Boolean), resposta: respostaNaEscala(e, p.nome) });
      });
      return { chave: areaDaEscala(e), titulo: tituloLimpo(e.titulo), pessoas };
    }).sort((a, b) => ordem.indexOf(a.chave) - ordem.indexOf(b.chave));
    const louvor = delas.filter(e => ministerioDe(areaDaEscala(e)) === 'LOUVOR'), musicas = [];
    louvor.flatMap(e => String(e.repertorio || '').split('\n')).map(l => l.trim()).filter(Boolean).forEach(l => {
      const [, titulo, tom] = l.match(/^(.+?)\s*\(([^()]*)\)$/) || [, l, ''];
      if (!musicas.some(x => nomeIgual(x.titulo, titulo))) musicas.push({ titulo, tom });
    });
    // Só o Frontline marcou: o culto é dele
    const dona = areas.every(a => unidadeDe(a.chave) === 'FRONTLINE') ? 'FRONTLINE' : unidade;
    const u = UNIDADES.find(x => x.chave === dona), tem = new Set(areas.map(a => ministerioDe(a.chave)));
    return { data, unidade: dona, nome: u.nome, titulo: tituloLimpo((louvor[0] || delas[0] || {}).titulo), musicas, areas,
      sem: u.ministerios.filter(m => !tem.has(m.chave)).map(m => m.nome) };
  }

  /** O próximo culto da unidade; na tela do Frontline, o da Be One e o da Base (o que é dos dois sai uma vez só). */
  function proximosCultos(escalas, unidade, hoje) {
    const cultos = (unidade === 'FRONTLINE' ? ['BEONE', 'BASE'] : [unidade]).flatMap(u => {
      const datas = cultosDa(escalas, u).map(e => e.data).filter(d => d >= hoje).sort();
      return datas.length ? [reunirCulto(escalas, datas[0], u)] : [];
    });
    return cultos.filter((c, i) => c.unidade !== 'FRONTLINE' || cultos.findIndex(x => x.unidade === 'FRONTLINE' && x.data === c.data) === i)
      .sort((x, y) => x.data.localeCompare(y.data));
  }

  /** Lista dos próximos cultos (Início das unidades e do Frontline). */
  const proximosCultosHtml = (escalas, unidade, hoje, louvores) => proximosCultos(escalas, unidade, hoje).map(c => cultoHtml(c, { louvores })).join('')
    || '<p class="culto-nota">Nenhum culto marcado ainda. Quando um ministério montar a escala, ele aparece aqui.</p>';

  function musicasHtml(musicas, louvores) {
    if (!musicas.length) return '<p class="culto-nota">O Louvor ainda não definiu as músicas.</p>';
    return `<ol class="culto-musicas">${musicas.map(({ titulo, tom }) => {
      const l = (louvores || []).find(x => nomeIgual(x.titulo, titulo)) || {};
      const dados = [tom && 'Tom ' + tom, l.bpm && l.bpm + ' BPM', l.compasso].filter(Boolean).join(' · ');
      const links = [['Letra', l.linkLetra], ['Multitrack', l.linkVs], ['YouTube', l.linkYoutube]].map(([nome, url]) => [nome, linkExterno(url)]).filter(([, url]) => url)
        .map(([nome, url]) => `<a href="${esc(url)}" target="_blank" rel="noopener" aria-label="${nome} de ${esc(titulo)}, abre em outra aba">${nome}</a>`);
      if (!linkExterno(l.linkLetra)) links.unshift('<span>Sem letra</span>');
      return `<li><div><b>${esc(titulo)}</b>${dados ? `<small>${esc(dados)}</small>` : ''}</div><div class="culto-links">${links.join('')}</div></li>`;
    }).join('')}</ol>`;
  }

  /** menosArea: numa janela que já mostra essa área, ela não se repete (e as músicas também não, se for o Louvor). */
  function cultoHtml(c, { louvores, menosArea, semTitulo = !!menosArea } = {}) {
    const areas = c.areas.filter(a => a.chave !== menosArea), variasUnidades = new Set(c.areas.map(a => unidadeDe(a.chave))).size > 1;
    const linhas = areas.map(a => {
      const k = configDe(a.chave), n = r => a.pessoas.filter(p => p.resposta === r).length, sim = n('CONFIRMADO'), nao = n('RECUSADO'), sem = n('PENDENTE');
      const repetida = c.areas.filter(x => x.chave === a.chave).length > 1;
      const nome = `<b><i class="fas ${esc(k.icone)}" aria-hidden="true"></i>${esc(k.nome)}${variasUnidades ? ' ' + esc(k.unidadeNome) : ''}${repetida ? ' · ' + esc(a.titulo) : ''}</b>`;
      if (!a.pessoas.length) return `<div class="culto-area">${nome}<span class="falta">Falta montar a equipe</span></div>`;
      const estado = [`${a.pessoas.length} na equipe`, sim && plural(sim, 'vai', 'vão'), nao && plural(nao, 'não vai', 'não vão'), sem && `${sem} sem resposta`].filter(Boolean).join(' · ');
      return `<details class="culto-area"><summary>${nome}<span>${estado}</span><i class="fas fa-chevron-down" aria-hidden="true"></i></summary><ul>${a.pessoas.map(p =>
        `<li><div><b>${esc(p.nome)}</b>${p.funcoes.length ? `<small>${esc(p.funcoes.join(', '))}</small>` : ''}</div>${seloResposta(p.resposta)}</li>`).join('')}</ul></details>`;
    }).join('');
    const h = semTitulo ? 'h3' : 'h4', parte = t => `<${h} class="culto-parte">${t}</${h}>`; // na janela, o título dela já é o h2
    const musicas = menosArea && ministerioDe(menosArea) === 'LOUVOR' ? '' : `${parte('Músicas')}${musicasHtml(c.musicas, louvores)}`;
    return `<div class="culto">${semTitulo ? '' : `<h3 class="culto-titulo">${esc(c.titulo)}</h3><p class="culto-dia">${esc(c.nome)} · ${diaPorExtenso(c.data)}</p>`}${musicas}`
      + `${parte(menosArea ? 'Outros ministérios' : 'Ministérios')}${linhas}${c.sem.length ? `<p class="culto-nota">Sem escala neste dia: ${esc(c.sem.join(', '))}.</p>` : ''}</div>`;
  }

  /**
   * dados: { titulo, unidades: [{chave, nome, marca}], membros: {BEONE: [...]}, soLideram, porMinisterio,
   *          linhas: [{ nome, icone, resto, un: { BEONE: { pessoas, area, proximo } } }] }  (un sem a unidade = não existe lá)
   */
  function montarPanorama(el, dados) {
    const { unidades, linhas } = dados, varias = unidades.length > 1;
    const maior = Math.max(1, ...linhas.flatMap(l => Object.values(l.un).map(v => v.pessoas.length)));
    const total = dividir(dados.membros);
    let modo = varias ? 'JUNTOS' : unidades[0].chave;

    const escalaTxt = v => v.proximo ? `${diaMes(v.proximo.data)} · ${v.proximo.frontline ? 'Frontline' : v.proximo.total + ' na escala'}` : 'sem escala';
    const nomes = v => v.pessoas.map(m => m.nome).sort((a, b) => a.localeCompare(b)).map(esc).join(', ') || 'Ninguém ainda.';

    function barra(l, u, rotulo) {
      const v = l.un[u.chave];
      const nome = rotulo ? `<span class="pan-rot">${esc(u.nome)}</span>` : '';
      if (!v) return `<span class="pan-barra">${nome}<span class="pan-nao">não tem este ministério</span></span>`;
      const n = v.pessoas.length;
      return `<span class="pan-barra">${nome}<span class="pan-trilho"><i class="cor-${u.chave}" style="--p:${n / maior}"></i>`
        + (n || l.resto ? `<b>${n}</b>` : '<b class="falta">ninguém</b>') + '</span>'
        + (dados.porMinisterio ? `<span class="pan-escala${v.proximo ? '' : ' falta'}">${escalaTxt(v)}</span>` : '') + '</span>';
    }

    // Na visão Frontline, o total da linha conta uma vez só quem está nas duas unidades
    function totalDaLinha(l) {
      if (Object.keys(l.un).length < 2) return '';
      const d = dividir(Object.fromEntries(Object.entries(l.un).map(([u, v]) => [u, v.pessoas])));
      return d.total ? `<small>${plural(d.total, 'pessoa', 'pessoas')}${d.duas ? ` · ${d.duas} nas duas` : ''}</small>` : '';
    }

    function linhaHtml(l, i, us) {
      const detalhe = us.filter(u => l.un[u.chave]).map(u => {
        const v = l.un[u.chave];
        return `<div class="pan-det">${us.length > 1 ? `<strong>${esc(u.nome)}</strong>` : ''}<p>${nomes(v)}</p>`
          + (v.proximo ? `<p class="pan-prox">Próximo culto${v.proximo.frontline ? ' (Frontline)' : ''}: ${diaMes(v.proximo.data)} ${respostasHtml(v.proximo)}</p>` : '')
          + (v.area ? `<a href="inicio.html" data-area="${esc(v.area)}">Abrir ${esc(u.nome)} · ${esc(l.nome)}</a>` : '') + '</div>';
      }).join('');
      return `<li><button type="button" class="pan-linha" aria-expanded="false" aria-controls="pan-d${i}">
        <span class="pan-nome">${l.icone ? `<i class="fas ${l.icone}" aria-hidden="true"></i>` : ''}${esc(l.nome)}${us.length > 1 ? totalDaLinha(l) : ''}</span>
        <span class="pan-barras">${us.map(u => barra(l, u, us.length > 1)).join('')}</span>
        <i class="fas fa-chevron-down pan-seta" aria-hidden="true"></i></button>
        <div class="pan-detalhe" id="pan-d${i}" hidden>${detalhe}</div></li>`;
    }

    // O que pede atenção, em palavras: é o que o líder precisa resolver
    function aviso(us) {
      const faltas = linhas.filter(l => !l.resto).flatMap(l => us
        .filter(u => l.un[u.chave] && (dados.porMinisterio ? !l.un[u.chave].proximo : !l.un[u.chave].pessoas.length))
        .map(u => esc(l.nome) + (us.length > 1 ? ` (${esc(u.nome)})` : '')));
      if (!faltas.length) return `<p class="pan-aviso ok"><i class="fas fa-check-circle" aria-hidden="true"></i><span>${dados.porMinisterio ? 'Todos os ministérios têm escala marcada.' : 'Todas as funções têm alguém.'}</span></p>`;
      const mostra = faltas.slice(0, 4).join(', ') + (faltas.length > 4 ? ` e mais ${faltas.length - 4}` : '');
      return `<p class="pan-aviso"><i class="fas fa-exclamation-circle" aria-hidden="true"></i><span><b>${dados.porMinisterio ? 'Sem próxima escala' : 'Sem ninguém'}:</b> ${mostra}</span></p>`;
    }

    const nota = () => dados.soLideram ? `<p class="pan-nota">Mais ${plural(dados.soLideram, 'pessoa que só lidera', 'pessoas que só lideram')} pelo Frontline, sem função nas unidades.</p>` : '';

    function juntos() {
      const [a, b] = unidades;
      const partes = [['cor-' + a.chave, 'Só ' + a.nome, total.so[a.chave]], ['cor-DUAS', 'Nas duas', total.duas], ['cor-' + b.chave, 'Só ' + b.nome, total.so[b.chave]]];
      return `<div class="pan-resumo"><p class="pan-total"><b>${total.total}</b> ${total.total === 1 ? 'pessoa' : 'pessoas'}</p>
        <div><div class="pan-divisao" role="img" aria-label="${partes.map(p => `${esc(p[1])}: ${p[2]}`).join(', ')}">${partes.filter(p => p[2]).map(p => `<i class="${p[0]}" style="flex-grow:${p[2]}"></i>`).join('')}</div>
        <ul class="pan-legenda">${partes.map(p => `<li><i class="${p[0]}" aria-hidden="true"></i>${esc(p[1])} <b>${p[2]}</b></li>`).join('')}</ul></div></div>`
        + nota() + aviso(unidades) + `<ul class="pan-linhas">${linhas.map((l, i) => linhaHtml(l, i, unidades)).join('')}</ul>`;
    }

    function separado(u) {
      const n = total.em[u.chave], outra = unidades.find(x => x !== u);
      return `<div class="pan-marca ${u.marca}"><div class="pan-marca-cab"><span class="pan-logo">${esc(u.nome)}</span>
        <p class="pan-total"><b>${n}</b> ${n === 1 ? 'pessoa' : 'pessoas'}${outra && total.duas ? `<small>${total.duas} também ${total.duas === 1 ? 'serve' : 'servem'} ${outra.chave === 'BASE' ? 'na Base' : 'no Be One'}</small>` : ''}</p></div>
        ${varias ? '' : nota()}${aviso([u])}<ul class="pan-linhas">${linhas.filter(l => l.un[u.chave] && (!l.resto || l.un[u.chave].pessoas.length)).map((l, i) => linhaHtml(l, i, [u])).join('')}</ul></div>`;
    }

    function desenhar() {
      const u = unidades.find(x => x.chave === modo);
      el.querySelectorAll('.pan-modos button').forEach(b => b.setAttribute('aria-pressed', b.dataset.modo === modo));
      const corpo = el.querySelector('.pan-corpo');
      corpo.innerHTML = u ? separado(u) : juntos();
      corpo.querySelectorAll('.pan-linha').forEach(b => b.onclick = () => {
        const abrir = b.getAttribute('aria-expanded') !== 'true';
        b.setAttribute('aria-expanded', abrir);
        b.nextElementSibling.hidden = !abrir;
      });
      corpo.querySelectorAll('a[data-area]').forEach(a => a.onclick = ev => {
        ev.preventDefault();
        localStorage.setItem('departamentoAtual', a.dataset.area);
        localStorage.setItem('corAtual', configDe(a.dataset.area).cor);
        location.href = 'inicio.html';
      });
    }

    el.classList.add('pan');
    el.innerHTML = `<div class="pan-cab"><h2>${esc(dados.titulo)}</h2>${varias ? `<div class="pan-modos" role="group" aria-label="Ver as unidades">
      <span class="pan-marcador" aria-hidden="true"></span><button type="button" data-modo="JUNTOS">Frontline</button>${unidades.map(u => `<button type="button" data-modo="${u.chave}">${esc(u.nome)}</button>`).join('')}</div>` : ''}</div><div class="pan-corpo"></div>`;
    const botoes = [...el.querySelectorAll('.pan-modos button')], marcador = el.querySelector('.pan-marcador');
    const moverMarcador = () => {
      const b = botoes.find(x => x.dataset.modo === modo);
      marcador.style.width = b.offsetWidth + 'px';
      marcador.style.translate = b.offsetLeft + 'px 0';
    };
    botoes.forEach((b, i) => b.onclick = () => {
      const antes = botoes.findIndex(x => x.dataset.modo === modo);
      if (i === antes) return;
      modo = b.dataset.modo;
      desenhar();
      moverMarcador();
      entrar(i > antes ? 1 : -1);
    });
    desenhar();
    if (varias) new ResizeObserver(moverMarcador).observe(el.querySelector('.pan-modos')); // gira a tela, carrega a fonte

    // A tela entra pelo lado do botão tocado e as barras crescem; o conteúdo já está pronto, a animação só acompanha
    function entrar(lado) {
      const calmo = matchMedia('(prefers-reduced-motion: reduce)').matches, easing = 'cubic-bezier(.16,1,.3,1)';
      const corpo = el.querySelector('.pan-corpo');
      corpo.getAnimations().forEach(a => a.cancel());
      corpo.animate([{ opacity: 0, transform: calmo ? 'none' : `translateX(${lado * 48}px)` }, { opacity: 1, transform: 'none' }], { duration: calmo ? 150 : 380, easing });
      if (!calmo) corpo.querySelectorAll('.pan-trilho i').forEach((b, i) =>
        b.animate([{ transform: 'scaleX(0)' }, { transform: 'scaleX(1)' }], { duration: 450, delay: Math.min(60 + i * 20, 220), easing, fill: 'backwards' }));
    }
  }

  Object.assign(window, { servem, semRepetir, dividir, linhasPorFuncao, proximoCulto, respostasHtml, seloResposta, montarPanorama, reunirCulto, proximosCultos, proximosCultosHtml, cultoHtml });
})();
