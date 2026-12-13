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

console.log('ok');
