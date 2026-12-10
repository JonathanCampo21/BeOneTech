# Frontline com unidades Be One e Base: plano de implementação

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: use superpowers:subagent-driven-development (recomendado) ou superpowers:executing-plans para implementar este plano tarefa por tarefa. Os passos usam caixas de seleção (`- [ ]`) para acompanhar o progresso.

**Objetivo:** transformar o "Be One Tech" no sistema **Frontline**, com as unidades **Be One** e **Base** separadas, a liderança do Frontline vendo as duas e uma identidade visual para cada marca.

**Arquitetura:**
- Todo ministério passa a ter uma chave `UNIDADE:MINISTERIO`, por exemplo `BEONE:LOUVOR` e `BASE:TECNICA`.
- Um catálogo único em Java (`CatalogoUnidades`) define unidades, ministérios, ícones e funções. O servidor o entrega ao navegador como script em `/unidades.js` (`window.UNIDADES` mais funções de apoio). As páginas carregam esse script de forma síncrona e deixam de ter listas próprias.
- Uma migração na subida do servidor coloca o prefixo `BEONE:` nos dados atuais.
- A identidade de cada marca vem de uma classe no `<body>`, com variáveis de cor e fonte definidas em `base.css`.

**Tecnologia:** Spring Boot 3.2 / Java 17 / JPA (MySQL); HTML, CSS e JS sem framework; JUnit 5 + Mockito; Node 24 só para o teste dos helpers em JS.

**Especificação:** `docs/superpowers/specs/2026-12-10-frontline-unidades-design.md`

## Restrições globais

- **Chaves:** unidade e ministério em maiúsculas, sem acento na unidade, separados por `:`.
  - Unidades: `FRONTLINE`, `BEONE`, `BASE`.
  - O nome do ministério na chave mantém o que existe hoje (`COMUNICAÇÃO`, `27+`). O ministério novo é `TECNICA`.
- **Ministérios da Be One:** LOUVOR, COMUNICAÇÃO, SALT, 27+, JOIN, KIDS, com as funções do catálogo atual.
- **Ministérios da Base:** LOUVOR, COMUNICAÇÃO, TECNICA, JOIN, SALT.
  - As funções são iguais às da Be One no mesmo ministério.
  - Técnica (proposta, ajustável): "Som", "Projeção", "Iluminação", "Transmissão".
- **Ministérios do Frontline:** a união das duas unidades. O líder do Frontline existe para todos por enquanto; a pergunta "quais ficam de fora" continua em aberto e se resolve só no catálogo.
- O sistema se chama **Frontline**. Nenhuma tela, título, manifest ou PDF mostra "Be One Tech".
- **Marcas** (dos esboços aprovados em `.superpowers/brainstorm/597-1796934521/content/`):
  - **Frontline:** fundo `#f4f1e8`, texto `#111`, azul `#2546e0`, vermelho `#e2362a`, post-it `#f7ef5a`. Títulos em Archivo 900 com `wdth 125`; Permanent Marker para o post-it e o "F".
  - **Be One:** fundo `#0d0d0d`, texto `#f3ead8`, azul `#1546d8`, tijolo `#b8432b`, amarelo `#f6d77a`. Títulos em Anton, caixa alta.
  - **Base:** fundo `#14082e`, roxo `#3412f0`, rosa `#ff6fd0`, sombra `#2a14c9`, amarelo `#ffd600`, ciano `#22d3ee`. Títulos em Bricolage Grotesque 800, caixa alta.
- Sem brilhos neon, degradês decorativos nem glassmorphism. Rodar o detector do impeccable nas páginas alteradas.
- Os testes atuais (13) continuam passando.

## Pontos de atenção na revisão

