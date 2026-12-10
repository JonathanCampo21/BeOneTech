// Rodar: node frontline-tech/src/test/js/unidades-helpers.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const m = (chave, funcoes = ['A']) => ({ chave, nome: chave, icone: 'fa-x', funcoes });
const window = {
  UNIDADES: [
    { chave: 'FRONTLINE', nome: 'Frontline', marca: 'marca-frontline', cor: '#2546e0',
      ministerios: ['LOUVOR', 'COMUNICAÇÃO', 'KIDS', 'TECNICA'].map(c => m(c, [])) },
    { chave: 'BEONE', nome: 'Be One', marca: 'marca-beone', cor: '#f6d77a', ministerios: [m('LOUVOR'), m('COMUNICAÇÃO'), m('KIDS')] },
    { chave: 'BASE', nome: 'Base', marca: 'marca-base', cor: '#ff6fd0', ministerios: [m('LOUVOR'), m('COMUNICAÇÃO'), m('TECNICA')] },
  ],
};
const ctx = vm.createContext({ window });
vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/unidades-helpers.js'), 'utf8'), ctx);
const h = ctx.window;

// chaves antigas (sem unidade) continuam valendo como Be One
assert.strictEqual(h.chaveNormalizada('LOUVOR'), 'BEONE:LOUVOR');
assert.strictEqual(h.chaveNormalizada('MIDIA'), 'BEONE:COMUNICAÇÃO');
assert.strictEqual(h.chaveNormalizada(' base:louvor '), 'BASE:LOUVOR');
assert.strictEqual(h.chaveNormalizada('BEONE:27'), 'BEONE:27+'); // "+" perdido num endereço sem codificação
assert.strictEqual(h.chaveNormalizada('27 '), 'BEONE:27+');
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
// convidado (vitrine) vê tudo, mas não lidera nada
assert.strictEqual(h.cardsDoPortal({ cargo: 'CONVIDADO' }).length, 10);
assert.strictEqual(h.ehLiderDe({ cargo: 'CONVIDADO' }, 'BEONE:LOUVOR'), false);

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
assert.strictEqual(y.cor, '#f6d77a');
assert.strictEqual(h.configDe('BASE:TECNICA').cor, '#ff6fd0');

// todos os ministérios das unidades (sem o Frontline), para buscas gerais
assert.deepStrictEqual(Array.from(h.ministeriosDasUnidades()),
  ['BEONE:LOUVOR', 'BEONE:COMUNICAÇÃO', 'BEONE:KIDS', 'BASE:LOUVOR', 'BASE:COMUNICAÇÃO', 'BASE:TECNICA']);

// tipo do evento pelo título: reunião de liderança, reunião com a equipe ou culto/escala
assert.strictEqual(h.tipoEvento('[LIDERANÇA] Alinhamento'), 'LIDERANCA');
assert.strictEqual(h.tipoEvento('[EQUIPE] Ensaio geral'), 'EQUIPE');
assert.strictEqual(h.tipoEvento('Culto de Sábado'), 'CULTO');
assert.strictEqual(h.tipoEvento(null), 'CULTO');
assert.strictEqual(h.tituloLimpo('[EQUIPE]  Ensaio geral '), 'Ensaio geral');
assert.strictEqual(h.tituloLimpo('[LIDERANÇA] Alinhamento'), 'Alinhamento');
assert.strictEqual(h.tituloLimpo(''), 'Sem título');

console.log('ok');
