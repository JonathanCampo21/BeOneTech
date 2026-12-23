// Avisos e perguntas têm a cara do site (notificar e perguntar, em ui.js): nada da caixa do navegador
const fs = require('fs'), path = require('path'), assert = require('assert');
const S = path.join(__dirname, '../../main/resources/static');
for (const f of fs.readdirSync(S).filter(n => /\.(html|js)$/.test(n))) {
    const t = fs.readFileSync(path.join(S, f), 'utf8');
    const achou = t.match(/(^|[^\w.])(window\.)?(alert|confirm|prompt)\(.*/m);
    assert(!achou, `${f}: caixa do navegador: ${achou && achou[0].trim().slice(0, 90)}`);
    // Sem o await, a pergunta seria sempre "sim"
    if (f !== 'ui.js') for (const [linha] of t.matchAll(/.*\bperguntar\(.*/g)) assert(/await perguntar\(/.test(linha), `${f}: perguntar sem await: ${linha.trim().slice(0, 90)}`);
    if (/\b(notificar|perguntar|mostrarJanela)\(/.test(t) && f.endsWith('.html')) assert(t.includes('src="ui.js"'), `${f}: sem ui.js`);
}
console.log('ok');
