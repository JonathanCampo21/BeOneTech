package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.MigracaoFuncoes;
import com.frontline.frontline_tech.controller.EscalaController;
import com.frontline.frontline_tech.controller.MembroController;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.service.PdfService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FrontlineUnidadesTest {

    private Membro membroAntigo() {
        Membro m = new Membro();
        m.setNome("Teste");
        m.setDepartamentos(new ArrayList<>(List.of("LOUVOR", "SALT")));
        m.definirFuncoes("LOUVOR", "Vocal");
        m.setLiderDe("LOUVOR, MIDIA");
        return m;
    }

    @Test
    void prefixaDepartamentosFuncoesELideranca() {
        Membro m = membroAntigo();
        assertTrue(MigracaoFuncoes.prefixarUnidade(m));
        assertEquals(List.of("BEONE:LOUVOR", "BEONE:SALT"), m.getDepartamentos());
        assertEquals(Map.of("BEONE:LOUVOR", "Vocal"), m.getFuncoesPorDepartamento());
        assertEquals("BEONE:LOUVOR, BEONE:COMUNICAÇÃO", m.getLiderDe());
    }

    @Test
    void prefixarDuasVezesNaoMuda() {
        Membro m = membroAntigo();
        MigracaoFuncoes.prefixarUnidade(m);
        assertFalse(MigracaoFuncoes.prefixarUnidade(m));
        assertEquals(List.of("BEONE:LOUVOR", "BEONE:SALT"), m.getDepartamentos());
    }

    @Test
    void membroSemMinisterioNaoQuebra() {
        Membro m = new Membro();
        assertFalse(MigracaoFuncoes.prefixarUnidade(m));
    }

    @Test
    void escalaSemDepartamentoViraLouvorBeOne() {
        Escala e = new Escala();
        assertTrue(MigracaoFuncoes.prefixarUnidade(e));
        assertEquals("BEONE:LOUVOR", e.getDepartamento());
        Escala s = new Escala();
        s.setDepartamento("SALT");
        assertTrue(MigracaoFuncoes.prefixarUnidade(s));
        assertEquals("BEONE:SALT", s.getDepartamento());
        assertFalse(MigracaoFuncoes.prefixarUnidade(s));
    }

    @Test
    void listagemAceitaChaveAntiga() {
        MembroRepository membros = mock(MembroRepository.class);
        Membro m = membroAntigo();
        MigracaoFuncoes.prefixarUnidade(m);
        when(membros.findAllByOrderByNomeAsc()).thenReturn(List.of(m));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "membroRepository", membros);
        assertEquals(1, mc.listarMembros("LOUVOR").size());
        assertEquals("Vocal", mc.listarMembros("louvor").get(0).getFuncao());
        assertEquals(0, mc.listarMembros("BASE:LOUVOR").size());

        EscalaRepository escalas = mock(EscalaRepository.class);
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ec.listarEscalas("LOUVOR");
        verify(escalas).findByDepartamento("BEONE:LOUVOR");
    }

    @Test
    void escalaSalvaComChaveAntigaFicaNaUnidade() {
        EscalaRepository escalas = mock(EscalaRepository.class);
        when(escalas.save(any())).thenAnswer(i -> i.getArgument(0));
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        Escala nova = new Escala();
        nova.setDepartamento("LOUVOR");
        assertEquals("BEONE:LOUVOR", ec.criarEscala(nova).getDepartamento());

        Escala existente = new Escala();
        existente.setDepartamento("BEONE:LOUVOR");
        when(escalas.findById(1L)).thenReturn(Optional.of(existente));
        Escala editada = new Escala();
        editada.setDepartamento("midia");
        ec.atualizarEscala(1L, editada);
        assertEquals("BEONE:COMUNICAÇÃO", existente.getDepartamento());
    }

    @Test
    void vinteESeteSemOMaisVoltaParaVinteESeteMais() {
        // "+" vira espaço num endereço sem codificação: "27+" chegava como "27"
        assertEquals("BEONE:27+", com.frontline.frontline_tech.config.CatalogoUnidades.normalizar("BEONE:27"));
        assertEquals("BEONE:27+", com.frontline.frontline_tech.config.CatalogoUnidades.normalizar("27 "));
        Membro m = new Membro();
        m.setNome("Teste");
        m.setDepartamentos(new ArrayList<>(List.of("BEONE:27")));
        m.definirFuncoes("BEONE:27", "Organização");
        assertTrue(MigracaoFuncoes.prefixarUnidade(m));
        assertEquals(List.of("BEONE:27+"), m.getDepartamentos());
        assertEquals(Map.of("BEONE:27+", "Organização"), m.getFuncoesPorDepartamento());
    }

    @Test
    void pdfDeLouvorDaBaseUsaTemplateDeLouvor() {
        assertEquals("template-pdf-louvor", PdfService.templatePara("BASE:LOUVOR"));
        assertEquals("template-pdf-louvor", PdfService.templatePara(null));
        assertEquals("template-pdf-padrao", PdfService.templatePara("BASE:TECNICA"));
    }

    @Test
    void salvarMinisteriosNaoTiraLiderancaDoFrontlineENormalizaChavesAntigas() {
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.save(any())).thenAnswer(x -> x.getArgument(0));
        Membro lider = new Membro();
        lider.setId(9L);
        lider.setCargo("LIDER");
        lider.setDepartamentos(new ArrayList<>(List.of("BEONE:LOUVOR")));
        lider.setLiderDe("FRONTLINE:LOUVOR, BEONE:LOUVOR");
        when(membros.findById(9L)).thenReturn(Optional.of(lider));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "membroRepository", membros);

        Membro corpo = new Membro();
        corpo.setDepartamentos(List.of("LOUVOR", "SALT")); // página antiga em cache
        mc.atualizarMembro(9L, corpo, null);

        assertEquals(List.of("BEONE:LOUVOR", "BEONE:SALT"), lider.getDepartamentos());
        assertEquals("FRONTLINE:LOUVOR, BEONE:LOUVOR", lider.getLiderDe());
    }
}
