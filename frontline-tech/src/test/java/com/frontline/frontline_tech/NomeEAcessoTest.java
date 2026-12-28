package com.frontline.frontline_tech;

import com.frontline.frontline_tech.controller.MembroController;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Indisponibilidade;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IndisponibilidadeRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.security.SecurityFilter;
import com.frontline.frontline_tech.security.TokenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** O nome liga a pessoa às escalas, respostas e faltas dela; e só quem tem ficha usa o sistema. */
class NomeEAcessoTest {

    private final MembroRepository membros = mock(MembroRepository.class);
    private final EscalaRepository escalas = mock(EscalaRepository.class);
    private final IndisponibilidadeRepository faltas = mock(IndisponibilidadeRepository.class);
    private final MembroController mc = new MembroController();
    private final List<Membro> todos = new ArrayList<>();
    private final Escala escala = new Escala();
    private final Indisponibilidade falta = new Indisponibilidade();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);
        ReflectionTestUtils.setField(mc, "escalaRepository", escalas);
        ReflectionTestUtils.setField(mc, "indisponibilidadeRepository", faltas);
        when(membros.save(any())).thenAnswer(i -> i.getArgument(0));
        when(membros.findAll()).thenReturn(todos);
        ficha(1, "Ana Lima");
        ficha(2, "José Souza");
        escala.setEquipe("Ana Lima (Vocal)\nAna Lima (Violão)\nMariana Lima (Vocal)");
        escala.setConfirmacoes("{\"Ana Lima\":\"CONFIRMADO\",\"Mariana Lima\":\"RECUSADO\"}");
        when(escalas.findAll()).thenReturn(List.of(escala));
        falta.setNomeMembro("Ana Lima");
        when(faltas.findAll()).thenReturn(List.of(falta));
    }

    @AfterEach
    void limpar() { SecurityContextHolder.clearContext(); }

    private Membro ficha(long id, String nome) {
        Membro m = new Membro();
        m.setId(id);
        m.setNome(nome);
        m.setCargo("MEMBRO");
        m.setDepartamentos(new ArrayList<>(List.of("BEONE:LOUVOR")));
        todos.add(m);
        when(membros.findById(id)).thenReturn(Optional.of(m));
        return m;
    }

    private int renomear(String para) {
        Membro corpo = new Membro();
        corpo.setNome(para);
        return mc.atualizarMembro(1L, corpo, null, PermissaoFichaTest.como(1)).getStatusCode().value();
    }

    @Test
    void trocarONomeLevaEscalasRespostasEFaltas() {
        assertEquals(200, renomear("Ana Prado"));
        assertEquals("Ana Prado (Vocal)\nAna Prado (Violão)\nMariana Lima (Vocal)", escala.getEquipe());
        assertEquals("{\"Ana Prado\":\"CONFIRMADO\",\"Mariana Lima\":\"RECUSADO\"}", escala.getConfirmacoes());
        assertEquals("Ana Prado", falta.getNomeMembro());
    }

    @Test
    void nomeDeOutraPessoaNaoPode() {
        assertEquals(409, renomear("jose  SOUZA"));
        verify(membros, never()).save(any());
        assertEquals("Ana Lima", falta.getNomeMembro());
    }

    @Test
    void comOutraFichaDeMesmoNomeAsEscalasFicam() {
        ficha(3, "ana lima");
        assertEquals(200, renomear("Ana Prado"));
        assertTrue(escala.getEquipe().startsWith("Ana Lima (Vocal)"));
    }

    @Test
    void cadastrarSemAcentoVinculaAFichaQueJaExiste() {
        Membro corpo = new Membro();
        corpo.setNome("Jose Souza");
        todos.get(0).setCargo("PASTOR");
        Membro salvo = (Membro) mc.adicionarMembro(corpo, "BASE:LOUVOR", PermissaoFichaTest.como(1)).getBody();
        assertEquals(2L, salvo.getId());
        assertEquals("José Souza", salvo.getNome());
    }

    @Test
    void buscarPorNomePrefereOIdentico() {
        ficha(3, "Jose Souza");
        assertEquals(3L, mc.buscarPorNome("Jose Souza").getBody().getId());
        assertEquals(2L, mc.buscarPorNome("José Souza").getBody().getId());
    }

    private boolean entra(long id) throws Exception {
        SecurityContextHolder.clearContext();
        TokenService tokens = new TokenService();
        ReflectionTestUtils.setField(tokens, "secret", "segredo-de-teste");
        SecurityFilter filtro = new SecurityFilter();
        ReflectionTestUtils.setField(filtro, "tokenService", tokens);
        ReflectionTestUtils.setField(filtro, "membroRepository", membros);
        Membro m = new Membro();
        m.setId(id);
        m.setCargo("MEMBRO");
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/membros");
        req.addHeader("Authorization", "Bearer " + tokens.gerarToken(m));
        filtro.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication() != null;
    }

    @Test
    void registrarOAcessoNaoRegravaAFicha() throws Exception {
        Igreja igreja = new Igreja("Teste", Igreja.Tipo.REGIONAL);
        ReflectionTestUtils.setField(igreja, "id", 1L);
        when(membros.igrejaDe(1L)).thenReturn(Optional.of(igreja));
        assertTrue(entra(1));
        verify(membros).registrarAcesso(eq(1L), any());
        verify(membros, never()).save(any());
        assertFalse(entra(50));
    }
}