1. **`departamentoAtual` antigo no navegador** ("LOUVOR", sem unidade) depois do deploy. Esperado: ser tratado como `BEONE:LOUVOR`, sem tela vazia. Teste na Tarefa 2: `chaveNormalizada('LOUVOR') === 'BEONE:LOUVOR'`.
2. **Liderança checada com `includes()` em texto.** Esperado: "BASE:LOUVOR" não dá liderança em "BEONE:LOUVOR". Testes na Tarefa 2: `ehLiderDe`, inclusive com "MIDIA" antigo.
3. **Escala antiga com departamento vazio.** Esperado: migrar para `BEONE:LOUVOR`, que já é o padrão usado no PdfService. Teste na Tarefa 3.
4. **Membro da Base abrindo a URL de uma página da Be One.** Esperado: voltar ao Portal. Hoje a API não restringe leitura por ministério (`/api/escalas` é pública). Este plano isola na interface, como o sistema faz hoje; travar no servidor fica registrado como dívida no final.
5. **Chave que não está no catálogo** (ministério excluído, digitação antiga). Esperado: `configDe` devolve um padrão neutro e a página não quebra. Teste na Tarefa 2.

---

### Tarefa 1: catálogo único servido em `/unidades.js`

**Arquivos:**
- Criar: `frontline-tech/src/main/java/com/frontline/frontline_tech/config/CatalogoUnidades.java`
- Criar: `frontline-tech/src/main/java/com/frontline/frontline_tech/controller/UnidadesController.java`
- Alterar: `config/MigracaoFuncoes.java`. O `CATALOGO` passa a vir de `CatalogoUnidades.funcoesDaUnidade("BEONE")`.
- Teste: `frontline-tech/src/test/java/com/frontline/frontline_tech/CatalogoUnidadesTest.java`

**Interfaces que esta tarefa cria:**
- `record Ministerio(String chave, String nome, String icone, List<String> funcoes)`. A chave é só o ministério, ex. `"LOUVOR"`; o ícone é uma classe do Font Awesome, ex. `"fa-music"`.
- `record Unidade(String chave, String nome, String marca, List<Ministerio> ministerios)`. A marca é a classe do body: `"marca-beone"`, `"marca-base"` ou `"marca-frontline"`.
- `static List<Unidade> CatalogoUnidades.UNIDADES`, na ordem FRONTLINE, BEONE, BASE. Os ministérios do FRONTLINE são a união dos das outras duas, sem repetir e sem funções próprias.
- `static Map<String, List<String>> CatalogoUnidades.funcoesDaUnidade(String unidade)`
- `GET /unidades.js` → `application/javascript`, com o corpo `window.UNIDADES = <json de UNIDADES>;` seguido do conteúdo de `static/unidades-helpers.js` (Tarefa 2). O `SecurityConfig` já libera `/*.js`.

- [ ] **Passo 1: testes que falham.**
  - `catalogoTemAsTresUnidadesNaOrdem()`: chaves `[FRONTLINE, BEONE, BASE]`.
  - `baseTemOsMinisteriosInformados()`: BASE tem exatamente `[LOUVOR, COMUNICAÇÃO, TECNICA, JOIN, SALT]`.
  - `frontlineEhUniaoSemRepetir()`: FRONTLINE tem as 7 chaves `[LOUVOR, COMUNICAÇÃO, SALT, 27+, JOIN, KIDS, TECNICA]`.
  - `funcoesDaBeOneIguaisAoCatalogoAntigo()`: `funcoesDaUnidade("BEONE").get("LOUVOR")` é igual à lista atual do `MigracaoFuncoes.CATALOGO` (Vocal…Diretor Musical).
  - `scriptExpoeUnidades()`: a resposta do controller começa com `window.UNIDADES = [` e contém `"marca-base"`.
- [ ] **Passo 2:** `mvn test -Dtest=CatalogoUnidadesTest` → FALHA (classe não existe).
- [ ] **Passo 3: implementar o catálogo e o controller.** O controller monta a string com o `ObjectMapper` injetado e lê `static/unidades-helpers.js` do classpath.
- [ ] **Passo 4:** `mvn test` → todos passam, incluindo os 6 da `FuncoesPorMinisterioTest`.
- [ ] **Passo 5: commit** `feat: catálogo único de unidades e ministérios`.

### Tarefa 2: funções de apoio em JS (`unidades-helpers.js`)

**Arquivos:**
- Criar: `frontline-tech/src/main/resources/static/unidades-helpers.js`. Fica anexado ao `/unidades.js`; não é carregado sozinho.
- Teste: `frontline-tech/src/test/js/unidades-helpers.test.js`, rodado com `node`, usando `assert` e um `window.UNIDADES` de exemplo.

