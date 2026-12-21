// Rodar: node frontline-tech/src/test/js/novidades.test.js
const assert = require('assert'), fs = require('fs'), path = require('path'), vm = require('vm');
const window = {}, lista = campo => u => (u[campo] || '').split(',').filter(Boolean);
vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/novidades.js'), 'utf8'), vm.createContext({
  window, localStorage: { getItem: () => null }, lideranca: lista('liderDe'), gestao: lista('gestorDe'), lideraUnidade: lista('liderDaUnidade') }));
const ver = u => window.novidadesDe(u), tem = u => ver(u).some(n => n.itens.some(i => i.lider));
const datas = Array.from(ver({ cargo: 'PASTOR' }), n => n.data);
assert.deepStrictEqual(datas, [...new Set(datas)].sort().reverse()); // uma por dia, a mais recente primeiro: a faixa depende disso
assert.ok(datas.every(d => /^\d{4}-\d\d-\d\d$/.test(d)));
assert.ok(!tem({ cargo: 'MEMBRO' }));
for (const u of [{ cargo: 'LIDER' }, { cargo: 'PASTOR' }, { cargo: 'MEMBRO', gestorDe: 'BASE' }]) assert.ok(tem(u));
console.log('ok');
