package com.frontline.frontline_tech;

import com.frontline.frontline_tech.controller.MembroController;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.AparelhoRepository;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IndisponibilidadeRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PermissaoFichaTest {

    static final long ADMIN = 1, DEV = 2, PASTOR = 3, LIDER_BEONE = 4, LIDER_FRONT = 5, MEMBRO = 6, OUTRO = 7, CONVIDADO = 8, GESTOR = 9, LIDER_DA_UNIDADE = 10;
    private MembroRepository repo;
    private MembroController mc;
    private final Map<Long, Membro> fichas = new HashMap<>();

    @BeforeEach
    void setUp() {
        ficha(ADMIN, "ADMIN", "");
        ficha(DEV, "DEV", "", "BEONE:LOUVOR");
        ficha(PASTOR, "PASTOR", "");
        ficha(LIDER_BEONE, "LIDER", "BEONE:LOUVOR", "BEONE:LOUVOR");
        ficha(LIDER_FRONT, "LIDER", "FRONTLINE:LOUVOR", "BEONE:LOUVOR", "BASE:LOUVOR");
        ficha(MEMBRO, "MEMBRO", "", "BEONE:LOUVOR");
        ficha(OUTRO, "MEMBRO", "", "BEONE:LOUVOR", "BEONE:SALT");
        ficha(CONVIDADO, "CONVIDADO", "");
        ficha(GESTOR, "MEMBRO", "", "BEONE:SALT", "BEONE:LOUVOR");
        fichas.get(GESTOR).setGestorDe("BEONE");
        ficha(LIDER_DA_UNIDADE, "LIDER", "");
        fichas.get(LIDER_DA_UNIDADE).setLiderDaUnidade("BEONE");
        repo = mock(MembroRepository.class);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(repo.findById(any())).thenAnswer(i -> Optional.ofNullable(fichas.get(i.<Long>getArgument(0))));
        when(repo.findAll()).thenAnswer(i -> new ArrayList<>(fichas.values()));
        mc = new MembroController();
        ReflectionTestUtils.setField(mc, "areasLigadas", SemIgreja.TUDO_LIGADO);
        ReflectionTestUtils.setField(mc, "membroRepository", repo);
        ReflectionTestUtils.setField(mc, "escalaRepository", mock(EscalaRepository.class));
        ReflectionTestUtils.setField(mc, "indisponibilidadeRepository", mock(IndisponibilidadeRepository.class));
        ReflectionTestUtils.setField(mc, "aparelhoRepository", mock(AparelhoRepository.class));
    }

    private void ficha(long id, String cargo, String lidera, String... depts) {
        Membro m = new Membro();
        m.setId(id);
        m.setNome("Pessoa " + id);
        m.setCargo(cargo);
        m.setLiderDe(lidera);
        m.setDepartamentos(new ArrayList<>(List.of(depts)));
        fichas.put(id, m);
    }

    static Authentication como(long id) {
        return new UsernamePasswordAuthenticationToken(String.valueOf(id), null, List.of());
    }

    private void muda(boolean pode, long quem, long alvo, String dept, Consumer<Membro> mudanca) {
        Membro corpo = new Membro();
        mudanca.accept(corpo);
        clearInvocations(repo);
        ResponseEntity<?> r = mc.atualizarMembro(alvo, corpo, dept, como(quem));
        assertEquals(pode ? 200 : 409, r.getStatusCode().value(), String.valueOf(r.getBody()));
        verify(repo, times(pode ? 1 : 0)).save(any());
    }

    @Test
    void membroMudaSoOsPropriosDados() {
        muda(true, MEMBRO, MEMBRO, null, m -> { m.setNome("Novo Nome"); m.setWhatsapp("24"); m.setSenha("nova"); m.setFotoPerfil("f"); });
        muda(false, MEMBRO, OUTRO, null, m -> m.setSenha("x"));
        muda(false, MEMBRO, OUTRO, null, m -> m.setWhatsapp("99"));
    }

    @Test
    void ninguemSePromove() { // a ficha de quem pede é a mesma que muda: vale o cargo de antes
        muda(false, MEMBRO, MEMBRO, null, m -> m.setCargo("ADMIN"));
    }

    @Test
    void ninguemSeDaLideranca() {
        muda(false, MEMBRO, MEMBRO, null, m -> m.setLiderDe("FRONTLINE:LOUVOR"));
    }

    @Test
    void liderancaForaDosMinisteriosDaPessoaTambemEhRecusada() {
        muda(false, LIDER_BEONE, LIDER_BEONE, null, m -> m.setLiderDe("BEONE:LOUVOR, BEONE:SALT"));
    }

    @Test
    void liderCuidaSoDoProprioMinisterio() {
        muda(true, LIDER_BEONE, OUTRO, "BEONE:LOUVOR", m -> { m.setFuncao("Vocal"); m.setWhatsapp("24"); m.setCargo("LIDER"); m.setLiderDe("BEONE:LOUVOR"); });
        muda(true, LIDER_BEONE, OUTRO, null, m -> { m.setDepartamentos(List.of("BEONE:SALT")); m.setLiderDe(""); m.setCargo("MEMBRO"); });
        muda(false, LIDER_BEONE, MEMBRO, "BEONE:SALT", m -> m.setFuncao("Conselheiro"));
    }

    @Test
    void liderNaoDaCargoDeChefia() { muda(false, LIDER_BEONE, MEMBRO, null, m -> m.setCargo("PASTOR")); }

    @Test
    void liderPassaMembroParaConvidadoMasNaoPastor() {
        Consumer<Membro> convidado = m -> { m.setCargo("CONVIDADO"); m.setLiderDe(""); m.setDepartamentos(List.of()); };
        muda(true, LIDER_FRONT, MEMBRO, "BEONE:LOUVOR", convidado);
        ficha(OUTRO, "PASTOR", "", "BEONE:LOUVOR");
        muda(false, LIDER_FRONT, OUTRO, "BEONE:LOUVOR", convidado);
        muda(true, ADMIN, OUTRO, "BEONE:LOUVOR", convidado);
    }

    @Test
    void liderNaoTrocaSenhaDeOutro() { muda(false, LIDER_BEONE, MEMBRO, null, m -> m.setSenha("x")); }

    @Test
    void liderDeUnidadeNaoDaLiderancaDoFrontline() {
        muda(false, LIDER_BEONE, MEMBRO, null, m -> { m.setLiderDe("FRONTLINE:LOUVOR"); m.setCargo("LIDER"); });
    }

    @Test
    void liderFrontlineTemAutonomiaNasDuasUnidades() {
        muda(true, LIDER_FRONT, MEMBRO, "BASE:LOUVOR", m -> { m.setDepartamentos(List.of("BEONE:LOUVOR", "BASE:LOUVOR")); m.setFuncao("Baixo"); });
        muda(true, LIDER_FRONT, MEMBRO, null, m -> { m.setLiderDe("BASE:LOUVOR"); m.setCargo("LIDER"); });
    }

    @Test
    void liderFrontlineDeixaDeLiderarAUnidadeEContinuaNoFrontline() {
        ficha(LIDER_FRONT, "LIDER", "BEONE:LOUVOR, FRONTLINE:LOUVOR", "BEONE:LOUVOR", "BASE:LOUVOR");
        muda(true, LIDER_FRONT, LIDER_FRONT, "BEONE:LOUVOR", m -> { m.setLiderDe("FRONTLINE:LOUVOR"); m.setCargo("LIDER"); m.setFuncao("Vocal"); m.setDepartamentos(List.of("BEONE:LOUVOR", "BASE:LOUVOR")); });
        assertEquals("FRONTLINE:LOUVOR", fichas.get(LIDER_FRONT).getLiderDe());
        assertEquals(List.of("BEONE:LOUVOR", "BASE:LOUVOR"), fichas.get(LIDER_FRONT).getDepartamentos());
        muda(true, LIDER_FRONT, MEMBRO, "BEONE:LOUVOR", m -> m.setFuncao("Baixo")); // e segue cuidando da unidade
    }

    @Test
    void liderancaDoFrontlineSoAChefiaDa() {
        muda(false, LIDER_FRONT, MEMBRO, null, m -> { m.setLiderDe("FRONTLINE:LOUVOR"); m.setCargo("LIDER"); });
    }

    @Test
    void liderFrontlineNaoTiraOutroLiderFrontline() {
        ficha(OUTRO, "LIDER", "FRONTLINE:LOUVOR", "BEONE:LOUVOR", "BASE:LOUVOR");
        muda(false, LIDER_FRONT, OUTRO, null, m -> { m.setLiderDe(""); m.setCargo("MEMBRO"); });
        assertEquals(409, mc.excluirMembro(OUTRO, como(LIDER_FRONT)).getStatusCode().value());
        muda(true, PASTOR, OUTRO, null, m -> { m.setLiderDe("FRONTLINE:LOUVOR, FRONTLINE:KIDS"); m.setCargo("LIDER"); });
    }

    @Test
    void pastorNaoMexeEmDev() {
        muda(true, PASTOR, MEMBRO, null, m -> { m.setCargo("LIDER"); m.setSenha("x"); });
        muda(true, PASTOR, DEV, "BEONE:LOUVOR", m -> m.setFuncao("Vocal"));
        muda(false, PASTOR, OUTRO, null, m -> m.setCargo("DEV"));
        muda(false, PASTOR, DEV, null, m -> m.setSenha("x"));
        assertEquals(409, mc.excluirMembro(DEV, como(PASTOR)).getStatusCode().value());
    }

    @Test
    void pastorNaoSeFazDev() { muda(false, PASTOR, PASTOR, null, m -> m.setCargo(" dev ")); }

    @Test
    void soODevDaCargoAdminOuDev() {
        setUp(); muda(true, DEV, MEMBRO, null, m -> m.setCargo("ADMIN"));
        setUp(); muda(true, DEV, OUTRO, null, m -> m.setCargo("DEV"));
        setUp(); muda(false, ADMIN, MEMBRO, null, m -> m.setCargo("ADMIN"));
        setUp(); muda(false, ADMIN, MEMBRO, null, m -> m.setCargo("DEV"));
        setUp(); muda(false, PASTOR, MEMBRO, null, m -> m.setCargo("ADMIN"));
    }

    @Test
    void soODevMexeNoAcessoDeUmAdmin() {
        setUp(); muda(false, PASTOR, ADMIN, null, m -> m.setCargo("MEMBRO"));
        setUp(); muda(false, PASTOR, ADMIN, null, m -> m.setSenha("x"));
        setUp(); muda(false, ADMIN, ADMIN, null, m -> m.setCargo("MEMBRO"));
        setUp(); muda(true, ADMIN, ADMIN, null, m -> m.setSenha("nova")); // a própria senha, sim
        setUp(); muda(true, DEV, ADMIN, null, m -> m.setCargo("PASTOR"));
        setUp(); assertEquals(409, mc.excluirMembro(ADMIN, como(PASTOR)).getStatusCode().value());
        setUp(); assertEquals(409, mc.excluirMembro(DEV, como(ADMIN)).getStatusCode().value());
        setUp(); assertEquals(200, mc.excluirMembro(ADMIN, como(DEV)).getStatusCode().value());
    }

    @Test
    void cadastroNovo() {
        Membro novo = new Membro();
        novo.setId(ADMIN); // id no corpo não pode sobrescrever a ficha de outra pessoa
        novo.setNome("Gente Nova");
        ResponseEntity<?> r = mc.adicionarMembro(novo, "BEONE:LOUVOR", como(LIDER_BEONE));
        assertEquals(200, r.getStatusCode().value());
        assertNull(((Membro) r.getBody()).getId());

        for (long quem : new long[]{MEMBRO, CONVIDADO, LIDER_BEONE, PASTOR}) {
            Membro m = new Membro();
            m.setNome("Chefe Falso");
            m.setCargo("DEV");
            assertEquals(409, mc.adicionarMembro(m, "BEONE:LOUVOR", como(quem)).getStatusCode().value());
        }
        Membro vinculo = new Membro();
        vinculo.setNome("Pessoa 6");
        assertEquals(409, mc.adicionarMembro(vinculo, "BEONE:SALT", como(LIDER_BEONE)).getStatusCode().value());
    }

    @Test
    void excluir() {
        assertEquals(409, mc.excluirMembro(OUTRO, como(MEMBRO)).getStatusCode().value());
        assertEquals(409, mc.excluirMembro(OUTRO, como(LIDER_BEONE)).getStatusCode().value()); // também é do SALT
        assertEquals(409, mc.excluirMembro(DEV, como(LIDER_BEONE)).getStatusCode().value());
        verify(repo, never()).deleteById(any());
        assertEquals(200, mc.excluirMembro(MEMBRO, como(LIDER_BEONE)).getStatusCode().value());
        assertEquals(200, mc.excluirMembro(OUTRO, como(PASTOR)).getStatusCode().value());
    }

    @Test
    void semFichaLogadaNaoMudaNada() {
        assertEquals(403, mc.atualizarMembro(MEMBRO, new Membro(), null, null).getStatusCode().value());
        assertEquals(403, mc.excluirMembro(MEMBRO, como(99)).getStatusCode().value());
    }
    @Test
    void gestorCadastraPessoaNovaEmQualquerMinisterioDaUnidade() {
        Membro nova = new Membro();
        nova.setNome("Fic Nova");
        nova.setFuncao("Recepção");
        assertEquals(200, mc.adicionarMembro(nova, "BEONE:SALT", como(GESTOR)).getStatusCode().value());
        Membro kids = new Membro();
        kids.setNome("Fic Kids");
        assertEquals(200, mc.adicionarMembro(kids, "BEONE:KIDS", como(GESTOR)).getStatusCode().value());
        Membro outra = new Membro();
        outra.setNome("Fic Outra");
        assertEquals(409, mc.adicionarMembro(outra, "BASE:SALT", como(GESTOR)).getStatusCode().value(), "outra unidade");
        Membro lider = new Membro();
        lider.setNome("Fic Lider");
        lider.setCargo("LIDER");
        lider.setLiderDe("BEONE:SALT");
        assertEquals(409, mc.adicionarMembro(lider, "BEONE:SALT", como(GESTOR)).getStatusCode().value(), "não cria líder");
    }

    @Test
    void gestorTrazQuemJaTemFichaParaUmMinisterioDaUnidade() {
        muda(true, GESTOR, MEMBRO, "BEONE:KIDS", m -> { m.setDepartamentos(List.of("BEONE:LOUVOR", "BEONE:KIDS")); m.setFuncao("Apoio Kids"); });
        muda(false, GESTOR, MEMBRO, "BASE:SALT", m -> { m.setDepartamentos(List.of("BEONE:LOUVOR", "BASE:SALT")); m.setFuncao("Intercessão"); });
    }

    @Test
    void gestorNaoTiraNinguemNemDaCargo() {
        muda(false, GESTOR, OUTRO, null, m -> m.setDepartamentos(List.of("BEONE:LOUVOR")));
        muda(false, GESTOR, OUTRO, null, m -> { m.setLiderDe("BEONE:SALT"); m.setCargo("LIDER"); });
        muda(false, GESTOR, OUTRO, null, m -> m.setGestorDe("BEONE"));
    }

    @Test
    void liderEGestorDaUnidadeSoAChefiaEscolhe() {
        muda(false, LIDER_BEONE, MEMBRO, null, m -> m.setGestorDe("BEONE"));
        muda(false, LIDER_DA_UNIDADE, OUTRO, null, m -> m.setGestorDe("BEONE"));
        muda(false, LIDER_DA_UNIDADE, MEMBRO, null, m -> { m.setLiderDaUnidade("BEONE"); m.setCargo("LIDER"); });
        muda(false, LIDER_DA_UNIDADE, LIDER_DA_UNIDADE, null, m -> m.setLiderDaUnidade("BEONE, BASE"));
        muda(true, ADMIN, MEMBRO, null, m -> m.setGestorDe("BEONE"));
        assertEquals("BEONE", fichas.get(MEMBRO).getGestorDe());
    }

    @Test
    void liderDaUnidadeEscolheOsLideresDosMinisteriosDela() {
        muda(true, LIDER_DA_UNIDADE, OUTRO, "BEONE:SALT", m -> { m.setLiderDe("BEONE:SALT"); m.setCargo("LIDER"); m.setFuncao("Intercessão"); });
        muda(true, LIDER_DA_UNIDADE, MEMBRO, null, m -> { m.setDepartamentos(List.of("BEONE:LOUVOR", "BEONE:KIDS")); m.setWhatsapp("24"); });
        muda(false, LIDER_DA_UNIDADE, MEMBRO, null, m -> m.setDepartamentos(List.of("BEONE:LOUVOR", "BASE:LOUVOR")));
        muda(false, LIDER_DA_UNIDADE, MEMBRO, null, m -> { m.setLiderDe("FRONTLINE:LOUVOR"); m.setCargo("LIDER"); });
    }
}
