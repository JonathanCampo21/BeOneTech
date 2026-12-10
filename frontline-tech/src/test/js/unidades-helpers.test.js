// Rodar: node frontline-tech/src/test/js/unidades-helpers.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const m = (chave, funcoes = ['A']) => ({ chave, nome: chave, icone: 'fa-x', funcoes });
const window = {
  UNIDADES: [
    { chave: 'FRONTLINE', nome: 'Frontline', marca: 'marca-frontline',
      ministerios: ['LOUVOR', 'COMUNICAÇÃO', 'KIDS', 'TECNICA'].map(c => m(c, [])) },
    { chave: 'BEONE', nome: 'Be One', marca: 'marca-beone', ministerios: [m('LOUVOR'), m('COMUNICAÇÃO'), m('KIDS')] },
    { chave: 'BASE', nome: 'Base', marca: 'marca-base', ministerios: [m('LOUVOR'), m('COMUNICAÇÃO'), m('TECNICA')] },
  ],
};
const ctx = vm.createContext({ window });
vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/unidades-helpers.js'), 'utf8'), ctx);
const h = ctx.window;

// chaves antigas (sem unidade) continuam valendo como Be One
assert.strictEqual(h.chaveNormalizada('LOUVOR'), 'BEONE:LOUVOR');
assert.strictEqual(h.chaveNormalizada('MIDIA'), 'BEONE:COMUNICAÇÃO');
assert.strictEqual(h.chaveNormalizada(' base:louvor '), 'BASE:LOUVOR');
assert.strictEqual(h.chaveNormalizada(null), '');
assert.strictEqual(h.chaveNormalizada(''), '');
assert.strictEqual(h.unidadeDe('BASE:TECNICA'), 'BASE');
assert.strictEqual(h.ministerioDe('BASE:TECNICA'), 'TECNICA');

// liderança: igualdade exata, nunca includes() em texto
assert.strictEqual(h.ehLiderDe({ liderDe: 'BASE:LOUVOR' }, 'BEONE:LOUVOR'), false);
assert.strictEqual(h.ehLiderDe({ liderDe: 'LOUVOR, MIDIA' }, 'BEONE:COMUNICAÇÃO'), true);
assert.strictEqual(h.ehLiderDe({ liderDe: 'FRONTLINE:LOUVOR' }, 'BASE:LOUVOR'), true);
assert.strictEqual(h.ehLiderDe({ liderDe: 'FRONTLINE:KIDS' }, 'BASE:KIDS'), false);
assert.strictEqual(h.ehLiderDe({ cargo: 'PASTOR', liderDe: '' }, 'BASE:TECNICA'), true);
assert.strictEqual(h.ehLiderDe({}, 'BEONE:LOUVOR'), false);

// cards do Portal
assert.deepStrictEqual(h.cardsDoPortal({ departamentos: [], liderDe: 'FRONTLINE:LOUVOR' }),
  ['FRONTLINE:LOUVOR', 'BEONE:LOUVOR', 'BASE:LOUVOR']);
assert.deepStrictEqual(h.cardsDoPortal({ departamentos: ['BASE:LOUVOR'] }), ['BASE:LOUVOR']);
assert.deepStrictEqual(h.cardsDoPortal({ departamentos: ['LOUVOR'] }), ['BEONE:LOUVOR']);
assert.deepStrictEqual(h.cardsDoPortal({ departamentos: [], liderDe: 'FRONTLINE:TECNICA' }),
  ['FRONTLINE:TECNICA', 'BASE:TECNICA']);
assert.strictEqual(h.cardsDoPortal({ cargo: 'DEV' }).length, 4 + 3 + 3);

// config de chave desconhecida não quebra a página
const x = h.configDe('BEONE:XYZ');
assert.strictEqual(x.funcoes.length, 0);
assert.strictEqual(x.marca, 'marca-frontline');
assert.strictEqual(x.nome, 'XYZ');
const y = h.configDe('LOUVOR');
assert.strictEqual(y.chave, 'BEONE:LOUVOR');
assert.strictEqual(y.unidadeNome, 'Be One');
assert.strictEqual(y.marca, 'marca-beone');
assert.deepStrictEqual(y.funcoes, ['A']);

console.log('ok');
