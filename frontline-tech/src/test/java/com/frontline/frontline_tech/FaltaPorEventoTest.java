package com.frontline.frontline_tech;

import com.frontline.frontline_tech.controller.IndisponibilidadeController;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Indisponibilidade;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IndisponibilidadeRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Falta ligada a um evento do dia: a regra do pastor olha só aquele evento. */
class FaltaPorEventoTest {

    private final IndisponibilidadeController c = new IndisponibilidadeController();
    private Membro lider, chamado;

    private static Escala escala(long id, String area, String titulo) {
        Escala e = new Escala();
        e.setId(id); e.setDepartamento(area); e.setTitulo(titulo); e.setData("2026-12-20"); e.setEquipe("Fic Chamado");
        return e;
    }

    @BeforeEach
    void setUp() {
        lider = new Membro(); lider.setId(1L); lider.setNome("Fic Líder"); lider.setCargo("LIDER"); lider.setLiderDe("FRONTLINE:LOUVOR");
        chamado = new Membro(); chamado.setId(2L); chamado.setNome("Fic Chamado"); chamado.setCargo("LIDER"); chamado.setLiderDe("FRONTLINE:LOUVOR");
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.findById(1L)).thenReturn(Optional.of(lider));
        when(membros.findAll()).thenReturn(List.of(lider, chamado));
        EscalaRepository escalas = mock(EscalaRepository.class);
        when(escalas.findByData("2026-12-20")).thenReturn(List.of(
                escala(10, "FRONTLINE:LOUVOR", "[LIDERANÇA] Reunião 19h30"), escala(11, "BEONE:LOUVOR", "Culto")));
        IndisponibilidadeRepository repo = mock(IndisponibilidadeRepository.class);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        ReflectionTestUtils.setField(c, "repo", repo);
        ReflectionTestUtils.setField(c, "membroRepository", membros);
        ReflectionTestUtils.setField(c, "escalaRepository", escalas);
    }

    private int marcar(Long escalaId) {
        Indisponibilidade f = new Indisponibilidade();
        f.setNomeMembro("Fic Chamado"); f.setData("2026-12-20"); f.setEscalaId(escalaId);
        return c.salvar(f, new UsernamePasswordAuthenticationToken("1", null, List.of())).getStatusCode().value();
    }

    @Test
    void faltaNoCultoDoDiaDaReuniaoPode() { assertEquals(200, marcar(11L)); }

    @Test
    void faltaNaReuniaoDaLiderancaContinuaSoDoPastor() {
        assertEquals(409, marcar(10L));
        assertEquals(409, marcar(null)); // sem evento: vale o dia todo, reunião junto
    }

    @Test
    void eventoDeOutroDiaERecusado() { assertEquals(409, marcar(99L)); }

    @Test
    void faltaDeEventoApagadoAindaSaiDaLista() {
        Indisponibilidade f = new Indisponibilidade();
        f.setId(5L); f.setNomeMembro("Fic Chamado"); f.setData("2026-12-20"); f.setEscalaId(99L);
        IndisponibilidadeRepository repo = (IndisponibilidadeRepository) ReflectionTestUtils.getField(c, "repo");
        when(repo.findById(5L)).thenReturn(Optional.of(f));
        assertEquals(200, c.deletar(5L, new UsernamePasswordAuthenticationToken("1", null, List.of())).getStatusCode().value());
    }
}
