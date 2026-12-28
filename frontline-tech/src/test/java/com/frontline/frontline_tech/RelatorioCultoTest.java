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
import java.time.ZoneId;
import java.util.*;

import static com.frontline.frontline_tech.config.IgrejaAtual.em;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Quem cuida do SALT lança quantas pessoas foram ao culto e quem furou a escala, na própria unidade e na própria igreja. */
@BancoDeTeste
class RelatorioCultoTest {

    static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    static final String DIA = HOJE.minusDays(2).toString();

    @Autowired MockMvc site;
    @Autowired TokenService tokens;
    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired EscalaRepository escalas;
    @Autowired IndisponibilidadeRepository faltas;
    @Autowired RelatorioCultoRepository relatorios;
    @Autowired JdbcTemplate sql;

    Long minha, outra;
    Membro salt;
    Escala louvor, tecnica, daBase;

    @BeforeEach
    void umCultoComDuasEquipes() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "escala", "louvor", "indisponibilidade", "relatorio_culto")) sql.update("delete from " + t);
        minha = igrejas.save(new Igreja("Igreja do relatório", Igreja.Tipo.REGIONAL)).getId();
        outra = igrejas.save(new Igreja("Outra igreja", Igreja.Tipo.REGIONAL)).getId();
        salt = pessoa(minha, "Líder do SALT", "LIDER", "BEONE:SALT");
        louvor = escala(minha, "BEONE:LOUVOR", DIA, "Ana (Vocal)\nBeto (Violão)");
        tecnica = escala(minha, "BEONE:TECNICA", DIA, "Caio (Som)");
        daBase = escala(minha, "BASE:LOUVOR", DIA, "Duda (Vocal)");
    }

    private Membro pessoa(Long igreja, String nome, String cargo, String lidera) {
        return em(igreja, () -> {
            Membro m = TravaDeIgrejaTest.membro(nome);
            m.setCargo(cargo);
            m.setLiderDe(lidera);
            return membros.save(m);
        });
    }

    private Escala escala(Long igreja, String area, String dia, String equipe) {
        return em(igreja, () -> {
            Escala e = new Escala();
            e.setTitulo("Culto");
            e.setData(dia);
            e.setDepartamento(area);
            e.setEquipe(equipe);
            return escalas.save(e);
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

    private static String url(String unidade, String dia) { return "/api/relatorios/" + unidade + "/" + dia; }

    private static String corpo(int pessoas, Object... faltas) {
        List<String> f = new ArrayList<>();
        for (int i = 0; i < faltas.length; i += 2) f.add("{\"escalaId\":" + faltas[i] + ",\"nome\":\"" + faltas[i + 1] + "\"}");
        return "{\"pessoas\":" + pessoas + ",\"faltas\":[" + String.join(",", f) + "]}";
    }

    @Test
    void oLiderDoSaltLancaECorrigeOCulto() throws Exception {
        JsonNode antes = json(pedir(salt, "GET", url("BEONE", DIA), null));
        assertTrue(antes.path("pessoas").isNull());
        assertEquals(List.of("Ana", "Beto", "Caio"), antes.path("equipe").findValuesAsText("nome"), "a equipe vem pronta, só da unidade");

        assertEquals(200, pedir(salt, "PUT", url("BEONE", DIA), corpo(120, louvor.getId(), "Beto", tecnica.getId(), "caio")).getStatus());
        JsonNode depois = json(pedir(salt, "GET", url("BEONE", DIA), null));
        assertEquals(120, depois.path("pessoas").asInt());
        assertEquals("[false, true, true]", depois.path("equipe").findValues("furou").toString());

        assertEquals(200, pedir(salt, "PUT", url("BEONE", DIA), corpo(118, louvor.getId(), "Beto")).getStatus());
        assertEquals(1, sql.queryForObject("select count(*) from relatorio_culto", Integer.class), "corrige o mesmo relatório");
        assertEquals(List.of("Beto"), sql.queryForList("select nome_membro from indisponibilidade", String.class), "a falta tirada some");
    }

    @Test
    void quemAvisouNaoFurou() throws Exception {
        em(minha, () -> {
            louvor.setConfirmacoes("{\"Beto\":\"RECUSADO\"}");
            escalas.save(louvor);
            Indisponibilidade i = new Indisponibilidade(); // o dia todo: a própria pessoa marcou antes
            i.setNomeMembro("Caio");
            i.setData(DIA);
            return faltas.save(i);
        });
        assertEquals(200, pedir(salt, "PUT", url("BEONE", DIA), corpo(100, louvor.getId(), "Beto", tecnica.getId(), "Caio")).getStatus());
        JsonNode r = json(pedir(salt, "GET", url("BEONE", DIA), null));
        assertEquals("[false, false, false]", r.path("equipe").findValues("furou").toString());
        assertEquals("[false, true, true]", r.path("equipe").findValues("avisou").toString());
        assertEquals(1, sql.queryForObject("select count(*) from indisponibilidade", Integer.class), "o aviso da pessoa continua");
    }

    @Test
    void soQuemCuidaDoSaltDaquelaUnidade() throws Exception {
        for (Membro quem : List.of(pessoa(minha, "Membro", "MEMBRO", ""), pessoa(minha, "Convidado", "CONVIDADO", ""),
                pessoa(minha, "Líder do Louvor", "LIDER", "BEONE:LOUVOR"), pessoa(minha, "SALT da Base", "LIDER", "BASE:SALT"))) {
            assertEquals(409, pedir(quem, "PUT", url("BEONE", DIA), corpo(10)).getStatus(), quem.getNome());
            assertEquals(409, pedir(quem, "GET", url("BEONE", DIA), null).getStatus(), quem.getNome());
            assertEquals(409, pedir(quem, "GET", "/api/relatorios/BEONE", null).getStatus(), quem.getNome());
        }
        assertEquals(403, pedir(null, "GET", url("BEONE", DIA), null).getStatus());
        for (Membro quem : List.of(pessoa(minha, "SALT Frontline", "LIDER", "FRONTLINE:SALT"), pessoa(minha, "Pastor", "PASTOR", "")))
            for (String u : List.of("BEONE", "BASE")) assertEquals(200, pedir(quem, "PUT", url(u, DIA), corpo(10)).getStatus(), quem.getNome() + " " + u);
    }

    @Test
    void lancamentoSemSentidoERecusado() throws Exception {
        String amanha = HOJE.plusDays(1).toString();
        assertEquals(409, pedir(salt, "PUT", url("BEONE", amanha), corpo(10)).getStatus(), "culto que não aconteceu");
        assertEquals(409, pedir(salt, "PUT", url("BEONE", "ontem"), corpo(10)).getStatus());
        assertEquals(409, pedir(salt, "PUT", url("XADREZ", DIA), corpo(10)).getStatus());
        assertEquals(409, pedir(salt, "PUT", url("BEONE", DIA), corpo(-1)).getStatus());
        assertEquals(409, pedir(salt, "PUT", url("BEONE", DIA), "{\"faltas\":[]}").getStatus(), "sem o total");
        assertEquals(409, pedir(salt, "PUT", url("BEONE", DIA), corpo(10, daBase.getId(), "Duda")).getStatus(), "escala da outra unidade");
        assertEquals(0, sql.queryForObject("select (select count(*) from relatorio_culto) + (select count(*) from indisponibilidade)", Integer.class));
        // Dia antigo, de antes das escalas no sistema: vale só o total
        assertEquals(200, pedir(salt, "PUT", url("BEONE", HOJE.minusDays(90).toString()), corpo(80)).getStatus());
    }

    @Test
    void aListaMostraOsCultosQueFaltamLancar() throws Exception {
        String antes = HOJE.minusDays(9).toString();
        escala(minha, "FRONTLINE:LOUVOR", antes, "Ana (Vocal)"); // o culto do Frontline vale para as duas unidades
        em(minha, () -> { Escala r = new Escala(); r.setTitulo("[EQUIPE] Ensaio"); r.setData(HOJE.minusDays(4).toString()); r.setDepartamento("BEONE:LOUVOR"); return escalas.save(r); });
        pedir(salt, "PUT", url("BEONE", DIA), corpo(120));
        JsonNode lista = json(pedir(salt, "GET", "/api/relatorios/BEONE", null));
        assertEquals(List.of(DIA, antes), lista.findValuesAsText("data"));
        assertEquals("[120, null]", lista.findValues("pessoas").toString());
    }

    @Test
    void cadaIgrejaTemOsSeusRelatorios() throws Exception {
        Membro la = pessoa(outra, "Líder do SALT", "LIDER", "BEONE:SALT");
        Escala delaLouvor = escala(outra, "BEONE:LOUVOR", DIA, "Ana (Vocal)");
        pedir(la, "PUT", url("BEONE", DIA), corpo(55, delaLouvor.getId(), "Ana"));
        assertTrue(json(pedir(salt, "GET", url("BEONE", DIA), null)).path("pessoas").isNull());
        assertEquals(409, pedir(salt, "PUT", url("BEONE", DIA), corpo(10, delaLouvor.getId(), "Ana")).getStatus());
        assertEquals(200, pedir(salt, "PUT", url("BEONE", DIA), corpo(10)).getStatus());
        assertEquals(55, sql.queryForObject("select pessoas from relatorio_culto where igreja_id=?", Integer.class, outra));
        assertEquals(1, sql.queryForObject("select count(*) from indisponibilidade where igreja_id=?", Integer.class, outra));
    }

    @Test
    void unidadeDesligadaNaoTemRelatorio() throws Exception {
        Igreja i = igrejas.findById(minha).orElseThrow();
        i.setAreasDesligadas(List.of("BASE"));
        igrejas.save(i);
        assertEquals(409, pedir(pessoa(minha, "Pastor", "PASTOR", ""), "PUT", url("BASE", DIA), corpo(10)).getStatus());
    }
}
