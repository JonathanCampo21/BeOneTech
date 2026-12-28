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

// depois do login: um ministério só (ou liderando um só) entra direto; senão escolhe no Portal
const entrada = (cargo, liderDe, ...departamentos) => h.areaDeEntrada({ cargo, liderDe, departamentos });
assert.strictEqual(entrada('MEMBRO', '', 'BEONE:LOUVOR'), 'BEONE:LOUVOR');
assert.strictEqual(entrada('MEMBRO', '', 'BEONE:LOUVOR', 'BEONE:KIDS'), null);
assert.strictEqual(entrada('LIDER', 'BEONE:LOUVOR', 'BEONE:LOUVOR'), 'BEONE:LOUVOR');
assert.strictEqual(entrada('LIDER', 'BEONE:LOUVOR', 'BEONE:LOUVOR', 'BASE:LOUVOR'), 'BEONE:LOUVOR');
assert.strictEqual(entrada('LIDER', 'BEONE:LOUVOR, BEONE:KIDS', 'BEONE:LOUVOR', 'BEONE:KIDS'), null);
assert.strictEqual(entrada('LIDER', 'BEONE:LOUVOR, BASE:LOUVOR', 'BEONE:LOUVOR', 'BASE:LOUVOR'), null);
assert.strictEqual(entrada('LIDER', 'FRONTLINE:LOUVOR', 'BEONE:LOUVOR', 'BASE:LOUVOR'), null);
assert.strictEqual(entrada('DEV', 'BEONE:LOUVOR', 'BEONE:LOUVOR'), null);
assert.strictEqual(entrada('MEMBRO', ''), null);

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

// reunião do líder com os liderados: é reunião de equipe, mas reservada (a chefia geral não vê)
assert.strictEqual(h.tipoEvento('[LIDERADOS] Alinhamento'), 'EQUIPE');
assert.strictEqual(h.tituloLimpo('[LIDERADOS] Alinhamento'), 'Alinhamento');
assert.strictEqual(h.prefixoDe('[LIDERADOS] Alinhamento'), '[LIDERADOS] ');
assert.strictEqual(h.prefixoDe('Culto'), '');

