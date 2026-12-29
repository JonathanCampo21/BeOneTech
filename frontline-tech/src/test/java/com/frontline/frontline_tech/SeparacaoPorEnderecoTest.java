package com.frontline.frontline_tech;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.config.IgrejaInicial;
import com.frontline.frontline_tech.model.*;
import com.frontline.frontline_tech.repository.*;
import com.frontline.frontline_tech.security.TokenService;
import com.frontline.frontline_tech.service.AgendaPessoal;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.frontline.frontline_tech.config.IgrejaAtual.em;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Duas igrejas com pessoas de MESMO nome, usadas pelos endereços do site: o pastor de uma tenta alcançar a outra. */
@BancoDeTeste
class SeparacaoPorEnderecoTest {

    static final String DIA = LocalDate.now().plusDays(3).toString();

    @Autowired MockMvc site;
    @Autowired TokenService tokens;
    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired EscalaRepository escalas;
    @Autowired LouvorRepository louvores;
    @Autowired IndisponibilidadeRepository faltas;
    @Autowired IgrejaInicial inicial;
    @Autowired JdbcTemplate sql;
    @Autowired EntityManagerFactory tabelas;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping enderecos;

    record Lado(Long igreja, Membro pastor, Membro ana, Escala escala, Louvor louvor, Indisponibilidade falta) {}
    Lado a, b;

