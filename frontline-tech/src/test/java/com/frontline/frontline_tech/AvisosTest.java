package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.RegrasAvisos;
import com.frontline.frontline_tech.config.RegrasAvisos.Aviso;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.service.PushCripto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AvisosTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 13);

    private final List<Membro> membros = List.of(
            ficha(1, "José Lima", "", "BEONE:LOUVOR"),
            ficha(2, "Ana", "", "BEONE:LOUVOR", "BASE:LOUVOR"),
            ficha(3, "Líder Be One", "BEONE:LOUVOR", "BEONE:LOUVOR"),
            ficha(4, "Líder Base", "BASE:LOUVOR", "BASE:LOUVOR"),
            ficha(5, "Líder Frontline", "FRONTLINE:LOUVOR", "BEONE:LOUVOR", "BASE:LOUVOR"),
            ficha(6, "Líder Join", "BEONE:JOIN,FRONTLINE:JOIN", "BEONE:JOIN"),
            ficha(7, "Ana", "", "BEONE:KIDS"));

    @Test
    void escalaNovaAvisaSoQuemEstaNela() {
        Aviso a = salvar(escala("Culto", "2026-12-19", "jose  lima (Vocal)\nAna (Baixo)"), "");
        assertEquals(Set.of(1L, 2L), a.para()); // a outra Ana é do Kids
        assertTrue(a.titulo().contains("Louvor"), a.titulo());
        assertTrue(a.corpo().contains("Culto") && a.corpo().contains("19/12"), a.corpo());
    }

    @Test
    void quemServeEmOutroMinisterioTambemRecebe() {
        Escala e = escala("Culto", "2026-12-19", "Líder Join (Vocal)");
        assertEquals(Set.of(6L), salvar(e, "").para());
    }

    @Test
    void editarAvisaSoQuemEntrouAgora() {
        Escala e = escala("Culto", "2026-12-19", "José Lima (Vocal, Violão)\nAna (Baixo)");
        assertEquals(Set.of(2L), salvar(e, "José Lima (Vocal)").para());
        assertTrue(RegrasAvisos.aoSalvar(e, e.getEquipe(), membros, HOJE).isEmpty());
    }

    @Test
    void escalaVaziaOuPassadaNaoAvisa() {
        assertTrue(RegrasAvisos.aoSalvar(escala("Culto", "2026-12-19", ""), "", membros, HOJE).isEmpty());
        assertTrue(RegrasAvisos.aoSalvar(escala("Culto", "2026-12-12", "Ana"), "", membros, HOJE).isEmpty());
        assertTrue(RegrasAvisos.aoSalvar(escala("Culto", null, "Ana"), null, membros, HOJE).isEmpty());
    }

    @Test
    void reuniaoAvisaOsChamadosEADeLiderancaSoOsLideres() {
        Aviso equipe = salvar(escala("[LIDERADOS] Alinhamento, 19h30", "2026-12-15", "Ana\nJosé Lima"), "");
        assertEquals(Set.of(1L, 2L), equipe.para());
        assertTrue(equipe.titulo().startsWith("Reunião"), equipe.titulo());
        assertFalse(equipe.corpo().contains("["), equipe.corpo());

        Escala lideres = escala("[LIDERANÇA] Planejamento", "2026-12-15", "");
        assertEquals(Set.of(3L), salvar(lideres, null).para()); // só o nível escolhido: o líder do Frontline não é chamado
        assertTrue(RegrasAvisos.aoSalvar(lideres, "", membros, HOJE).isEmpty()); // editar não chama de novo
    }

    @Test
    void reuniaoDaLiderancaDoFrontlineChamaSoOsLideresDoFrontline() {
        Escala e = escala("[LIDERANÇA] Planejamento", "2026-12-15", "");
        e.setDepartamento("FRONTLINE:LOUVOR");
        assertEquals(Set.of(5L), salvar(e, null).para());
        assertTrue(salvar(e, null).corpo().contains("Louvor Frontline"));
    }

    @Test
    void cultoDoFrontlineAvisaGenteDasDuasUnidades() {
        Escala e = escala("Culto Frontline", "2026-12-19", "José Lima (Vocal)\nAna (Baixo)\nLíder Base (Violão)");
        e.setDepartamento("FRONTLINE:LOUVOR");
        assertEquals(Set.of(1L, 2L, 4L), salvar(e, null).para()); // a Ana do Kids não
        assertEquals(Set.of(5L), RegrasAvisos.aoRecusar(e, membros.get(1), membros, HOJE).orElseThrow().para());
    }

    @Test
    void reuniaoRemarcadaAvisaQuemJaEstavaChamado() {
        Escala e = escala("[LIDERADOS] Alinhamento, 19h30", "2026-12-18", "Ana\nJosé Lima");
        Aviso a = RegrasAvisos.aoRemarcar(e, "[LIDERADOS] Alinhamento, 19h30", "2026-12-15", "Ana", membros, HOJE).orElseThrow();
        assertEquals(Set.of(2L), a.para()); // José entrou agora: recebe o "Reunião marcada"
        assertEquals("Reunião remarcada", a.titulo());
        assertTrue(a.corpo().contains("18/12") && a.corpo().contains("15/12"), a.corpo());

        // mudou só a hora, que fica no título
        Aviso hora = RegrasAvisos.aoRemarcar(e, "[LIDERADOS] Alinhamento, 20h", "2026-12-18", "Ana", membros, HOJE).orElseThrow();
        assertTrue(hora.corpo().contains("19h30") && hora.corpo().contains("20h"), hora.corpo());

        // corrigir o assunto ou a lista não é remarcar; reunião que já passou também não avisa
        assertTrue(RegrasAvisos.aoRemarcar(e, "[LIDERADOS] Alinhamnto, 19:30", "2026-12-18", "Ana", membros, HOJE).isEmpty());
        assertTrue(RegrasAvisos.aoRemarcar(escala("[EQUIPE] R", "2026-12-10", "Ana"), "[EQUIPE] R", "2026-12-09", "Ana", membros, HOJE).isEmpty());
    }

    @Test
    void reuniaoDeLiderancaRemarcadaOuCanceladaAvisaSoAqueleNivel() {
        Escala e = escala("[LIDERANÇA] Planejamento", "2026-12-18", "");
        assertEquals(Set.of(3L), RegrasAvisos.aoRemarcar(e, e.getTitulo(), "2026-12-15", "", membros, HOJE).orElseThrow().para());
        Aviso c = RegrasAvisos.aoCancelar(e, membros, HOJE).orElseThrow();
        assertEquals(Set.of(3L), c.para());
        assertEquals("Reunião cancelada", c.titulo());
        assertTrue(c.corpo().contains("18/12"), c.corpo());
    }

    @Test
    void cancelarAvisaOsChamadosMenosSeJaPassou() {
        assertEquals(Set.of(1L, 2L), RegrasAvisos.aoCancelar(escala("[EQUIPE] R", "2026-12-13", "Ana\nJosé Lima"), membros, HOJE).orElseThrow().para());
        assertTrue(RegrasAvisos.aoCancelar(escala("[EQUIPE] R", "2026-12-12", "Ana"), membros, HOJE).isEmpty());
        assertTrue(RegrasAvisos.aoCancelar(escala("Culto", "2026-12-12", "Ana"), membros, HOJE).isEmpty());
    }

    @Test
    void cultoQueMudaDeDiaOuEApagadoAvisaQuemServe() {
        Escala e = escala("Culto", "2026-12-20", "Ana (Baixo)\nJosé Lima (Vocal)");
        Aviso a = RegrasAvisos.aoRemarcar(e, "Culto", "2026-12-19", "Ana (Baixo)", membros, HOJE).orElseThrow();
        assertEquals(Set.of(2L), a.para()); // José entrou agora: recebe o "Você entrou na escala"
        assertEquals("Sua escala de Louvor mudou de dia", a.titulo());
        assertTrue(a.corpo().contains("20/12") && a.corpo().contains("19/12"), a.corpo());
        assertTrue(RegrasAvisos.aoRemarcar(e, "Culto", "2026-12-20", "Ana (Baixo)", membros, HOJE).isEmpty()); // só a lista mudou

        Aviso c = RegrasAvisos.aoCancelar(e, membros, HOJE).orElseThrow();
        assertEquals(Set.of(1L, 2L), c.para());
        assertEquals("Escala de Louvor cancelada", c.titulo());
    }

    @Test
    void mesmaReuniaoEmVariasAreasTemAMesmaMarca() {
        Escala a = escala("[EQUIPE] Geral", "2026-12-15", "Ana"), b = escala("[EQUIPE] Geral", "2026-12-15", "Ana");
        b.setDepartamento("BASE:LOUVOR");
        assertEquals(salvar(a, null).marca(), salvar(b, null).marca());
    }

    @Test
    void recusaVaiParaOLiderDoMinisterioEODoFrontline() {
        Escala e = escala("Culto", "2026-12-19", "Ana (Baixo)");
        Aviso a = RegrasAvisos.aoRecusar(e, membros.get(1), membros, HOJE).orElseThrow();
        assertEquals(Set.of(3L, 5L), a.para());
        assertTrue(a.titulo().contains("Ana"), a.titulo());

        // quem recusa não avisa a si
        assertEquals(Set.of(5L), RegrasAvisos.aoRecusar(e, membros.get(2), membros, HOJE).orElseThrow().para());
        assertTrue(RegrasAvisos.aoRecusar(escala("[EQUIPE] Reunião", "2026-12-19", "Ana"), membros.get(1), membros, HOJE).isEmpty());
    }

    @Test
    void lembreteNaVesperaMenosQuemRecusou() {
        Escala e = escala("Culto", "2026-12-14", "Ana (Baixo)\nJosé Lima (Vocal)");
        e.setConfirmacoes("{\"Ana\":\"RECUSADO\",\"José Lima\":\"CONFIRMADO\"}");
        Aviso a = RegrasAvisos.lembrete(e, membros, HOJE).orElseThrow();
        assertEquals(Set.of(1L), a.para());
        assertTrue(a.titulo().contains("manhã"), a.titulo());
        assertTrue(RegrasAvisos.lembrete(e, membros, HOJE.plusDays(1)).orElseThrow().titulo().contains("oje"));
        assertTrue(RegrasAvisos.lembrete(e, membros, HOJE.minusDays(1)).isEmpty());
        assertTrue(RegrasAvisos.lembrete(e, membros, HOJE.plusDays(2)).isEmpty());
        assertTrue(RegrasAvisos.lembrete(escala("[EQUIPE] R", "2026-12-14", "Ana"), membros, HOJE).isEmpty());
    }

    // Exemplo oficial da RFC 8291, seção 5: mesmas chaves e sal têm que dar o mesmo texto cifrado
    @Test
    void cifraIgualAoExemploDaRfc8291() throws Exception {
        var servidor = PushCripto.parDeChaves("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8",
                "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw");
        byte[] corpo = PushCripto.cifrar("When I grow up, I want to be a watermelon".getBytes(),
                "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4",
                "BTBZMqHH6r4Tts7J_aSIgg", servidor, PushCripto.deBase64("DGv6ra1nlYgDCS1FRnbzlw"));
        assertEquals("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN",
                PushCripto.base64(corpo));
    }

    @Test
    void soMandaParaServicosDeNotificacaoConhecidos() {
        assertTrue(PushCripto.enderecoConfiavel("https://fcm.googleapis.com/fcm/send/abc"));
        assertTrue(PushCripto.enderecoConfiavel("https://web.push.apple.com/abc"));
        assertTrue(PushCripto.enderecoConfiavel("https://updates.push.services.mozilla.com/wpush/v2/abc"));
        for (String ruim : new String[]{null, "", "http://fcm.googleapis.com/x", "https://localhost/x", "https://169.254.169.254/",
                "https://fcm.googleapis.com.mau.com/x", "https://mau.com/fcm.googleapis.com", "https://fcm.googleapis.com@mau.com/x",
                "https://fcm.googleapis.com:8443/x", "nada a ver"})
            assertFalse(PushCripto.enderecoConfiavel(ruim), ruim);
    }

    private Aviso salvar(Escala e, String equipeAntes) {
        Optional<Aviso> a = RegrasAvisos.aoSalvar(e, equipeAntes == null || equipeAntes.isEmpty() ? null : equipeAntes, membros, HOJE);
        return a.orElseThrow();
    }

    private static Escala escala(String titulo, String data, String equipe) {
        Escala e = new Escala();
        e.setId(10L); e.setTitulo(titulo); e.setData(data); e.setEquipe(equipe); e.setDepartamento("BEONE:LOUVOR");
        return e;
    }

    private static Membro ficha(long id, String nome, String lidera, String... depts) {
        Membro m = new Membro();
        m.setId(id); m.setNome(nome); m.setLiderDe(lidera); m.setDepartamentos(List.of(depts));
        return m;
    }
}
