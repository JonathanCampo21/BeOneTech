// Rodar: node frontline-tech/src/test/js/panorama.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const m = (chave, funcoes = []) => ({ chave, nome: chave, icone: 'fa-x', funcoes });
const window = { UNIDADES: [
  { chave: 'FRONTLINE', nome: 'Frontline', ministerios: [m('LOUVOR')] },
  { chave: 'BEONE', nome: 'Be One', ministerios: [m('LOUVOR', ['Vocal', 'Baixo'])] },
  { chave: 'BASE', nome: 'Base', ministerios: [m('LOUVOR', ['Vocal', 'Baixo'])] },
] };
window.window = window;
const ctx = vm.createContext(window);
['unidades-helpers.js', 'panorama.js'].forEach(f => vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static', f), 'utf8'), ctx));
const limpo = x => JSON.parse(JSON.stringify(x));

const ana = { id: 1, nome: 'Ana', funcao: 'Vocal, Baixo' }, bia = { id: 2, nome: 'Bia', funcao: 'Violino' }, caio = { id: 3, nome: 'Caio', funcao: '' };
const lider = { id: 4, nome: 'Lia', funcao: '', liderDe: 'FRONTLINE:LOUVOR' };

// quem só lidera pelo Frontline não conta como pessoa da unidade
assert.deepStrictEqual(limpo(window.servem([ana, lider], 'BEONE:LOUVOR')).map(p => p.id), [1]);
assert.strictEqual(window.servem([{ ...lider, funcao: 'Vocal' }], 'BEONE:LOUVOR').length, 1);

// a mesma pessoa com dois cadastros (acento, espaço) conta uma vez, com as funções somadas
const dobrado = window.servem([{ id: 8, nome: 'José', funcao: 'Vocal' }, { id: 9, nome: 'jose ', funcao: 'Vocal, Baixo' }], 'BEONE:LOUVOR');
assert.deepStrictEqual(limpo(dobrado), [{ id: 8, nome: 'José', funcao: 'Vocal, Baixo' }]);
assert.strictEqual(window.dividir({ BEONE: [{ id: 8, nome: 'José' }], BASE: [{ id: 9, nome: 'Jose' }] }).total, 1);

// quem está nas duas conta uma vez; repetido na mesma unidade (dois ministérios) também
assert.deepStrictEqual(limpo(window.dividir({ BEONE: [ana, ana, bia], BASE: [ana, caio] })),
  { total: 3, duas: 1, so: { BEONE: 1, BASE: 1 }, em: { BEONE: 2, BASE: 2 } });

// funções do catálogo, as antigas que sobraram na ficha e quem está sem função
const linhas = window.linhasPorFuncao('LOUVOR', { BEONE: [ana, bia], BASE: [caio] });
assert.deepStrictEqual(limpo(linhas.map(l => [l.nome, l.un.BEONE.pessoas.length, l.un.BASE.pessoas.length])),
  [['Vocal', 1, 0], ['Baixo', 1, 0], ['Violino', 1, 0], ['Sem função', 0, 1]]);

// próximo culto: o mais perto, só daquela área, sem reunião; pessoa com duas funções conta uma vez
const e = (data, titulo, departamento, confirmacoes) => ({ data, titulo, departamento, confirmacoes, equipe: 'Ana (Vocal)\nAna (Baixo)\nJosé (Vocal)\nBia (Vocal)' });
const prox = window.proximoCulto([e('2026-12-26', 'Culto', 'BEONE:LOUVOR'), e('2026-12-19', 'Culto', 'LOUVOR', '{"ana":"CONFIRMADO","Jose":"RECUSADO"}'),
  e('2026-12-18', '[EQUIPE] Ensaio', 'BEONE:LOUVOR'), e('2026-12-18', 'Culto', 'BASE:LOUVOR'), e('2026-12-01', 'Culto', 'BEONE:LOUVOR')], 'BEONE:LOUVOR', '2026-12-13');
assert.deepStrictEqual(limpo(prox), { data: '2026-12-19', total: 3, sim: 1, nao: 1, pend: 1 });
// culto do Frontline vale para as duas unidades, só no mesmo ministério; no mesmo dia, o da unidade vem antes
const geral = [e('2026-12-26', 'Culto', 'FRONTLINE:LOUVOR'), e('2026-12-20', 'Culto', 'FRONTLINE:JOIN'), e('2026-12-20', '[EQUIPE] Ensaio', 'FRONTLINE:LOUVOR')];
['BEONE:LOUVOR', 'BASE:LOUVOR'].forEach(a => assert.deepStrictEqual(limpo(window.proximoCulto(geral, a, '2026-12-13')), { data: '2026-12-26', total: 3, sim: 0, nao: 0, pend: 3, frontline: true }));
assert.strictEqual(window.proximoCulto(geral.concat(e('2026-12-26', 'Culto', 'BASE:LOUVOR')), 'BASE:LOUVOR', '2026-12-13').frontline, undefined);
assert.strictEqual(window.proximoCulto([], 'BEONE:LOUVOR', '2026-12-13'), null);
assert.strictEqual(window.proximoCulto([e('2026-12-19', 'Culto', 'BEONE:LOUVOR', 'x')], 'BEONE:LOUVOR', '2026-12-13').pend, 3);
console.log('ok');
