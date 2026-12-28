package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.config.EquipeDoCulto.Pessoa;
import com.frontline.frontline_tech.model.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * "Esta igreja está indo bem?": as contas e os avisos para o pastor, com os dados de uma igreja só.
 * Público e faltas vêm só dos cultos com relatório: sem ele não se sabe quem foi.
 */
public final class SaudeIgreja {

    /** Até onde olhar para trás ao buscar escalas e relatórios. */
    public static final int DIAS_LIDOS = 120;

    static final int RECENTES = 3, ANTERIORES = 8, MINIMO_ANTES = 3, SEGUIDOS_AJUDA = 4, DIAS_PARADO = 60, DIAS_PROXIMO = 7, SEMANAS = 8;
    static final double QUEDA_ATENCAO = .10, FUROS_ATENCAO = .20;
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    public record Ficha(String nome, String cargo, String liderDe, Set<String> areas) {}
    public record Dados(List<Escala> escalas, List<Indisponibilidade> faltas, List<RelatorioCulto> relatorios, List<Ficha> pessoas, Collection<String> desligadas) {}

    public record Alerta(String nivel, String texto) {}
    /** publico e servindo: média dos últimos 3 cultos; antes: média dos 8 anteriores; furamPorCulto: média de pessoas nos últimos 8. null = ainda sem dados. */
    public record Numeros(Integer publico, Integer antes, Integer servindo, Double furamPorCulto, Integer porVoluntario) {}
    /** O culto mais recente com relatório de uma unidade. */
    public record Ultimo(String data, int pessoas) {}
    public record Semana(String data, Map<String, Integer> pessoas) {}
    public record Furo(String area, int quantos) {}
    /** situacao: AJUDA, ATENCAO, JUNTANDO (poucos cultos lançados) ou BEM. semLider: a tela destaca, mas não é aviso nem muda a situação. */
    public record Saude(String situacao, List<Alerta> alertas, List<String> unidades, Map<String, Numeros> numeros, Map<String, Ultimo> ultimos, List<Semana> semanas,
                        List<Furo> furos, List<String> semLider, int voluntarios, int parados) {}
    public record Servo(String area, String nome, String funcao, String situacao) {}
    public record Dia(String data, Map<String, Integer> pessoas, List<Servo> equipe) {}

    /** Um culto da unidade, ou a semana inteira do Frontline. */
    private record Culto(LocalDate dia, int pessoas, int serviram, int furaram) {
        boolean teveEscala() { return serviram + furaram > 0; }
    }

    private final Dados d;
    private final LocalDate hoje;
    private final List<String> unidades;
    private final Set<String> dev;

    private SaudeIgreja(Dados d, LocalDate hoje) {
        // Uma data mal escrita numa escala antiga não pode derrubar a tela
        this.d = new Dados(d.escalas().stream().filter(e -> dataValida(e.getData())).toList(), d.faltas(),
                d.relatorios(), d.pessoas(), d.desligadas());
        this.hoje = hoje;
        this.unidades = unidades(d.desligadas());
        this.dev = d.pessoas().stream().filter(p -> "DEV".equals(p.cargo())).map(p -> RegrasAvisos.limpo(p.nome())).collect(Collectors.toSet());
    }

    private static List<String> unidades(Collection<String> desligadas) {
        return CatalogoUnidades.UNIDADES.stream().map(CatalogoUnidades.Unidade::chave).filter(u -> !u.equals("FRONTLINE") && AreasLigadas.ligada(desligadas, u)).toList();
    }

    /** Os ministérios ligados das unidades: BEONE:LOUVOR, BASE:LOUVOR... */
    public static List<String> ministerios(Collection<String> desligadas) {
        return CatalogoUnidades.UNIDADES.stream().filter(u -> !u.chave().equals("FRONTLINE"))
                .flatMap(u -> u.ministerios().stream().map(m -> u.chave() + ":" + m.chave())).filter(a -> AreasLigadas.ligada(desligadas, a)).toList();
    }

    public static Saude calcular(Dados d, LocalDate hoje) { return new SaudeIgreja(d, hoje).saude(); }

