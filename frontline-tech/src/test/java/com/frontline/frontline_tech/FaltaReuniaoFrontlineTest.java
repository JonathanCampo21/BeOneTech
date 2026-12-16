package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.frontline.frontline_tech.PermissaoAreaTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Na reunião da liderança do Frontline, a falta de quem foi chamado só o pastor (a chefia) marca. */
class FaltaReuniaoFrontlineTest {

    static Escala reuniao(String area, String titulo) {
        Escala e = new Escala();
        e.setDepartamento(area); e.setTitulo(titulo); e.setData("2026-12-20");
        return e;
    }

    static Membro lider(String liderDe) {
        Membro m = new Membro();
        m.setNome("Fic Líder"); m.setCargo("LIDER"); m.setLiderDe(liderDe);
        return m;
    }

    static final String TITULO = "[LIDERANÇA] Reunião 19h30";
    static final List<Escala> FRONTLINE = List.of(reuniao("FRONTLINE:LOUVOR", TITULO), reuniao("FRONTLINE:COMUNICAÇÃO", TITULO));
    static final Membro CHAMADO = lider("FRONTLINE:COMUNICAÇÃO");

    @Test
    void liderNaoMarcaFaltaDeQuemFoiChamado() {
        assertNotNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, CHAMADO, false, FRONTLINE));
    }

    @Test
    void pastorEAPropriaPessoaPodem() {
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(PASTOR, CHAMADO, false, FRONTLINE));
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, CHAMADO, true, FRONTLINE));
    }

    @Test
    void outrasReunioesECultosSeguemARegraDeSempre() {
        String culto = "Culto de domingo 18h30";
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, CHAMADO, false, List.of(reuniao("FRONTLINE:COMUNICAÇÃO", culto))));
        // Liderança de Frontline e Be One juntas não é só do Frontline
        List<Escala> juntas = List.of(reuniao("FRONTLINE:COMUNICAÇÃO", TITULO), reuniao("BEONE:COMUNICAÇÃO", TITULO));
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, CHAMADO, false, juntas));
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, CHAMADO, false, List.of()));
    }

    @Test
    void quemNaoFoiChamadoSegueARegraDeSempre() {
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, lider("BEONE:LOUVOR"), false, FRONTLINE));
        assertNull(PermissaoArea.recusaFaltaNaLiderancaFrontline(LIDER_FRONT, null, false, FRONTLINE));
    }
}
