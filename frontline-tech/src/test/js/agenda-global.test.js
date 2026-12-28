// Rodar: node frontline-tech/src/test/js/agenda-global.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const window = {};
window.window = window;
vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/agenda-global.js'), 'utf8'), vm.createContext(window));

const congresso = { id: 1, nome: 'Congresso', inicio: '2027-01-30', fim: '2027-02-02' }, vigilia = { id: 2, nome: 'Vigília', inicio: '2027-02-02', fim: '2027-02-02' };
const eventos = [congresso, vigilia], nomes = l => l.map(e => e.nome).join();

// O evento vale em todos os dias, do começo ao fim, mesmo virando o mês
assert.strictEqual(nomes(window.eventosEm(eventos, '2027-01-29')), '');
assert.strictEqual(nomes(window.eventosEm(eventos, '2027-01-31')), 'Congresso');
assert.strictEqual(nomes(window.eventosEm(eventos, '2027-02-02')), 'Congresso,Vigília');
assert.strictEqual(nomes(window.eventosEm(eventos, '2027-01')), 'Congresso');
assert.strictEqual(nomes(window.eventosEm(eventos, '2027-02')), 'Congresso,Vigília');
assert.strictEqual(nomes(window.eventosEm(eventos, '2027-03')), '');
assert.strictEqual(nomes(window.eventosEm([{ nome: 'Virada', inicio: '2027-12-31', fim: '2028-01-01' }], '2028')), 'Virada');

// Período por extenso
assert.strictEqual(window.periodo(vigilia), '2 de fevereiro');
assert.strictEqual(window.periodo(congresso), '30 de janeiro a 2 de fevereiro');
assert.strictEqual(window.periodo({ inicio: '2027-07-09', fim: '2027-07-11' }), '9 a 11 de julho');
assert.strictEqual(window.periodo({ inicio: '2027-12-31', fim: '2028-01-01' }), '31 de dezembro de 2027 a 1 de janeiro de 2028');

// O nome vem de quem digitou: nunca vira código na página
assert.ok(!window.eventosDaSedeHtml([{ ...vigilia, nome: '<img src=x>', detalhes: '<b>' }]).includes('<img'));
console.log('ok');
