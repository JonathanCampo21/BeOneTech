// Rodar: node frontline-tech/src/test/js/compromissos.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const min = [{ chave: 'LOUVOR', nome: 'Louvor', icone: '', funcoes: ['Vocal'] }];
const ctx = vm.createContext({ UNIDADES: ['FRONTLINE', 'BEONE', 'BASE'].map(chave => ({ chave, nome: chave, ministerios: min })) });
ctx.window = ctx;
for (const f of ['unidades-helpers.js', 'compromissos.js'])
  vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/', f), 'utf8'), ctx);

const evento = (id, data, titulo, area, equipe = '') => ({ id, data, titulo, departamento: area + ':LOUVOR', equipe });
const escalas = [
  evento(1, '2026-12-20', 'Culto', 'BASE', 'Lia (Vocal)'),
  evento(2, '2026-12-18', '[LIDERANÇA] Metas', 'BEONE'),
  evento(3, '2026-12-18', '[LIDERANÇA] Metas', 'FRONTLINE'),
  evento(4, '2026-12-19', '[LIDERANÇA] Só Base', 'BASE'),
  evento(5, '2026-12-21', 'Culto Frontline', 'FRONTLINE', 'Ana (Vocal)'),
];
const ids = (user, area) => Array.from(ctx.agruparCompromissos(escalas, user, area), g => Array.from(g, e => e.id));
const lia = { nome: 'Lia', cargo: 'LIDER', liderDe: 'FRONTLINE:LOUVOR' };
// reunião nos dois níveis: ela responde só a que é dela; a da Base aparece só dentro da Base, para saber
assert.deepStrictEqual(ids(lia, 'FRONTLINE:LOUVOR'), [[3], [1]]);
assert.deepStrictEqual(ids(lia, 'BASE:LOUVOR'), [[3], [4], [1]]);
assert.deepStrictEqual(ids({ nome: 'Ana', cargo: 'MEMBRO' }, 'BASE:LOUVOR'), [[5]]);
assert.deepStrictEqual(ids({ nome: 'P', cargo: 'PASTOR' }, 'FRONTLINE:LOUVOR'), [[3, 2], [4]]);

// Um título por mês, só quando pedido; devolve quantos esperam a resposta
const ana = { nome: 'Ana', cargo: 'MEMBRO' }, lista = {}, resumo = {};
const dela = ctx.agruparCompromissos([evento(6, '2026-12-21', 'A', 'BASE', 'Ana (Vocal)'), evento(7, '2026-12-28', 'B', 'BASE', 'Ana (Vocal)'),
  { ...evento(8, '2027-01-04', 'C', 'BASE', 'Ana (Vocal)'), confirmacoes: '{"Ana":"CONFIRMADO"}' }], ana, 'BASE:LOUVOR');
assert.strictEqual(ctx.mostrarCompromissos(lista, resumo, dela, { user: ana, porMes: true }), 2);
assert.deepStrictEqual(lista.innerHTML.match(/class="mes">[^<]+/g).map(x => x.split('>')[1]), ['Dezembro', 'Janeiro']);
ctx.mostrarCompromissos(lista, resumo, dela, { user: ana });
assert.ok(!lista.innerHTML.includes('class="mes"'));

// Reunião que a própria líder conduz: cartão igual aos outros, sem pedir resposta
assert.strictEqual(ctx.mostrarCompromissos(lista, resumo, [[evento(9, '2026-12-26', '[LIDERADOS] Reunião, 17h30', 'FRONTLINE', 'Ana (Vocal)')]], { user: lia }), 0);
assert.ok(lista.innerHTML.includes('Você conduz') && lista.innerHTML.includes('Ver detalhes') && !lista.innerHTML.includes('data-resposta'));

console.log('ok');
