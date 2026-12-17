package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PermissaoAreaTest {

    static Retrato pessoa(String cargo, String lidera, String... depts) {
        return new Retrato(1L, "X", cargo, "", "", "", lidera.isEmpty() ? Set.of() : Set.of(lidera.split(",")), Set.of(depts), Map.of(), Set.of(), Set.of());
    }

    static final Retrato GESTOR_BEONE = new Retrato(9L, "G", "MEMBRO", "", "", "", Set.of(), Set.of(), Map.of(), Set.of("BEONE"), Set.of());
    static final Retrato LIDER_DA_BASE = new Retrato(10L, "L", "LIDER", "", "", "", Set.of(), Set.of(), Map.of(), Set.of(), Set.of("BASE"));

    @Test
    void gestorDaUnidadeMexeNasEscalasDeTodosOsMinisteriosDelaMasNaoEmReuniao() {
        assertNull(PermissaoArea.recusaEscala(GESTOR_BEONE, false, "BEONE:SALT"));
        assertNull(PermissaoArea.recusaEscala(GESTOR_BEONE, false, "BEONE:SALT", "BEONE:KIDS"));
        assertNotNull(PermissaoArea.recusaEscala(GESTOR_BEONE, true, "BEONE:SALT"), "reunião é só de quem lidera");
        assertNotNull(PermissaoArea.recusaEscala(GESTOR_BEONE, false, "BASE:SALT"), "outra unidade");
        assertNotNull(PermissaoArea.recusaEscala(GESTOR_BEONE, false, "FRONTLINE:SALT"));
        assertNull(PermissaoArea.recusaAusencia(GESTOR_BEONE, pessoa("MEMBRO", "", "BEONE:KIDS"), false));
        assertNotNull(PermissaoArea.recusaLouvor(GESTOR_BEONE));
    }

    @Test
    void liderDaUnidadeCuidaDeTodosOsMinisteriosDela() {
        assertNull(PermissaoArea.recusaEscala(LIDER_DA_BASE, true, "BASE:SALT"), "marca reunião");
        assertNull(PermissaoArea.recusaEscala(LIDER_DA_BASE, false, "BASE:LOUVOR", "BASE:TECNICA"));
        assertNotNull(PermissaoArea.recusaEscala(LIDER_DA_BASE, false, "BEONE:SALT"));
        assertNotNull(PermissaoArea.recusaEscala(LIDER_DA_BASE, false, "FRONTLINE:SALT"));
        assertNull(PermissaoArea.recusaLouvor(LIDER_DA_BASE));
        assertNull(PermissaoArea.recusaAusencia(LIDER_DA_BASE, pessoa("MEMBRO", "", "BASE:JOIN"), false));
    }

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
    void reuniaoEhOTituloComMarca() {
        for (String t : new String[]{"[LIDERANÇA] Alinhamento", "[EQUIPE] Ensaio, 19h", "[LIDERADOS] Conversa"}) assertTrue(PermissaoArea.ehReuniao(t), t);
        assertFalse(PermissaoArea.ehReuniao("Culto de domingo"));
        assertFalse(PermissaoArea.ehReuniao(null));
    }
}
