package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.model.*;
import com.frontline.frontline_tech.repository.*;
import com.frontline.frontline_tech.service.AvisosService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** O aviso sai em segundo plano: precisa levar junto a igreja da escala. */
class AvisosPorIgrejaTest {

    private final MembroRepository membros = mock(MembroRepository.class);
    private final EscalaRepository escalas = mock(EscalaRepository.class);
    private final AparelhoRepository aparelhos = mock(AparelhoRepository.class);
    private final IgrejaRepository igrejas = mock(IgrejaRepository.class);
    private final BlockingQueue<Long> consultadas = new LinkedBlockingQueue<>();
    private final AvisosService avisos = new AvisosService(aparelhos, mock(ChaveAvisosRepository.class), membros, escalas, igrejas);

    {
        when(aparelhos.count()).thenReturn(1L);
        when(membros.findAll()).thenAnswer(i -> { consultadas.add(IgrejaAtual.atual()); return List.of(); });
    }

    private static Escala escala() {
        Escala e = new Escala();
        e.setTitulo("Culto");
        e.setData(LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(1).toString());
        e.setEquipe("Ana Silva (Vocal)");
        return e;
    }

    @Test
    void oAvisoProcuraPessoasSoNaIgrejaDaEscala() throws Exception {
        IgrejaAtual.em(7L, () -> { avisos.escalaSalva(escala(), null); return null; });
        assertEquals(7L, consultadas.poll(5, TimeUnit.SECONDS));
    }

    @Test
    void oLembretePassaPorCadaIgreja() throws Exception {
        Igreja sete = new Igreja("Sete", Igreja.Tipo.REGIONAL), oito = new Igreja("Oito", Igreja.Tipo.FILHA);
        ReflectionTestUtils.setField(sete, "id", 7L);
        ReflectionTestUtils.setField(oito, "id", 8L);
        when(igrejas.findAll()).thenReturn(List.of(sete, oito));
        when(escalas.findByData(any())).thenAnswer(i -> i.getArgument(0).equals(escala().getData()) ? List.of(escala()) : List.of());
        when(escalas.marcarLembrete(any(), any())).thenReturn(1);
        avisos.lembrarTodas();
        assertEquals(Set.of(7L, 8L), Set.of(consultadas.poll(5, TimeUnit.SECONDS), consultadas.poll(5, TimeUnit.SECONDS)));
    }
}
