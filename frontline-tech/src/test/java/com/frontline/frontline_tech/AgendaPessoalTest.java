package com.frontline.frontline_tech;

import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.service.AgendaPessoal;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgendaPessoalTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 16);

    static Membro pessoa(long id, String nome, String cargo, String liderDe) {
        Membro m = new Membro();
        m.setId(id); m.setNome(nome); m.setCargo(cargo); m.setLiderDe(liderDe);
        return m;
    }

    static Escala escala(String titulo, String data, String area, String equipe, String confirmacoes) {
        Escala e = new Escala();
        e.setTitulo(titulo); e.setData(data); e.setDepartamento(area); e.setEquipe(equipe); e.setConfirmacoes(confirmacoes);
        return e;
    }

    final Membro ana = pessoa(1, "Ana Souza", "MEMBRO", ""), caio = pessoa(2, "Caio", "LIDER", "FRONTLINE:LOUVOR"),
            pastor = pessoa(3, "Pastor", "PASTOR", ""), dev = pessoa(4, "Developer", "DEV", "");

    final List<Escala> escalas = List.of(
            escala("Culto de domingo, 18h30", "2026-12-20", "BEONE:LOUVOR", "Ana Souza (Vocal)\nBeto (Bateria)", "{}"),
            escala("Culto de sexta", "2026-12-18", "BEONE:LOUVOR", "Ana Souza (Teclado)", "{\"Ana Souza\":\"RECUSADO\"}"),
            escala("Culto antigo, 18h", "2026-10-01", "BEONE:LOUVOR", "Ana Souza (Vocal)", "{}"),
            escala("[LIDERANÇA] Reunião Frontline, 20h", "2026-12-25", "FRONTLINE:LOUVOR", "", "{}"),
            escala("[LIDERANÇA] Reunião Frontline, 20h", "2026-12-25", "FRONTLINE:COMUNICAÇÃO", "", "{}"),
            escala("[EQUIPE] Ensaio, 19h", "2026-12-19", "BASE:LOUVOR", "Beto", "{}"));

    @Test
    void voluntarioVeSoOQueEleVaiFazer() {
        String ics = AgendaPessoal.ics(ana, escalas, List.of(), HOJE);
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"));
        assertTrue(ics.contains("SUMMARY:Culto de domingo\\, 18h30"), "vírgula vai escapada no iCalendar");
        assertTrue(ics.contains("Vocal"), "a função dela vai na descrição");
        assertTrue(ics.contains("DTSTART:20261220T213000Z"), "18h30 de Petrópolis = 21h30 UTC");
        assertTrue(ics.contains("DTEND:20261220T233000Z"));
        assertFalse(ics.contains("Culto de sexta"), "disse que não vai");
        assertFalse(ics.contains("Culto antigo"), "passou faz tempo");
        assertFalse(ics.contains("Reunião Frontline") || ics.contains("Ensaio"));
        assertEquals(1, ics.split("BEGIN:VEVENT").length - 1);
    }

    @Test
    void reuniaoDeLiderancaApareceUmaVezParaQuemFoiChamado() {
        String caioIcs = AgendaPessoal.ics(caio, escalas, List.of(), HOJE);
        assertEquals(1, caioIcs.split("SUMMARY:Reunião Frontline").length - 1);
        assertEquals(1, AgendaPessoal.ics(pastor, escalas, List.of(), HOJE).split("SUMMARY:Reunião Frontline").length - 1, "uma por área, mas é a mesma reunião");
    }

    @Test
    void semHoraViraDiaInteiroEDevNaoTemNada() {
        Escala semHora = escala("Culto da virada", "2026-12-31", "BEONE:LOUVOR", "Ana Souza (Vocal)", "{}");
        assertTrue(AgendaPessoal.ics(ana, List.of(semHora), List.of(), HOJE).contains("DTSTART;VALUE=DATE:20261231"));
        assertFalse(AgendaPessoal.ics(dev, escalas, List.of(), HOJE).contains("BEGIN:VEVENT"));
    }

    @Test
    void chaveDoLinkSoServeParaAPessoa() {
        String chave = AgendaPessoal.chave("segredo", 1L, null);
        assertTrue(AgendaPessoal.chaveValida("segredo", 1L, null, chave));
        assertFalse(AgendaPessoal.chaveValida("segredo", 2L, null, chave));
        assertFalse(AgendaPessoal.chaveValida("outro", 1L, null, chave));
        assertFalse(AgendaPessoal.chaveValida("segredo", 1L, null, ""));
    }

    @Test
    void linkNovoInvalidaOAntigo() {
        String antigo = AgendaPessoal.chave("segredo", 1L, null);
        assertEquals(antigo, AgendaPessoal.chave("segredo", 1L, 0)); // quem nunca trocou segue com o link de sempre
        String novo = AgendaPessoal.chave("segredo", 1L, 1);
        assertNotEquals(antigo, novo);
        assertTrue(AgendaPessoal.chaveValida("segredo", 1L, 1, novo));
        assertFalse(AgendaPessoal.chaveValida("segredo", 1L, 1, antigo));
    }
}
