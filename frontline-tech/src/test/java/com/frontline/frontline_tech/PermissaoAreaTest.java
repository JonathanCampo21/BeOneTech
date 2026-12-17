package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PermissaoAreaTest {

    static Retrato pessoa(String cargo, String lidera, String... depts) {
        return new Retrato(1L, "X", cargo, "", "", "", lidera.isEmpty() ? Set.of() : Set.of(lidera.split(",")), Set.of(depts), Map.of(), Set.of());
    }

    static final Retrato GESTOR_SALT = new Retrato(9L, "G", "MEMBRO", "", "", "", Set.of(), Set.of("BEONE:SALT"), Map.of(), Set.of("BEONE:SALT"));

    static final Retrato PASTOR = pessoa("PASTOR", ""), ADMIN = pessoa("ADMIN", ""), DEV = pessoa("DEV", "");
    static final Retrato LIDER_BEONE = pessoa("LIDER", "BEONE:LOUVOR", "BEONE:LOUVOR");
    static final Retrato LIDER_FRONT = pessoa("LIDER", "FRONTLINE:LOUVOR", "BEONE:LOUVOR");
    static final Retrato LIDER_TECNICA = pessoa("LIDER", "BASE:TECNICA", "BASE:TECNICA");
    static final Retrato MEMBRO = pessoa("MEMBRO", "", "BEONE:LOUVOR"), CONVIDADO = pessoa("CONVIDADO", "");

    @Test
    void escalaSoDeQuemLideraAArea() {
        for (Retrato chefia : new Retrato[]{PASTOR, ADMIN, DEV}) assertNull(PermissaoArea.recusaEscala(chefia, "BASE:KIDS"));
        assertNull(PermissaoArea.recusaEscala(LIDER_BEONE, "BEONE:LOUVOR"));
        assertNotNull(PermissaoArea.recusaEscala(LIDER_BEONE, "BASE:LOUVOR"));
        assertNotNull(PermissaoArea.recusaEscala(LIDER_BEONE, "BEONE:LOUVOR", "BASE:LOUVOR"), "mudar de área exige as duas");
        // Frontline cuida do mesmo ministério nas duas unidades e no próprio Frontline
        for (String a : new String[]{"BEONE:LOUVOR", "BASE:LOUVOR", "FRONTLINE:LOUVOR"}) assertNull(PermissaoArea.recusaEscala(LIDER_FRONT, a));
        assertNotNull(PermissaoArea.recusaEscala(LIDER_FRONT, "BEONE:KIDS"));
        assertNotNull(PermissaoArea.recusaEscala(MEMBRO, "BEONE:LOUVOR"));
        assertNotNull(PermissaoArea.recusaEscala(CONVIDADO, "BEONE:LOUVOR"));
    }

    @Test
    void repertorioSoDeQuemLideraOLouvor() {
        assertNull(PermissaoArea.recusaLouvor(PASTOR));
        assertNull(PermissaoArea.recusaLouvor(LIDER_BEONE));
        assertNull(PermissaoArea.recusaLouvor(LIDER_FRONT));
        assertNotNull(PermissaoArea.recusaLouvor(LIDER_TECNICA));
        assertNotNull(PermissaoArea.recusaLouvor(MEMBRO));
        assertNotNull(PermissaoArea.recusaLouvor(CONVIDADO));
    }

    @Test
    void ausenciaDaPropriaPessoaOuDeQuemLideraEla() {
        Retrato voluntarioBase = pessoa("MEMBRO", "", "BASE:LOUVOR");
        assertNull(PermissaoArea.recusaAusencia(MEMBRO, null, true), "a própria");
        assertNotNull(PermissaoArea.recusaAusencia(MEMBRO, voluntarioBase, false));
        assertNull(PermissaoArea.recusaAusencia(PASTOR, voluntarioBase, false));
        assertNull(PermissaoArea.recusaAusencia(LIDER_FRONT, voluntarioBase, false));
        assertNotNull(PermissaoArea.recusaAusencia(LIDER_BEONE, voluntarioBase, false));
        assertNull(PermissaoArea.recusaAusencia(LIDER_BEONE, pessoa("LIDER", "BEONE:LOUVOR"), false), "quem lidera a mesma área");
        assertNotNull(PermissaoArea.recusaAusencia(LIDER_BEONE, null, false), "nome que não é de ninguém: só a chefia");
        assertNotNull(PermissaoArea.recusaAusencia(CONVIDADO, null, true));
    }
    @Test
    void gestorMontaEMudaEscalaDoMinisterioMasNaoReuniao() {
        assertNull(PermissaoArea.recusaEscala(GESTOR_SALT, false, "BEONE:SALT"));
        assertNotNull(PermissaoArea.recusaEscala(GESTOR_SALT, true, "BEONE:SALT"), "reunião é só de quem lidera");
        assertNotNull(PermissaoArea.recusaEscala(GESTOR_SALT, false, "BASE:SALT"), "outra unidade");
        assertNotNull(PermissaoArea.recusaEscala(GESTOR_SALT, false, "BEONE:SALT", "BEONE:KIDS"));
        assertNull(PermissaoArea.recusaEscala(LIDER_BEONE, true, "BEONE:LOUVOR"), "líder marca reunião");
        assertNull(PermissaoArea.recusaAusencia(GESTOR_SALT, pessoa("MEMBRO", "", "BEONE:SALT"), false));
        assertNotNull(PermissaoArea.recusaLouvor(GESTOR_SALT));
    }

    @Test
    void reuniaoEhOTituloComMarca() {
        for (String t : new String[]{"[LIDERANÇA] Alinhamento", "[EQUIPE] Ensaio, 19h", "[LIDERADOS] Conversa"}) assertTrue(PermissaoArea.ehReuniao(t), t);
        assertFalse(PermissaoArea.ehReuniao("Culto de domingo"));
        assertFalse(PermissaoArea.ehReuniao(null));
    }
}
