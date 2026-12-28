package com.frontline.frontline_tech;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.model.*;
import com.frontline.frontline_tech.repository.*;
import com.frontline.frontline_tech.security.TokenService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.*;

import static com.frontline.frontline_tech.config.IgrejaAtual.em;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Só o Dev cadastra e vê as igrejas; igreja desativada não entra; login repetido pergunta a igreja. */
@BancoDeTeste
class CadastroDeIgrejasTest {

    static final String DIA = LocalDate.now().plusDays(3).toString();

    @Autowired MockMvc site;
    @Autowired TokenService tokens;
    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired EscalaRepository escalas;
    @Autowired JdbcTemplate sql;

    Long minha;
    Membro dev;

    @BeforeEach
    void umaIgrejaComDev() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "escala", "louvor", "indisponibilidade")) sql.update("delete from " + t);
        sql.update("delete from igreja where id <> 1");
        minha = igrejas.save(new Igreja("Regional Teste", Igreja.Tipo.REGIONAL)).getId();
        dev = pessoa(minha, "Dev Teste", "DEV", "senha-dev");
    }

    private Membro pessoa(Long igreja, String nome, String cargo, String senha) {
        return em(igreja, () -> {
            Membro m = TravaDeIgrejaTest.membro(nome);
            m.setCargo(cargo);
            m.setSenha(senha);
            return membros.save(m);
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

    private static JsonNode json(MockHttpServletResponse r) throws Exception { return new ObjectMapper().readTree(r.getContentAsString()); }

    private static String filha(Long regional, String nome, String pastor) {
        return "{\"nome\":\"" + nome + "\",\"tipo\":\"FILHA\",\"regionalId\":" + regional + ",\"areasDesligadas\":[],"
                + "\"pastor\":{\"nome\":\"" + pastor + "\",\"senha\":\"senha-nova\"}}";
    }

    private JsonNode fichaDe(Long id) throws Exception {
        for (JsonNode i : json(pedir(dev, "GET", "/api/igrejas", null))) if (i.path("id").asLong() == id) return i;
        return fail("igreja fora da lista");
    }

    private long criarFilha(String nome, String pastor) throws Exception {
        MockHttpServletResponse r = pedir(dev, "POST", "/api/igrejas", filha(minha, nome, pastor));
        assertEquals(200, r.getStatus(), r.getContentAsString());
        return json(r).path("id").asLong();
    }

    private MockHttpServletResponse entrar(String nome, String senha, Long igreja) throws Exception {
        return pedir(null, "POST", "/api/auth/login", "{\"nome\":\"" + nome + "\",\"senha\":\"" + senha + "\"" + (igreja == null ? "" : ",\"igreja\":\"" + igreja + "\"") + "}");
    }

    @Test
    void soODevAlcancaOCadastro() throws Exception {
        for (String cargo : List.of("PASTOR", "ADMIN", "LIDER", "MEMBRO", "CONVIDADO")) {
            Membro quem = pessoa(minha, "Pessoa " + cargo, cargo, "x");
            String[][] pedidos = {{"GET", "/api/igrejas", null}, {"GET", "/api/igrejas/" + minha + "/uso?areas=BASE", null},
                    {"POST", "/api/igrejas", filha(minha, "Invadida", "Pastor X")}, {"PUT", "/api/igrejas/" + minha, "{\"nome\":\"Invadida\",\"tipo\":\"SEDE\"}"}};
            for (String[] p : pedidos) {
                MockHttpServletResponse r = pedir(quem, p[0], p[1], p[2]);
                assertEquals(409, r.getStatus(), cargo + " " + p[0] + " " + p[1]);
                assertFalse(r.getContentAsString().contains("Regional"), "não mostra nenhuma igreja");
            }
        }
        assertEquals(403, pedir(null, "GET", "/api/igrejas", null).getStatus());
        assertEquals(0, sql.queryForObject("select count(*) from igreja where nome='Invadida'", Integer.class));
    }

    @Test
    void aIgrejaNovaNasceComOPastorDela() throws Exception {
        long nova = criarFilha("Filha Um", "Pastor Novo");
        Membro pastor = em(nova, () -> membros.findByNome("Pastor Novo")).orElseThrow();
        assertEquals("PASTOR", pastor.getCargo());
        assertEquals(pastor.getId(), json(entrar("pastor novo", "senha-nova", null)).path("id").asLong());
        assertEquals("[\"Pastor Novo\"]", new ObjectMapper().readTree(pedir(pastor, "GET", "/api/membros", null).getContentAsString()).findValues("nome").toString());

        JsonNode ficha = fichaDe(nova);
        assertEquals("Filha Um", ficha.path("nome").asText());
        assertEquals(minha, ficha.path("regionalId").asLong());
        assertEquals(1, ficha.path("pessoas").asInt());
        assertEquals(List.of("Pastor Novo"), ficha.path("pastores").findValuesAsText("nome"));
        assertTrue(ficha.path("ativa").asBoolean());
    }

    @Test
    void oEstadoDaIgrejaEOpcionalEPrecisaExistir() throws Exception {
        long nova = criarFilha("Filha Um", "Pastor Novo");
        assertTrue(fichaDe(nova).path("estado").isNull(), "sem estado também vale");
        String corpo = "{\"nome\":\"Filha Um\",\"tipo\":\"FILHA\",\"regionalId\":" + minha + ",\"ativa\":true,\"estado\":\"%s\"}";
        assertEquals(200, pedir(dev, "PUT", "/api/igrejas/" + nova, corpo.formatted("RJ")).getStatus());
        assertEquals("RJ", fichaDe(nova).path("estado").asText());
        assertEquals(409, pedir(dev, "PUT", "/api/igrejas/" + nova, corpo.formatted("XX")).getStatus());
        assertEquals(200, pedir(dev, "PUT", "/api/igrejas/" + nova, corpo.formatted("")).getStatus());
        assertTrue(fichaDe(nova).path("estado").isNull());
        for (JsonNode i : json(pedir(dev, "GET", "/api/saude/igrejas", null))) assertTrue(i.has("estado"), "o Frontline Global filtra por ele");
    }

    @Test
    void oDevNaoContaComoPessoaDaIgreja() throws Exception {
        pessoa(minha, "Ana Silva", "MEMBRO", "x");
        assertEquals(1, fichaDe(minha).path("pessoas").asInt());
    }

    @Test
    void cadastroIncompletoOuSemSentidoERecusado() throws Exception {
        long outra = criarFilha("Filha Um", "Pastor Novo");
        String pastor = ",\"pastor\":{\"nome\":\"P\",\"senha\":\"s\"}}";
        for (String corpo : List.of(
                "{\"nome\":\" \",\"tipo\":\"FILHA\"" + pastor, "{\"nome\":\"Sem tipo\"" + pastor, "{\"nome\":\"Sem pastor\",\"tipo\":\"FILHA\"}",
                "{\"nome\":\"Sem senha\",\"tipo\":\"FILHA\",\"pastor\":{\"nome\":\"P\",\"senha\":\"\"}}",
                "{\"nome\":\"filha um\",\"tipo\":\"FILHA\"" + pastor, // já existe
                "{\"nome\":\"De filha\",\"tipo\":\"FILHA\",\"regionalId\":" + outra + pastor, // só regional cuida de filha
                "{\"nome\":\"Tudo desligado\",\"tipo\":\"FILHA\",\"areasDesligadas\":[\"BEONE\",\"BASE\"]" + pastor,
                "{\"nome\":\"Área que não existe\",\"tipo\":\"FILHA\",\"areasDesligadas\":[\"BEONE:XADREZ\"]" + pastor)) {
            MockHttpServletResponse r = pedir(dev, "POST", "/api/igrejas", corpo);
            assertEquals(409, r.getStatus(), corpo);
            assertFalse(r.getContentAsString().isBlank());
        }
        assertEquals(1, sql.queryForObject("select count(*) from igreja where tipo='FILHA'", Integer.class));
        // Regional que ainda cuida de filha não deixa de ser regional; a própria igreja do Dev não se desativa
        assertEquals(409, pedir(dev, "PUT", "/api/igrejas/" + minha, "{\"nome\":\"Regional Teste\",\"tipo\":\"SEDE\",\"ativa\":true}").getStatus());
        assertEquals(409, pedir(dev, "PUT", "/api/igrejas/" + minha, "{\"nome\":\"Regional Teste\",\"tipo\":\"REGIONAL\",\"ativa\":false}").getStatus());
    }

    @Test
    void mudarAIgrejaGuardaOsDadosEPodeTrocarASenhaDoPastor() throws Exception {
        long nova = criarFilha("Filha Um", "Pastor Novo");
        String mudanca = "{\"nome\":\"Filha Dois\",\"tipo\":\"REGIONAL\",\"regionalId\":" + minha + ",\"ativa\":true,\"areasDesligadas\":[\"BASE\"],\"pastor\":{\"nome\":\"pastor novo\",\"senha\":\"outra\"}}";
        JsonNode ficha = json(pedir(dev, "PUT", "/api/igrejas/" + nova, mudanca));
        assertEquals("Filha Dois", ficha.path("nome").asText());
        assertTrue(ficha.path("regionalId").isNull(), "só filha responde a uma regional");
        assertEquals(1, ficha.path("pessoas").asInt(), "a mesma ficha, sem repetir");
        assertEquals(200, entrar("Pastor Novo", "outra", null).getStatus());

        pessoa(nova, "Ana Silva", "MEMBRO", "x");
        String promove = "{\"nome\":\"Filha Dois\",\"tipo\":\"REGIONAL\",\"ativa\":true,\"pastor\":{\"nome\":\"Ana Silva\",\"senha\":\"outra\"}}";
        assertEquals(409, pedir(dev, "PUT", "/api/igrejas/" + nova, promove).getStatus(), "quem já serve lá não vira pastor por engano");
    }

    @Test
    void igrejaDesativadaNaoEntraEVoltaIgual() throws Exception {
        long nova = criarFilha("Filha Um", "Pastor Novo");
        Membro pastor = em(nova, () -> membros.findByNome("Pastor Novo")).orElseThrow();
        String corpo = "{\"nome\":\"Filha Um\",\"tipo\":\"FILHA\",\"ativa\":%s}";
        assertEquals(200, pedir(dev, "PUT", "/api/igrejas/" + nova, corpo.formatted("false")).getStatus());
        assertEquals(409, entrar("Pastor Novo", "senha-nova", null).getStatus());
        assertEquals(403, pedir(pastor, "GET", "/api/membros", null).getStatus(), "quem já estava dentro sai");
        assertEquals(200, pedir(dev, "PUT", "/api/igrejas/" + nova, corpo.formatted("true")).getStatus());
        assertEquals(200, pedir(pastor, "GET", "/api/membros", null).getStatus());
    }

    @Test
    void nomeESenhaIguaisEmDuasIgrejasPerguntamAIgreja() throws Exception {
        long nova = criarFilha("Filha Um", "Pastor Novo");
        Membro daqui = pessoa(minha, "Ana Silva", "MEMBRO", "igual"), dela = pessoa(nova, "Ana Silva", "MEMBRO", "igual");
        MockHttpServletResponse r = entrar("ana silva", "igual", null);
        assertEquals(409, r.getStatus());
        assertEquals(Set.of("Regional Teste", "Filha Um"), new HashSet<>(json(r).path("igrejas").findValuesAsText("nome")));
        assertFalse(r.getContentAsString().contains("token"));
        assertEquals(daqui.getId(), json(entrar("ana silva", "igual", minha)).path("id").asLong());
        assertEquals(dela.getId(), json(entrar("ana silva", "igual", nova)).path("id").asLong());
        assertEquals("Senha incorreta!", entrar("ana silva", "errada", null).getContentAsString(), "sem a senha certa não se sabe em que igrejas o nome existe");
        assertEquals(401, entrar("ana silva", "errada", nova).getStatus());
    }
}