    private Saude saude() {
        Map<String, List<Culto>> cultos = new LinkedHashMap<>();
        cultos.put("FRONTLINE", semanasDoFrontline(true));
        unidades.forEach(u -> cultos.put(u, relatorios(u).stream().map(r -> culto(LocalDate.parse(r.getData()), List.of(r))).toList()));
        Map<String, Numeros> numeros = new LinkedHashMap<>();
        // Furos são sempre por culto: no Frontline, a semana tem o do Be One e o da Base
        List<Culto> recentes = unidades.stream().flatMap(u -> ultimos(cultos.get(u), ANTERIORES).stream()).toList();
        cultos.forEach((u, c) -> numeros.put(u, numeros(c, u.equals("FRONTLINE") ? recentes : ultimos(c, ANTERIORES))));
        // Sem nenhuma semana completa, o total mostra o que já foi lançado; os avisos continuam esperando as completas
        if (cultos.get("FRONTLINE").isEmpty()) numeros.put("FRONTLINE", numeros(semanasDoFrontline(false), recentes));
        Map<String, Ultimo> ultimos = new LinkedHashMap<>();
        for (String u : unidades) ultimos(relatorios(u), 1).forEach(r -> ultimos.put(u, new Ultimo(r.getData(), r.getPessoas())));

        List<String> areas = ministerios(d.desligadas()), semLider = areas.stream().filter(a -> !temLider(a)).toList();
        List<Alerta> alertas = new ArrayList<>();
        publico(cultos, alertas);
        for (String u : unidades) {
            List<Culto> comEscala = ultimos(cultos.get(u), ANTERIORES).stream().filter(Culto::teveEscala).toList();
            double furam = porCulto(comEscala, Culto::furaram), escalados = furam + porCulto(comEscala, Culto::serviram);
            if (cultos.get(u).size() >= RECENTES && furam > 0 && furam >= FUROS_ATENCAO * escalados)
                alertas.add(new Alerta("ATENCAO", (u.equals("BASE") ? "Na Base" : "No Be One") + ", a média é de " + umaCasa(furam) + (furam < 2 ? " pessoa" : " pessoas")
                        + " furando a escala por culto, de " + umaCasa(escalados) + " escaladas."));
            semEscala(u, areas, alertas);
            relatorioAtrasado(u, alertas);
        }
        alertas.sort(Comparator.comparing(a -> !a.nivel().equals("AJUDA"))); // o mais grave primeiro

        boolean juntando = unidades.stream().anyMatch(u -> numeros.get(u).antes() == null);
        String situacao = alertas.isEmpty() ? juntando ? "JUNTANDO" : "BEM" : alertas.get(0).nivel();
        List<String> voluntarios = voluntarios(areas);
        Set<String> servindo = d.escalas().stream().filter(e -> ehCulto(e) && !dia(e).isBefore(hoje.minusDays(DIAS_PARADO)))
                .flatMap(e -> equipe(e).stream()).map(p -> RegrasAvisos.limpo(p.nome())).collect(Collectors.toSet());
        return new Saude(situacao, alertas, unidades, numeros, ultimos, semanas(), furos(), semLider,
                voluntarios.size(), (int) voluntarios.stream().filter(v -> !servindo.contains(v)).count());
    }

    // --- Público e equipes ---

    private List<RelatorioCulto> relatorios(String unidade) {
        return d.relatorios().stream().filter(r -> r.getUnidade().equals(unidade)).sorted(Comparator.comparing(RelatorioCulto::getData)).toList();
    }

    /** O sábado do Be One e a sexta da Base são da mesma semana. Completas: só as semanas com todas as unidades, para uma unidade sem relatório não parecer queda. */
    private List<Culto> semanasDoFrontline(boolean completas) {
        List<String> lancam = unidades.stream().filter(u -> !relatorios(u).isEmpty()).toList();
        return porSemana().values().stream()
                .filter(rs -> !completas || rs.stream().map(RelatorioCulto::getUnidade).collect(Collectors.toSet()).containsAll(lancam))
                .map(rs -> culto(LocalDate.parse(rs.get(rs.size() - 1).getData()), rs)).toList();
    }

