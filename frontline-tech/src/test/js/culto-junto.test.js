// Rodar: node frontline-tech/src/test/js/culto-junto.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const m = (chave, nome) => ({ chave, nome, icone: 'fa-x', funcoes: [] });
const todos = [m('LOUVOR', 'Louvor'), m('TECNICA', 'Técnica'), m('SALT', 'SALT')];
const window = { UNIDADES: [
  { chave: 'FRONTLINE', nome: 'Frontline', ministerios: todos },
  { chave: 'BEONE', nome: 'Be One', ministerios: todos },
  { chave: 'BASE', nome: 'Base', ministerios: todos },
] };
window.window = window;
const ctx = vm.createContext(window);
['unidades-helpers.js', 'panorama.js'].forEach(f => vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static', f), 'utf8'), ctx));
const limpo = x => JSON.parse(JSON.stringify(x));

const e = (id, departamento, data, titulo, equipe = '', mais = {}) => ({ id, departamento, data, titulo, equipe, ...mais });
const sab = '2027-01-02', sex = '2027-01-01';
const escalas = [
  e(1, 'BEONE:LOUVOR', sab, 'Mountain Line', 'Ana (Vocal)\nBia (Baixo)\nAna (Violão)', { repertorio: 'Canção (Ao vivo) (G)\nSem tom', confirmacoes: '{"Ana":"CONFIRMADO"}' }),
  e(2, 'BEONE:TECNICA', sab, 'Be One', ''),
  e(3, 'BASE:LOUVOR', sab, 'Base', 'Caio (Vocal)', { repertorio: 'Da Base (A)' }),
  e(4, 'BEONE:SALT', sab, '[EQUIPE] Reunião', 'Duda (Recepção)'),
  e(5, 'BASE:LOUVOR', sex, 'Sexta', 'Caio (Vocal)'),
];

// o mesmo dia e a mesma unidade formam um culto, mesmo com títulos diferentes; reunião e outra unidade ficam fora
const c = limpo(window.reunirCulto(escalas, sab, 'BEONE'));
assert.deepStrictEqual(c.areas.map(a => a.chave), ['BEONE:LOUVOR', 'BEONE:TECNICA']);
assert.strictEqual(c.titulo, 'Mountain Line'); // o título é o do Louvor
assert.deepStrictEqual(c.sem, ['SALT']);
assert.deepStrictEqual(c.musicas, ['Canção (Ao vivo)', 'Sem tom']);
assert.deepStrictEqual(c.areas[0].pessoas, [{ nome: 'Ana', funcoes: ['Vocal', 'Violão'], resposta: 'CONFIRMADO' }, { nome: 'Bia', funcoes: ['Baixo'], resposta: 'PENDENTE' }]);

// o culto do Frontline vale para as duas unidades
const front = [e(9, 'FRONTLINE:LOUVOR', sab, 'Frontline Day', 'Lia (Vocal)', { repertorio: 'Uma (C)' })];
assert.deepStrictEqual(limpo(window.reunirCulto(front, sab, 'BASE')).areas.map(a => a.chave), ['FRONTLINE:LOUVOR']);

// próximos: um por unidade na tela do Frontline; o culto que é dos dois aparece uma vez só
assert.deepStrictEqual(limpo(window.proximosCultos(escalas, 'FRONTLINE', sex)).map(x => x.data), [sex, sab]);
assert.strictEqual(window.proximosCultos(front, 'FRONTLINE', sex).length, 1);
assert.deepStrictEqual(limpo(window.proximosCultos(escalas, 'BEONE', '2027-02-01')), []);

// música: só o nome e o YouTube de referência, se tiver (tom, BPM e o resto são do Louvor). Texto digitado não vira código
const louvores = [{ titulo: 'canção (ao vivo)', bpm: 72, linkLetra: 'letras.com/x', linkYoutube: 'youtu.be/x' }];
const html = window.cultoHtml(window.reunirCulto(escalas, sab, 'BEONE'), { louvores });
assert.ok(html.includes('href="https://youtu.be/x"') && html.includes('Sem tom'), html);
assert.strictEqual(html.split('<a ').length - 1, 1);
assert.ok(!/BPM|Tom G|letras\.com|Sem letra/.test(html), html);
assert.ok(html.includes('Falta montar a equipe') && html.includes('Sem escala neste dia: SALT'));
assert.ok(html.includes('2 na equipe') && html.includes('1 vai') && html.includes('1 sem resposta'));
const mau = [e(7, 'BEONE:LOUVOR', sab, '<b>x', '<i>Zé (Vocal)', { repertorio: '<u>y (C)' })];
assert.ok(!/<b>x|<i>Zé|<u>y/.test(window.cultoHtml(window.reunirCulto(mau, sab, 'BEONE'), { louvores: [] })));

// sem repertório ainda; e a área que já está aberta na janela não se repete
const vazio = window.cultoHtml(window.reunirCulto([escalas[1]], sab, 'BEONE'), { louvores });
assert.ok(vazio.includes('O Louvor ainda não definiu as músicas'));
const janela = window.cultoHtml(window.reunirCulto(escalas, sab, 'BEONE'), { louvores, menosArea: 'BEONE:LOUVOR' });
assert.ok(!janela.includes('Ana') && !janela.includes('Músicas') && janela.includes('Técnica'));
console.log('culto-junto: ok');
