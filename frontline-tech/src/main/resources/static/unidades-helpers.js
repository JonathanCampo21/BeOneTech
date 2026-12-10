// Funções de unidade e liderança. Servido junto com window.UNIDADES em /unidades.js.
(function () {
  const CHEFIA_GERAL = ['PASTOR', 'DEV', 'ADMIN'];

  function chaveNormalizada(chave) {
    const c = String(chave || '').trim().toUpperCase();
    if (!c) return '';
    if (c === 'MIDIA') return 'BEONE:COMUNICAÇÃO';
    return c.includes(':') ? c : 'BEONE:' + c;
  }
  const unidadeDe = chave => chaveNormalizada(chave).split(':')[0];
  const ministerioDe = chave => chaveNormalizada(chave).split(':').slice(1).join(':');

  const unidade = u => (window.UNIDADES || []).find(x => x.chave === u);
  const existe = chave => !!(unidade(unidadeDe(chave)) || { ministerios: [] }).ministerios
    .some(m => m.chave === ministerioDe(chave));

  function configDe(chave) {
    const c = chaveNormalizada(chave), u = unidade(unidadeDe(c)), min = ministerioDe(c);
    const m = u && u.ministerios.find(x => x.chave === min);
    if (!m) return { chave: c, unidade: unidadeDe(c), unidadeNome: u ? u.nome : '', marca: 'marca-frontline',
                     ministerio: min, nome: min, icone: 'fa-users', funcoes: [] };
    return { chave: c, unidade: u.chave, unidadeNome: u.nome, marca: u.marca,
             ministerio: min, nome: m.nome, icone: m.icone, funcoes: m.funcoes };
  }

  const lideranca = user => String((user && user.liderDe) || '').split(',').map(chaveNormalizada).filter(Boolean);

  function ehLiderDe(user, chave) {
    if (!user) return false;
    if (CHEFIA_GERAL.includes(user.cargo)) return true;
    const c = chaveNormalizada(chave), lid = lideranca(user);
    return lid.includes(c) || (lid.includes('FRONTLINE:' + ministerioDe(c)) && existe(c));
  }

  function cardsDoPortal(user) {
    const todas = (window.UNIDADES || []).flatMap(u => u.ministerios.map(m => u.chave + ':' + m.chave));
    if (user && CHEFIA_GERAL.includes(user.cargo)) return todas;
    const meus = new Set(((user && user.departamentos) || []).map(chaveNormalizada));
    lideranca(user).forEach(c => {
      meus.add(c);
      if (unidadeDe(c) === 'FRONTLINE') ['BEONE', 'BASE'].forEach(u => meus.add(u + ':' + ministerioDe(c)));
    });
    return todas.filter(c => meus.has(c));
  }

  Object.assign(window, { chaveNormalizada, unidadeDe, ministerioDe, configDe, lideranca, ehLiderDe, cardsDoPortal });
})();