// papel da pessoa no evento
const culto = { titulo: 'Culto', departamento: 'BASE:LOUVOR', equipe: 'Ana Paula (Vocal)\nJosé  Lima (Baixo)\nJosé Lima (Violão)' };
const reserv = { titulo: '[LIDERADOS] Papo', departamento: 'BASE:LOUVOR', equipe: 'Ana Paula' };
const equipe = { titulo: '[EQUIPE] Ensaio', departamento: 'BASE:LOUVOR', equipe: 'Ana Paula' };
const lid = { titulo: '[LIDERANÇA] Metas', departamento: 'BASE:LOUVOR', equipe: '' };
const ana = { nome: 'ana paula', cargo: 'MEMBRO' }, liderBase = { nome: 'L', cargo: 'LIDER', liderDe: 'BASE:LOUVOR' };
const liderF = { nome: 'F', cargo: 'LIDER', liderDe: 'FRONTLINE:LOUVOR' }, pastor = { nome: 'P', cargo: 'PASTOR' };
assert.strictEqual(h.papelNoEvento(ana, culto), 'CONFIRMA');
assert.strictEqual(h.papelNoEvento({ nome: 'Ana', cargo: 'MEMBRO' }, culto), ''); // "Ana" não é "Ana Paula"
assert.strictEqual(h.papelNoEvento({ nome: 'Jose Lima', cargo: 'MEMBRO' }, culto), 'CONFIRMA'); // acento e espaço não atrapalham
assert.strictEqual(h.papelNoEvento(liderBase, culto), 'LIDERA');
assert.strictEqual(h.papelNoEvento(ana, reserv), 'CONFIRMA');
assert.strictEqual(h.papelNoEvento({ nome: 'Zé', cargo: 'MEMBRO' }, reserv), '');
assert.strictEqual(h.papelNoEvento(liderBase, reserv), 'LIDERA');
assert.strictEqual(h.papelNoEvento(liderF, reserv), 'CIENTE');
assert.strictEqual(h.papelNoEvento({ nome: 'K', cargo: 'LIDER', liderDe: 'FRONTLINE:KIDS' }, reserv), '');
assert.strictEqual(h.papelNoEvento(pastor, reserv), '');
assert.strictEqual(h.papelNoEvento(pastor, equipe), 'LIDERA');
assert.strictEqual(h.papelNoEvento(liderF, equipe), 'CIENTE');
assert.strictEqual(h.papelNoEvento(liderBase, lid), 'CONFIRMA');
assert.strictEqual(h.papelNoEvento(ana, lid), '');
// reunião de liderança: só confirma quem lidera naquele nível; a da unidade, o líder do Frontline só sabe
const lidF = { titulo: '[LIDERANÇA] Metas', departamento: 'FRONTLINE:LOUVOR', equipe: '', confirmacoes: '{"Antigo":"CONFIRMADO"}' };
assert.strictEqual(h.papelNoEvento(liderF, lid), 'CIENTE');
assert.strictEqual(h.papelNoEvento(liderF, lidF), 'CONFIRMA');
assert.strictEqual(h.papelNoEvento(liderBase, lidF), '');
assert.strictEqual(h.papelNoEvento({ nome: 'K', cargo: 'LIDER', liderDe: 'FRONTLINE:KIDS' }, lidF), '');
assert.strictEqual(h.papelNoEvento(pastor, lidF), 'CONFIRMA');
assert.deepStrictEqual(Array.from(h.chamadosLideranca([ana, liderBase, liderF, pastor, { nome: 'antigo', cargo: 'MEMBRO' }], lidF), m => m.nome), ['F', 'antigo']); // quem já respondeu continua na lista
assert.strictEqual(h.respostaNaEscala(lidF, 'ANTIGO'), 'CONFIRMADO');
assert.strictEqual(h.respostaNaEscala(lidF, 'F'), 'PENDENTE');
assert.strictEqual(h.respostaNaEscala({ confirmacoes: 'quebrado' }, 'F'), 'PENDENTE');
// reunião marcada para várias áreas: junta os registros e mostra todos os chamados, cada um com o que lidera nela
const regs = [lidF, { ...lidF, departamento: 'FRONTLINE:KIDS', confirmacoes: '{"K":"RECUSADO"}' }];
const tudo = [...regs, { ...lidF, data: '2026-12-25' }, culto];
assert.strictEqual(h.mesmaReuniao(tudo, regs[0]).length, 2);
assert.strictEqual(h.mesmaReuniao([reserv, { ...reserv }], reserv).length, 1); // a dos liderados é de cada líder
const gente = [{ nome: 'F', cargo: 'LIDER', liderDe: 'BEONE:LOUVOR, FRONTLINE:LOUVOR' }, { nome: 'K', cargo: 'LIDER', liderDe: 'FRONTLINE:KIDS' }, liderBase, { nome: 'antigo', cargo: 'DEV' }];
assert.deepStrictEqual(Array.from(h.chamadosDaReuniao(gente, regs), p => [p.nome, p.papel || p.areas, p.resposta].join('|')),
  ['F|FRONTLINE:LOUVOR|PENDENTE', 'K|FRONTLINE:KIDS|RECUSADO', 'antigo|Dev|CONFIRMADO']);
// um ministério por linha, com as unidades ao lado (Frontline primeiro)
const linhas = h.linhasDeAreas(['BEONE:LOUVOR', 'FRONTLINE:KIDS', 'FRONTLINE:LOUVOR']);
assert.strictEqual(linhas.split('class="linha-area"').length - 1, 2);
assert.ok(linhas.indexOf('min-FRONTLINE', linhas.indexOf('LOUVOR')) < linhas.indexOf('min-BEONE'));
assert.ok(!h.linhasDeAreas(['BEONE:<IMG>']).includes('<IMG>')); // nome estranho não vira HTML
// o nível chamado, em palavras, e a contagem das respostas
const em = (titulo, ...areas) => areas.map(departamento => ({ titulo, departamento, data: '2026-12-25', equipe: 'Ana (Vocal)\nBia' }));
const todasDasUnidades = Array.from(h.ministeriosDasUnidades());
const nomeU = c => window.UNIDADES.find(u => u.chave === c).nome;
assert.strictEqual(h.nivelDaReuniao(em('[LIDERANÇA] X', 'FRONTLINE:LOUVOR')), 'Liderança ' + nomeU('FRONTLINE'));
assert.strictEqual(h.nivelDaReuniao(em('[LIDERANÇA] X', 'BASE:LOUVOR')), 'Liderança ' + nomeU('BASE'));
assert.strictEqual(h.nivelDaReuniao(em('[LIDERANÇA] X', 'FRONTLINE:LOUVOR', 'BEONE:LOUVOR', 'BASE:LOUVOR')), 'Liderança total');
assert.strictEqual(h.nivelDaReuniao(em('[EQUIPE] X', ...todasDasUnidades)), 'Todos os voluntários');
assert.ok(h.nivelDaReuniao(em('[EQUIPE] X', todasDasUnidades[0])).startsWith('Equipe '));
const vol = em('[EQUIPE] X', ...todasDasUnidades); vol[1].confirmacoes = '{"ana":"CONFIRMADO"}';
const chamados = h.chamadosDaReuniao([], vol); // a mesma pessoa em várias áreas conta uma vez
assert.deepStrictEqual(Array.from(chamados, p => p.nome + '|' + p.resposta), ['Ana|CONFIRMADO', 'Bia|PENDENTE']);
assert.strictEqual(h.resumoDaReuniao(vol, chamados), 'Todos os voluntários · 2 pessoas: 1 vai, 1 sem resposta');
assert.ok(h.resumoDaReuniao(vol, [{ resposta: 'PENDENTE' }]).endsWith('1 pessoa, ninguém respondeu ainda'));
// culto do Frontline: quem está na escala confirma, o líder do Frontline cuida
const cultoF = { titulo: 'Culto Frontline', departamento: 'FRONTLINE:LOUVOR', equipe: 'Ana Paula (Vocal)' };
assert.strictEqual(h.papelNoEvento(ana, cultoF), 'CONFIRMA');
assert.strictEqual(h.papelNoEvento(liderF, cultoF), 'LIDERA');
assert.strictEqual(h.papelNoEvento(liderBase, cultoF), '');
assert.strictEqual(h.nomeIgual('', null), false);
assert.deepStrictEqual(Array.from(h.funcoesNoEvento({ nome: 'José Lima' }, culto)), ['Baixo', 'Violão']);

