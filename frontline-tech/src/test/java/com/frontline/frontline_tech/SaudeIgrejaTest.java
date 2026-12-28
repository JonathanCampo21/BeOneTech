package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.SaudeIgreja;
import com.frontline.frontline_tech.config.SaudeIgreja.*;
import com.frontline.frontline_tech.model.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** As contas de "a igreja está indo bem?": público, equipes, líderes e os avisos. */
class SaudeIgrejaTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 28); // segunda-feira
    static final LocalDate SABADO = LocalDate.of(2026, 12, 26), SEXTA = SABADO.minusDays(1);

    final List<Escala> escalas = new ArrayList<>();
    final List<Indisponibilidade> faltas = new ArrayList<>();
    final List<RelatorioCulto> relatorios = new ArrayList<>();
    final List<Ficha> pessoas = new ArrayList<>();
    List<String> desligadas = new ArrayList<>();
    long ids = 1;

    private Saude saude() { return SaudeIgreja.calcular(new Dados(escalas, faltas, relatorios, pessoas, desligadas), HOJE); }

    private Escala escala(String area, LocalDate dia, String... equipe) {
        Escala e = new Escala();
        e.setId(ids++);
        e.setTitulo("Culto");
        e.setData(dia.toString());
        e.setDepartamento(area);
        e.setEquipe(Arrays.stream(equipe).map(n -> n + " (Função)").collect(Collectors.joining("\n")));
        escalas.add(e);
        return e;
    }

    private void furou(Escala e, String nome) {
        Indisponibilidade i = new Indisponibilidade();
        i.setNomeMembro(nome);
        i.setData(e.getData());
        i.setEscalaId(e.getId());
        faltas.add(i);
    }

    /** Um relatório por semana, do culto mais antigo ao mais novo. */
    private void publico(String unidade, LocalDate ultimo, int... totais) {
        for (int i = 0; i < totais.length; i++) relatorios.add(new RelatorioCulto(unidade, ultimo.minusWeeks(totais.length - 1 - i).toString(), totais[i]));
    }

    /** Todos os ministérios com líder, para sobrar só o que cada teste mexe. */
    private void todosComLider() { pessoas.add(new Ficha("Líder de tudo", "PASTOR", SaudeIgreja.ministerios(desligadas).stream().collect(Collectors.joining(",")), Set.of())); }

    private static List<String> textos(Saude s) { return s.alertas().stream().map(a -> a.nivel() + " " + a.texto()).toList(); }

    @Test
    void publicoEstavelComTudoEmDiaVaiBem() {
        todosComLider();
        publico("BEONE", SABADO, 100, 104, 98, 102, 100, 101);
        publico("BASE", SEXTA, 50, 52, 50, 49, 50, 51);
        Saude s = saude();
        assertEquals("BEM", s.situacao(), textos(s).toString());
        assertEquals(List.of(), textos(s));
        assertEquals(101, s.numeros().get("BEONE").publico());
        assertEquals(50, s.numeros().get("BASE").publico());
        assertEquals(151, s.numeros().get("FRONTLINE").publico(), "a sexta da Base e o sábado do Be One são da mesma semana");
        assertEquals(151, s.numeros().get("FRONTLINE").antes());
        assertEquals(6, s.semanas().size());
        assertEquals(Map.of("BEONE", 101, "BASE", 51), s.semanas().get(5).pessoas());
    }

    @Test
    void comPoucosCultosAindaNaoRespondeSobreOPublico() {
        todosComLider();
        publico("BEONE", SABADO, 200, 100, 50, 20);
        Saude s = saude();
        assertEquals("JUNTANDO", s.situacao());
        assertNull(s.numeros().get("BEONE").antes());
        assertNull(s.numeros().get("BASE").publico());
        assertEquals("JUNTANDO", SaudeIgreja.calcular(new Dados(List.of(), List.of(), List.of(), pessoas, List.of()), HOJE).situacao());
    }

    @Test
    void oPrimeiroRelatorioDeUmaUnidadeApareceNaHora() {
        publico("BASE", SEXTA.minusWeeks(1), 40);
        Saude s = saude();
        assertEquals(Map.of("BASE", new Ultimo(SEXTA.minusWeeks(1).toString(), 40)), s.ultimos());
        assertEquals(40, s.numeros().get("BASE").publico());
        assertEquals(40, s.numeros().get("FRONTLINE").publico());
        publico("BEONE", SABADO, 100); // semanas diferentes: nenhuma completa ainda
        s = saude();
        assertEquals(new Ultimo(SABADO.toString(), 100), s.ultimos().get("BEONE"));
        assertEquals(70, s.numeros().get("FRONTLINE").publico(), "sem semana completa, usa as que já têm número");
        assertEquals(2, s.semanas().size());
    }

    @Test
    void quedaDoPublicoDizDeQuemE() {
        todosComLider();
        publico("BEONE", SABADO, 100, 100, 100, 100, 100, 100);
        publico("BASE", SEXTA, 100, 100, 100, 90, 89, 88); // 11% abaixo
        Saude s = saude();
        assertEquals("ATENCAO", s.situacao());
        assertEquals(List.of("ATENCAO A Base caiu de 100 para 89 pessoas por culto."), textos(s));
        relatorios.clear();
        publico("BEONE", SABADO, 100, 100, 100, 80, 80, 80); // 20%
        publico("BASE", SEXTA, 100, 100, 100, 91, 91, 91); // 9%: normal
        s = saude();
        assertEquals("ATENCAO", s.situacao(), "queda grande, mas só há 3 cultos");
        assertEquals(List.of("ATENCAO O Be One caiu de 100 para 80 pessoas por culto."), textos(s));
    }

    @Test
    void precisaDeAjudaSoDepoisDeQuatroCultosSeguidosAbaixoDaMedia() {
        todosComLider();
        publico("BEONE", SABADO, 100, 100, 100, 98, 95, 97, 96);
        assertEquals(List.of("AJUDA O Be One está há 4 cultos seguidos abaixo da média de público."), textos(saude()));
        relatorios.clear();
        publico("BEONE", SABADO, 100, 100, 100, 98, 100, 97, 96); // um deles ficou na média
        assertEquals(List.of(), textos(saude()));
    }

    @Test
    void frontlineAbaixoQuatroSemanasAvisaMesmoComAtencaoNumaUnidade() {
        todosComLider();
        publico("BEONE", SABADO, 100, 100, 100, 101, 70, 70, 70); // o culto de 4 semanas atrás foi bom
        publico("BASE", SEXTA, 50, 50, 50, 40, 51, 50, 50);
        assertEquals(List.of("AJUDA O Frontline está há 4 semanas seguidas abaixo da média de público.",
                "ATENCAO O Be One caiu de 100 para 70 pessoas por culto."), textos(saude()));
    }

    @Test
    void aMediaDeAntesUsaNoMaximoOitoCultos() {
        todosComLider();
        publico("BEONE", SABADO, 900, 900, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10);
        assertEquals(10, saude().numeros().get("BEONE").antes());
    }

    @Test
    void aQuedaDaUnidadeNaoSeRepeteNoFrontline() {
        todosComLider();
        desligadas = List.of();
        publico("BEONE", SABADO, 100, 100, 100, 90, 91, 91); // 9,3%
        publico("BASE", SEXTA, 10, 10, 10, 8, 9, 8); // 16,7%, mas é a Base que avisa
        assertEquals(List.of("ATENCAO A Base caiu de 10 para 8 pessoas por culto."), textos(saude()), "o Frontline não repete o aviso da unidade");
    }

    @Test
    void ministerioSemLider() {
        List<String> todos = SaudeIgreja.ministerios(List.of());
        pessoas.add(new Ficha("Lu", "LIDER", todos.stream().filter(a -> !a.equals("BASE:TECNICA")).collect(Collectors.joining(",")), Set.of()));
        assertEquals(List.of("BASE:TECNICA"), saude().semLider());
        pessoas.set(0, new Ficha("Lu", "LIDER", "FRONTLINE:TECNICA", Set.of()));
        assertEquals(todos.size() - 2, saude().semLider().size(), "o líder do Frontline cobre as duas unidades");
        pessoas.set(0, new Ficha("Dev", "DEV", String.join(",", todos), Set.of()));
        publico("BEONE", SABADO, 100, 100, 100, 100, 100, 100);
        publico("BASE", SEXTA, 50, 50, 50, 50, 50, 50);
        assertEquals(List.of(), textos(saude()), "fica em destaque na tela, sem virar aviso");
        assertEquals("BEM", saude().situacao());
        assertEquals(todos.size(), saude().semLider().size(), "o Dev não conta como líder");
        desligadas = List.of("BASE");
        assertTrue(saude().semLider().stream().noneMatch(a -> a.startsWith("BASE")), "ministério desligado não faz falta");
    }

    @Test
    void quemServeEQuemFura() {
        todosComLider();
        for (int i = 0; i < 4; i++) {
            Escala e = escala("BEONE:LOUVOR", SABADO.minusWeeks(i), "Ana", "Beto", "Caio", "Duda");
            Escala t = escala("BEONE:TECNICA", SABADO.minusWeeks(i), "Ana", "Edu"); // a Ana está nas duas
            furou(e, "Beto");
            if (i == 0) furou(t, "Edu");
        }
        escalas.get(0).setConfirmacoes("{\"Caio\":\"RECUSADO\"}"); // avisou: não serviu nem furou
        publico("BEONE", SABADO, 60, 60, 60, 60);
        Numeros n = saude().numeros().get("BEONE");
        assertEquals(3, n.servindo(), "Ana e Duda; Ana, Caio, Duda e Edu nos outros");
        assertEquals(1.3, n.furamPorCulto(), "5 furos em 4 cultos");
        assertEquals(18, n.porVoluntario());
        assertEquals(List.of(new Furo("BEONE:LOUVOR", 4), new Furo("BEONE:TECNICA", 1)), saude().furos());
        assertTrue(textos(saude()).contains("ATENCAO No Be One, a média é de 1,3 pessoa furando a escala por culto, de 4,8 escaladas."), textos(saude()).toString());
    }

    @Test
    void semRelatorioNaoSeSabeQuemServiu() {
        escala("BEONE:LOUVOR", SABADO, "Ana");
        assertNull(saude().numeros().get("BEONE").servindo());
        assertEquals(List.of(), saude().furos());
    }

    @Test
    void cultoChegandoSemEscalaDeQuemCostumaEscalar() {
        todosComLider();
        publico("BEONE", SABADO, 60, 60);
        escala("BEONE:LOUVOR", SABADO, "Ana");
        escala("BEONE:TECNICA", SABADO, "Edu");
        LocalDate proximo = SABADO.plusWeeks(1);
        escala("BEONE:LOUVOR", proximo, "Ana");
        assertEquals(List.of("ATENCAO Culto do Be One de 02/01 ainda sem escala de Técnica."), textos(saude()), "Kids e outros que não usam escala não aparecem");
        escala("BEONE:TECNICA", proximo);
        assertEquals(1, saude().alertas().size(), "escala sem ninguém ainda não está montada");
        escalas.remove(escalas.size() - 1);
        escala("BEONE:TECNICA", proximo, "Edu");
        assertEquals(0, saude().alertas().size());
    }

    @Test
    void oFrontlineContaOsFurosPorCultoENaoPorSemana() {
        for (int i = 0; i < 2; i++) {
            furou(escala("BEONE:LOUVOR", SABADO.minusWeeks(i), "Ana", "Beto"), "Beto");
            Escala b = escala("BASE:LOUVOR", SEXTA.minusWeeks(i), "Caio", "Duda", "Edu");
            furou(b, "Duda");
            furou(b, "Edu");
        }
        publico("BEONE", SABADO, 60, 60);
        publico("BASE", SEXTA, 50, 50);
        assertEquals(1.0, saude().numeros().get("BEONE").furamPorCulto());
        assertEquals(2.0, saude().numeros().get("BASE").furamPorCulto());
        assertEquals(1.5, saude().numeros().get("FRONTLINE").furamPorCulto(), "6 furos em 4 cultos");
    }

    @Test
    void relatorioAtrasado() {
        todosComLider();
        IntStream.range(0, 4).forEach(i -> escala("BEONE:LOUVOR", SABADO.minusWeeks(i), "Ana"));
        assertEquals(List.of(), textos(saude()), "quem nunca lançou está em Juntando dados");
        publico("BEONE", SABADO.minusWeeks(1), 60);
        assertEquals(List.of(), textos(saude()), "um só ainda não é atraso");
        relatorios.clear();
        publico("BEONE", SABADO.minusWeeks(2), 60);
        assertEquals(List.of("ATENCAO Faltam os relatórios dos 2 últimos cultos do Be One. Os números podem estar velhos."), textos(saude()));
    }

    @Test
    void voluntariosParadosHaDoisMeses() {
        Set<String> louvor = Set.of("BEONE:LOUVOR");
        for (String n : List.of("Ana", "Beto", "Caio")) pessoas.add(new Ficha(n, "MEMBRO", "", louvor));
        pessoas.add(new Ficha("Dev", "DEV", "", louvor));
        pessoas.add(new Ficha("Convidado", "CONVIDADO", "", louvor));
        pessoas.add(new Ficha("Líder Frontline", "LIDER", "FRONTLINE:LOUVOR", louvor));
        pessoas.add(new Ficha("Sem ministério", "MEMBRO", "", Set.of()));
        escala("BEONE:LOUVOR", HOJE.minusDays(61), "Beto");
        escala("BEONE:LOUVOR", HOJE.minusDays(59), "Ana");
        escala("BEONE:LOUVOR", HOJE.plusDays(20), "caio");
        assertEquals(3, saude().voluntarios());
        assertEquals(1, saude().parados());
    }

    @Test
    void igrejaSemBase() {
        todosComLider();
        desligadas = List.of("BASE");
        publico("BEONE", SABADO, 70, 70, 70, 70, 70, 70);
        publico("BASE", SEXTA, 10, 10); // de antes de desligar
        Saude s = saude();
        assertEquals(List.of("BEONE"), s.unidades());
        assertEquals("BEM", s.situacao());
        assertEquals(70, s.numeros().get("FRONTLINE").publico());
        assertFalse(s.numeros().containsKey("BASE"));
    }

    @Test
    void dataMalEscritaNaoDerrubaAsContas() {
        todosComLider();
        escala("BEONE:LOUVOR", SABADO, "Ana").setData("25/12/2026");
        escala("BEONE:LOUVOR", SABADO, "Ana").setData(null);
        escala("BEONE:LOUVOR", SABADO, "Ana").setDepartamento(null);
        assertEquals("JUNTANDO", saude().situacao());
        assertEquals(0, SaudeIgreja.dias(new Dados(escalas, faltas, relatorios, pessoas, desligadas), HOJE).size());
    }

    @Test
    void osDiasDeCulto() {
        Escala e = escala("BEONE:LOUVOR", SABADO, "Ana", "Beto");
        escala("BASE:LOUVOR", SABADO, "Duda");
        furou(e, "Beto");
        publico("BEONE", SABADO, 120);
        Escala f = escala("BEONE:LOUVOR", SABADO.plusWeeks(1), "Ana", "Beto", "Caio");
        f.setConfirmacoes("{\"Ana\":\"CONFIRMADO\",\"Beto\":\"RECUSADO\"}");
        List<Dia> dias = SaudeIgreja.dias(new Dados(escalas, faltas, relatorios, pessoas, desligadas), HOJE);
        assertEquals(List.of(SABADO.plusWeeks(1).toString(), SABADO.toString()), dias.stream().map(Dia::data).toList());
        assertEquals(List.of("CONFIRMADO", "RECUSADO", "PENDENTE"), dias.get(0).equipe().stream().map(Servo::situacao).toList());
        assertEquals(Map.of("BEONE", 120), dias.get(1).pessoas());
        assertEquals(List.of("SERVIU", "FUROU", "SEM_RELATORIO"), dias.get(1).equipe().stream().map(Servo::situacao).toList(), "a Base ainda não lançou");
    }
}
