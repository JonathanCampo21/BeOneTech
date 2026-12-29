// Funções de unidade e liderança. Servido junto com window.UNIDADES em /unidades.js.
(function () {
  const CHEFIA_GERAL = ['PASTOR', 'DEV', 'ADMIN'];
  const VEEM_TUDO = CHEFIA_GERAL.concat('CONVIDADO'); // convidado = vitrine só de leitura

  function chaveNormalizada(chave) {
    const c = String(chave || '').trim().toUpperCase();
    if (!c) return '';
    if (c === 'MIDIA') return 'BEONE:COMUNICAÇÃO';
    const k = c.includes(':') ? c : 'BEONE:' + c;
    return k.endsWith(':27') ? k + '+' : k; // "+" perdido num endereço sem codificação
  }
  const unidadeDe = chave => chaveNormalizada(chave).split(':')[0];
  const ministerioDe = chave => chaveNormalizada(chave).split(':').slice(1).join(':');

  // Cada igreja pode ter áreas desligadas ("BASE" ou "BEONE:KIDS"): UNIDADES fica só com as ligadas.
  // O Frontline segue as unidades: um ministério dele existe enquanto alguma delas o tiver
  const CATALOGO = window.UNIDADES || [];
  const areasDesligadas = () => (typeof localStorage === 'undefined' ? null : localStorage.getItem('areasDesligadas')) || '';
  function ligarAreas() {
    const fora = new Set(areasDesligadas().split(',').filter(Boolean));
    const sobra = CATALOGO.filter(u => !fora.has(u.chave)).map(u => ({ ...u, ministerios: u.ministerios.filter(m => !fora.has(u.chave + ':' + m.chave)) }));
    const nasUnidades = new Set(sobra.filter(u => u.chave !== 'FRONTLINE').flatMap(u => u.ministerios.map(m => m.chave)));
    window.UNIDADES = !fora.size ? CATALOGO : sobra.map(u => u.chave !== 'FRONTLINE' ? u : { ...u, ministerios: u.ministerios.filter(m => nasUnidades.has(m.chave)) });
  }
  const catalogoCompleto = () => CATALOGO; // só para o Dev escolher o que cada igreja tem
  const guardarAreas = lista => { localStorage.setItem('areasDesligadas', lista); ligarAreas(); };
  ligarAreas();

  // Toda resposta do servidor diz as áreas desligadas: se o Dev mudou, a tela recomeça já certa, sem precisar sair e entrar
  const buscar = window.fetch;
  if (buscar) window.fetch = async (...pedido) => {
    const r = await buscar.apply(window, pedido), novas = r.headers.get('X-Areas-Desligadas');
    if (novas !== null && decodeURIComponent(novas) !== areasDesligadas()) {
      guardarAreas(decodeURIComponent(novas));
      if (!/\/(login|igrejas)\.html$/.test(location.pathname)) location.reload(); // o login segue adiante sozinho; o cadastro não usa a lista
    }
    return r;
  };

  const unidade = u => window.UNIDADES.find(x => x.chave === u);
  const existe = chave => !!(unidade(unidadeDe(chave)) || { ministerios: [] }).ministerios
    .some(m => m.chave === ministerioDe(chave));

  function configDe(chave) {
    const c = chaveNormalizada(chave), u = CATALOGO.find(x => x.chave === unidadeDe(c)), min = ministerioDe(c);
    const m = u && u.ministerios.find(x => x.chave === min);
    if (!m) return { chave: c, unidade: unidadeDe(c), unidadeNome: u ? u.nome : '', marca: 'marca-frontline', cor: '#2546e0',
                     ministerio: min, nome: min, icone: 'fa-users', funcoes: [] };
    return { chave: c, unidade: u.chave, unidadeNome: u.nome, marca: u.marca, cor: u.cor,
             ministerio: min, nome: m.nome, icone: m.icone, funcoes: m.funcoes };
  }

  const lideranca = user => String((user && user.liderDe) || '').split(',').map(chaveNormalizada).filter(Boolean);

  function ehLiderDe(user, chave) {
    if (!user) return false;
    if (CHEFIA_GERAL.includes(user.cargo)) return true;
    const c = chaveNormalizada(chave), lid = lideranca(user);
    return lid.includes(c) || ((lid.includes('FRONTLINE:' + ministerioDe(c)) || ehLiderDaUnidade(user, c)) && existe(c));
  }

  // Líder e Gestor do Be One e da Base: a unidade inteira. O Líder cuida de todos os ministérios dela;
  // o Gestor monta e muda escalas e traz pessoas para eles, sem marcar reunião
  const unidadesDo = (user, campo) => String((user && user[campo]) || '').split(',').map(x => x.trim().toUpperCase()).filter(u => u !== 'FRONTLINE' && unidade(u));
  const gestao = user => unidadesDo(user, 'gestorDe');
  const lideraUnidade = user => unidadesDo(user, 'liderDaUnidade');
  const ehGestorDe = (user, chave) => gestao(user).includes(unidadeDe(chave));
  const ehLiderDaUnidade = (user, chave) => !!user && String(user.cargo).toUpperCase() === 'LIDER' && lideraUnidade(user).includes(unidadeDe(chave));

  function cardsDoPortal(user) {
    const todas = (window.UNIDADES || []).flatMap(u => u.ministerios.map(m => u.chave + ':' + m.chave));
    if (user && VEEM_TUDO.includes(user.cargo)) return todas;
    const meus = new Set(((user && user.departamentos) || []).map(chaveNormalizada));
    [...gestao(user), ...lideraUnidade(user)].forEach(u => todas.filter(c => unidadeDe(c) === u).forEach(c => meus.add(c)));
    lideranca(user).forEach(c => {
      meus.add(c);
      if (unidadeDe(c) === 'FRONTLINE') ['BEONE', 'BASE'].forEach(u => meus.add(u + ':' + ministerioDe(c)));
    });
    return todas.filter(c => meus.has(c));
  }

  /** Área em que a pessoa cai depois do login, ou null quando precisa escolher no Portal. */
  function areaDeEntrada(user) {
    const cards = cardsDoPortal(user);
    if (cards.length === 1) return cards[0];
    if (!user || user.cargo !== 'LIDER') return null;
    // Lidera um ministério só: cai nele, mesmo servindo em outros (que ficam no Portal)
    const lidera = cards.filter(c => lideranca(user).includes(c));
    return lidera.length === 1 && unidadeDe(lidera[0]) !== 'FRONTLINE' ? lidera[0] : null;
  }

  /** De quais unidades a pessoa lança o Relatório do culto: quem lidera o SALT delas e quem está acima. */
  const unidadesDoRelatorio = user => ['BEONE', 'BASE'].filter(u => user?.cargo !== 'CONVIDADO' && existe(u + ':SALT') && ehLiderDe(user, u + ':SALT'));

  const ministeriosDasUnidades = () => (window.UNIDADES || []).filter(u => u.chave !== 'FRONTLINE')
    .flatMap(u => u.ministerios.map(m => u.chave + ':' + m.chave));

  // Eventos são escalas; o título diz o tipo: "[LIDERANÇA] ..." (só líderes), "[EQUIPE] ..." (reunião com os convidados da equipe)
  // ou "[LIDERADOS] ..." (reunião que o líder do ministério marca com os liderados: acima dele, só o líder do Frontline vê)
  const prefixoDe = titulo => (String(titulo || '').match(/\[(LIDERANÇA|EQUIPE|LIDERADOS)\]/) || [''])[0].replace(/\]$/, '] ');
  const tipoEvento = titulo => ({ '[LIDERANÇA] ': 'LIDERANCA', '': 'CULTO' })[prefixoDe(titulo)] || 'EQUIPE';
  const tituloLimpo = titulo => String(titulo || '').replace(prefixoDe(titulo).trim(), '').trim() || 'Sem título';

  // A hora da reunião fica no fim do título ("Alinhamento, 19h30"): toda tela e todo aviso já mostram. No formulário ela tem campo próprio.
  const HORA_NO_FIM = /[\s,–-]+(?:[àa]s\s+)?([01]?\d|2[0-3])\s?(?:h(?:s|oras)?|:(?=\d))([0-5]\d)?h?$/i;
  const separarHora = titulo => {
    const t = String(titulo || '').trim(), m = t.match(HORA_NO_FIM);
    return m ? { assunto: t.slice(0, m.index), hora: `${m[1].padStart(2, '0')}:${m[2] || '00'}` } : { assunto: t, hora: '' };
  };
  const comHora = (assunto, hora) => {
    if (!hora) return assunto;
    const [h, min] = hora.split(':');
    return `${separarHora(assunto).assunto}, ${Number(h)}h${min === '00' ? '' : min}`;
  };

  // "José  Lima" = "jose lima": nome digitado e nome da ficha nem sempre batem letra por letra
  /** Texto de ficha, escala ou louvor dentro de HTML: "D'Ávila", aspas e < aparecem como foram escritos. */
  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
  /** Link colado num cadastro. Sem o https:// o navegador procuraria a página dentro do nosso site; o que não é endereço da web vira ''. */
  const linkExterno = url => {
    const u = String(url || '').trim();
    return /^https?:\/\//i.test(u) ? u : !u || /^[a-z][a-z\d+.-]*:(?!\d)/i.test(u) ? '' : 'https://' + u.replace(/^\/+/, '');
  };
  const nomeLimpo = s => String(s || '').normalize('NFD').replace(/\p{M}/gu, '').trim().replace(/\s+/g, ' ').toLowerCase();
  /** Região do país de cada estado, para achar igrejas. */
  const REGIOES = { Norte: ['AC', 'AM', 'AP', 'PA', 'RO', 'RR', 'TO'], Nordeste: ['AL', 'BA', 'CE', 'MA', 'PB', 'PE', 'PI', 'RN', 'SE'],
    'Centro-Oeste': ['DF', 'GO', 'MS', 'MT'], Sudeste: ['ES', 'MG', 'RJ', 'SP'], Sul: ['PR', 'RS', 'SC'] };
  const nomeIgual = (a, b) => !!nomeLimpo(a) && nomeLimpo(a) === nomeLimpo(b);
  /** Linhas "Nome (Função)" da equipe. */
  const equipeDe = escala => String((escala && escala.equipe) || '').split('\n').map(l => l.trim()).filter(Boolean).map(l => {
    const i = l.lastIndexOf('(');
    return { nome: (i > 0 ? l.slice(0, i) : l).trim(), funcao: i > 0 ? l.slice(i + 1, l.lastIndexOf(')')).trim() : '' };
  });
  const funcoesNoEvento = (user, escala) => equipeDe(escala).filter(p => nomeIgual(p.nome, user.nome)).map(p => p.funcao).filter(Boolean);
  const ehLiderFrontline = (membro, chave) => lideranca(membro).includes('FRONTLINE:' + ministerioDe(chave));

  /** O que o evento é para a pessoa: CONFIRMA (pede presença), LIDERA (cuida dele), CIENTE (só sabe) ou '' (não vê). */
  function papelNoEvento(user, escala) {
    if (String(user.cargo).toUpperCase() === 'DEV') return 'CIENTE'; // quem mantém o sistema não é chamado para nada
    const chave = chaveNormalizada(escala.departamento || 'LOUVOR'), tipo = tipoEvento(escala.titulo);
    const lidera = ehLiderDe(user, chave) || user.cargo === 'CONVIDADO';
    // Chama só quem lidera naquele nível; a reunião da unidade, o líder do Frontline só fica sabendo
    if (tipo === 'LIDERANCA') return lideranca(user).includes(chave) || VEEM_TUDO.includes(user.cargo) ? 'CONFIRMA' : lidera ? 'CIENTE' : '';
    if (equipeDe(escala).some(p => nomeIgual(p.nome, user.nome))) return 'CONFIRMA';
    if (tipo === 'EQUIPE') {
      if (lideranca(user).includes(chave)) return 'LIDERA';
      if (ehLiderFrontline(user, chave)) return 'CIENTE';
      if (ehLiderDaUnidade(user, chave)) return 'LIDERA';
      if (prefixoDe(escala.titulo) === '[LIDERADOS] ') return '';
    }
    return lidera ? 'LIDERA' : '';
  }

  /** CONFIRMADO, RECUSADO ou PENDENTE. */
  function respostaNaEscala(escala, nome) {
    let conf = {};
    try { conf = JSON.parse(escala.confirmacoes || '{}') || {}; } catch (e) { /* resposta com defeito conta como pendente */ }
    return conf[Object.keys(conf).find(n => nomeIgual(n, nome))] || 'PENDENTE';
  }

  /** Reunião de liderança não tem lista: são os líderes daquele nível, e quem já respondeu. */
  const chamadosLideranca = (membros, escala) => membros.filter(m => lideranca(m).includes(chaveNormalizada(escala.departamento))
    || respostaNaEscala(escala, m.nome) !== 'PENDENTE');

  /** Reunião marcada para várias áreas é um registro por área: devolve todos. A dos liderados é de cada líder, não se junta. */
  const mesmaReuniao = (escalas, e) => tipoEvento(e.titulo) === 'CULTO' || prefixoDe(e.titulo) === '[LIDERADOS] ' ? [e]
    : escalas.filter(x => x.data === e.data && x.titulo === e.titulo);

  /** Que nível a reunião chama: "Liderança Be One", "Liderança total", "Todos os voluntários"... */
  function nivelDaReuniao(registros) {
    const areas = registros.map(e => chaveNormalizada(e.departamento));
    const us = window.UNIDADES.filter(u => areas.some(a => unidadeDe(a) === u.chave)), nomes = us.map(u => u.nome).join(' e ');
    if (tipoEvento(registros[0].titulo) === 'LIDERANCA') return 'Liderança ' + (us.length === window.UNIDADES.length ? 'total' : nomes);
    if (areas.length === 1) return 'Equipe ' + configDe(areas[0]).nome;
    return ministeriosDasUnidades().every(a => areas.includes(a)) ? 'Todos os voluntários' : 'Voluntários ' + nomes;
  }

  /** "Liderança total · 8 pessoas: 3 vão, 1 não vai, 4 sem resposta" */
  function resumoDaReuniao(registros, pessoas) {
    const n = r => pessoas.filter(p => p.resposta === r).length, sim = n('CONFIRMADO'), nao = n('RECUSADO'), sem = sim + nao ? pessoas.length - sim - nao : 0;
    const partes = [sim && `${sim} ${sim === 1 ? 'vai' : 'vão'}`, nao && `${nao} não ${nao === 1 ? 'vai' : 'vão'}`, sem && `${sem} sem resposta`].filter(Boolean);
    return `${nivelDaReuniao(registros)} · ${pessoas.length} ${pessoas.length === 1 ? 'pessoa' : 'pessoas'}${partes.length ? ': ' + partes.join(', ') : pessoas.length ? ', ninguém respondeu ainda' : ''}`;
  }

  /** Um ministério por linha, com as unidades dele ao lado, cada uma na letra dela (Frontline primeiro). Estilos em marcas.css. */
  function linhasDeAreas(chaves) {
    const porMinisterio = new Map();
    [...chaves].sort((a, b) => (unidadeDe(b) === 'FRONTLINE') - (unidadeDe(a) === 'FRONTLINE'))
      .forEach(c => porMinisterio.set(configDe(c).nome, [...(porMinisterio.get(configDe(c).nome) || []), c]));
    return [...porMinisterio].map(([nome, dele]) => `<span class="linha-area"><span class="nome-area">${esc(nome)}</span>`
      + dele.map(c => `<span class="min-${esc(unidadeDe(c))}">${esc(configDe(c).unidadeNome)}</span>`).join('') + '</span>').join('');
  }

  /** Todos os chamados da reunião e a resposta. Na de liderança, com as áreas que cada um lidera nela (ou o cargo, para quem é da chefia). */
  function chamadosDaReuniao(membros, registros) {
    if (tipoEvento(registros[0].titulo) !== 'LIDERANCA') {
      const pessoas = {};
      registros.forEach(e => equipeDe(e).forEach(({ nome }) => {
        const p = pessoas[nomeLimpo(nome)] = pessoas[nomeLimpo(nome)] || { nome, papel: '', resposta: 'PENDENTE' };
        if (p.resposta === 'PENDENTE') p.resposta = respostaNaEscala(e, nome);
      }));
      return Object.values(pessoas).sort((a, b) => a.nome.localeCompare(b.nome));
    }
    const cargos = { PASTOR: 'Pastor', ADMIN: 'Administrador', DEV: 'Dev' }, areas = registros.map(e => chaveNormalizada(e.departamento));
    return membros.filter(m => registros.some(e => chamadosLideranca([m], e).length)).map(m => {
      const dele = areas.filter(a => lideranca(m).includes(a));
      return { nome: m.nome, areas: dele, papel: dele.length ? '' : cargos[String(m.cargo).toUpperCase()] || '',
               resposta: registros.map(e => respostaNaEscala(e, m.nome)).find(r => r !== 'PENDENTE') || 'PENDENTE' };
    });
  }

  /** Tem todas as funções do ministério. */
  function fazTudo(funcoes, chave) {
    const todas = configDe(chave).funcoes, dela = String(funcoes || '').split(',').map(f => f.trim());
    return todas.length > 1 && todas.every(f => dela.includes(f));
  }

  /**
   * Presença do mês para a planilha: uma linha por pessoa chamada, uma coluna por evento, os totais no fim.
   * Até hoje: Foi, Faltou (falta marcada no dia) ou Avisou que não ia; depois de hoje: Vai ou Sem resposta.
   * eventos: [{ data, titulo, escalas }], a mesma reunião em várias áreas num evento só. O Dev não aparece.
   */
  function planilhaDePresenca(eventos, membros, faltas, hoje) {
    const dev = new Set(membros.filter(m => String(m.cargo).toUpperCase() === 'DEV').map(m => nomeLimpo(m.nome)));
    const pessoas = {}, SITUACOES = ['Foi', 'Faltou', 'Avisou que não ia'];
    eventos.forEach((ev, i) => chamadosDaReuniao(membros, ev.escalas).forEach(p => {
      if (dev.has(nomeLimpo(p.nome))) return;
      const faltou = faltas.some(f => f.data === ev.data && nomeIgual(f.nomeMembro, p.nome)
        && (!f.escalaId || ev.escalas.some(e => e.id === f.escalaId))); // sem evento: vale o dia todo
      const situacao = p.resposta === 'RECUSADO' ? 'Avisou que não ia'
        : ev.data > hoje ? (p.resposta === 'CONFIRMADO' ? 'Vai' : 'Sem resposta') : faltou ? 'Faltou' : 'Foi';
      (pessoas[nomeLimpo(p.nome)] = pessoas[nomeLimpo(p.nome)] || { nome: p.nome, dias: [] }).dias[i] = situacao;
    }));
    return {
      colunas: ['Nome', ...eventos.map(ev => `${ev.data.slice(8, 10)}/${ev.data.slice(5, 7)} ${ev.titulo}`), ...SITUACOES],
      linhas: Object.values(pessoas).sort((a, b) => a.nome.localeCompare(b.nome))
        .map(p => [p.nome, ...eventos.map((_, i) => p.dias[i] || ''), ...SITUACOES.map(s => p.dias.filter(d => d === s).length)]),
    };
  }

  /**
   * "Frontline Global" logo abaixo do Início: o Dev e o pastor que ele marcou.
   * A marca pode mudar com o pastor já dentro do site: a ficha confirma.
   */
  async function itemGlobal(barra, usuario) {
      const cargo = String(usuario.cargo).toUpperCase();
      const mostrar = ve => {
          barra.querySelector('[data-global]')?.remove();
          if (ve) barra.querySelector('a').insertAdjacentHTML('afterend', '<a href="global.html" data-global><i class="fas fa-globe" aria-hidden="true"></i> <span>Frontline Global</span></a>');
      };
      mostrar(cargo === 'DEV' || cargo === 'PASTOR' && usuario.frontlineGlobal);
      itemAgenda(barra, usuario);
      if (cargo !== 'PASTOR') return;
      try {
          const r = await fetch('/api/membros/buscar-por-nome?nome=' + encodeURIComponent(usuario.nome), { headers: { Authorization: 'Bearer ' + localStorage.getItem('token') } });
          const ficha = r.ok ? await r.json() : null;
          if (!ficha || ficha.id !== usuario.id || !!ficha.frontlineGlobal === !!usuario.frontlineGlobal) return;
          localStorage.setItem('usuario', JSON.stringify({ ...JSON.parse(localStorage.getItem('usuario')), frontlineGlobal: ficha.frontlineGlobal }));
          mostrar(ficha.frontlineGlobal);
      } catch (e) { /* sem internet: fica como estava */ }
  }

  /** "Agenda global" no menu de quem o pastor da sede escolheu; o próprio pastor e o Dev entram pelo Frontline Global. */
  async function itemAgenda(barra, usuario) {
      if (['DEV', 'CONVIDADO'].includes(String(usuario.cargo).toUpperCase())) return;
      const mostrar = pode => {
          barra.querySelector('[data-agenda]')?.remove();
          if (pode) (barra.querySelector(':scope > a[href="inicio.html"]') || barra.querySelector('a'))
              .insertAdjacentHTML('afterend', '<a href="global.html#agenda" data-agenda><i class="fas fa-calendar-days" aria-hidden="true"></i> <span>Agenda global</span></a>');
      };
      mostrar(usuario.marcaAgenda);
      try {
          const r = await fetch('/api/agenda-global', { headers: { Authorization: 'Bearer ' + localStorage.getItem('token') } });
          if (!r.ok) return;
          const { podeEditar, podeDelegar } = await r.json(), pode = podeEditar && !podeDelegar;
          if (pode === !!usuario.marcaAgenda) return;
          localStorage.setItem('usuario', JSON.stringify({ ...JSON.parse(localStorage.getItem('usuario')), marcaAgenda: pode }));
          mostrar(pode);
      } catch (e) { /* sem internet: fica como estava */ }
  }

  // Barra lateral da liderança do Frontline nas telas da área (Escalas, Visão geral); estilos em marcas.css.
  // Sem área (cfg null): a Visão geral do Frontline inteiro, do pastor
  function montarBarraFrontline(barra, cfg, usuario) {
      const ministerio = cfg?.ministerio, daArea = cfg ? '?area=' + encodeURIComponent(cfg.chave) : '', pagina = location.pathname.split('/').pop();
      const link = (href, icone, texto, extra = '') => `<a href="${href}" ${extra}><i class="fas ${icone}" aria-hidden="true"></i> <span></span></a>`.replace('<span></span>', `<span>${String(texto).replace(/[&<>"]/g, '')}</span>`);
      const areas = cardsDoPortal(usuario).filter(c => unidadeDe(c) === 'FRONTLINE');
      const unidades = cfg ? UNIDADES.filter(u => u.chave !== 'FRONTLINE' && u.ministerios.some(m => m.chave === ministerio)) : [];
      barra.classList.add('barra-f');
      barra.innerHTML = `
          <div class="marca-f"><span class="f-marca" aria-hidden="true">F</span>frontline</div>
          <div class="quem"><strong></strong><span></span></div>
          ${link('frontline.html', 'fa-home', 'Início')}
          <p class="grupo">Áreas que você lidera</p>
          <nav aria-label="Áreas do Frontline">${areas.map(c => link('frontline.html#ministerio', configDe(c).icone, configDe(c).nome, `data-area="${c}"`)).join('')}</nav>
          <p class="grupo"></p>
          <nav aria-label="Telas desta área">
              ${link('painel_pastor.html' + daArea, 'fa-calendar-days', 'Visão geral')}
              ${cfg ? link('escalas.html', 'fa-calendar-plus', 'Escalas e reuniões') : ''}
              ${ministerio === 'SALT' && unidadesDoRelatorio(usuario).length ? link('relatorio.html', 'fa-clipboard-list', 'Relatório do culto') : ''}
              ${['ADMIN', 'DEV', 'PASTOR'].includes(String(usuario.cargo).toUpperCase()) ? link('lideranca_frontline.html' + daArea, 'fa-user-plus', 'Cadastrar liderança') : ''}
              ${unidades.map(u => link('inicio.html', 'fa-arrow-right', u.nome, `class="un-${u.chave.toLowerCase()}" data-area="${u.chave}:${ministerio}"`)).join('')}
          </nav>
          <p class="grupo">Geral</p>
          ${link('portal.html', 'fa-th-large', 'Portal')}
          ${link('perfil.html', 'fa-user', 'Meu perfil')}
          ${String(usuario.cargo).toUpperCase() === 'DEV' ? link('usuarios.html', 'fa-user-shield', 'Gestão de usuários') + link('igrejas.html', 'fa-church', 'Igrejas') : ''}
          <a href="javascript:void(0)" onclick="sairSistema()" class="btn-sair"><i class="fas fa-sign-out-alt" aria-hidden="true"></i> Sair</a>`;
      itemGlobal(barra, usuario);
      barra.querySelector('.quem strong').textContent = usuario.nome || '';
      barra.querySelector('.quem span').textContent = usuario.cargo || '';
      barra.querySelectorAll('.grupo')[1].textContent = cfg ? cfg.nome : 'Frontline';
      // Trocar de área ou de unidade muda a área aberta antes de ir
      barra.querySelectorAll('[data-area]').forEach(a => a.addEventListener('click', () => localStorage.setItem('departamentoAtual', a.dataset.area)));
      const atual = [...barra.querySelectorAll('nav a')].find(a => a.getAttribute('href').split('?')[0] === pagina);
      if (atual) { atual.classList.add('active'); atual.setAttribute('aria-current', 'page'); }
  }

  Object.assign(window, { esc, linkExterno, tipoEvento, tituloLimpo, prefixoDe, separarHora, comHora, nomeLimpo, nomeIgual, REGIOES, equipeDe, funcoesNoEvento, papelNoEvento, respostaNaEscala, chamadosLideranca, mesmaReuniao, linhasDeAreas, chamadosDaReuniao, nivelDaReuniao, resumoDaReuniao, fazTudo, ehLiderFrontline,
                          chaveNormalizada, unidadeDe, ministerioDe, configDe, existe, areasDesligadas, guardarAreas, catalogoCompleto, lideranca, ehLiderDe, gestao, ehGestorDe, lideraUnidade, ehLiderDaUnidade, cardsDoPortal, areaDeEntrada, ministeriosDasUnidades, unidadesDoRelatorio, itemGlobal, itemAgenda, montarBarraFrontline, planilhaDePresenca });
})();
