package com.frontline.frontline_tech;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.controller.NossoMinisterioController;
import com.frontline.frontline_tech.controller.NossoMinisterioController.*;
import com.frontline.frontline_tech.model.Evento;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.model.PaginaMinisterio;
import com.frontline.frontline_tech.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.*;

import static com.frontline.frontline_tech.PermissaoFichaTest.como;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NossoMinisterioTest {

    static final long PASTOR = 1, LIDER_BEONE = 2, LIDER_FRONT = 3, MEMBRO = 4, CONVIDADO = 5;
    private final Map<String, PaginaMinisterio> paginas = new HashMap<>();
    private final EventoRepository eventos = mock(EventoRepository.class);
    private NossoMinisterioController c;

    @BeforeEach
    void setUp() {
        Map<Long, Membro> fichas = new HashMap<>();
        ficha(fichas, PASTOR, "PASTOR", "");
        ficha(fichas, LIDER_BEONE, "LIDER", "BEONE:LOUVOR");
        ficha(fichas, LIDER_FRONT, "LIDER", "FRONTLINE:LOUVOR");
        ficha(fichas, MEMBRO, "MEMBRO", "");
        ficha(fichas, CONVIDADO, "CONVIDADO", "");
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.findByCargoOrderByNomeAsc("PASTOR")).thenReturn(List.of(fichas.get(PASTOR)));
        when(membros.findById(any())).thenAnswer(i -> Optional.ofNullable(fichas.get(i.<Long>getArgument(0))));
        PaginaMinisterioRepository repo = mock(PaginaMinisterioRepository.class);
        when(repo.findById(any())).thenAnswer(i -> Optional.ofNullable(paginas.get(i.<String>getArgument(0))));
        when(repo.save(any())).thenAnswer(i -> { PaginaMinisterio p = i.getArgument(0); paginas.put(p.getArea(), p); return p; });
        when(eventos.save(any())).thenAnswer(i -> i.getArgument(0));
        Evento salvo = new Evento();
        salvo.setId(9L);
        when(eventos.findById(9L)).thenReturn(Optional.of(salvo));
        c = new NossoMinisterioController(repo, eventos, membros, new ObjectMapper());
    }

    private static void ficha(Map<Long, Membro> fichas, long id, String cargo, String lidera) {
        Membro m = new Membro();
        m.setId(id);
        m.setNome("Pessoa " + id);
        m.setCargo(cargo);
        m.setLiderDe(lidera);
        fichas.put(id, m);
    }

    private static Conteudo pagina(String sobre, Material... materiais) {
        return new Conteudo(sobre, "Sábado, 19h30", Map.of("Vocal", "Chega antes", "Baixo", " "), List.of(materiais));
    }

    private static DadosEvento evento(String data, String fim, String link, String unidade) {
        return new DadosEvento("Acampamento", data, fim, "Sítio", "Leve a Bíblia", link, unidade);
    }

    private void status(int esperado, ResponseEntity<?> r) {
        assertEquals(esperado, r.getStatusCode().value(), String.valueOf(r.getBody()));
    }

    @Test
    void soQuemCuidaDoMinisterioEdita() {
        status(200, c.salvarPagina("BEONE:LOUVOR", pagina("Oi"), como(LIDER_BEONE)));
        status(200, c.salvarPagina("BASE:LOUVOR", pagina("Oi"), como(LIDER_FRONT)));
        status(200, c.salvarPagina("BEONE:KIDS", pagina("Oi"), como(PASTOR)));
        status(409, c.salvarPagina("BASE:LOUVOR", pagina("Oi"), como(LIDER_BEONE)));
        status(409, c.salvarPagina("BEONE:SALT", pagina("Oi"), como(LIDER_FRONT)));
        status(409, c.salvarPagina("BEONE:LOUVOR", pagina("Oi"), como(MEMBRO)));
        status(409, c.salvarPagina("BEONE:LOUVOR", pagina("Oi"), como(CONVIDADO)));
        status(403, c.salvarPagina("BEONE:LOUVOR", pagina("Oi"), null));
        assertEquals(Set.of("BEONE:LOUVOR", "BASE:LOUVOR", "BEONE:KIDS"), paginas.keySet());
    }

    @Test
    void guardaELeDeVolta() throws Exception {
        c.salvarPagina("BEONE:LOUVOR", pagina("  Servimos com excelência  ", new Material("Apostila", "https://exemplo.com/a")), como(LIDER_BEONE));
        Conteudo lido = c.pagina("LOUVOR"); // chave antiga, sem unidade = Be One
        assertEquals("Servimos com excelência", lido.sobre());
        assertEquals(Map.of("Vocal", "Chega antes"), lido.funcoes()); // função em branco não é guardada
        assertEquals("https://exemplo.com/a", lido.materiais().get(0).link());
        assertEquals("", c.pagina("BASE:KIDS").sobre());
    }

    @Test
    void doPastorSoSaiNomeEFoto() throws Exception {
        assertEquals("[{\"nome\":\"Pessoa 1\",\"foto\":null}]", new ObjectMapper().writeValueAsString(c.pastor()));
    }

    @Test
    void recusaLinkPerigosoTextoGrandeEAreaDesconhecida() {
        status(400, c.salvarPagina("BEONE:LOUVOR", pagina("Oi", new Material("X", "javascript:alert(1)")), como(PASTOR)));
        status(400, c.salvarPagina("BEONE:LOUVOR", pagina("Oi", new Material("", "https://a.com")), como(PASTOR)));
        status(400, c.salvarPagina("BEONE:LOUVOR", pagina("a".repeat(3001)), como(PASTOR)));
        status(400, c.salvarPagina("BEONE:NADA", pagina("Oi"), como(PASTOR)));
        status(400, c.salvarPagina("FRONTLINE:LOUVOR", pagina("Oi"), como(PASTOR)));
        assertTrue(paginas.isEmpty());
    }

    @Test
    void eventosSoLiderancaDoFrontlineEChefia() {
        DadosEvento bom = evento("2027-07-10", "2027-07-12", "", "FRONTLINE");
        status(200, c.criarEvento(bom, como(PASTOR)));
        status(200, c.criarEvento(bom, como(LIDER_FRONT)));
        status(200, c.mudarEvento(9L, bom, como(LIDER_FRONT)));
        status(200, c.apagarEvento(9L, como(LIDER_FRONT)));
        clearInvocations(eventos);
        for (long quem : new long[]{LIDER_BEONE, MEMBRO, CONVIDADO}) {
            status(409, c.criarEvento(bom, como(quem)));
            status(409, c.mudarEvento(9L, bom, como(quem)));
            status(409, c.apagarEvento(9L, como(quem)));
        }
        verify(eventos, never()).save(any());
        verify(eventos, never()).delete(any());
    }

    @Test
    void finalidadeDeCadaUnidadeEhDaLiderancaDoFrontline() throws Exception {
        assertEquals(Map.of(), c.finalidades());
        status(200, c.salvarFinalidades(Map.of("FRONTLINE", " Cuidar da juventude ", "BASE", " ", "OUTRA", "x"), como(LIDER_FRONT)));
        assertEquals(Map.of("FRONTLINE", "Cuidar da juventude"), c.finalidades());
        status(409, c.salvarFinalidades(Map.of("BEONE", "x"), como(LIDER_BEONE)));
        status(409, c.salvarFinalidades(Map.of("BEONE", "x"), como(MEMBRO)));
        status(400, c.salvarFinalidades(Map.of("BEONE", "a".repeat(1501)), como(PASTOR)));
        assertEquals(Map.of("FRONTLINE", "Cuidar da juventude"), c.finalidades());
    }

    @Test
    void conferaOsDadosDoEvento() {
        status(400, c.criarEvento(evento("2027-02-30", "", "", "BASE"), como(PASTOR)));
        status(400, c.criarEvento(evento("2027-07-10", "2027-07-09", "", "BASE"), como(PASTOR)));
        status(400, c.criarEvento(evento("2027-07-10", "", "ftp://x", "BASE"), como(PASTOR)));
        status(400, c.criarEvento(evento("2027-07-10", "", "", "OUTRA"), como(PASTOR)));
        status(404, c.mudarEvento(8L, evento("2027-07-10", "", "", "BASE"), como(PASTOR)));
        Evento e = (Evento) c.criarEvento(evento("2027-07-10", "2027-07-10", "", "BASE"), como(PASTOR)).getBody();
        assertNull(e.getDataFim()); // começa e termina no mesmo dia: é de um dia só
    }
}