// faz tudo: todas as funções do catálogo (com uma função só não vale destaque)
window.UNIDADES[1].ministerios[0].funcoes = ['Vocal', 'Baixo'];
assert.strictEqual(h.fazTudo('Baixo, Vocal', 'BEONE:LOUVOR'), true);
assert.strictEqual(h.fazTudo('Baixo', 'BEONE:LOUVOR'), false);
assert.strictEqual(h.fazTudo('A', 'BASE:LOUVOR'), false);
assert.strictEqual(h.ehLiderFrontline(liderF, 'BASE:LOUVOR'), true);
assert.strictEqual(h.ehLiderFrontline(pastor, 'BASE:LOUVOR'), false);

// a hora da reunião mora no fim do título
const hora = t => { const { assunto, hora } = h.separarHora(t); return [assunto, hora]; };
assert.deepStrictEqual(hora('Alinhamento, 19h30'), ['Alinhamento', '19:30']);
assert.deepStrictEqual(hora('Alinhamento às 9h'), ['Alinhamento', '09:00']);
assert.deepStrictEqual(hora('Alinhamento 20:15'), ['Alinhamento', '20:15']);
assert.deepStrictEqual(hora('Ensaio do culto das 10h no salão'), ['Ensaio do culto das 10h no salão', '']);
assert.deepStrictEqual(hora('Metas 2027'), ['Metas 2027', '']);
assert.deepStrictEqual(hora('Sala 99h'), ['Sala 99h', '']);
assert.strictEqual(h.comHora('Alinhamento', '19:30'), 'Alinhamento, 19h30');
assert.strictEqual(h.comHora('Alinhamento, 19h', '09:00'), 'Alinhamento, 9h'); // digitou no assunto também: vale o campo
assert.strictEqual(h.comHora('Culto', ''), 'Culto');

// Quem mantém o sistema não é chamado para nada, nem a reunião de liderança
const devConta = { nome: 'Developer', cargo: 'DEV' };
assert.strictEqual(h.papelNoEvento(devConta, { titulo: '[LIDERANÇA] Geral, 20h', departamento: 'FRONTLINE:LOUVOR' }), 'CIENTE');
assert.strictEqual(h.papelNoEvento({ nome: 'Pr', cargo: 'PASTOR' }, { titulo: '[LIDERANÇA] Geral, 20h', departamento: 'FRONTLINE:LOUVOR' }), 'CONFIRMA');