**Interfaces que esta tarefa cria** (globais, em `window`):
- `chaveNormalizada(chave: string) -> string`: sem `:`, vira `BEONE:` + chave; `"MIDIA"` vira `BEONE:COMUNICAÇÃO`; `null` ou `""` viram `""`.
- `unidadeDe(chave) -> string` e `ministerioDe(chave) -> string`
- `configDe(chave) -> {chave, unidade, unidadeNome, marca, ministerio, nome, icone, funcoes}`. Se a chave não estiver no catálogo, devolve `{marca:'marca-frontline', nome: ministerio, icone:'fa-users', funcoes:[]}`.
- `lideranca(user) -> string[]`: `user.liderDe` separado por vírgula, com cada item passado por `chaveNormalizada`.
- `ehLiderDe(user, chave) -> boolean`: verdadeiro se a chave estiver na liderança, ou se `FRONTLINE:`+ministério estiver e a unidade tiver esse ministério, ou se o cargo for PASTOR, DEV ou ADMIN.
- `cardsDoPortal(user) -> string[]`: chaves visíveis no Portal, na ordem do catálogo. Inclui os ministérios do usuário, os `FRONTLINE:X` da sua liderança e, para cada um deles, `BEONE:X` e `BASE:X` quando existirem. PASTOR, DEV e ADMIN veem todas.

- [ ] **Passo 1: testes que falham.**
  - `chaveNormalizada('LOUVOR')==='BEONE:LOUVOR'`
  - `chaveNormalizada('MIDIA')==='BEONE:COMUNICAÇÃO'`
  - `ehLiderDe({liderDe:'BASE:LOUVOR'},'BEONE:LOUVOR')===false`
  - `ehLiderDe({liderDe:'FRONTLINE:LOUVOR'},'BASE:LOUVOR')===true`
  - `ehLiderDe({liderDe:'FRONTLINE:KIDS'},'BASE:KIDS')===false` (a Base não tem Kids)
  - `cardsDoPortal({departamentos:[],liderDe:'FRONTLINE:LOUVOR'})` é igual a `['FRONTLINE:LOUVOR','BEONE:LOUVOR','BASE:LOUVOR']`
  - `configDe('BEONE:XYZ').funcoes.length===0`
- [ ] **Passo 2:** `node frontline-tech/src/test/js/unidades-helpers.test.js` → FALHA.
- [ ] **Passo 3: implementar as funções.**
- [ ] **Passo 4:** rodar o mesmo comando → imprime `ok`.
- [ ] **Passo 5: commit** `feat: funções de unidade e liderança do Frontline no navegador`.

### Tarefa 3: migração das chaves para `BEONE:`

**Arquivos:**
- Alterar: `config/MigracaoFuncoes.java`. Depois de `migrar(m)` e `migrarSenhaAntiga()`, roda `static boolean prefixarUnidade(Membro m)`. Em seguida, num laço próprio, roda `static boolean prefixarUnidade(Escala e)` usando o `EscalaRepository`, que passa a ser injetado.
- Alterar: `MembroController.java`. Na listagem, aceitar `?departamento=LOUVOR` antigo aplicando a mesma normalização (`CatalogoUnidades.normalizar(String)`).
- Alterar: `EscalaController.java`. O mesmo vale para `?departamento=`.
- Alterar: `service/PdfService.java:40,168`. O padrão passa a ser `"BEONE:LOUVOR"`, e o template de louvor é escolhido por `dept.endsWith(":LOUVOR")`.
- Teste: `FrontlineUnidadesTest.java`.

**Interfaces:**
- Consome `CatalogoUnidades` (Tarefa 1).
- Cria `static String CatalogoUnidades.normalizar(String chave)`, com as mesmas regras de `chaveNormalizada`.

- [ ] **Passo 1: testes que falham.**
  - `prefixaDepartamentosFuncoesELideranca()`: um membro com `["LOUVOR","SALT"]`, funções `{LOUVOR:"Vocal"}` e `liderDe "LOUVOR, MIDIA"` fica com `["BEONE:LOUVOR","BEONE:SALT"]`, `{BEONE:LOUVOR:"Vocal"}` e `"BEONE:LOUVOR, BEONE:COMUNICAÇÃO"`.
  - `prefixarDuasVezesNaoMuda()`: a segunda chamada devolve `false`.
  - `escalaSemDepartamentoViraLouvorBeOne()`
  - `listagemAceitaChaveAntiga()`: `GET ?departamento=LOUVOR` consulta `BEONE:LOUVOR`.
  - `pdfDeLouvorDaBaseUsaTemplateDeLouvor()`
