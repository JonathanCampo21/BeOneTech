package com.frontline.frontline_tech;

import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UsuarioInicialTest {

    private final MembroRepository repo = mock(MembroRepository.class);

    private void iniciar(String senha) throws Exception {
        new FrontlineTechApplication().initDatabase(repo, senha).run();
    }

    @Test
    void semSenhaConfiguradaNaoCriaUsuario() throws Exception {
        iniciar("");
        verify(repo, never()).save(any());
    }

    @Test
    void criaComASenhaConfigurada() throws Exception {
        iniciar("senha-de-teste");
        ArgumentCaptor<Membro> salvo = ArgumentCaptor.forClass(Membro.class);
        verify(repo).save(salvo.capture());
        assertTrue(salvo.getValue().confereSenha("senha-de-teste"));
    }

    @Test
    void bancoComMembrosNaoMuda() throws Exception {
        when(repo.count()).thenReturn(1L);
        iniciar("senha-de-teste");
        verify(repo, never()).save(any());
    }
}
