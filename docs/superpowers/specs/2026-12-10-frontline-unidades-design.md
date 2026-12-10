# Frontline: unidades Be One e Base, com a liderança do Frontline por cima

Data: 10/12/2026 · Status: aguardando aprovação

## Por quê

O sistema nasceu para a Be One. A juventude, porém, é o **Frontline**, que tem duas unidades em Petrópolis:
- a **Be One**, de jovens, com culto aos sábados;
- a **Base**, de adolescentes, com culto às sextas.

Cada unidade tem os seus ministérios (Louvor, JOIN, SALT, Comunicação…). Algumas listas são diferentes de uma unidade para a outra. Cada ministério tem um líder em cada unidade. Acima deles, quase todo ministério tem um **líder do Frontline**, que cuida daquele ministério na juventude inteira. A Base precisa passar a usar o sistema sem se misturar com a Be One, e a liderança do Frontline precisa ver as duas pontas.

## Objetivos

1. **O sistema passa a se chamar Frontline.** Some o "Be One Tech" das telas, dos títulos, do PWA e dos PDFs.
2. **Duas unidades, separadas como hoje:**
   - "Louvor da Be One" e "Louvor da Base" são ministérios diferentes, cada um com equipe, líderes, funções e escalas próprias.
   - Quem é só da Base vê só a Base. Quem é só da Be One continua exatamente como hoje.
3. **Liderança do Frontline por ministério.** O líder de Louvor do Frontline entra no sistema como quem serve em vários ministérios. No Portal ele escolhe entre:
   - **Frontline · Louvor**: a tela nova, com as duas unidades juntas;
   - **Be One · Louvor** e **Base · Louvor**: as telas normais, onde ele tem os mesmos poderes de um líder da unidade.
4. **Uma identidade visual para cada marca**, aprovada nos esboços:
   - **Be One:** escuro, azul royal, títulos em caixa alta estreita (pôster), destaques em vermelho-tijolo granulado.
   - **Base:** roxo elétrico, "BASE" rosa com sombra 3D, amarelo e etiquetas coloridas.
   - **Frontline:** claro (papel), estilo "cartaz": letra larga e pesada, bloco azul cobalto, linhas pretas, selo vermelho, o "F" com olhinhos e asterisco azul, e o **post-it amarelo de pendências**.
5. **Os dados de hoje passam a ser da Be One**, automaticamente e sem perder nada.

## O que fica de fora agora

- Ministérios só do Frontline (escala de culto conjunto, eventos gerais). Isso fica para depois, se surgir a necessidade.
- A unidade Essência, citada no Instagram do Frontline. A estrutura aceita mais unidades depois sem mudar código, só o cadastro.
- Logos em arquivo: usamos o nome escrito em cada marca e a foto do Instagram como ícone pequeno, e trocamos quando houver os arquivos.

## O que seria um fracasso

- A Base enxergar ou mexer em dados da Be One, ou o contrário, para quem não é do Frontline.
- Quem usa a Be One hoje notar qualquer perda: escalas, funções, logins.
- Visual com cara de "feito por IA": brilhos, degradês e cards iguais em todo lugar.

## Restrições

- Mesmo servidor (Spring Boot no Render) e mesmo banco, que até 21/12 precisa migrar do Aiven para o TiDB. **Fazer a migração do banco antes de pôr isto no ar.**
- Front em HTML/CSS/JS puro, como hoje. Nada de framework novo.
- Plano grátis: nada que exija um segundo servidor.

## Como construir

**Opções consideradas:**
- **A. Escrever a unidade no nome do ministério e repetir as listas em cada página.** É rápida, mas as cores, funções e ministérios já estão repetidos em umas 9 páginas, e dobrariam.
- **B. Escrever a unidade no nome do ministério e ter um cadastro único de unidades e ministérios servido pela API (escolhida).** As páginas leem esse cadastro. Um ministério novo na Base vira só uma linha no cadastro.
- **C. Tabelas novas de unidade, ministério e liderança no banco.** Reescreveria quase tudo e não entrega nada a mais para o que foi pedido.

**A opção B foi a minha recomendação.** O Jonathan não escolheu entre elas: ele descreveu como a liderança funciona e aprovou o visual, e a B é a que atende isso com menos risco.

### Decisões (minhas, para conferir)

