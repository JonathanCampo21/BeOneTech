// Rodar: node frontline-tech/src/test/js/frontline-pendencias.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const window = {
  UNIDADES: [
    { chave: 'BEONE', nome: 'Be One', marca: 'marca-beone', cor: '#f6d77a', ministerios: [] },
    { chave: 'BASE', nome: 'Base', marca: 'marca-base', cor: '#ff6fd0', ministerios: [] },
  ],
};
const ctx = vm.createContext({ window });
const dir = path.join(__dirname, '../../main/resources/static');
vm.runInContext(fs.readFileSync(path.join(dir, 'unidades-helpers.js'), 'utf8'), ctx);
vm.runInContext(fs.readFileSync(path.join(dir, 'frontline-pendencias.js'), 'utf8'), ctx);
const { pendencias, resumoPendencias } = ctx.window;
const lista = x => Array.from(x);

// 2026-12-11 é sexta-feira
const escala = {
  departamento: 'BASE:LOUVOR', data: '2026-12-11',
  equipe: 'Pedro Lima (Vocal)\nBia Nunes (Bateria)', repertorio: 'Aquieta (Tom G)\nNova Canção',
};
const louvores = [{ titulo: 'Aquieta', linkCifra: 'http://x' }, { titulo: 'Nova Canção', linkCifra: '' }];

// função do catálogo sem ninguém
assert.deepStrictEqual(lista(pendencias({ ...escala, repertorio: '' }, ['Vocal', 'Baixo', 'Bateria'], [], louvores)),
  ['falta Baixo na Base sexta']);
// pessoa com duas funções na mesma linha cobre as duas
assert.deepStrictEqual(lista(pendencias({ ...escala, equipe: 'Pedro Lima (Vocal, Baixo)', repertorio: '' }, ['Vocal', 'Baixo'], [], [])), []);
// pessoa escalada que marcou indisponível
assert.deepStrictEqual(lista(pendencias({ ...escala, repertorio: '' }, ['Vocal'], [{ nomeMembro: 'pedro lima', data: '2026-12-11' }], [])),
  ['Pedro não pode sexta']);
// indisponível em outra data não conta
assert.deepStrictEqual(lista(pendencias({ ...escala, repertorio: '' }, ['Vocal'], [{ nomeMembro: 'Pedro Lima', data: '2026-12-12' }], [])), []);
// Louvor: música sem cifra (sem link ou fora do repertório cadastrado)
assert.deepStrictEqual(lista(pendencias(escala, ['Vocal'], [], louvores)), ['1 música sem cifra']);
assert.deepStrictEqual(lista(pendencias(escala, ['Vocal'], [], [])), ['2 músicas sem cifra']);
// fora do Louvor, repertório não conta
assert.deepStrictEqual(lista(pendencias({ ...escala, departamento: 'BASE:TECNICA' }, ['Vocal'], [], [])), []);
// ordem: indisponível e cifra antes de função vazia
assert.deepStrictEqual(lista(pendencias(escala, ['Vocal', 'Baixo', 'Bateria'], [{ nomeMembro: 'Bia Nunes', data: '2026-12-11' }], [])),
  ['Bia não pode sexta', '2 músicas sem cifra', 'falta Baixo na Base sexta']);
// tudo certo
assert.deepStrictEqual(lista(pendencias({ ...escala, repertorio: 'Aquieta' }, ['Vocal', 'Bateria'], [], louvores)), []);
// sem escala: nada a avisar
assert.deepStrictEqual(lista(pendencias(null, ['Vocal'], [], [])), []);

// post-it mostra até 3 e resume o resto
assert.deepStrictEqual(lista(resumoPendencias(['a', 'b', 'c', 'd', 'e'])), ['a', 'b', 'c', '+2 pendências']);
assert.deepStrictEqual(lista(resumoPendencias(['a', 'b', 'c', 'd'])), ['a', 'b', 'c', '+1 pendência']);
assert.deepStrictEqual(lista(resumoPendencias(['a'])), ['a']);

console.log('ok');
