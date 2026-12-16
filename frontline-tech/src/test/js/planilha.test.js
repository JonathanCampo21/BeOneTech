// Rodar: node frontline-tech/src/test/js/planilha.test.js
// O .xlsx é um zip: confere o índice, a integridade (CRC) de cada parte e o conteúdo da folha
const assert = require('assert'), fs = require('fs'), path = require('path'), vm = require('vm'), zlib = require('zlib');
const window = {};
vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/planilha.js'), 'utf8'), vm.createContext({ window, TextEncoder }));
const b = Buffer.from(window.planilhaXlsx({
  titulo: 'Presença · Louvor', subtitulo: 'Dezembro de 2026',
  eventos: [{ data: '2026-12-06', titulo: 'Culto <de> domingo' }],
  linhas: [['=Ana & Bia', 'Foi', 1, 0, 0], ['Cadu', '', 0, 0, 0]],
}));
const fim = b.lastIndexOf(Buffer.from([0x50, 0x4b, 0x05, 0x06]));
assert.strictEqual(b.readUInt16LE(fim + 10), 6); // seis partes
const partes = {};
for (let o = 0; b.readUInt32LE(o) === 0x04034b50;) {
  const n = b.readUInt16LE(o + 26), tam = b.readUInt32LE(o + 18), nome = b.toString('utf8', o + 30, o + 30 + n), dados = b.subarray(o + 30 + n, o + 30 + n + tam);
  assert.strictEqual(zlib.crc32(dados), b.readUInt32LE(o + 14), nome);
  partes[nome] = dados.toString('utf8'); o += 30 + n + tam;
}
const folha = partes['xl/worksheets/sheet1.xml'];
assert.ok(folha.includes('Dom 06/12\nCulto &lt;de&gt; domingo')); // dia da semana certo e texto escapado
assert.ok(folha.includes('=Ana &amp; Bia') && !folha.includes('<f>')); // texto puro, nunca fórmula
assert.ok(folha.includes('<c r="F5" s="12"><v>1</v></c>')); // presença 100% de quem foi
assert.ok(folha.includes('<c r="F6" s="10"/>')); // sem evento passado: presença em branco
console.log('ok');