1. **Chave do ministério = `UNIDADE:MINISTERIO`**, por exemplo `BEONE:LOUVOR`, `BASE:LOUVOR` e `FRONTLINE:LOUVOR`. Ela substitui o "LOUVOR" de hoje em todos os lugares onde o sistema guarda o ministério:
   - os ministérios do membro;
   - as funções por ministério;
   - o campo "líder de";
   - o ministério da escala;
   - o ministério atual guardado no navegador.
2. **Cadastro único** num arquivo do servidor, `unidades.json` ou uma classe Java, entregue em `GET /api/unidades`. Ele tem as unidades, com nome, cores e fonte de cada marca, e os ministérios de cada unidade, com ícone e catálogo de funções. Isso substitui:
   - o `CATALOGO` da migração;
   - o `FUNCOES_POR_DEPARTAMENTO` do membros.html;
   - as tabelas de cores do auth.js, login, portal, início e painel do pastor;
   - os cards fixos do Portal.
3. **Liderança do Frontline:**
   - Quem tem `FRONTLINE:LOUVOR` no "líder de" ganha, sem cadastro extra, os poderes de líder em `BEONE:LOUVOR` e `BASE:LOUVOR`, mas só nas unidades que têm aquele ministério.
   - No Portal, essa pessoa vê os três cards.
   - O pastor (cargo PASTOR), DEV e ADMIN veem tudo, como hoje.
4. **Tela Frontline · Ministério**, nova e só de leitura nesta primeira versão:
   - próxima escala de cada unidade, lado a lado;
   - quem serve nas duas;
   - post-it de pendências: função do catálogo sem ninguém escalado na próxima escala, pessoa escalada que marcou indisponível naquela data e, no Louvor, música da escala sem link de cifra. Sem pendências, o post-it não aparece.
   - Para editar, o líder entra na tela da unidade.
5. **O repertório (Louvores) continua compartilhado** entre as unidades. Hoje ele não tem ministério nem unidade, e o Frontline usa um banco de músicas comum. A indisponibilidade também continua por pessoa, valendo para as duas unidades.
6. **Migração automática na subida**, junto da `MigracaoFuncoes`, e só uma vez:
   - toda chave sem unidade vira `BEONE:`, tanto nos ministérios, funções e "líder de" dos membros quanto no ministério das escalas;
   - o "MIDIA" antigo no "líder de" vira `BEONE:COMUNICAÇÃO`.
   - Antes de tudo, fazer backup.
7. **Identidade por unidade:** o "Motor Camaleão" do auth.js passa a aplicar a unidade inteira, e não só uma cor:
   - uma classe no `<body>` (`marca-beone`, `marca-base`, `marca-frontline`) com variáveis de cor, fundo, fonte de título e logo escrito;
   - os estilos de cada marca ficam no `base.css`, a partir dos esboços aprovados;
   - o topo e o menu mostram o nome da marca da tela atual;
   - Login e Portal usam a marca Frontline.
8. **Renomear para Frontline:**
   - títulos das páginas;
   - manifest do PWA (nome "Frontline" e ícone com o "F");
   - tela "acordando";
   - templates de PDF.
   - O endereço `beonetech.onrender.com` fica como está. Trocar exige criar outro serviço no Render; fica como opção futura.
9. **Telas de cadastro:**
   - Usuários e Membros ganham a escolha da unidade ao vincular alguém a um ministério;
   - o líder do Frontline aparece como opção de liderança, por exemplo "Frontline · Louvor".

### Fica a critério de quem construir

- O desenho final de cada tela dentro da identidade aprovada, passando pelo impeccable/ui-ux-pro-max.
- A ordem das entregas. Sugestão: (1) chaves com unidade + migração + cadastro único; (2) identidade por marca e renomear; (3) tela Frontline + post-it.
- Testes: os de hoje seguem passando. Entram testes novos para a migração das chaves, para a herança da liderança do Frontline e para o isolamento entre Base e Be One.

## Em aberto (só o Jonathan responde)

1. ~~Quais ministérios a Base tem~~ **Resposta:** Louvor, Comunicação, Técnica, JOIN e SALT. Provavelmente há mais; o Jonathan informa depois, e cada um entra como uma linha no cadastro único. As funções da Técnica são uma proposta minha (Som, Projeção, Iluminação, Transmissão) e ainda precisam ser confirmadas.
2. **Quais ministérios têm líder do Frontline.** Ele disse "uns 95%": quais ficam de fora?
