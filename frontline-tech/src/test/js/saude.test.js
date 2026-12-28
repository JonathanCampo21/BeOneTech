// Rodar: node frontline-tech/src/test/js/saude.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const m = chave => ({ chave, nome: chave, icone: 'fa-x', funcoes: [] });
const window = { UNIDADES: [
  { chave: 'FRONTLINE', nome: 'Frontline', ministerios: [m('SALT'), m('LOUVOR')] },
  { chave: 'BEONE', nome: 'Be One', ministerios: [m('SALT'), m('LOUVOR')] },
  { chave: 'BASE', nome: 'Base', ministerios: [m('SALT'), m('LOUVOR')] },
] };
const guardado = {};
window.localStorage = { getItem: k => guardado[k] ?? null, setItem: (k, v) => { guardado[k] = v; }, removeItem: k => { delete guardado[k]; } };
const ctx = vm.createContext(window);
window.window = window;
['unidades-helpers.js', 'saude.js'].forEach(f => vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static', f), 'utf8'), ctx));

// Quem lança o Relatório do culto, e de qual unidade (o servidor confere de novo)
const de = u => window.unidadesDoRelatorio(u).join();
assert.strictEqual(de({ cargo: 'LIDER', liderDe: 'BEONE:SALT' }), 'BEONE');
assert.strictEqual(de({ cargo: 'LIDER', liderDe: 'FRONTLINE:SALT' }), 'BEONE,BASE');
assert.strictEqual(de({ cargo: 'LIDER', liderDaUnidade: 'BASE' }), 'BASE');
assert.strictEqual(de({ cargo: 'PASTOR' }), 'BEONE,BASE');
assert.strictEqual(de({ cargo: 'LIDER', liderDe: 'BEONE:LOUVOR' }), '');
assert.strictEqual(de({ cargo: 'MEMBRO', departamentos: ['BEONE:SALT'] }), '');
assert.strictEqual(de({ cargo: 'CONVIDADO' }), '');
window.guardarAreas('BASE');
assert.strictEqual(de({ cargo: 'PASTOR' }), 'BEONE'); // igreja sem a Base
window.guardarAreas('');

const n = (publico, antes) => ({ publico, antes, servindo: 5, furamPorCulto: 1.5, porVoluntario: 8 });
const saude = { situacao: 'ATENCAO', alertas: [{ nivel: 'ATENCAO', texto: 'Kids <b> sem líder' }], unidades: ['BEONE', 'BASE'],
  numeros: { FRONTLINE: n(165, 150), BEONE: n(100, 90), BASE: n(65, 60) }, semanas: [{ data: '2026-12-20', pessoas: { BEONE: 100, BASE: 65 } }],
  semLider: ['BEONE:LOUVOR', 'BASE:SALT'], ultimos: { BEONE: { data: '2026-12-26', pessoas: 132 } },
  furos: [{ area: 'BEONE:LOUVOR', quantos: 3 }], voluntarios: 10, parados: 2 };
const html = window.saudeHtml(saude);
assert(html.includes('Vai bem, com 1 atenção') && html.includes('eram 150') && html.includes('Lado a lado'));
assert(html.includes('pessoas por culto') && html.includes('<td>1,5</td>')); // furos em pessoas, não em porcentagem
assert(!html.includes('<b> sem')); // texto do banco nunca vira HTML

// Ministério sem líder: destaque próprio, por unidade; com todos cobertos, o quadro some
assert(html.includes('2 ministérios sem líder') && html.includes('LOUVOR</li>') && html.includes('SALT</li>'));
assert(!window.saudeHtml({ ...saude, semLider: [] }).includes('sem líder</h3>'));

// Sem relatório nenhum: diz isso, sem número inventado nem tabela de traços
const vazio = n(null, null), nova = { ...saude, situacao: 'JUNTANDO', alertas: [], semanas: [], ultimos: {}, furos: [], voluntarios: 0, parados: 0, numeros: { FRONTLINE: vazio, BEONE: vazio, BASE: vazio } };
const semDados = window.saudeHtml(nova);
assert(semDados.includes('Ainda juntando dados') && !semDados.includes('<table') && !/null|NaN|undefined/.test(semDados));

// O último culto de cada unidade aparece assim que é lançado; a que não lançou diz isso
assert(html.includes('Último culto') && html.includes('132') && html.includes('26/12') && html.includes('Ainda sem relatório'));

// Dias: futuro conta respostas; passado conta público e furos; a pessoa em duas funções conta uma vez
const p = (nome, situacao, funcao = 'Vocal') => ({ area: 'BEONE:LOUVOR', nome, funcao, situacao });
const dias = window.diasHtml([
  { data: '2027-01-02', pessoas: {}, equipe: [p('Ana', 'CONFIRMADO'), p('ana', 'CONFIRMADO', 'Violão'), p('Bia', 'PENDENTE')] },
  { data: '2026-12-26', pessoas: { BEONE: 120 }, equipe: [p('Ana', 'SERVIU'), p('<i>Leo', 'FUROU')] },
  { data: '2026-12-19', pessoas: {}, equipe: [p('Ana', 'SEM_RELATORIO')] },
], '2026-12-28', ['BEONE', 'BASE']);
assert(dias.includes('2 escalados') && dias.includes('1 vai · 1 sem resposta'));
assert(dias.includes('120 pessoas no culto') && dias.includes('1 serviu · 1 furou a escala'));
assert(dias.includes('ainda não foi lançado') && !dias.includes('<i>Leo'));

// Média de pessoas por culto: cada culto do Be One e da Base conta uma vez; sem relatório, nada
const media = (...pessoas) => window.mediaPorCulto({ semanas: pessoas.map(p => ({ pessoas: p })) });
assert.strictEqual(media({ BEONE: 100, BASE: 60 }, { BEONE: 110 }), 90);
assert.strictEqual(media({ BEONE: 52 }), 52);
assert.strictEqual(media(), null);

// Barra de pesquisa do Frontline Global
const ig = (id, nome, tipo, regionalId, estado, ...pastores) => ({ id, nome, tipo, regionalId, estado, pastores });
const todas = [ig(1, 'Atitude Petrópolis', 'REGIONAL', null, 'RJ', 'Zé Átila'), ig(2, 'Norte', 'FILHA', 1, 'RJ'), ig(3, 'Atitude Recife', 'REGIONAL', null, 'PE'), ig(4, 'Sul', 'FILHA', 3, null), ig(5, 'Solta', 'FILHA', null, 'SP')];
const acha = f => window.filtrarIgrejas(todas, f).map(i => i.id).join();
assert.strictEqual(acha({}), '1,2,3,4,5');
assert.strictEqual(acha({ busca: ' petropolis ' }), '1'); // sem acento
assert.strictEqual(acha({ busca: 'atila atitude' }), '1'); // pastor e nome, em qualquer ordem
assert.strictEqual(acha({ busca: 'rj' }), '1,2');
assert.strictEqual(acha({ tipo: 'FILHA' }), '2,4,5');
assert.strictEqual(acha({ regional: 1 }), '1,2');
assert.strictEqual(acha({ regional: 1, tipo: 'FILHA' }), '2');
assert.strictEqual(acha({ regiao: 'Sudeste' }), '1,2,5');
assert.strictEqual(acha({ regiao: 'Sudeste', regional: 3 }), '');
todas.forEach((i, n) => { i.saude = { situacao: n < 2 ? 'AJUDA' : 'BEM' }; });
assert.strictEqual(acha({ situacao: 'AJUDA' }), '1,2');
assert.strictEqual(acha({ situacao: 'BEM', tipo: 'REGIONAL' }), '3');
assert.strictEqual(Object.values(window.REGIOES).flat().length, 27);

console.log('ok');
