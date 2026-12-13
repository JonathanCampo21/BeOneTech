// Pendências da próxima escala de uma unidade, para o post-it da tela Frontline. Funções puras.
(function () {
  const DIAS = ['domingo', 'segunda', 'terça', 'quarta', 'quinta', 'sexta', 'sábado'];
  const norm = s => String(s || '').trim().toLowerCase();
  const semParenteses = linha => (linha.includes('(') ? linha.slice(0, linha.lastIndexOf('(')) : linha).trim();
  const linhas = s => String(s || '').split('\n').map(x => x.trim()).filter(Boolean);

  function diaDaSemana(data) {
    const [a, m, d] = String(data || '').split('-').map(Number);
    return a ? DIAS[new Date(a, m - 1, d).getDay()] : '';
  }

  /** escala: {departamento, data, equipe "Nome (Função)" por linha, repertorio}; devolve frases curtas. */
  function pendencias(escala, funcoesDoMinisterio, indisponiveis, louvores) {
    if (!escala) return [];
    const dia = diaDaSemana(escala.data);
    const unidade = window.configDe(escala.departamento).unidadeNome;
    const equipe = linhas(escala.equipe).map(l => {
      const i = l.lastIndexOf('(');
      return { nome: semParenteses(l), funcao: i >= 0 ? l.slice(i + 1, l.lastIndexOf(')')).trim() : '' };
    });
    // Ordem: quem não pode ir, música sem cifra e, por último, função sem ninguém (a mais comum)
    const avisos = [];
    equipe.forEach(p => {
      if ((indisponiveis || []).some(x => norm(x.nomeMembro) === norm(p.nome) && x.data === escala.data))
        avisos.push(`${p.nome.split(' ')[0]} não pode ${dia}`);
    });

    if (window.ministerioDe(escala.departamento) === 'LOUVOR') {
      const semCifra = linhas(escala.repertorio).map(semParenteses).filter(t => {
        const l = (louvores || []).find(x => norm(x.titulo) === norm(t));
        return !l || !String(l.linkCifra || '').trim();
      }).length;
      if (semCifra) avisos.push(`${semCifra} ${semCifra === 1 ? 'música' : 'músicas'} sem cifra`);
    }

    (funcoesDoMinisterio || []).forEach(f => {
      if (!equipe.some(p => p.funcao.split(',').map(norm).includes(norm(f)))) avisos.push(`falta ${f} ${unidade === 'Frontline' ? 'no' : 'na'} ${unidade} ${dia}`);
    });
    return avisos;
  }

  function resumoPendencias(avisos, max = 3) {
    if (avisos.length <= max) return avisos;
    const resto = avisos.length - max;
    return avisos.slice(0, max).concat(`+${resto} ${resto === 1 ? 'pendência' : 'pendências'}`);
  }

  Object.assign(window, { pendencias, resumoPendencias, diaDaSemana });
})();