- [ ] **Passo 2:** `mvn test -Dtest=FrontlineUnidadesTest` → FALHA.
- [ ] **Passo 3: implementar.**
- [ ] **Passo 4:** `mvn test` → tudo passa.
- [ ] **Passo 5: ensaio com dados reais.** Restaurar o backup em `beone_aiven_copia2`, subir o jar na porta 8081 e conferir no MySQL que nenhuma linha de `membro_departamentos`, `membro_funcoes` ou `escala` ficou sem `:`.
- [ ] **Passo 6: commit** `feat: dados atuais passam a ser da unidade Be One`.

### Tarefa 4: páginas usando o catálogo e as chaves novas

**Arquivos:**
- Alterar: auth.js, login.html, portal.html, inicio.html, membros.html, escalas.html, perfil.html, painel_pastor.html, usuarios.html, escala-wpp.html.
  - Em todas: `<script src="/unidades.js"></script>` antes de `auth.js`.
  - Sai: `DEPARTAMENTOS_CORES`, `DEPARTAMENTOS_CONFIG` e `FUNCOES_POR_DEPARTAMENTO`. Entra: `configDe(deptAtual)`.
  - Toda leitura de `departamentoAtual` passa por `chaveNormalizada`.
  - `(user.liderDe||"").includes(deptAtual)` vira `ehLiderDe(user, deptAtual)`.
  - `deptAtual.toUpperCase()==='LOUVOR'` vira `ministerioDe(deptAtual)==='LOUVOR'`.
- Portal: os cards passam a ser gerados por `cardsDoPortal(user)`, agrupados por unidade (Frontline, Be One, Base). O card `FRONTLINE:X` leva a `frontline.html`; os outros levam a `inicio.html`.
- Login: o redirecionamento usa `cardsDoPortal(user)`. Com um card só, entra direto; com mais de um, vai para o Portal. O `deptUnico` padrão deixa de ser "LOUVOR".
- auth.js: se `deptAtual` não estiver em `cardsDoPortal(user)`, redireciona para `portal.html`. Isso cobre o ponto de atenção 4.
- usuarios.html e membros.html: na escolha de liderança, as opções saem do catálogo (`FRONTLINE:X`, `BEONE:X`, `BASE:X`).

- [ ] **Passo 1: verificação manual guiada** (não há testes de interface no projeto). Com o servidor local e o banco de teste, criar 3 membros pela API:
  - A: só em `BASE:LOUVOR`;
  - B: líder de `FRONTLINE:LOUVOR`;
  - C: só em `BEONE:SALT`.
- [ ] **Passo 2: implementar as trocas acima.**
- [ ] **Passo 3: conferir no navegador.**
  - A cai direto no início da Base · Louvor. Ao trocar `departamentoAtual` para `BEONE:LOUVOR` na mão, volta para o Portal.
  - B vê 3 cards e tem controles de líder nas duas unidades.
  - C fica igual a hoje.
  - `grep -rn "DEPARTAMENTOS_CONFIG\|FUNCOES_POR_DEPARTAMENTO\|DEPARTAMENTOS_CORES" static/` não encontra nada.
- [ ] **Passo 4:** `mvn test` e o teste em node passam.
- [ ] **Passo 5: commit** `feat: páginas usam unidades e liderança do Frontline`.

### Tarefa 5: identidade de cada marca e nome Frontline

**Arquivos:**
- Alterar: `static/base.css`. Classes `body.marca-frontline`, `body.marca-beone` e `body.marca-base`, que definem `--primary`, `--fundo`, `--superficie`, `--texto`, `--texto-suave`, `--fonte-titulo` e os detalhes de cada marca:
  - Frontline: selo e post-it;
  - Be One: bloco tijolo granulado;
  - Base: rosa com sombra 3D.
  - Valores exatos em "Restrições globais".
