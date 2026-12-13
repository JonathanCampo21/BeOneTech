// Só as fontes das marcas podem aparecer: nada da fonte antiga nem da padrão do navegador
const fs = require('fs'), path = require('path'), assert = require('assert');
const R = path.join(__dirname, '../../main/resources');
const MARCAS = ['archivo', 'archivo expandido', 'archivo bold', 'anton', 'bricolage grotesque', 'permanent marker', 'font awesome 6 free', 'bricolage', 'archivo-500', 'archivo-800', 'archivo-expandido-900', 'bricolage-500', 'bricolage-800'];
const IGUAL = /^(inherit|initial|var\(.*|sans-serif|system-ui|cursive)$/;
for (const pasta of ['static', 'templates']) {
    for (const f of fs.readdirSync(path.join(R, pasta)).filter(n => /\.(html|css|js)$/.test(n))) {
        const t = fs.readFileSync(path.join(R, pasta, f), 'utf8');
        assert(!/urbanist|fonts\.googleapis/i.test(t), `${f}: fonte antiga ou de fora`);
        for (const [, lista] of t.matchAll(/font-family:\s*([^;}\n]+)/g))
            for (const nome of lista.split(',').map(n => n.trim().replace(/["']/g, '').toLowerCase()).filter(Boolean))
                assert(IGUAL.test(nome) || /^[)]|--/.test(nome) || MARCAS.includes(nome), `${f}: fonte fora das marcas: ${nome}`);
        if (pasta === 'static' && f.endsWith('.html') && !['acordando.html', 'admin.html'].includes(f))
            assert(t.includes('marcas.css'), `${f}: sem marcas.css`);
    }
}
assert(/:where\(button, input[^)]*\) \{ font-family: inherit; \}/.test(fs.readFileSync(path.join(R, 'static/marcas.css'), 'utf8')), 'botões e campos precisam herdar a fonte');
console.log('ok');
