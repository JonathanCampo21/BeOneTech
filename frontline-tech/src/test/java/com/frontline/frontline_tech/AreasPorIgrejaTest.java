package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.model.*;
import com.frontline.frontline_tech.repository.*;
import com.frontline.frontline_tech.security.TokenService;
import com.frontline.frontline_tech.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static com.frontline.frontline_tech.config.IgrejaAtual.em;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** A filha sem Base não vê nem cria nada da Base; a outra igreja segue igual; religada, tudo volta como estava. */
@BancoDeTeste
class AreasPorIgrejaTest {

    static final String DIA = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1).toString();

    @Autowired MockMvc site;
    @Autowired TokenService tokens;
    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired EscalaRepository escalas;
    @Autowired AvisosService avisos;
    @Autowired JdbcTemplate sql;

    Igreja semBase, completa;
    Membro pastor, outro;
    Escala daBase;

    @BeforeEach
    void duasIgrejas() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "escala", "louvor", "indisponibilidade")) sql.update("delete from " + t);
        semBase = igrejas.save(new Igreja("Sem Base", Igreja.Tipo.FILHA));
        completa = igrejas.save(new Igreja("Completa", Igreja.Tipo.FILHA));
        pastor = pastor(semBase);
        outro = pastor(completa);
        daBase = escala(semBase, "BASE:LOUVOR");
        escala(semBase, "BEONE:LOUVOR");
        escala(completa, "BASE:LOUVOR");
        desligar("BASE", "BEONE:KIDS");
    }

    private void desligar(String... areas) {
        semBase.setAreasDesligadas(List.of(areas));
        semBase = igrejas.save(semBase);
    }

    private Membro pastor(Igreja i) {
        return em(i.getId(), () -> {
            Membro m = TravaDeIgrejaTest.membro("Pastor " + i.getNome());
            m.setCargo("PASTOR");
            Membro daBase = TravaDeIgrejaTest.membro("Ana Silva");
            daBase.setDepartamentos(new java.util.ArrayList<>(List.of("BASE:LOUVOR")));
            membros.save(daBase);
            return membros.save(m);
        });
    }

    private Escala escala(Igreja i, String area) {
        return em(i.getId(), () -> {
            Escala e = new Escala();
            e.setTitulo("Culto " + area);
            e.setData(DIA);
            e.setDepartamento(area);
            e.setEquipe("Ana Silva (Vocal)");
            e.garantirCodigoLink();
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

    private static String nova(String area) { return "{\"titulo\":\"Novo\",\"data\":\"" + DIA + "\",\"departamento\":\"" + area + "\"}"; }

    @Test
    void aRegraDeCadaArea() {
        List<String> off = List.of("BASE", "BEONE:KIDS");
        for (String area : List.of("BEONE", "BEONE:LOUVOR", "FRONTLINE:LOUVOR", "FRONTLINE", "LOUVOR")) assertTrue(AreasLigadas.ligada(off, area), area);
        for (String area : List.of("BASE", "BASE:LOUVOR", "BEONE:KIDS", "FRONTLINE:KIDS")) assertFalse(AreasLigadas.ligada(off, area), area);
        assertTrue(AreasLigadas.ligada(List.of("BASE"), "FRONTLINE:KIDS"), "o Be One ainda tem Kids");
        assertEquals(Optional.of(List.of("BASE")), AreasLigadas.conferir(List.of("BASE:LOUVOR", "BASE:COMUNICAÇÃO", "BASE:TECNICA", "BASE:JOIN", "BASE:SALT", "BASE:DIRECAO")), "sem ministério nenhum, a unidade sai");
        assertEquals(Optional.empty(), AreasLigadas.conferir(List.of("BASE", "BEONE")));
        assertEquals(Optional.empty(), AreasLigadas.conferir(List.of("FRONTLINE:LOUVOR")), "o Frontline existe em toda igreja");
    }

    @Test
    void aAreaDesligadaNaoAparece() throws Exception {
        for (String url : List.of("/api/escalas", "/api/escalas?departamento=BASE:LOUVOR"))
            assertFalse(pedir(pastor, "GET", url, null).getContentAsString().contains("Culto BASE"), url);
        assertTrue(pedir(pastor, "GET", "/api/escalas", null).getContentAsString().contains("Culto BEONE"));
        assertEquals("[]", pedir(pastor, "GET", "/api/membros?departamento=BASE:LOUVOR", null).getContentAsString());
        assertFalse(pedir(pastor, "GET", "/api/membros?departamento=FRONTLINE:LOUVOR", null).getContentAsString().contains("Ana Silva"));
        assertEquals(404, pedir(null, "GET", "/api/escalas/link/" + daBase.getCodigoLink(), null).getStatus());
        assertEquals(204, pedir(pastor, "GET", "/api/escalas/pdf?departamento=BASE:LOUVOR", null).getStatus());
        assertEquals("BASE,BEONE:KIDS", java.net.URLDecoder.decode(pedir(pastor, "GET", "/api/escalas", null).getHeader("X-Areas-Desligadas"), "UTF-8"));

        assertTrue(pedir(outro, "GET", "/api/escalas", null).getContentAsString().contains("Culto BASE"), "a outra igreja segue igual");
        assertTrue(pedir(outro, "GET", "/api/membros?departamento=BASE:LOUVOR", null).getContentAsString().contains("Ana Silva"));
        assertEquals("", pedir(outro, "GET", "/api/escalas", null).getHeader("X-Areas-Desligadas"));
    }

    @Test
    void naAreaDesligadaNaoSeCriaNada() throws Exception {
        Long ana = em(semBase.getId(), () -> membros.findByNome("Ana Silva")).orElseThrow().getId();
        String[][] pedidos = {
                {"POST", "/api/escalas", nova("BASE:LOUVOR")}, {"POST", "/api/escalas", nova("BEONE:KIDS")}, {"POST", "/api/escalas", nova("FRONTLINE:KIDS")},
                {"PUT", "/api/escalas/" + daBase.getId(), nova("BASE:LOUVOR")}, {"DELETE", "/api/escalas/" + daBase.getId(), null},
                {"POST", "/api/membros?departamentoAtual=BASE:SALT", "{\"nome\":\"Bia Nova\"}"},
                {"PUT", "/api/membros/" + ana, "{\"departamentos\":[\"BASE:LOUVOR\",\"BASE:SALT\"]}"},
                {"PUT", "/api/membros/" + ana, "{\"liderDe\":\"BEONE:KIDS\"}"}, {"PUT", "/api/membros/" + ana, "{\"gestorDe\":\"BASE\"}"},
                {"POST", "/api/membros/lideranca-frontline?area=BASE:LOUVOR", "{\"id\":" + ana + "}"},
                {"POST", "/api/membros/lideranca-frontline?area=FRONTLINE:KIDS", "{\"id\":" + ana + "}"},
                {"POST", "/api/membros/lideranca-unidade?unidade=BASE&papel=LIDER", "{\"id\":" + ana + "}"}};
        for (String[] p : pedidos) {
            MockHttpServletResponse r = pedir(pastor, p[0], p[1], p[2]);
            assertEquals(409, r.getStatus(), p[0] + " " + p[1]);
            assertEquals(AreasLigadas.RECUSA, r.getContentAsString(), p[0] + " " + p[1]);
        }
        assertEquals(0, sql.queryForObject("select count(*) from membro where nome='Bia Nova'", Integer.class));
        assertEquals(200, pedir(outro, "POST", "/api/escalas", nova("BASE:LOUVOR")).getStatus(), "na outra igreja pode");
        assertEquals(200, pedir(pastor, "POST", "/api/escalas", nova("BEONE:LOUVOR")).getStatus());
    }

    @Test
    void quemJaServiaLaContinuaEditavelEVoltaComoEstava() throws Exception {
        Long ana = em(semBase.getId(), () -> membros.findByNome("Ana Silva")).orElseThrow().getId();
        assertEquals(200, pedir(pastor, "PUT", "/api/membros/" + ana, "{\"whatsapp\":\"11\",\"departamentos\":[\"BASE:LOUVOR\",\"BEONE:LOUVOR\"]}").getStatus());
        assertEquals(200, pedir(pastor, "POST", "/api/membros/lideranca-frontline?area=FRONTLINE:LOUVOR", "{\"id\":" + ana + "}").getStatus(), "lidera o que está ligado");
        desligar();
        String escalasDepois = pedir(pastor, "GET", "/api/escalas", null).getContentAsString();
        assertTrue(escalasDepois.contains("Culto BASE") && escalasDepois.contains("Ana Silva (Vocal)"));
        assertTrue(pedir(pastor, "GET", "/api/membros?departamento=BASE:LOUVOR", null).getContentAsString().contains("Ana Silva"));
    }

    @Test
    void oLembreteDaAreaDesligadaNaoSai() {
        avisos.lembrarTodas();
        assertNull(sql.queryForObject("select lembrete_de from escala where id=?", String.class, daBase.getId()));
        assertEquals(2, sql.queryForObject("select count(*) from escala where lembrete_de=?", Integer.class, DIA));
        completa.setAtiva(false);
        igrejas.save(completa);
        sql.update("update escala set lembrete_de=null");
        avisos.lembrarTodas();
        assertEquals(1, sql.queryForObject("select count(*) from escala where lembrete_de=?", Integer.class, DIA), "igreja desativada não manda aviso");
    }

    @Test
    void aAgendaPulaAAreaDesligada() throws Exception {
        Membro ana = em(semBase.getId(), () -> membros.findByNome("Ana Silva")).orElseThrow();
        String url = "/api/agenda/" + ana.getId() + "/" + AgendaPessoal.chave("teste-local", ana.getId(), null) + ".ics";
        String ics = pedir(null, "GET", url, null).getContentAsString();
        assertTrue(ics.contains("Culto BEONE"), ics);
        assertFalse(ics.contains("Culto BASE"), ics);
    }

    @Test
    void antesDeDesligarODevSabeQuantosSaem() throws Exception {
        desligar();
        Membro dev = em(semBase.getId(), () -> { Membro m = TravaDeIgrejaTest.membro("Dev Teste"); m.setCargo("DEV"); return membros.save(m); });
        assertEquals("{\"pessoas\":1,\"escalas\":1}", pedir(dev, "GET", "/api/igrejas/" + semBase.getId() + "/uso?areas=BASE", null).getContentAsString());
        assertEquals("{\"pessoas\":0,\"escalas\":0}", pedir(dev, "GET", "/api/igrejas/" + semBase.getId() + "/uso?areas=BEONE:KIDS", null).getContentAsString());
        assertEquals("{\"pessoas\":0,\"escalas\":0}", pedir(dev, "GET", "/api/igrejas/" + semBase.getId() + "/uso", null).getContentAsString());
    }
}
