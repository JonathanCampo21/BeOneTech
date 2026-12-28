package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.MigracaoFuncoes;
import com.frontline.frontline_tech.controller.MembroController;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IndisponibilidadeRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FuncoesPorMinisterioTest {

    private MembroRepository repo;
    private MembroController controller;

    @BeforeEach
    void setUp() {
        repo = mock(MembroRepository.class);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(repo.findById(99L)).thenReturn(Optional.of(membro(99, "Admin", "ADMIN")));
        controller = new MembroController();
        ReflectionTestUtils.setField(controller, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(controller, "membroRepository", repo);
        ReflectionTestUtils.setField(controller, "escalaRepository", mock(EscalaRepository.class));
        ReflectionTestUtils.setField(controller, "indisponibilidadeRepository", mock(IndisponibilidadeRepository.class));
    }

    private static Membro membro(long id, String nome, String cargo, String... depts) {
        Membro m = new Membro();
        m.setId(id);
        m.setNome(nome);
        m.setCargo(cargo);
        m.setDepartamentos(new ArrayList<>(List.of(depts)));
        return m;
    }

    private static boolean migrar(Membro m) throws Exception {
        Method metodo = MigracaoFuncoes.class.getDeclaredMethod("migrar", Membro.class);
        metodo.setAccessible(true);
        return (boolean) metodo.invoke(null, m);
    }

    @Test
    // dados como ficam no banco após a migração (BEONE:); as chamadas usam chaves antigas de propósito
    void listagemMostraSoQuemTemVinculoESoAsFuncoesDoMinisterio() {
        Membro ana = membro(1, "Ana", "MEMBRO", "BEONE:LOUVOR", "BEONE:SALT");
        ana.definirFuncoes("BEONE:LOUVOR", "Vocal");
        ana.definirFuncoes("BEONE:SALT", "Conselheiro");
        Membro convidado = membro(2, "Visitante", "CONVIDADO");
        Membro pastor = membro(3, "Pr. João", "PASTOR");
        when(repo.findAllByOrderByNomeAsc()).thenReturn(List.of(ana, convidado, pastor));

        List<Membro> louvor = controller.listarMembros("LOUVOR");
        assertEquals(List.of("Ana"), louvor.stream().map(Membro::getNome).toList());
        assertEquals("Vocal", louvor.get(0).getFuncao());

        assertEquals("Conselheiro", controller.listarMembros("SALT").get(0).getFuncao());
        assertTrue(controller.listarMembros("27+").isEmpty());
    }

    @Test
    void listagemDoFrontlineJuntaAsDuasUnidadesSemRepetir() {
        Membro ana = membro(1, "Ana", "MEMBRO", "BEONE:LOUVOR", "BASE:LOUVOR");
        ana.definirFuncoes("BEONE:LOUVOR", "Vocal, Baixo");
        ana.definirFuncoes("BASE:LOUVOR", "Vocal, Violão");
        Membro bia = membro(2, "Bia", "MEMBRO", "BASE:LOUVOR", "BEONE:SALT");
        bia.definirFuncoes("BEONE:SALT", "Conselheiro");
        when(repo.findAllByOrderByNomeAsc()).thenReturn(List.of(ana, bia, membro(3, "Caio", "MEMBRO", "BASE:JOIN")));

        List<Membro> louvor = controller.listarMembros("FRONTLINE:LOUVOR");
        assertEquals(List.of("Ana", "Bia"), louvor.stream().map(Membro::getNome).toList());
        assertEquals("Vocal, Baixo, Violão", louvor.get(0).getFuncao());
        assertEquals("", louvor.get(1).getFuncao());
    }

    @Test
    void editarFuncaoNumMinisterioNaoMexeNoOutro() {
        Membro ana = membro(1, "Ana", "MEMBRO", "BEONE:LOUVOR", "BEONE:SALT");
        ana.definirFuncoes("BEONE:LOUVOR", "Vocal");
        ana.definirFuncoes("BEONE:SALT", "Conselheiro");
        when(repo.findById(1L)).thenReturn(Optional.of(ana));

        Membro corpo = new Membro();
        corpo.setFuncao("Vocal, Violão");
        corpo.setDepartamentos(List.of("LOUVOR", "SALT"));
        controller.atualizarMembro(1L, corpo, "LOUVOR", PermissaoFichaTest.como(99));

        assertEquals("Vocal, Violão", ana.getFuncoesPorDepartamento().get("BEONE:LOUVOR"));
        assertEquals("Conselheiro", ana.getFuncoesPorDepartamento().get("BEONE:SALT"));
    }

    @Test
    void salvarPerfilSemLiderancaNaoTiraALideranca() throws Exception {
        Membro lider = membro(1, "Bia", "LIDER", "LOUVOR");
        lider.setLiderDe("LOUVOR");
        lider.definirFuncoes("LOUVOR", "Ministro");
        when(repo.findById(1L)).thenReturn(Optional.of(lider));

        // O que o Perfil envia (só dados pessoais), desserializado como o Spring faz
        Membro corpo = new com.fasterxml.jackson.databind.ObjectMapper()
                .readValue("{\"nome\":\"Bia Souza\",\"whatsapp\":\"24988887777\"}", Membro.class);
        controller.atualizarMembro(1L, corpo, null, PermissaoFichaTest.como(99));

        assertEquals("LOUVOR", lider.getLiderDe());
        assertEquals("LIDER", lider.getCargo());
        assertEquals(List.of("LOUVOR"), lider.getDepartamentos());
        assertEquals("Ministro", lider.getFuncoesPorDepartamento().get("LOUVOR"));
    }

    @Test
    void sairDeUmMinisterioApagaFuncaoELiderancaSoDele() {
        Membro caio = membro(1, "Caio", "LIDER", "BEONE:LOUVOR", "BEONE:JOIN");
        caio.setLiderDe("BEONE:LOUVOR, BEONE:JOIN");
        caio.definirFuncoes("BEONE:LOUVOR", "Baixo");
        caio.definirFuncoes("BEONE:JOIN", "Coordenador");
        when(repo.findById(1L)).thenReturn(Optional.of(caio));

        Membro corpo = new Membro();
        corpo.setDepartamentos(List.of("LOUVOR"));
        controller.atualizarMembro(1L, corpo, null, PermissaoFichaTest.como(99));

        assertEquals(Map.of("BEONE:LOUVOR", "Baixo"), caio.getFuncoesPorDepartamento());
        assertEquals("BEONE:LOUVOR", caio.getLiderDe());
    }

    @Test
    void migracaoDistribuiFuncoesPeloCatalogo() throws Exception {
        Membro ana = membro(1, "Ana", "MEMBRO", "LOUVOR", "SALT", "JOIN");
        ana.setFuncaoLegada("Vocal, Intercessão, Boas Vindas, Algo Novo");
        assertTrue(migrar(ana));

        assertEquals("Vocal, Algo Novo", ana.getFuncoesPorDepartamento().get("LOUVOR"));
        assertEquals("Intercessão", ana.getFuncoesPorDepartamento().get("SALT"));
        assertEquals("Boas Vindas", ana.getFuncoesPorDepartamento().get("JOIN"));
        assertNull(ana.getFuncaoLegada());
        assertFalse(migrar(ana), "rodar de novo não muda nada");
    }

    @Test
    void migracaoLevaFichaAntigaSemMinisterioParaOLouvor() throws Exception {
        Membro antigo = membro(1, "Davi", "LIDER");
        antigo.setFuncaoLegada("Diretor Musical, Guitarra");
        migrar(antigo);
        assertEquals(List.of("LOUVOR"), antigo.getDepartamentos());
        assertEquals("LOUVOR", antigo.getLiderDe());
        assertEquals("Diretor Musical, Guitarra", antigo.getFuncoesPorDepartamento().get("LOUVOR"));

        Membro convidado = membro(2, "Visitante", "CONVIDADO");
        convidado.setFuncaoLegada("Vocal");
        migrar(convidado);
        assertTrue(convidado.getDepartamentos().isEmpty());
    }
    @Test
    void funcoesQueSairamDoCatalogoSaemDasFichas() {
        Membro m = new Membro();
        m.getFuncoesPorDepartamento().putAll(Map.of(
                "BEONE:COMUNICAÇÃO", "Fotografia, Transmissão, Camera transmissão",
                "BEONE:TECNICA", "Transmissão",
                "BASE:SALT", "Conselheiro, Intercessão, Líder de Célula",
                "BEONE:JOIN", "Líder",
                "BASE:KIDS", "Professor(a), Teatrinho, Louvor Kids, Algo Novo"));
        assertTrue(MigracaoFuncoes.tirarFuncoesRemovidas(m));
        assertEquals(Map.of("BEONE:COMUNICAÇÃO", "Fotografia", "BEONE:TECNICA", "Transmissão",
                "BASE:SALT", "Intercessão", "BASE:KIDS", "Algo Novo"), m.getFuncoesPorDepartamento());
        assertFalse(MigracaoFuncoes.tirarFuncoesRemovidas(m), "rodar de novo não muda nada");
    }
}