- Alterar: auth.js. Aplica `configDe(deptAtual).marca` no `<body>` e escreve no topo e no menu o nome da marca e o do ministério, em texto.
- Alterar: as páginas internas, trocando as cores fixas do CSS embutido (`#0a0a0a`, `#111`, `#1a1a1a`, `#333`, `white` nos textos) por essas variáveis. Login, Portal e acordando.html usam `marca-frontline`.
- Renomear: "Be One Tech" vira "Frontline" em todas as páginas, `manifest.webmanifest` (`name`/`short_name` "Frontline"), `acordando.html`, `templates/*.html` e no `<title>`. Novos ícones `img/icone-*.png` com o "F" (gerados como os atuais, via System.Drawing).
- Usar `impeccable` (polish) e `ui-ux-pro-max` em cada página. Rodar o detector do impeccable antes e depois.

- [ ] **Passo 1:** `grep -rn "Be One Tech" frontline-tech/src/main` → hoje aparece em 39 lugares.
- [ ] **Passo 2: implementar** as marcas e a troca de nome.
- [ ] **Passo 3:** repetir o grep → nada encontrado. O detector do impeccable não traz achados novos de "AI slop".
- [ ] **Passo 4: fotografar** início, membros e escalas em `BEONE:LOUVOR`, `BASE:LOUVOR` e a tela Frontline, em 375px e 1280px. Comparar com os esboços aprovados: sem rolagem lateral e textos legíveis.
- [ ] **Passo 5: commit** `feat: sistema Frontline com identidade por unidade`.

### Tarefa 6: tela Frontline · Ministério (`frontline.html`)

**Arquivos:**
- Criar: `static/frontline.html`, na marca Frontline, só de leitura. Para `FRONTLINE:X`:
  - busca `/api/escalas?departamento=BEONE:X` e `BASE:X`, `/api/membros` das duas e `/api/indisponibilidades?data=` da próxima escala de cada uma (o endpoint que já existe);
  - no Louvor, também `/api/louvores`.
- Criar: `static/frontline-pendencias.js`, com `pendencias(escala, funcoesDoMinisterio, indisponiveis, louvores) -> string[]`. A função é pura e alimenta o post-it.
- Teste: `frontline-tech/src/test/js/frontline-pendencias.test.js`.

**Conteúdo da tela** (esboço aprovado `frontline-v5.html`):
- cabeçalho com o "F" e "frontline";
- título "[MINISTÉRIO] / JUNTOS" com o bloco azul e o selo;
- grade com duas colunas (unidade, dia, hora, quantos escalados), sendo uma coluna só quando o ministério existe em uma unidade só;
- post-it de pendências, que não aparece se a lista estiver vazia;
- "Serve nas duas", com nome e função por unidade;
- um link para cada unidade, que grava `departamentoAtual` e abre `inicio.html`.

- [ ] **Passo 1: testes que falham** em `pendencias`:
  - função do catálogo sem ninguém na equipe → `"falta Baixo na Base sexta"`;
  - pessoa escalada e indisponível na data → `"Pedro não pode sexta"`;
  - Louvor com música sem `linkCifra` → `"1 música sem cifra"`;
  - tudo certo → `[]`.
  - Os textos exatos são estes, com o dia da semana por extenso e em minúsculas.
- [ ] **Passo 2:** `node .../frontline-pendencias.test.js` → FALHA.
- [ ] **Passo 3: implementar** `pendencias` e a página.
- [ ] **Passo 4:** o teste em node passa. No navegador, entrar como B (da Tarefa 4) e ver as duas escalas e o post-it; sem pendências, o post-it some.
- [ ] **Passo 5: commit** `feat: tela Frontline com as duas unidades e o post-it de pendências`.

---

## Dívidas registradas (fora deste plano)

- `shortcut:` a API não restringe a leitura por ministério; o isolamento é na interface. Para travar de verdade, aplicar `ehLiderDe`/pertencimento também no servidor, em `/api/membros` e `/api/escalas`.
- Funções da Técnica e a lista de ministérios sem líder do Frontline: confirmar com o Jonathan e ajustar só no `CatalogoUnidades`.
- Migrar o banco para o TiDB **antes** do deploy deste plano (prazo 21/12).
