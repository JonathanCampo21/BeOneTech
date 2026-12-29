package com.frontline.frontline_tech;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.IgrejaRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.security.TokenService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static com.frontline.frontline_tech.config.IgrejaAtual.em;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** A sede (quem vê o Frontline Global) e o Dev marcam os eventos; todas as igrejas veem, mais ninguém muda. */
@BancoDeTeste
class AgendaGlobalTest {

    static final String URL = "/api/agenda-global", DIA = LocalDate.now().plusDays(20).toString(), FIM = LocalDate.now().plusDays(22).toString();

    @Autowired MockMvc site;
    @Autowired TokenService tokens;
    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired JdbcTemplate sql;

    Membro dev, pastorSede, outroDaSede, pastorRegional, voluntaria;

    @BeforeEach
    void tresIgrejas() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "evento_global")) sql.update("delete from " + t);
        sql.update("delete from igreja where id <> 1");
        Igreja sede = igrejas.save(new Igreja("Sede", Igreja.Tipo.SEDE)), regional = igrejas.save(new Igreja("Regional", Igreja.Tipo.REGIONAL));
        Igreja filha = new Igreja("Filha", Igreja.Tipo.FILHA);
        filha.setRegionalId(regional.getId());
        igrejas.save(filha);
        dev = pessoa(regional, "Dev", "DEV", false);
        pastorSede = pessoa(sede, "Pastor Sede", "PASTOR", true);
        outroDaSede = pessoa(sede, "Outro Pastor", "PASTOR", false);
        pastorRegional = pessoa(regional, "Pastor Regional", "PASTOR", true);
        voluntaria = pessoa(filha, "Ana Silva", "MEMBRO", false);
    }

    private Membro pessoa(Igreja igreja, String nome, String cargo, boolean global) {
        return em(igreja.getId(), () -> {
            Membro m = TravaDeIgrejaTest.membro(nome);
            m.setCargo(cargo);
            m.marcarVeFilhas(global);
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

    private static String evento(String nome, String inicio, String fim) {
        return "{\"nome\":\"" + nome + "\",\"inicio\":\"" + inicio + "\",\"fim\":" + (fim == null ? "null" : "\"" + fim + "\"") + ",\"detalhes\":\"Na sede, 19h\"}";
    }

    private JsonNode agenda(Membro quem) throws Exception { return new ObjectMapper().readTree(pedir(quem, "GET", URL, null).getContentAsString()); }

    @Test
    void oQueASedeMarcaApareceEmTodasAsIgrejas() throws Exception {
        assertEquals(200, pedir(pastorSede, "POST", URL, evento("Congresso", DIA, FIM)).getStatus());
        for (Membro m : List.of(pastorSede, pastorRegional, voluntaria, dev)) {
            JsonNode e = agenda(m).get("eventos").get(0);
            assertEquals("Congresso " + DIA + " " + FIM, e.get("nome").asText() + " " + e.get("inicio").asText() + " " + e.get("fim").asText(), m.getNome());
        }
        assertEquals(403, pedir(null, "GET", URL, null).getStatus());
    }

    @Test
    void soASedeEODevMudam() throws Exception {
        assertEquals(200, pedir(dev, "POST", URL, evento("Congresso", DIA, null)).getStatus());
        long id = agenda(dev).get("eventos").get(0).get("id").asLong();
        for (Membro m : List.of(outroDaSede, pastorRegional, voluntaria)) {
            assertFalse(agenda(m).get("podeEditar").asBoolean(), m.getNome());
            assertEquals(409, pedir(m, "POST", URL, evento("Outro", DIA, null)).getStatus(), m.getNome());
            assertEquals(409, pedir(m, "PUT", URL + "/" + id, evento("Outro", DIA, null)).getStatus(), m.getNome());
            assertEquals(409, pedir(m, "DELETE", URL + "/" + id, null).getStatus(), m.getNome());
        }
        assertEquals("Congresso", agenda(voluntaria).get("eventos").get(0).get("nome").asText());
        assertTrue(agenda(pastorSede).get("podeEditar").asBoolean());
        assertEquals(200, pedir(pastorSede, "PUT", URL + "/" + id, evento("Conferência", FIM, null)).getStatus());
        JsonNode e = agenda(voluntaria).get("eventos").get(0);
        assertEquals("Conferência " + FIM + " " + FIM, e.get("nome").asText() + " " + e.get("inicio").asText() + " " + e.get("fim").asText(), "sem término, dura um dia");
        assertEquals(200, pedir(pastorSede, "DELETE", URL + "/" + id, null).getStatus());
        assertEquals(0, agenda(voluntaria).get("eventos").size());
        assertEquals(409, pedir(pastorSede, "PUT", URL + "/" + id, evento("Sumiu", DIA, null)).getStatus());
    }

    @Test
    void oPastorDaSedeDelegaParaAlguemDaIgrejaDele() throws Exception {
        String equipe = URL + "/equipe";
        Membro bia = em(pastorSede.getIgrejaId(), () -> membros.save(TravaDeIgrejaTest.membro("Bia Sede")));
        em(pastorSede.getIgrejaId(), () -> { Membro d = TravaDeIgrejaTest.membro("Dev da Sede"); d.setCargo("DEV"); return membros.save(d); });
        assertTrue(agenda(pastorSede).get("podeDelegar").asBoolean());
        assertEquals("[{\"id\":" + bia.getId() + ",\"nome\":\"Bia Sede\",\"marca\":false},{\"id\":" + outroDaSede.getId() + ",\"nome\":\"Outro Pastor\",\"marca\":false}]",
                pedir(pastorSede, "GET", equipe, null).getContentAsString(), "só a própria igreja, sem ele e sem o Dev");
        assertEquals(409, pedir(bia, "POST", URL, evento("Congresso", DIA, null)).getStatus());

        assertEquals(200, pedir(pastorSede, "PUT", equipe + "/" + bia.getId(), "{\"marca\":true}").getStatus());
        assertTrue(agenda(bia).get("podeEditar").asBoolean());
        assertEquals(200, pedir(bia, "POST", URL, evento("Congresso", DIA, null)).getStatus());
        assertEquals(409, pedir(bia, "GET", "/api/saude/igrejas", null).getStatus(), "só a agenda, não os números das igrejas");

        // Só ele delega, e só para quem é da igreja dele; ninguém se marca pela própria ficha
        assertFalse(agenda(bia).get("podeDelegar").asBoolean());
        for (Membro m : List.of(bia, outroDaSede, pastorRegional, voluntaria, dev)) {
            assertEquals(409, pedir(m, "GET", equipe, null).getStatus(), m.getNome());
            assertEquals(409, pedir(m, "PUT", equipe + "/" + outroDaSede.getId(), "{\"marca\":true}").getStatus(), m.getNome());
        }
        assertEquals(409, pedir(pastorSede, "PUT", equipe + "/" + voluntaria.getId(), "{\"marca\":true}").getStatus());
        pedir(outroDaSede, "PUT", "/api/membros/" + outroDaSede.getId(), "{\"nome\":\"Outro Pastor\",\"cargo\":\"PASTOR\",\"marcaAgenda\":true}");
        assertFalse(agenda(outroDaSede).get("podeEditar").asBoolean());

        // Mudar a ficha dela não tira a função; o pastor tira quando quiser
        assertEquals(200, pedir(pastorSede, "PUT", "/api/membros/" + bia.getId(), "{\"nome\":\"Bia Sede\",\"cargo\":\"LIDER\"}").getStatus());
        assertTrue(agenda(bia).get("podeEditar").asBoolean());
        assertEquals(200, pedir(pastorSede, "PUT", equipe + "/" + bia.getId(), "{\"marca\":false}").getStatus());
        assertFalse(agenda(bia).get("podeEditar").asBoolean());
    }

    @Test
    void recusaEventoIncompletoOuComDataTrocada() throws Exception {
        for (String ruim : List.of(evento("  ", DIA, null), evento("Congresso", FIM, DIA), evento("Congresso", "9026-01-10", null),
                evento("x".repeat(121), DIA, null), "{\"nome\":\"Sem data\"}"))
            assertEquals(409, pedir(pastorSede, "POST", URL, ruim).getStatus(), ruim);
        assertEquals(0, agenda(dev).get("eventos").size());
    }

    @Test
    void entraNoCalendarioDoCelular() throws Exception {
        pedir(pastorSede, "POST", URL, evento("Congresso", DIA, FIM));
        String caminho = new ObjectMapper().readTree(pedir(voluntaria, "GET", "/api/agenda/meu-link", null).getContentAsString()).get("caminho").asText();
        String ics = pedir(null, "GET", caminho, null).getContentAsString();
        assertTrue(ics.contains("SUMMARY:Congresso"), ics);
        assertTrue(ics.contains("DTSTART;VALUE=DATE:" + DIA.replace("-", "")));
        assertTrue(ics.contains("DTEND;VALUE=DATE:" + LocalDate.parse(FIM).plusDays(1).toString().replace("-", "")), "no iCalendar o fim é o dia seguinte");
    }
}
