# BeOneTech (Frontline)

Sistema web que organiza as escalas, as equipes e as reuniões dos ministérios de uma igreja. Está em uso real.

Começou como projeto da faculdade, para um grupo só. Hoje se chama **Frontline** e atende duas unidades: **Be One** (jovens) e **Base** (adolescentes), com uma liderança em comum.

![Tela de entrada com as unidades Frontline, Be One e Base](docs/imagens/02-portal.jpg)

## O problema

As escalas eram combinadas por mensagens, o repertório ficava espalhado e era difícil saber quem estava disponível em cada culto. O sistema reúne tudo em um lugar só.

## O que ele faz

- **Escalas** por ministério, com confirmação de presença e aviso de indisponibilidade
- **Avisos no celular** de escala, mudança de data e reunião
- **Reuniões** com resposta de quem foi chamado
- **Visão geral** para a liderança acompanhar as duas unidades juntas
- **Repertório** de músicas ligado a cada escala
- **PDF** da escala e envio pelo WhatsApp
- **Planilha** de presença do mês em Excel
- **Calendário** pessoal, para ver as escalas na agenda do celular
- **Acesso por cargo**: cada pessoa vê e muda só o que cabe a ela

## Telas

Imagens de um ambiente de teste, com nomes inventados.

**Visão geral da liderança**

![Visão geral com pessoas por ministério e próximas escalas](docs/imagens/03-visao-geral-frontline.jpg)

**O mesmo sistema, com a identidade de cada unidade**

| Be One | Base |
|---|---|
| ![Escalas da Be One em preto e amarelo](docs/imagens/07-escalas-be-one.jpg) | ![Escalas da Base em roxo e rosa](docs/imagens/10-escalas-base.jpg) |

## Tecnologias

| Parte | O que usa |
|---|---|
| Back-end | Java 17, Spring Boot 3.2, Spring Data JPA (Hibernate) |
| Segurança | Spring Security e JWT |
| Banco | MySQL |
| Front-end | HTML, CSS e JavaScript, sem framework |
| PDF | Thymeleaf, Flying Saucer e OpenPDF |
| Testes | JUnit no servidor e Node.js nas telas |
| Publicação | Docker, com testes no GitHub Actions a cada envio |

## Decisões técnicas

- **Um sistema, duas identidades.** Cores e fontes ficam em variáveis CSS por unidade. As telas são as mesmas, sem código duplicado.
- **Cada ministério pertence a uma unidade.** O Louvor da Be One e o da Base têm equipes e agendas separadas, no mesmo banco.
- **Planilha gerada no navegador.** O arquivo do Excel é montado na tela de quem pediu, sem dar trabalho ao servidor.
- **Regras cobertas por testes.** São mais de 100 testes no servidor, além dos testes das telas.

## Como rodar

Você precisa de **Java 17**, **Maven** e **MySQL**.

1. Clone o projeto:

   ```bash
   git clone https://github.com/JonathanCampo21/BeOneTech.git
   cd BeOneTech/frontline-tech
   ```

2. Defina as variáveis de ambiente:

   | Variável | Para que serve |
   |---|---|
   | `DB_URL` | Endereço do banco, por exemplo `jdbc:mysql://localhost:3306/beone_db?createDatabaseIfNotExist=true` |
   | `DB_USER` | Usuário do banco |
   | `DB_PASS` | Senha do banco |
   | `JWT_SECRET` | Chave que assina os logins. Use um texto longo e aleatório |
   | `SENHA_INICIAL` | Senha do primeiro usuário, `Admin`, criado quando o banco está vazio |

3. Inicie e abra `http://localhost:8080`:

   ```bash
   mvn spring-boot:run
   ```

Para rodar os testes que não precisam de banco:

```bash
mvn test -Dtest='!FrontlineTechApplicationTests'
```

## Autor

**Jonathan Campos**, desenvolvedor Java júnior e estudante de Engenharia de Software.

[LinkedIn](https://www.linkedin.com/in/jonathancs21/) · [GitHub](https://github.com/JonathanCampo21)