    @BeforeEach
    void duasIgrejas() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "escala", "louvor", "indisponibilidade")) sql.update("delete from " + t);
        a = lado("A");
        b = lado("B");
    }

    private Lado lado(String letra) {
        Long igreja = igrejas.save(new Igreja("Igreja " + letra, Igreja.Tipo.REGIONAL)).getId();
        return em(igreja, () -> {
            Membro pastor = TravaDeIgrejaTest.membro("Pastor " + letra);
            pastor.setCargo("PASTOR");
            Membro ana = TravaDeIgrejaTest.membro("Ana Silva");
            ana.setSenha("senha-" + letra);
            ana.setWhatsapp("zap-" + letra);
            Escala e = new Escala();
            e.setTitulo("Culto " + letra);
            e.setData(DIA);
            e.setDepartamento("BEONE:LOUVOR");
            e.setEquipe("Ana Silva (Vocal)");
            e.setRepertorio("Canção " + letra + " (G)");
            e.garantirCodigoLink();
            Louvor l = new Louvor();
            l.setTitulo("Canção " + letra);
            Louvor fora = new Louvor();
            fora.setTitulo("Fora da escala " + letra);
            louvores.save(fora);
            Indisponibilidade f = new Indisponibilidade();
            f.setNomeMembro("Ana Silva");
            f.setData(DIA);
            return new Lado(igreja, membros.save(pastor), membros.save(ana), escalas.save(e), louvores.save(l), faltas.save(f));
        });
    }

    private MockHttpServletResponse pedir(Membro quem, String metodo, String url, String corpo) throws Exception {
        var pedido = request(HttpMethod.valueOf(metodo), url).contentType(MediaType.APPLICATION_JSON).characterEncoding("UTF-8");
        if (quem != null) pedido.header("Authorization", "Bearer " + tokens.gerarToken(quem));
        if (corpo != null) pedido.content(corpo);
        MockHttpServletResponse r = site.perform(pedido).andReturn().getResponse();
        r.setCharacterEncoding("UTF-8");
        return r;
    }

    private String retratoDaB() {
        return Map.of("m", sql.queryForList("select * from membro where igreja_id=? order by id", b.igreja()),
                "d", sql.queryForList("select d.* from membro_departamentos d join membro m on m.id=d.membro_id where m.igreja_id=? order by 1,2", b.igreja()),
                "f", sql.queryForList("select d.* from membro_funcoes d join membro m on m.id=d.membro_id where m.igreja_id=? order by 1,2", b.igreja()),
                "e", sql.queryForList("select * from escala where igreja_id=? order by id", b.igreja()),
                "l", sql.queryForList("select * from louvor where igreja_id=? order by id", b.igreja()),
                "i", sql.queryForList("select * from indisponibilidade where igreja_id=? order by id", b.igreja())).toString();
    }

    @Test
    void nenhumaLeituraMostraAOutraIgreja() throws Exception {
        for (String url : List.of("/api/membros", "/api/membros?departamento=BEONE:LOUVOR", "/api/membros?nome=ana", "/api/membros/buscar-por-nome?nome=Ana Silva",
                "/api/escalas", "/api/escalas?departamento=BEONE:LOUVOR", "/api/louvores", "/api/indisponibilidade", "/api/indisponibilidade/data/" + DIA)) {
            String minha = pedir(a.pastor(), "GET", url, null).getContentAsString();
            assertAll(url,
                    () -> assertFalse(minha.contains("Igreja B") || minha.contains("Culto B") || minha.contains("Canção B") || minha.contains("Pastor B") || minha.contains("zap-B"), minha),
                    () -> assertFalse(minha.contains("igrejaId"), "não expõe o número da igreja"),
                    () -> assertTrue(minha.contains("Ana Silva") || minha.contains(" A\""), "a própria igreja aparece: " + minha));
        }
        assertEquals(404, pedir(a.pastor(), "GET", "/api/escalas/pdf?id=" + b.escala().getId(), null).getStatus());
        assertEquals(200, pedir(a.pastor(), "GET", "/api/escalas/pdf?id=" + a.escala().getId(), null).getStatus());
    }

    @Test
    void nenhumPedidoMudaAOutraIgreja() throws Exception {
        String antes = retratoDaB();
        long m = b.ana().getId(), e = b.escala().getId(), l = b.louvor().getId(), f = b.falta().getId();
        String ficha = "{\"nome\":\"Invadida\",\"cargo\":\"MEMBRO\",\"departamentos\":[\"BEONE:LOUVOR\"],\"igrejaId\":" + b.igreja() + "}";
        String escala = "{\"titulo\":\"Invadida\",\"data\":\"" + DIA + "\",\"departamento\":\"BEONE:LOUVOR\"}";
        Membro invasora = a.ana();
        String[][] pedidos = {
                {"PUT", "/api/membros/" + m, ficha}, {"DELETE", "/api/membros/" + m, null}, {"DELETE", "/api/membros/" + m + "?departamento=BEONE:LOUVOR", null},
                {"POST", "/api/membros/lideranca-frontline", "{\"membroId\":" + m + ",\"id\":" + m + ",\"ministerio\":\"LOUVOR\",\"ministerios\":[\"LOUVOR\"]}"},
                {"POST", "/api/membros/lideranca-unidade", "{\"membroId\":" + m + ",\"id\":" + m + ",\"unidade\":\"BEONE\",\"papel\":\"LIDER\"}"},
                {"DELETE", "/api/membros/" + m + "/lideranca-unidade?unidade=BEONE", null}, {"DELETE", "/api/membros/" + m + "/lideranca-frontline?ministerio=LOUVOR", null},
                {"PUT", "/api/escalas/" + e, escala}, {"DELETE", "/api/escalas/" + e, null},
                {"PUT", "/api/louvores/" + l, "{\"titulo\":\"Invadida\"}"}, {"DELETE", "/api/louvores/" + l, null},
                {"DELETE", "/api/indisponibilidade/" + f, null}, {"POST", "/api/membros", ficha.replace("{\"nome\"", "{\"id\":" + m + ",\"nome\"")},
                {"POST", "/api/escalas", escala.replace("{", "{\"id\":" + e + ",")}, {"POST", "/api/louvores", "{\"id\":" + l + ",\"titulo\":\"Nova\"}"}};
        for (String[] p : pedidos) {
            int status = pedir(a.pastor(), p[0], p[1], p[2]).getStatus();
            assertTrue(status < 500 && status != 401 && status != 403, p[0] + " " + p[1] + " deu " + status);
            assertEquals(antes, retratoDaB(), p[0] + " " + p[1]);
        }
        pedir(invasora, "PUT", "/api/escalas/" + e + "/presenca", "{\"resposta\":\"RECUSADO\"}");
        assertEquals(antes, retratoDaB(), "presença");
    }

    @Test
    void mudarQuemTemOMesmoNomeSoValeNaPropriaIgreja() throws Exception {
        String antes = retratoDaB();
        assertEquals(200, pedir(a.pastor(), "PUT", "/api/membros/" + a.ana().getId(), "{\"nome\":\"Ana Souza\"}").getStatus());
        assertEquals("Ana Souza (Vocal)", sql.queryForObject("select equipe from escala where id=?", String.class, a.escala().getId()), "a troca vale na própria");
        assertEquals(200, pedir(a.pastor(), "DELETE", "/api/membros/" + a.ana().getId(), null).getStatus());
        assertEquals(antes, retratoDaB());
    }

    @Test
    void oQueSeCriaFicaNaIgrejaDeQuemCriou() throws Exception {
        pedir(a.pastor(), "POST", "/api/louvores", "{\"titulo\":\"Nova\",\"igrejaId\":" + b.igreja() + "}");
        assertEquals(a.igreja(), sql.queryForObject("select igreja_id from louvor where titulo='Nova'", Long.class));
    }

    @Test
    void oLoginEntraNaIgrejaDaSenha() throws Exception {
        for (Lado lado : List.of(a, b)) {
            String senha = lado == a ? "senha-A" : "senha-B";
            MockHttpServletResponse r = pedir(null, "POST", "/api/auth/login", "{\"nome\":\"ana silva\",\"senha\":\"" + senha + "\"}");
            JsonNode dados = new ObjectMapper().readTree(r.getContentAsString());
            assertEquals(lado.ana().getId(), dados.path("id").asLong());
        }
    }

    @Test
    void oLinkDaEscalaLevaSoAsMusicasDela() throws Exception {
        String link = pedir(null, "GET", "/api/escalas/link/" + b.escala().getCodigoLink(), null).getContentAsString(StandardCharsets.UTF_8);
        JsonNode musicas = new ObjectMapper().readTree(link).path("louvores");
        assertEquals(1, musicas.size(), link);
        assertEquals("Canção B", musicas.get(0).path("titulo").asText());
        // Quem é de outra igreja e está com login abre o link do mesmo jeito
        assertEquals(link, pedir(a.pastor(), "GET", "/api/escalas/link/" + b.escala().getCodigoLink(), null).getContentAsString(StandardCharsets.UTF_8));
        MockHttpServletResponse lista = pedir(null, "GET", "/api/louvores", null);
        assertEquals(200, lista.getStatus(), "a tela que espera o site acordar pergunta aqui");
        assertEquals("[]", lista.getContentAsString());
    }

    @Test
    void aAgendaMostraSoAPropriaIgreja() throws Exception {
        String chave = AgendaPessoal.chave("teste-local", b.ana().getId(), null);
        String ics = pedir(null, "GET", "/api/agenda/" + b.ana().getId() + "/" + chave + ".ics", null).getContentAsString();
        assertTrue(ics.contains("Culto B"), ics);
        assertFalse(ics.contains("Culto A"), ics);
        assertEquals(404, pedir(null, "GET", "/api/agenda/" + a.ana().getId() + "/" + chave + ".ics", null).getStatus());
    }

    @Test
    void dadosDeAntesDasIgrejasEntramNaPrimeira() {
        sql.execute("alter table louvor modify igreja_id bigint null");
        sql.update("insert into louvor (titulo, igreja_id) values ('Antigo vazio', null), ('Antigo zero', 0)");
        inicial.preparar();
        sql.update("insert into louvor (titulo) values ('Da versão antiga')"); // a versão anterior do site ainda grava enquanto a nova entra
        assertEquals(3, sql.queryForObject("select count(*) from louvor where igreja_id=1", Integer.class));
        assertEquals(4, sql.queryForObject("select count(*) from louvor where igreja_id in (?,?)", Integer.class, a.igreja(), b.igreja()), "o que já tem igreja não muda");
        inicial.preparar();
        assertEquals(1, sql.queryForObject("select count(*) from igreja where id=1", Integer.class));
    }

    /** Endereço ou tabela nova quebra este teste de propósito: decida de que igreja é e teste a separação antes de pôr na lista. */
    @Test
    void enderecoOuTabelaNovaPrecisaSerPensada() {
        Set<String> atuais = enderecos.getHandlerMethods().keySet().stream()
                .flatMap(i -> i.getPatternValues().stream().filter(p -> p.startsWith("/api"))
                        .flatMap(p -> i.getMethodsCondition().getMethods().stream().map(m -> m + " " + p)))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(new TreeSet<>(Set.of(
                "GET /api/agenda/meu-link", "POST /api/agenda/novo-link", "GET /api/agenda/{id}/{chave}.ics", "POST /api/auth/login",
                "GET /api/avisos/chave", "POST /api/avisos/aparelho", "DELETE /api/avisos/aparelho",
                "GET /api/escalas", "POST /api/escalas", "GET /api/escalas/link/{codigo}", "PUT /api/escalas/{id}", "PUT /api/escalas/{id}/presenca",
                "DELETE /api/escalas/{id}", "GET /api/escalas/pdf",
                "GET /api/indisponibilidade", "GET /api/indisponibilidade/data/{data}", "POST /api/indisponibilidade", "DELETE /api/indisponibilidade/{id}",
                "GET /api/louvores", "POST /api/louvores", "PUT /api/louvores/{id}", "DELETE /api/louvores/{id}",
                "GET /api/membros", "GET /api/membros/buscar-por-nome", "POST /api/membros", "PUT /api/membros/{id}", "DELETE /api/membros/{id}",
                "POST /api/membros/lideranca-frontline", "DELETE /api/membros/{id}/lideranca-frontline",
                "POST /api/membros/lideranca-unidade", "DELETE /api/membros/{id}/lideranca-unidade",
                // RelatorioCultoTest
                "GET /api/relatorios/{unidade}", "GET /api/relatorios/{unidade}/{data}", "PUT /api/relatorios/{unidade}/{data}",
                // Atravessam as igrejas de propósito, só para o Dev: CadastroDeIgrejasTest
                "GET /api/igrejas", "POST /api/igrejas", "PUT /api/igrejas/{id}", "GET /api/igrejas/{id}/uso", "PUT /api/igrejas/{id}/global",
                // De todas as igrejas de propósito, sem dado de pessoa; só a sede e o Dev mudam: AgendaGlobalTest
                "GET /api/agenda-global", "POST /api/agenda-global", "PUT /api/agenda-global/{id}", "DELETE /api/agenda-global/{id}",
                "GET /api/agenda-global/equipe", "PUT /api/agenda-global/equipe/{id}",
                // Só leitura de outra igreja, só para quem o Dev marcou: FrontlineGlobalTest
                "GET /api/saude", "GET /api/saude/igrejas", "GET /api/saude/igrejas/{id}")), atuais);

        // Aparelho segue a igreja do membro; ChaveAvisos e EventoGlobal são do site inteiro
        assertEquals(Set.of("Aparelho", "ChaveAvisos", "EventoGlobal", "Igreja"), tabelas.getMetamodel().getEntities().stream()
                .filter(t -> !DaIgreja.class.isAssignableFrom(t.getJavaType())).map(t -> t.getName()).collect(Collectors.toSet()));
    }
}