    private Map<LocalDate, List<RelatorioCulto>> porSemana() {
        return d.relatorios().stream().filter(r -> unidades.contains(r.getUnidade())).sorted(Comparator.comparing(RelatorioCulto::getData))
                .collect(Collectors.groupingBy(r -> LocalDate.parse(r.getData()).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), TreeMap::new, Collectors.toList()));
    }

    private Culto culto(LocalDate dia, List<RelatorioCulto> relatorios) {
        Set<String> serviram = new HashSet<>(), furaram = new HashSet<>();
        for (Escala e : escalasDe(relatorios))
            for (Pessoa p : equipe(e)) {
                String quem = e.getData() + "|" + RegrasAvisos.limpo(p.nome()); // em duas equipes no mesmo dia, conta uma vez
                if (p.serviu()) serviram.add(quem);
                if (p.furou()) furaram.add(quem);
            }
        furaram.removeAll(serviram);
        return new Culto(dia, relatorios.stream().mapToInt(RelatorioCulto::getPessoas).sum(), serviram.size(), furaram.size());
    }

    private List<Escala> escalasDe(List<RelatorioCulto> relatorios) {
        return d.escalas().stream().filter(e -> relatorios.stream().anyMatch(r -> r.getData().equals(e.getData()) && EquipeDoCulto.daUnidade(e, r.getUnidade()))).toList();
    }

    private static <T> List<T> ultimos(List<T> lista, int n) { return lista.subList(Math.max(0, lista.size() - n), lista.size()); }

    private static List<Culto> antes(List<Culto> cultos) { return ultimos(cultos.subList(0, Math.max(0, cultos.size() - RECENTES)), ANTERIORES); }

    private static double media(List<Culto> cultos) { return cultos.stream().mapToInt(Culto::pessoas).average().orElse(0); }

    private static Numeros numeros(List<Culto> cultos, List<Culto> paraFuros) {
        List<Culto> agora = ultimos(cultos, RECENTES), antes = antes(cultos), comEscala = agora.stream().filter(Culto::teveEscala).toList();
        List<Culto> furos = paraFuros.stream().filter(Culto::teveEscala).toList();
        double servindo = comEscala.stream().mapToInt(Culto::serviram).average().orElse(0);
        return new Numeros(cultos.isEmpty() ? null : inteiro(media(agora)), antes.size() < MINIMO_ANTES ? null : inteiro(media(antes)),
                comEscala.isEmpty() ? null : inteiro(servindo), furos.isEmpty() ? null : Math.round(porCulto(furos, Culto::furaram) * 10) / 10.0,
                servindo == 0 ? null : inteiro(media(comEscala) / servindo));
    }

    private static double porCulto(List<Culto> cultos, ToIntFunction<Culto> quantos) { return cultos.stream().mapToInt(quantos).average().orElse(0); }

    /** 1,3 ou 2 (sem o ",0"). */
    private static String umaCasa(double n) { return String.valueOf(Math.round(n * 10) / 10.0).replace(".0", "").replace('.', ','); }

    private static int inteiro(double n) { return (int) Math.round(n); }

    private static void publico(Map<String, List<Culto>> cultos, List<Alerta> alertas) {
        List<String> ordem = new ArrayList<>(cultos.keySet());
        ordem.sort(Comparator.comparing("FRONTLINE"::equals)); // o Frontline só avisa se nenhuma unidade já disse algo tão grave
        for (String u : ordem) {
            List<Culto> c = cultos.get(u), antes = antes(c);
            boolean geral = u.equals("FRONTLINE");
            if (seguidosAbaixo(c)) {
                if (geral && alertas.stream().anyMatch(a -> a.nivel().equals("AJUDA"))) continue;
                alertas.add(new Alerta("AJUDA", (u.equals("BASE") ? "A " : "O ") + nome(u) + " está há " + SEGUIDOS_AJUDA + (geral ? " semanas seguidas" : " cultos seguidos") + " abaixo da média de público."));
                continue;
            }
            if (antes.size() < MINIMO_ANTES || geral && !alertas.isEmpty()) continue;
            double era = media(antes), agora = media(ultimos(c, RECENTES)), queda = era == 0 ? 0 : (era - agora) / era + 1e-9;
            if (queda < QUEDA_ATENCAO) continue;
            alertas.add(new Alerta("ATENCAO", (u.equals("BASE") ? "A " : "O ") + nome(u) + " caiu de " + inteiro(era)
                    + " para " + inteiro(agora) + (geral ? " pessoas por semana." : " pessoas por culto.")));
        }
    }

    /** Os últimos 4, todos abaixo da média dos 8 antes deles: um culto fraco sozinho não pede ajuda. */
    private static boolean seguidosAbaixo(List<Culto> c) {
        List<Culto> antes = ultimos(c.subList(0, Math.max(0, c.size() - SEGUIDOS_AJUDA)), ANTERIORES);
        return antes.size() >= MINIMO_ANTES && ultimos(c, SEGUIDOS_AJUDA).stream().allMatch(x -> x.pessoas() < media(antes));
    }

    private List<Semana> semanas() {
        return ultimos(new ArrayList<>(porSemana().values()), SEMANAS).stream().map(rs -> new Semana(rs.get(rs.size() - 1).getData(),
                rs.stream().collect(Collectors.toMap(RelatorioCulto::getUnidade, RelatorioCulto::getPessoas, Integer::sum, TreeMap::new)))).toList();
    }

    private List<Furo> furos() {
        Map<String, Integer> r = new HashMap<>();
        List<RelatorioCulto> oito = unidades.stream().flatMap(u -> ultimos(relatorios(u), ANTERIORES).stream()).toList();
        for (Escala e : escalasDe(oito)) equipe(e).stream().filter(Pessoa::furou).forEach(p -> r.merge(p.area(), 1, Integer::sum));
        return r.entrySet().stream().map(f -> new Furo(f.getKey(), f.getValue())).sorted(Comparator.comparing(Furo::quantos).reversed().thenComparing(Furo::area)).toList();
    }

    // --- Líderes, escalas e voluntários ---

    /** Direto no ministério, ou pelo Frontline. O Dev mantém o sistema, não lidera. */
    private boolean temLider(String area) {
        String geral = "FRONTLINE:" + CatalogoUnidades.ministerioDe(area);
        return d.pessoas().stream().filter(p -> !"DEV".equals(p.cargo())).flatMap(p -> Membro.separar(p.liderDe()).stream())
                .map(CatalogoUnidades::normalizar).anyMatch(a -> a.equals(area) || a.equals(geral));
    }

    private List<String> voluntarios(List<String> areas) {
        return d.pessoas().stream().filter(p -> !Set.of("DEV", "CONVIDADO", "PASTOR", "ADMIN").contains(p.cargo()))
                .filter(p -> p.liderDe() == null || !p.liderDe().contains("FRONTLINE:")) // está nas listas por liderar, não por servir
                .filter(p -> p.areas().stream().map(CatalogoUnidades::normalizar).anyMatch(areas::contains))
                .map(p -> RegrasAvisos.limpo(p.nome())).distinct().toList();
    }

    /** Só cobra de quem costuma montar escala: nem todo ministério usa. */
    private void semEscala(String unidade, List<String> areas, List<Alerta> alertas) {
        Set<String> proximos = d.escalas().stream().filter(e -> EquipeDoCulto.daUnidade(e, unidade) && !dia(e).isBefore(hoje) && !dia(e).isAfter(hoje.plusDays(DIAS_PROXIMO)))
                .map(Escala::getData).collect(Collectors.toCollection(TreeSet::new));
        for (String data : proximos) {
            List<String> faltam = areas.stream().filter(a -> a.startsWith(unidade + ":"))
                    .filter(a -> montou(a, e -> dia(e).isBefore(hoje) && !dia(e).isBefore(hoje.minusDays(DIAS_PARADO))) && !montou(a, e -> e.getData().equals(data)))
                    .map(CatalogoUnidades::ministerio).toList();
            if (!faltam.isEmpty()) alertas.add(new Alerta("ATENCAO", "Culto " + doOuDa(unidade) + " de " + DIA_MES.format(LocalDate.parse(data)) + " ainda sem escala de " + juntar(faltam) + "."));
        }
    }

    private boolean montou(String area, Predicate<Escala> quando) {
        String geral = "FRONTLINE:" + CatalogoUnidades.ministerioDe(area);
        return d.escalas().stream().filter(this::ehCulto).filter(quando).filter(e -> Set.of(area, geral).contains(CatalogoUnidades.normalizar(e.getDepartamento())))
                .anyMatch(e -> !equipe(e).isEmpty());
    }

    private void relatorioAtrasado(String unidade, List<Alerta> alertas) {
        Set<String> lancados = relatorios(unidade).stream().map(RelatorioCulto::getData).collect(Collectors.toSet());
        if (lancados.isEmpty()) return;
        long faltam = d.escalas().stream().filter(e -> EquipeDoCulto.daUnidade(e, unidade) && dia(e).isBefore(hoje)).map(Escala::getData).distinct()
                .sorted(Comparator.reverseOrder()).takeWhile(x -> !lancados.contains(x)).count();
        if (faltam >= 2) alertas.add(new Alerta("ATENCAO", "Faltam os relatórios dos " + faltam + " últimos cultos " + doOuDa(unidade) + ". Os números podem estar velhos."));
    }

    // --- Dias de culto ---

    /** Do mais distante no futuro ao mais antigo: os próximos dois meses e as últimas 8 semanas. */
    public static List<Dia> dias(Dados d, LocalDate hoje) { return new SaudeIgreja(d, hoje).dias(); }

    private List<Dia> dias() {
        String de = hoje.minusWeeks(SEMANAS).toString(), ate = hoje.plusDays(DIAS_PARADO).toString();
        Predicate<String> noPeriodo = x -> x.compareTo(de) >= 0 && x.compareTo(ate) <= 0;
        List<String> areas = CatalogoUnidades.UNIDADES.stream().flatMap(u -> u.ministerios().stream().map(m -> u.chave() + ":" + m.chave())).toList();
        Map<String, List<Escala>> escalas = d.escalas().stream().filter(e -> ehCulto(e) && noPeriodo.test(e.getData()))
                .sorted(Comparator.comparing(e -> areas.indexOf(CatalogoUnidades.normalizar(e.getDepartamento()))))
                .collect(Collectors.groupingBy(Escala::getData, () -> new TreeMap<>(Comparator.reverseOrder()), Collectors.toList()));
        d.relatorios().stream().filter(r -> unidades.contains(r.getUnidade()) && noPeriodo.test(r.getData())).forEach(r -> escalas.putIfAbsent(r.getData(), List.of()));
        return escalas.entrySet().stream().map(dia -> {
            Map<String, Integer> pessoas = d.relatorios().stream().filter(r -> r.getData().equals(dia.getKey()) && unidades.contains(r.getUnidade()))
                    .collect(Collectors.toMap(RelatorioCulto::getUnidade, RelatorioCulto::getPessoas, Integer::sum, TreeMap::new));
            return new Dia(dia.getKey(), pessoas, dia.getValue().stream().flatMap(e -> servos(e, pessoas.keySet()).stream()).toList());
        }).toList();
    }

    private List<Servo> servos(Escala e, Set<String> lancadas) {
        boolean lancado = lancadas.stream().anyMatch(u -> EquipeDoCulto.daUnidade(e, u));
        Set<String> confirmaram = RegrasAvisos.responderam(e, "CONFIRMADO");
        return equipe(e).stream().map(p -> new Servo(p.area(), p.nome(), p.funcao(),
                lancado ? p.furou() ? "FUROU" : p.avisou() ? "RECUSADO" : "SERVIU"
                        : p.avisou() ? "RECUSADO" : dia(e).isBefore(hoje) ? "SEM_RELATORIO" : confirmaram.contains(RegrasAvisos.limpo(p.nome())) ? "CONFIRMADO" : "PENDENTE")).toList();
    }

    // --- Apoio ---

    private boolean ehCulto(Escala e) {
        return unidades.stream().anyMatch(u -> EquipeDoCulto.daUnidade(e, u)) && AreasLigadas.ligada(d.desligadas(), CatalogoUnidades.normalizar(e.getDepartamento()));
    }

    private List<Pessoa> equipe(Escala e) {
        return EquipeDoCulto.de(e, d.faltas()).stream().filter(p -> !dev.contains(RegrasAvisos.limpo(p.nome()))).toList();
    }

    private static boolean dataValida(String data) {
        try { return data != null && LocalDate.parse(data) != null; } catch (DateTimeParseException x) { return false; }
    }

    private static LocalDate dia(Escala e) { return LocalDate.parse(e.getData()); }

    private static String nome(String unidade) { return CatalogoUnidades.UNIDADES.stream().filter(u -> u.chave().equals(unidade)).findFirst().orElseThrow().nome(); }

    private static String doOuDa(String unidade) { return unidade.equals("BASE") ? "da Base" : "do Be One"; }


    private static String juntar(List<String> nomes) {
        return nomes.size() < 2 ? String.join("", nomes) : String.join(", ", nomes.subList(0, nomes.size() - 1)) + " e " + nomes.get(nomes.size() - 1);
    }
}
