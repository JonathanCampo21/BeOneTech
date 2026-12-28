package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.LiderancaFrontline;
import com.frontline.frontline_tech.config.MigracaoFuncoes;
import com.frontline.frontline_tech.controller.EscalaController;
import com.frontline.frontline_tech.controller.MembroController;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.service.PdfService;
import com.frontline.frontline_tech.service.AvisosService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FrontlineUnidadesTest {

    private final AvisosService avisos = mock(AvisosService.class);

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
    void contaDeDevNaoApareceNasListas() {
        Membro dev = new Membro(), pastor = new Membro();
        dev.setId(1L); dev.setNome("Developer"); dev.setCargo("DEV"); dev.setDepartamentos(new ArrayList<>(List.of("BEONE:LOUVOR")));
        pastor.setId(2L); pastor.setNome("Pastor"); pastor.setCargo("PASTOR"); pastor.setDepartamentos(new ArrayList<>(List.of("BEONE:LOUVOR")));
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.findAllByOrderByNomeAsc()).thenReturn(List.of(dev, pastor));
        when(membros.findById(1L)).thenReturn(Optional.of(dev));
        when(membros.findById(2L)).thenReturn(Optional.of(pastor));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);
        Authentication comoPastor = new UsernamePasswordAuthenticationToken("2", null, List.of());
        Authentication comoDev = new UsernamePasswordAuthenticationToken("1", null, List.of());

        assertEquals(List.of("Pastor"), mc.listar(null, false, comoPastor).stream().map(Membro::getNome).toList());
        assertEquals(List.of("Pastor"), mc.listar("BEONE:LOUVOR", false, comoPastor).stream().map(Membro::getNome).toList());
        assertEquals(List.of("Pastor"), mc.listar(null, false, comoDev).stream().map(Membro::getNome).toList(), "nem para o próprio Dev");
        assertEquals(List.of("Pastor"), mc.listar(null, true, comoPastor).stream().map(Membro::getNome).toList(), "só o Dev vê contas de Dev");
        assertEquals(2, mc.listar(null, true, comoDev).size(), "na gestão de acessos, o Dev vê a própria conta");
    }

    @Test
    void listagemAceitaChaveAntiga() {
        MembroRepository membros = mock(MembroRepository.class);
        Membro m = membroAntigo();
        MigracaoFuncoes.prefixarUnidade(m);
        when(membros.findAllByOrderByNomeAsc()).thenReturn(List.of(m));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);
        assertEquals(1, mc.listarMembros("LOUVOR").size());
        assertEquals("Vocal", mc.listarMembros("louvor").get(0).getFuncao());
        assertEquals(0, mc.listarMembros("BASE:LOUVOR").size());

        EscalaRepository escalas = mock(EscalaRepository.class);
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "areas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ReflectionTestUtils.setField(ec, "avisos", avisos);
        ec.listarEscalas("LOUVOR");
        verify(escalas).findByDepartamento("BEONE:LOUVOR");
    }

    @Test
    void remarcarPedeConfirmacaoDeNovoECancelarAvisa() {
        EscalaRepository escalas = mock(EscalaRepository.class);
        when(escalas.save(any())).thenAnswer(i -> i.getArgument(0));
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "areas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ReflectionTestUtils.setField(ec, "avisos", avisos);
        Escala guardada = reuniao("2026-12-15");
        guardada.setConfirmacoes("{\"Ana\":\"CONFIRMADO\"}");
        when(escalas.findById(1L)).thenReturn(Optional.of(guardada));

        Authentication pastor = logado(ec, "PASTOR", "");
        assertTrue(((Escala) ec.atualizarEscala(1L, reuniao("2026-12-15"), pastor).getBody()).getConfirmacoes().contains("CONFIRMADO"));
        assertEquals("{}", ((Escala) ec.atualizarEscala(1L, reuniao("2026-12-18"), pastor).getBody()).getConfirmacoes());
        verify(avisos).reuniaoRemarcada(guardada, "[EQUIPE] Geral, 20h", "2026-12-15", "Ana");

        ec.excluirEscala(1L, pastor);
        verify(escalas).delete(guardada);
        verify(avisos).reuniaoCancelada(guardada);
    }

    /** Põe no controlador uma pessoa logada com o cargo e a liderança dados. */
    private static Authentication logado(EscalaController ec, String cargo, String liderDe) {
        Membro m = new Membro();
        m.setId(9L); m.setNome("Quem Pede"); m.setCargo(cargo); m.setLiderDe(liderDe);
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.findById(9L)).thenReturn(Optional.of(m));
        ReflectionTestUtils.setField(ec, "membroRepository", membros);
        return new UsernamePasswordAuthenticationToken("9", null, List.of());
    }

    @Test
    void escalaSoMudaQuemLideraAArea() {
        EscalaRepository escalas = mock(EscalaRepository.class);
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "areas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ReflectionTestUtils.setField(ec, "avisos", avisos);
        Escala guardada = reuniao("2026-12-15");
        when(escalas.findById(1L)).thenReturn(Optional.of(guardada));

        Authentication voluntario = logado(ec, "MEMBRO", "");
        assertEquals(409, ec.criarEscala(reuniao("2026-12-20"), voluntario).getStatusCode().value());
        assertEquals(409, ec.atualizarEscala(1L, reuniao("2026-12-20"), voluntario).getStatusCode().value());
        assertEquals(409, ec.excluirEscala(1L, voluntario).getStatusCode().value());
        Authentication liderBase = logado(ec, "LIDER", "BASE:LOUVOR");
        assertEquals(409, ec.excluirEscala(1L, liderBase).getStatusCode().value());
        Escala paraBase = reuniao("2026-12-20");
        paraBase.setDepartamento("BASE:LOUVOR");
        assertEquals(409, ec.atualizarEscala(1L, paraBase, liderBase).getStatusCode().value(), "tirar de outra área também conta");
        verify(escalas, never()).save(any());
        verify(escalas, never()).delete(any());
        assertEquals(403, ec.criarEscala(reuniao("2026-12-20"), null).getStatusCode().value());
    }

    private static Escala reuniao(String data) {
        Escala e = new Escala();
        e.setTitulo("[EQUIPE] Geral, 20h"); e.setData(data); e.setEquipe("Ana"); e.setDepartamento("BEONE:LOUVOR");
        return e;
    }

    @Test
    void escalaSalvaComChaveAntigaFicaNaUnidade() {
        EscalaRepository escalas = mock(EscalaRepository.class);
        when(escalas.save(any())).thenAnswer(i -> i.getArgument(0));
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "areas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ReflectionTestUtils.setField(ec, "avisos", avisos);
        Escala nova = new Escala();
        nova.setDepartamento("LOUVOR");
        Authentication pastor = logado(ec, "PASTOR", "");
        assertEquals("BEONE:LOUVOR", ((Escala) ec.criarEscala(nova, pastor).getBody()).getDepartamento());

        Escala existente = new Escala();
        existente.setDepartamento("BEONE:LOUVOR");
        when(escalas.findById(1L)).thenReturn(Optional.of(existente));
        Escala editada = new Escala();
        editada.setDepartamento("midia");
        ec.atualizarEscala(1L, editada, pastor);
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
    void pdfSegueAMarcaDaUnidadeOuADoFrontline() {
        assertEquals("marca-base", PdfService.marcaPara("BASE:LOUVOR", false));
        assertEquals("marca-beone", PdfService.marcaPara(null, false));
        assertEquals("marca-frontline", PdfService.marcaPara("BASE:LOUVOR", true));
    }

    @Test
    void reunioesNaoEntramNoPdfDoMes() {
        assertTrue(PdfService.ehReuniao("[LIDERANÇA] Metas"));
        assertTrue(PdfService.ehReuniao("[EQUIPE] Ensaio"));
        assertTrue(PdfService.ehReuniao("[LIDERADOS] Papo"));
        assertFalse(PdfService.ehReuniao("Culto de Sexta"));
        assertFalse(PdfService.ehReuniao(null));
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
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);

        Membro corpo = new Membro();
        corpo.setDepartamentos(List.of("LOUVOR", "SALT")); // página antiga em cache
        when(membros.findById(1L)).thenReturn(Optional.of(pessoa(1L, "Admin", "ADMIN", "")));
        mc.atualizarMembro(9L, corpo, null, como(1));

        // BASE:LOUVOR entra sozinho: lidera o Louvor no Frontline
        assertEquals(List.of("BEONE:LOUVOR", "BEONE:SALT", "BASE:LOUVOR"), lider.getDepartamentos());
        assertEquals("FRONTLINE:LOUVOR, BEONE:LOUVOR", lider.getLiderDe());
    }

    // ---- Confirmar presença ----

    private static Authentication como(long id) {
        return new UsernamePasswordAuthenticationToken(String.valueOf(id), null, List.of());
    }

    private static Membro pessoa(long id, String nome, String cargo, String liderDe) {
        Membro m = new Membro();
        m.setId(id);
        m.setNome(nome);
        m.setCargo(cargo);
        m.setLiderDe(liderDe);
        m.setDepartamentos(new ArrayList<>());
        return m;
    }

    @Test
    void confirmarPresencaMudaSoARespostaDeQuemConfirma() {
        EscalaRepository escalas = mock(EscalaRepository.class);
        MembroRepository membros = mock(MembroRepository.class);
        when(escalas.save(any())).thenAnswer(i -> i.getArgument(0));
        Escala e = new Escala();
        e.setTitulo("Culto");
        e.setEquipe("José Lima (Baixo)\nAna (Vocal)");
        e.setConfirmacoes("{\"Ana\":\"CONFIRMADO\"}");
        when(escalas.findById(1L)).thenReturn(Optional.of(e));
        when(membros.findById(7L)).thenReturn(Optional.of(pessoa(7L, "jose  lima", "MEMBRO", "")));
        when(membros.findById(8L)).thenReturn(Optional.of(pessoa(8L, "Intruso", "MEMBRO", "")));
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "areas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ReflectionTestUtils.setField(ec, "avisos", avisos);
        ReflectionTestUtils.setField(ec, "membroRepository", membros);

        when(escalas.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals(200, ec.responderPresenca(1L, Map.of("resposta", "RECUSADO"), como(7)).getStatusCode().value());
        ec.responderPresenca(1L, Map.of("resposta", "RECUSADO"), como(7));
        verify(avisos, times(1)).presencaRecusada(any(), any()); // tocar de novo em "Não vou" não avisa duas vezes
        // guarda com o nome que está na escala, e a resposta da Ana continua lá
        assertTrue(e.getConfirmacoes().contains("\"José Lima\":\"RECUSADO\""));
        assertTrue(e.getConfirmacoes().contains("\"Ana\":\"CONFIRMADO\""));

        assertEquals(409, ec.responderPresenca(1L, Map.of("resposta", "CONFIRMADO"), como(8)).getStatusCode().value());
        assertEquals(400, ec.responderPresenca(1L, Map.of("resposta", "talvez"), como(7)).getStatusCode().value());

        // reunião de liderança não tem lista: responde quem lidera naquele nível, e a chefia
        e.setTitulo("[LIDERANÇA] Metas");
        e.setEquipe("");
        e.setDepartamento("FRONTLINE:LOUVOR");
        when(membros.findById(9L)).thenReturn(Optional.of(pessoa(9L, "Líder F", "LIDER", "FRONTLINE:LOUVOR")));
        when(membros.findById(10L)).thenReturn(Optional.of(pessoa(10L, "Líder B", "LIDER", "BEONE:LOUVOR")));
        when(membros.findById(11L)).thenReturn(Optional.of(pessoa(11L, "Pastor", "PASTOR", "")));
        for (long id : new long[]{9, 11}) assertEquals(200, ec.responderPresenca(1L, Map.of("resposta", "CONFIRMADO"), como(id)).getStatusCode().value());
        for (long id : new long[]{8, 10}) assertEquals(409, ec.responderPresenca(1L, Map.of("resposta", "CONFIRMADO"), como(id)).getStatusCode().value());
        assertTrue(e.getConfirmacoes().contains("\"Líder F\":\"CONFIRMADO\""));
    }

    // ---- Liderança do Frontline ----

    @Test
    void liderDoFrontlineEntraNaListaDasDuasUnidades() {
        Membro m = pessoa(1L, "Líder", "LIDER", "FRONTLINE:LOUVOR");
        assertTrue(LiderancaFrontline.sincronizar(m, ""));
        assertEquals(List.of("BEONE:LOUVOR", "BASE:LOUVOR"), m.getDepartamentos());
        assertFalse(LiderancaFrontline.sincronizar(m, "FRONTLINE:LOUVOR"));

        Membro kids = pessoa(2L, "Kids", "LIDER", "FRONTLINE:KIDS");
        LiderancaFrontline.sincronizar(kids, null);
        assertEquals(List.of("BEONE:KIDS"), kids.getDepartamentos()); // a Base não tem Kids
    }

    @Test
    void deixarDeLiderarTiraSoDeOndeAPessoaNaoServe() {
        Membro m = pessoa(1L, "Líder", "LIDER", "FRONTLINE:LOUVOR");
        LiderancaFrontline.sincronizar(m, "");
        m.definirFuncoes("BASE:LOUVOR", "Baixo");
        m.setLiderDe("");
        assertTrue(LiderancaFrontline.sincronizar(m, "FRONTLINE:LOUVOR"));
        assertEquals(List.of("BASE:LOUVOR"), m.getDepartamentos());
    }

    @Test
    void cadastrarLiderancaDoFrontlineSoAChefia() {
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.save(any())).thenAnswer(i -> i.getArgument(0));
        Membro alvo = pessoa(5L, "Nova Líder", "MEMBRO", "BEONE:SALT");
        alvo.setDepartamentos(new ArrayList<>(List.of("BEONE:SALT")));
        when(membros.findById(5L)).thenReturn(Optional.of(alvo));
        when(membros.findById(1L)).thenReturn(Optional.of(pessoa(1L, "Admin", "ADMIN", "")));
        when(membros.findById(2L)).thenReturn(Optional.of(pessoa(2L, "Líder da Base", "LIDER", "BASE:LOUVOR")));
        when(membros.findById(3L)).thenReturn(Optional.of(pessoa(3L, "Líder Frontline", "LIDER", "FRONTLINE:LOUVOR")));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);

        var dados = new MembroController.DadosLideranca(5L, null, null, Map.of("BASE:LOUVOR", "Vocal", "BEONE:SALT", "Apoio"));
        assertEquals(403, mc.salvarLiderancaFrontline("FRONTLINE:LOUVOR", dados, como(2)).getStatusCode().value());
        assertEquals(400, mc.salvarLiderancaFrontline("BEONE:27+", dados, como(1)).getStatusCode().value()); // 27+ não é do Frontline
        assertEquals(403, mc.salvarLiderancaFrontline("FRONTLINE:LOUVOR", dados, como(3)).getStatusCode().value());
        assertEquals(200, mc.salvarLiderancaFrontline("FRONTLINE:LOUVOR", dados, como(1)).getStatusCode().value());
        assertEquals("LIDER", alvo.getCargo());
        assertEquals("BEONE:SALT, FRONTLINE:LOUVOR", alvo.getLiderDe());
        assertEquals(List.of("BEONE:SALT", "BEONE:LOUVOR", "BASE:LOUVOR"), alvo.getDepartamentos());
        // só mexe nas funções do ministério dessa liderança
        assertEquals(Map.of("BASE:LOUVOR", "Vocal"), alvo.getFuncoesPorDepartamento());

        assertEquals(403, mc.removerLiderancaFrontline(5L, "FRONTLINE:LOUVOR", como(3)).getStatusCode().value());
        assertEquals(403, mc.removerLiderancaFrontline(5L, "FRONTLINE:LOUVOR", como(2)).getStatusCode().value());
        assertEquals(200, mc.removerLiderancaFrontline(5L, "FRONTLINE:LOUVOR", como(1)).getStatusCode().value());
        assertEquals("BEONE:SALT", alvo.getLiderDe());
        assertEquals("LIDER", alvo.getCargo()); // ainda lidera o SALT
        assertEquals(List.of("BEONE:SALT", "BASE:LOUVOR"), alvo.getDepartamentos());
    }

    @Test
    void liderDeUmaUnidadeEscolhidoNaTelaDoFrontline() {
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.save(any())).thenAnswer(i -> i.getArgument(0));
        Membro alvo = pessoa(5L, "Nova Líder", "MEMBRO", "");
        alvo.setDepartamentos(new ArrayList<>(List.of("BEONE:SALT", "BEONE:LOUVOR")));
        when(membros.findById(5L)).thenReturn(Optional.of(alvo));
        when(membros.findById(1L)).thenReturn(Optional.of(pessoa(1L, "Admin", "ADMIN", "")));
        when(membros.findById(3L)).thenReturn(Optional.of(pessoa(3L, "Líder Frontline", "LIDER", "FRONTLINE:LOUVOR")));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);

        var dados = new MembroController.DadosLideranca(5L, null, null, Map.of("BEONE:LOUVOR", "Vocal", "BASE:LOUVOR", "Baixo"));
        assertEquals(403, mc.salvarLiderancaFrontline("BEONE:LOUVOR", dados, como(3)).getStatusCode().value());
        assertEquals(200, mc.salvarLiderancaFrontline("BEONE:LOUVOR", dados, como(1)).getStatusCode().value());
        assertEquals("LIDER", alvo.getCargo());
        assertEquals("BEONE:LOUVOR", alvo.getLiderDe());
        assertEquals(List.of("BEONE:SALT", "BEONE:LOUVOR"), alvo.getDepartamentos(), "só a unidade escolhida");
        assertEquals(Map.of("BEONE:LOUVOR", "Vocal"), alvo.getFuncoesPorDepartamento());

        Membro novo = (Membro) mc.salvarLiderancaFrontline("BASE:LOUVOR",
                new MembroController.DadosLideranca(null, "Fic Base", "11", null), como(1)).getBody();
        assertEquals("BASE:LOUVOR", novo.getLiderDe());
        assertEquals(List.of("BASE:LOUVOR"), novo.getDepartamentos());

        assertEquals(200, mc.removerLiderancaFrontline(5L, "BEONE:LOUVOR", como(1)).getStatusCode().value());
        assertEquals("", alvo.getLiderDe());
        assertEquals("MEMBRO", alvo.getCargo());
        assertEquals(List.of("BEONE:SALT", "BEONE:LOUVOR"), alvo.getDepartamentos(), "continua servindo lá");
    }

    @Test
    void liderEGestorDaUnidadeEscolhidosNaTelaDoFrontline() {
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.save(any())).thenAnswer(i -> i.getArgument(0));
        Membro alvo = pessoa(5L, "Nova Líder", "MEMBRO", "");
        alvo.setDepartamentos(new ArrayList<>(List.of("BEONE:SALT")));
        when(membros.findById(5L)).thenReturn(Optional.of(alvo));
        when(membros.findById(1L)).thenReturn(Optional.of(pessoa(1L, "Admin", "ADMIN", "")));
        when(membros.findById(3L)).thenReturn(Optional.of(pessoa(3L, "Líder Frontline", "LIDER", "FRONTLINE:LOUVOR")));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);
        var dados = new MembroController.DadosLideranca(5L, null, null, null);

        assertEquals(403, mc.salvarLiderancaUnidade("BEONE", "GESTOR", dados, como(3)).getStatusCode().value());
        assertEquals(400, mc.salvarLiderancaUnidade("FRONTLINE", "GESTOR", dados, como(1)).getStatusCode().value());
        assertEquals(400, mc.salvarLiderancaUnidade("BEONE", "PASTOR", dados, como(1)).getStatusCode().value());
        assertEquals(200, mc.salvarLiderancaUnidade("BEONE", "GESTOR", dados, como(1)).getStatusCode().value());
        assertEquals("BEONE", alvo.getGestorDe());
        assertEquals("MEMBRO", alvo.getCargo());
        assertEquals(List.of("BEONE:SALT"), alvo.getDepartamentos(), "não entra em nenhuma lista");

        assertEquals(200, mc.salvarLiderancaUnidade("BEONE", "LIDER", dados, como(1)).getStatusCode().value());
        assertEquals("BEONE", alvo.getLiderDaUnidade());
        assertEquals("", alvo.getGestorDe(), "na mesma unidade é um ou outro");
        assertEquals("LIDER", alvo.getCargo());

        assertEquals(200, mc.removerLiderancaUnidade(5L, "BEONE", como(1)).getStatusCode().value());
        assertEquals("", alvo.getLiderDaUnidade());
        assertEquals("MEMBRO", alvo.getCargo());

        Membro novo = (Membro) mc.salvarLiderancaUnidade("BASE", "LIDER", new MembroController.DadosLideranca(null, "Fic Base", "11", null), como(1)).getBody();
        assertEquals("BASE", novo.getLiderDaUnidade());
        assertEquals("LIDER", novo.getCargo());
    }

    @Test
    void gestorPorMinisterioDeAntesSaiDaFicha() {
        Membro m = pessoa(1L, "Fic", "MEMBRO", "");
        m.setGestorDe("BEONE:SALT, BASE");
        assertTrue(MigracaoFuncoes.gestorSoDeUnidade(m));
        assertEquals("BASE", m.getGestorDe());
        assertFalse(MigracaoFuncoes.gestorSoDeUnidade(m));
    }

    @Test
    void cadastrarLiderancaComNomeNovoCriaAFicha() {
        MembroRepository membros = mock(MembroRepository.class);
        when(membros.save(any())).thenAnswer(i -> i.getArgument(0));
        when(membros.findById(1L)).thenReturn(Optional.of(pessoa(1L, "Admin", "ADMIN", "")));
        MembroController mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", membros);
        assertEquals(400, mc.salvarLiderancaFrontline("FRONTLINE:LOUVOR", new MembroController.DadosLideranca(null, " ", null, null), como(1)).getStatusCode().value());
        Membro novo = (Membro) mc.salvarLiderancaFrontline("FRONTLINE:LOUVOR",
                new MembroController.DadosLideranca(null, " Maria Nova ", "11", null), como(1)).getBody();
        assertEquals("Maria Nova", novo.getNome());
        assertEquals("LIDER", novo.getCargo());
        assertFalse(novo.isTemAcesso());
        assertEquals(List.of("BEONE:LOUVOR", "BASE:LOUVOR"), novo.getDepartamentos());
    }

    @Test
    void linkDoWhatsappAbreSoAEscalaDoCodigoENuncaReuniao() {
        EscalaRepository escalas = mock(EscalaRepository.class);
        EscalaController ec = new EscalaController();
        ReflectionTestUtils.setField(ec, "areas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(ec, "escalaRepository", escalas);
        ReflectionTestUtils.setField(ec, "avisos", avisos);
        ReflectionTestUtils.setField(ec, "louvorRepository", mock(com.frontline.frontline_tech.repository.LouvorRepository.class));
        Escala culto = new Escala();
        culto.setTitulo("Culto");
        culto.setEquipe("Ana (Vocal)");
        culto.garantirCodigoLink();
        String codigo = culto.getCodigoLink();
        culto.garantirCodigoLink();
        assertEquals(codigo, culto.getCodigoLink()); // editar a escala não quebra o link já enviado
        Escala reuniao = new Escala();
        reuniao.setTitulo("[LIDERANÇA] Reunião");
        when(escalas.findByCodigoLink(codigo)).thenReturn(Optional.of(culto));
        when(escalas.findByCodigoLink("r")).thenReturn(Optional.of(reuniao));
        assertEquals("Ana (Vocal)", ec.abrirPeloLink(codigo).getBody().equipe());
        assertEquals(404, ec.abrirPeloLink("r").getStatusCode().value());
        assertEquals(404, ec.abrirPeloLink("1").getStatusCode().value());
    }
}