// planilha de presença: uma linha por pessoa, uma coluna por evento do mês, os totais no fim; o Dev não aparece
const cultoDia = (data, equipe, confirmacoes) => ({ data, titulo: 'Culto', escalas: [{ titulo: 'Culto', departamento: 'BEONE:LOUVOR', data, equipe, confirmacoes }] });
const planilha = h.planilhaDePresenca([
  cultoDia('2026-12-06', 'Ana (Vocal)\nBia (Teclado)', '{"Bia":"RECUSADO"}'),
  cultoDia('2026-12-13', 'Ana (Vocal)\nCadu (Baixo)\nDev X (Som)', '{"Cadu":"CONFIRMADO"}'),
  cultoDia('2026-12-27', 'Ana (Vocal)\nCadu (Baixo)', '{"Ana":"CONFIRMADO"}'),
], [{ nome: 'Dev X', cargo: 'DEV' }], [{ nomeMembro: 'ana', data: '2026-12-13' }], '2026-12-16');
assert.strictEqual(JSON.stringify(planilha), JSON.stringify({
  colunas: ['Nome', '06/12 Culto', '13/12 Culto', '27/12 Culto', 'Foi', 'Faltou', 'Avisou que não ia'],
  linhas: [
    ['Ana', 'Foi', 'Faltou', 'Vai', 1, 1, 0],
    ['Bia', 'Avisou que não ia', '', '', 0, 0, 1],
    ['Cadu', '', 'Foi', 'Sem resposta', 1, 0, 0],
  ],
}));

// Falta ligada a um evento: no mesmo dia, só aquele evento conta como falta (o culto, não a reunião)
const doDia = [
  { data: '2026-12-13', titulo: 'Culto', escalas: [{ id: 1, titulo: 'Culto', departamento: 'BEONE:LOUVOR', data: '2026-12-13', equipe: 'Ana (Vocal)' }] },
  { data: '2026-12-13', titulo: 'Ensaio', escalas: [{ id: 2, titulo: '[EQUIPE] Ensaio', departamento: 'BEONE:LOUVOR', data: '2026-12-13', equipe: 'Ana' }] },
];
const linhasDe = faltas => JSON.stringify(h.planilhaDePresenca(doDia, [], faltas, '2026-12-16').linhas);
assert.strictEqual(linhasDe([{ nomeMembro: 'Ana', data: '2026-12-13', escalaId: 2 }]), JSON.stringify([['Ana', 'Foi', 'Faltou', 1, 1, 0]]));
assert.strictEqual(linhasDe([{ nomeMembro: 'Ana', data: '2026-12-13' }]), JSON.stringify([['Ana', 'Faltou', 'Faltou', 0, 2, 0]])); // falta antiga, sem evento: vale o dia todo, como antes

// link colado num cadastro: sem https:// ainda abre; o que não é endereço da web não vira link
assert.strictEqual(h.linkExterno(' youtu.be/abc '), 'https://youtu.be/abc');
assert.strictEqual(h.linkExterno('http://cifra.com/x'), 'http://cifra.com/x');
assert.strictEqual(h.linkExterno('site.com:8080/x'), 'https://site.com:8080/x');
for (const ruim of ['', null, 'javascript:alert(1)', ' JavaScript:alert(1)', 'data:text/html,x']) assert.strictEqual(h.linkExterno(ruim), '');
assert.strictEqual(h.esc(`<b>"D'Ávila"</b>`), '&#60;b&#62;&#34;D&#39;Ávila&#34;&#60;/b&#62;');

// área desligada na igreja: some das listas e do portal, em qualquer cargo; o nome dela continua legível
const guardado = {};
ctx.localStorage = { getItem: k => guardado[k] ?? null, setItem: (k, v) => { guardado[k] = v; } };
const areas = () => h.UNIDADES.flatMap(u => u.ministerios.map(x => u.chave + ':' + x.chave)).join(' ');
const todas = areas(), filha = { cargo: 'LIDER', departamentos: ['BASE:LOUVOR', 'BEONE:LOUVOR'], liderDe: 'FRONTLINE:LOUVOR', liderDaUnidade: 'BASE' };
h.guardarAreas('BASE,BEONE:KIDS');
assert.strictEqual(areas(), 'FRONTLINE:LOUVOR FRONTLINE:COMUNICAÇÃO BEONE:LOUVOR BEONE:COMUNICAÇÃO');
assert.strictEqual(h.cardsDoPortal({ cargo: 'PASTOR' }).join(' '), areas());
assert.strictEqual(h.cardsDoPortal(filha).join(' '), 'FRONTLINE:LOUVOR BEONE:LOUVOR');
assert.strictEqual(h.lideraUnidade(filha).length, 0);
assert.strictEqual(h.existe('BASE:LOUVOR'), false);
assert.strictEqual(h.configDe('BASE:LOUVOR').unidadeNome, 'Base');
assert.strictEqual(h.areasDesligadas(), 'BASE,BEONE:KIDS');
h.guardarAreas(''); // religada: volta tudo
assert.strictEqual(areas(), todas);
assert.strictEqual(h.lideraUnidade(filha).join(), 'BASE');

console.log('ok');
