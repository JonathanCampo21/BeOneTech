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

/** Só o pastor que o Dev marcou vê outras igrejas: a regional vê as filhas dela, a sede vê todas. Ninguém muda nada por aqui. */
@BancoDeTeste
class FrontlineGlobalTest {

    static final String DIA = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusDays(2).toString();

    @Autowired MockMvc site;
    @Autowired TokenService tokens;
    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired EscalaRepository escalas;
    @Autowired RelatorioCultoRepository relatorios;
    @Autowired JdbcTemplate sql;

    Igreja sede, regional, outraRegional, filha, filhaDaOutra;
    Membro dev, pastorSede, pastorRegional, pastorFilha;

    @BeforeEach
    void cincoIgrejas() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "escala", "louvor", "indisponibilidade", "relatorio_culto")) sql.update("delete from " + t);
        sql.update("delete from igreja where id <> 1");
        sede = igreja("Sede", Igreja.Tipo.SEDE, null);
        regional = igreja("Regional", Igreja.Tipo.REGIONAL, null);
        outraRegional = igreja("Outra Regional", Igreja.Tipo.REGIONAL, null);
        filha = igreja("Filha", Igreja.Tipo.FILHA, regional.getId());
        filhaDaOutra = igreja("Filha da Outra", Igreja.Tipo.FILHA, outraRegional.getId());
        dev = pessoa(regional, "Dev", "DEV");
        pastorSede = pessoa(sede, "Pastor Sede", "PASTOR");
        pastorRegional = pessoa(regional, "Pastor Regional", "PASTOR");
        pastorFilha = pessoa(filha, "Pastora Filha", "PASTOR");
        em(filha.getId(), () -> {
            Escala e = new Escala();
            e.setTitulo("Culto");
            e.setData(DIA);
            e.setDepartamento("BEONE:LOUVOR");
            e.setEquipe("Ana Silva (Vocal)");
            escalas.save(e);
            return relatorios.save(new RelatorioCulto("BEONE", DIA, 77));
        });
    }

    private Igreja igreja(String nome, Igreja.Tipo tipo, Long regional) {
        Igreja i = new Igreja(nome, tipo);
        i.setRegionalId(regional);
        return igrejas.save(i);
    }

    private Membro pessoa(Igreja igreja, String nome, String cargo) {
        return em(igreja.getId(), () -> {
            Membro m = TravaDeIgrejaTest.membro(nome);
            m.setCargo(cargo);
            m.setWhatsapp("zap-" + nome);
            m.setFotoPerfil("foto-" + nome);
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

    private int marcar(Membro quem, Igreja igreja, Membro pastor, boolean ve) throws Exception {
        return pedir(quem, "PUT", "/api/igrejas/" + igreja.getId() + "/global", "{\"membroId\":" + pastor.getId() + ",\"ve\":" + ve + "}").getStatus();
    }

    private Set<String> ve(Membro quem) throws Exception {
        MockHttpServletResponse r = pedir(quem, "GET", "/api/saude/igrejas", null);
        return r.getStatus() != 200 ? null : new TreeSet<>(json(r).findValuesAsText("nome"));
    }

    @Test
    void semAMarcaDoDevNinguemVeOutraIgreja() throws Exception {
        for (Membro quem : List.of(pastorSede, pastorRegional, pastorFilha, pessoa(regional, "Admin", "ADMIN"), pessoa(regional, "Líder", "LIDER"), pessoa(regional, "Membro", "MEMBRO"))) {
            assertEquals(409, pedir(quem, "GET", "/api/saude/igrejas", null).getStatus(), quem.getNome());
            assertEquals(409, pedir(quem, "GET", "/api/saude/igrejas/" + filha.getId(), null).getStatus(), quem.getNome());
        }
        assertEquals(403, pedir(null, "GET", "/api/saude/igrejas", null).getStatus());
    }

    @Test
    void cadaPastorMarcadoVeSoAsDele() throws Exception {
        assertEquals(200, marcar(dev, regional, pastorRegional, true));
        assertEquals(200, marcar(dev, sede, pastorSede, true));
        assertEquals(Set.of("Filha"), ve(pastorRegional));
        assertEquals(409, pedir(pastorRegional, "GET", "/api/saude/igrejas/" + filhaDaOutra.getId(), null).getStatus());
        assertEquals(409, pedir(pastorRegional, "GET", "/api/saude/igrejas/" + sede.getId(), null).getStatus());
        assertTrue(ve(pastorSede).containsAll(Set.of("Regional", "Outra Regional", "Filha", "Filha da Outra")));
        assertFalse(ve(pastorSede).contains("Sede"), "a própria fica na Visão geral");
        assertTrue(ve(dev).containsAll(Set.of("Sede", "Regional", "Outra Regional", "Filha", "Filha da Outra")), "o Dev confere todas, a dele também");

        assertEquals(200, marcar(dev, regional, pastorRegional, false));
        assertNull(ve(pastorRegional), "vale no pedido seguinte");
    }

    @Test
    void aMarcaSoValeParaPastorDeSedeOuRegional() throws Exception {
        assertEquals(409, marcar(dev, filha, pastorFilha, true));
        assertEquals(409, marcar(dev, regional, pessoa(regional, "Admin", "ADMIN"), true));
        assertEquals(409, marcar(dev, regional, pastorSede, true), "pastor de outra igreja");
        for (Membro quem : List.of(pastorRegional, pessoa(regional, "Outro Admin", "ADMIN"))) assertEquals(409, marcar(quem, regional, pastorRegional, true));
        assertEquals(200, marcar(dev, regional, pastorRegional, true));
        sql.update("update membro set cargo='LIDER' where id=?", pastorRegional.getId());
        assertNull(ve(pastorRegional), "deixou de ser pastor");
        sql.update("update membro set cargo='PASTOR' where id=?", pastorRegional.getId());
        sql.update("update igreja set tipo='FILHA' where id=?", regional.getId());
        assertNull(ve(pastorRegional), "a igreja deixou de ser regional");
    }

    @Test
    void ninguemSeMarcaPelaFichaDeMembro() throws Exception {
        String corpo = "{\"nome\":\"Pastor Regional\",\"cargo\":\"PASTOR\",\"frontlineGlobal\":true,\"veFilhas\":true}";
        pedir(pastorRegional, "PUT", "/api/membros/" + pastorRegional.getId(), corpo);
        pedir(pastorRegional, "POST", "/api/membros", corpo.replace("Pastor Regional", "Pastor Novo"));
        assertEquals(0, sql.queryForObject("select count(*) from membro where ve_filhas = true", Integer.class));
        marcar(dev, regional, pastorRegional, true);
        pedir(pastorRegional, "PUT", "/api/membros/" + pastorRegional.getId(), "{\"nome\":\"Pastor Regional\",\"cargo\":\"PASTOR\",\"frontlineGlobal\":false}");
        assertEquals(Set.of("Filha"), ve(pastorRegional), "salvar o perfil não tira a marca");
    }

    @Test
    void oQueSaiDaOutraIgrejaNaoLevaContatoNemFoto() throws Exception {
        marcar(dev, regional, pastorRegional, true);
        String lista = pedir(pastorRegional, "GET", "/api/saude/igrejas", null).getContentAsString();
        String r = pedir(pastorRegional, "GET", "/api/saude/igrejas/" + filha.getId(), null).getContentAsString();
        for (String corpo : List.of(lista, r)) assertFalse(corpo.contains("zap-") || corpo.contains("foto-") || corpo.contains("senha"), corpo);
        JsonNode igreja = new ObjectMapper().readTree(r);
        assertEquals("Filha", igreja.path("nome").asText());
        assertEquals("[\"Pastora Filha\"]", igreja.path("pastores").toString());
        assertEquals(77, igreja.path("saude").path("numeros").path("BEONE").path("publico").asInt());
        assertEquals("Ana Silva", igreja.path("dias").path(0).path("equipe").path(0).path("nome").asText());
    }

    @Test
    void igrejaDesativadaSaiDaLista() throws Exception {
        marcar(dev, regional, pastorRegional, true);
        filha.setAtiva(false);
        igrejas.save(filha);
        assertEquals(Set.of(), ve(pastorRegional));
        assertEquals(409, pedir(pastorRegional, "GET", "/api/saude/igrejas/" + filha.getId(), null).getStatus());
    }

    @Test
    void aPropriaIgrejaSoAChefiaVe() throws Exception {
        JsonNode minha = json(pedir(pastorFilha, "GET", "/api/saude", null));
        assertEquals(77, minha.path("saude").path("numeros").path("BEONE").path("publico").asInt(), "não depende da marca");
        assertTrue(json(pedir(pastorRegional, "GET", "/api/saude", null)).path("saude").path("numeros").path("BEONE").path("publico").isNull(), "só os dados da própria");
        for (String cargo : List.of("LIDER", "MEMBRO", "CONVIDADO")) assertEquals(409, pedir(pessoa(filha, "P " + cargo, cargo), "GET", "/api/saude", null).getStatus(), cargo);
    }

    @Test
    void oMenuSabeQuemVeOFrontlineGlobal() throws Exception {
        marcar(dev, regional, pastorRegional, true);
        for (JsonNode m : json(pedir(pastorRegional, "GET", "/api/membros", null)))
            assertEquals(m.path("nome").asText().equals("Pastor Regional"), m.path("frontlineGlobal").asBoolean(), m.path("nome").asText());
        JsonNode daLista = null;
        for (JsonNode i : json(pedir(dev, "GET", "/api/igrejas", null))) if (i.path("id").asLong() == regional.getId()) daLista = i;
        assertEquals("[{\"id\":" + pastorRegional.getId() + ",\"nome\":\"Pastor Regional\",\"veFilhas\":true}]", daLista.path("pastores").toString());
    }
}
