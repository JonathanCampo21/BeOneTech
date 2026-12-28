// Novidades do sistema: a lista (mais recente primeiro), a página novidades.html e a faixa que avisa ao abrir o sistema.
// A cada atualização que muda algo para as pessoas, entra um item no topo. "lideranca" só aparece para quem lidera.
// O arquivo abre sem login: aqui só vai o que pode ser público.
(function () {
  const NOVIDADES = [
    { data: '2026-12-28',
      todos: [
        ['O culto inteiro num lugar só', 'O Início mostra o próximo culto com as músicas e a equipe de todos os ministérios. Os detalhes da sua escala também.'],
        ['Músicas para a projeção', 'A Técnica vê quais louvores vão ser cantados no culto, com o link do YouTube quando tiver.'],
        ['Eventos da sede no calendário', 'O que a sede marca para o ano aparece no Início, em Escalas e no calendário do celular.'],
      ],
      lideranca: [
        ['Relatório do culto', 'Quem lidera o SALT lança quantas pessoas foram ao culto e quem furou a escala. Fica no menu do SALT.'],
        ['Como a igreja está', 'Na Visão geral, o pastor vê o público, quem está servindo e o que pede atenção, no Frontline, no Be One e na Base.'],
        ['Agenda com os cultos de todos', 'A Visão geral de cada ministério mostra também os cultos marcados pelos outros. Só quem marcou edita ou apaga.'],
      ] },
    { data: '2026-12-23',
      todos: [
        ['Trocar o nome não desfaz mais as escalas', 'Ao mudar o nome em Meu perfil, as suas escalas, respostas e ausências vão junto.'],
        ['Todas as suas funções na escala', 'Quem serve em duas funções no mesmo dia vê as duas nos detalhes, no Início.'],
        ['Links do repertório abrem mesmo sem https://', 'Cifra, letra, YouTube e multitrack funcionam do jeito que foram colados.'],
        ['Avisos com a cara do site', 'Os recados aparecem no pé da tela, na letra e na cor de cada área. Se algo der errado, o aviso fica até você fechar.'],
        ['Trocar de tela ficou mais suave', 'O menu fica parado e só o conteúdo muda. O cartão tocado cresce e vira a janela de detalhes.'],
      ],
      lideranca: [
        ['Cargo preservado ao dar uma senha', 'Escolher a pessoa em Usuários já mostra o cargo dela. Tirar a liderança de alguém pede confirmação.'],
        ['Avisos quando algo não salva', 'Escalas, repertório e Visão geral dizem o motivo e deixam tentar de novo.'],
        ['Desfazer', 'Apagou um louvor ou tirou alguém do ministério sem querer? O recado traz o botão Desfazer por alguns segundos.'],
      ] },
    { data: '2026-12-21',
      todos: [
        ['Novidades num lugar só', 'Quando o sistema mudar, um aviso aparece ao abrir. Esta página guarda tudo e também fica em Meu perfil.'],
      ],
      lideranca: [
        ['Quem foi chamado para a reunião', 'Cada ministério da pessoa fica numa linha, com Frontline, Be One e Base ao lado.'],
        ['Cadastrar liderança explica o que foi salvo', 'Quem lidera só no Be One ou só na Base não entra em “Quem lidera hoje”, e agora a tela diz isso.'],
      ] },
    { data: '2026-12-17',
      todos: [
        ['Direção de culto', 'Novo ministério no Be One e na Base.'],
        ['Funções atualizadas', 'SALT, JOIN, Kids e Técnica estão com a lista de funções revisada. A Técnica ganhou Câmera da transmissão.'],
        ['Meu perfil no menu', 'No Be One e na Base, o seu perfil abre direto pelo menu.'],
      ],
      lideranca: [
        ['Líder e Gestor do Be One e da Base', 'O Líder cuida de todos os ministérios da unidade. O Gestor monta escalas e cadastra pessoas neles.'],
        ['Visão geral mais limpa', 'Na lista de pessoas, cada ministério aparece numa linha.'],
      ] },
    { data: '2026-12-16',
      todos: [
        ['Escalas no seu calendário', 'Na tela Escalas, adicione as suas escalas e reuniões ao calendário do celular.'],
        ['Escala do culto numa página só', 'Equipe e repertório juntos, prontos para imprimir ou mandar no grupo.'],
      ],
      lideranca: [
        ['Planilha de presença', 'Na Visão geral, baixe em Excel quem foi, quem faltou e quem avisou, mês a mês.'],
        ['Falta ligada ao evento', 'A falta vale para o culto ou a reunião em que foi marcada, e não para o dia todo.'],
      ] },
    { data: '2026-12-14',
      todos: [
        ['Repertório separado da equipe', 'As músicas do dia têm um quadro próprio nos detalhes da escala.'],
        ['Quem vai e quem não vai', 'A resposta de cada pessoa aparece numa etiqueta colorida na equipe da escala.'],
        ['Página do Frontline para quem é de fora', 'O endereço principal do site mostra os horários, os eventos do ano e como chegar.'],
      ],
      lideranca: [
        ['Agenda do mês por dia', 'Os ministérios e as reuniões do mesmo dia aparecem juntos.'],
        ['Reunião por nível', 'O pastor escolhe quem chamar: a liderança do Frontline, do Be One ou da Base, todos os líderes ou todos os voluntários.'],
      ] },
    { data: '2026-12-13',
      todos: [
        ['Suas escalas e reuniões no Início', 'Tudo em que você está, de todos os ministérios. Responda “Vou” ou “Não vou” ali mesmo.'],
        ['Avisos no celular', 'Quem ativa fica sabendo quando entra numa escala ou reunião e recebe um lembrete na véspera.'],
      ],
      lideranca: [
        ['Escala montada por função', 'Ao escolher cada função, você vê quem pode naquele dia.'],
        ['Reunião com dia e hora', 'Se o dia ou a hora mudar, todos são avisados e confirmam de novo.'],
        ['Cadastrar liderança', 'Escolha quem lidera cada ministério pelo Frontline, só no Be One ou só na Base.'],
      ] },
    { data: '2026-12-10',
      todos: [
        ['Frontline, Be One e Base juntos', 'Um sistema só, cada unidade com o visual dela.'],
        ['Modo claro e escuro', 'Nas telas do Frontline, escolha no botão do canto. A escolha fica guardada no aparelho.'],
        ['O site como aplicativo', 'Dá para instalar na tela inicial do celular.'],
      ],
      lideranca: [
        ['Visão geral das unidades', 'Os totais do Be One e da Base, ministério por ministério.'],
      ] },
  ];

  const usuario = JSON.parse(localStorage.getItem('usuario') || 'null');
  const ehLideranca = u => ['LIDER', 'PASTOR', 'ADMIN', 'DEV'].includes(String(u.cargo).toUpperCase())
    || [lideranca(u), gestao(u), lideraUnidade(u)].some(x => x.length);
  /** As atualizações com algo para a pessoa: [{ data, itens: [{ titulo, texto, lider }] }] */
  const novidadesDe = u => NOVIDADES.map(n => ({ data: n.data, itens: [
    ...n.todos.map(([titulo, texto]) => ({ titulo, texto })),
    ...(ehLideranca(u) ? n.lideranca : []).map(([titulo, texto]) => ({ titulo, texto, lider: true })),
  ] })).filter(n => n.itens.length);

  // Cookie, e não localStorage, porque o Sair limpa o localStorage. Por pessoa: o aparelho pode ser de mais de uma
  const nomeCookie = u => 'novidades' + u.id;
  const jaViu = (u, data) => document.cookie.split('; ').some(c => c.startsWith(nomeCookie(u) + '=') && c.split('=')[1] >= data);
  const marcarVista = (u, data) => { document.cookie = `${nomeCookie(u)}=${data}; max-age=31536000; path=/; samesite=lax`; };

  window.novidadesDe = novidadesDe;
  if (!usuario) return;

  document.addEventListener('DOMContentLoaded', () => {
    const lista = novidadesDe(usuario), pagina = document.getElementById('novidades');
    if (!lista.length) return;
    if (pagina) {
      const dia = d => new Date(d + 'T12:00').toLocaleDateString('pt-BR', { day: 'numeric', month: 'long', year: 'numeric' });
      pagina.innerHTML = lista.map(n => `<section><h2><time datetime="${n.data}">${dia(n.data)}</time></h2><ul>`
        + n.itens.map(i => `<li><h3>${i.titulo}${i.lider ? ' <span class="para-lider">Liderança</span>' : ''}</h3><p>${i.texto}</p></li>`).join('') + '</ul></section>').join('');
      return marcarVista(usuario, lista[0].data);
    }
    const faixa = document.querySelector('[data-novidades]');
    if (!faixa || String(usuario.cargo).toUpperCase() === 'CONVIDADO' || jaViu(usuario, lista[0].data)) return;
    faixa.className = 'avisos novidades';
    faixa.setAttribute('role', 'region');
    faixa.setAttribute('aria-label', 'Novidades do sistema');
    faixa.innerHTML = `<i class="fas fa-bullhorn" aria-hidden="true"></i><p><b>O sistema foi atualizado.</b> Veja o que mudou.</p>
      <div class="avisos-botoes"><a class="avisos-ligar" href="novidades.html">Ver novidades</a><button type="button" class="leve">Fechar</button></div>`;
    faixa.querySelector('button').onclick = () => { marcarVista(usuario, lista[0].data); faixa.hidden = true; };
    faixa.hidden = false;
  });
})();
