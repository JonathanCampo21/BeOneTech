package com.frontline.frontline_tech;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.controller.AuthController;
import com.frontline.frontline_tech.controller.MembroController;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SenhaELoginTest {

    private MembroRepository repo;
    private AuthController auth;

    @BeforeEach
    void setUp() {
        repo = mock(MembroRepository.class);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        auth = new AuthController();
        TokenService tokens = new TokenService();
        ReflectionTestUtils.setField(tokens, "secret", "segredo-de-teste");
        ReflectionTestUtils.setField(auth, "membroRepository", repo);
        ReflectionTestUtils.setField(auth, "tokenService", tokens);
    }

    private static Membro membro(long id, String nome, String senha) {
        Membro m = new Membro();
        m.setId(id);
        m.setNome(nome);
        m.setCargo("MEMBRO");
        m.setSenha(senha);
        return m;
    }

    @Test
    void senhaFicaComHashENuncaSaiNoJson() throws Exception {
        Membro m = membro(1, "Ana", "segredo42");
        assertNotEquals("segredo42", m.getSenha());
        assertTrue(m.getSenha().startsWith("$2"));
        assertTrue(m.confereSenha("segredo42"));
        assertFalse(m.confereSenha("errada"));

        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(m);
        assertFalse(json.contains("senha"), json);
        assertTrue(json.contains("\"temAcesso\":true"), json);

        // Na entrada a senha continua aceita (Perfil e Usuários mandam "senha")
        Membro lido = new ObjectMapper().readValue("{\"nome\":\"Ana\",\"senha\":\"nova\"}", Membro.class);
        assertTrue(lido.confereSenha("nova"));
    }

    @Test
    void senhaPadraoNaoContaComoAcesso() {
        assertFalse(membro(1, "Ana", Membro.SENHA_PADRAO).isTemAcesso());
        assertFalse(membro(2, "Bia", null).isTemAcesso());
        assertTrue(membro(3, "Caio", "propria").isTemAcesso());
    }

    @Test
    void senhaAntigaEmTextoPuroViraHashUmaVez() {
        Membro m = new Membro();
        ReflectionTestUtils.setField(m, "senha", "antiga");
        assertTrue(m.migrarSenhaAntiga());
        String hash = m.getSenha();
        assertFalse(m.migrarSenhaAntiga());
        assertEquals(hash, m.getSenha());
        assertTrue(m.confereSenha("antiga"));
        assertTrue(m.isTemAcesso());
    }

    @Test
    void putComSenhaNaoRefazOHash() {
        Membro salvo = membro(1, "Ana", "velha");
        when(repo.findById(1L)).thenReturn(Optional.of(salvo));
        MembroController membros = new MembroController();
        ReflectionTestUtils.setField(membros, "membroRepository", repo);

        Membro corpo = new Membro();
        corpo.setSenha("nova");
        membros.atualizarMembro(1L, corpo, null, PermissaoFichaTest.como(1));
        assertTrue(salvo.confereSenha("nova"));

        membros.atualizarMembro(1L, new Membro(), null, PermissaoFichaTest.como(1)); // sem senha: mantém
        assertTrue(salvo.confereSenha("nova"));
    }

    @Test
    void loginIgnoraMaiusculasAcentosEEspacos() {
        when(repo.findAll()).thenReturn(List.of(membro(7, "José  da Silva", "abc")));
        ResponseEntity<?> ok = auth.login(Map.of("nome", "  jose DA silva ", "senha", "abc"));
        assertEquals(200, ok.getStatusCode().value());
        assertEquals(7L, ((Map<?, ?>) ok.getBody()).get("id"));
        assertEquals("José  da Silva", ((Map<?, ?>) ok.getBody()).get("nome"));

        assertEquals(401, auth.login(Map.of("nome", "jose da silva", "senha", "xyz")).getStatusCode().value());
        assertEquals(401, auth.login(Map.of("nome", "maria", "senha", "abc")).getStatusCode().value());
    }

    @Test
    void nomesRepetidosEntramPelaSenhaCerta() {
        when(repo.findAll()).thenReturn(List.of(membro(1, "Lucas", "um"), membro(2, "Lucas", "dois")));
        ResponseEntity<?> r = auth.login(Map.of("nome", "lucas", "senha", "dois"));
        assertEquals(2L, ((Map<?, ?>) r.getBody()).get("id"));
    }
}
