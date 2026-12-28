package com.frontline.frontline_tech.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.service.PdfService;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Quem recebe cada aviso no celular, e o texto dele. */
public final class RegrasAvisos {

    /** marca: avisos com a mesma marca se substituem no aparelho (a reunião de várias áreas chega uma vez só). */
    public record Aviso(Set<Long> para, String titulo, String corpo, String marca) {}

    private RegrasAvisos() {}

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.forLanguageTag("pt-BR"));
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Escala ou reunião salva. equipeAntes == null: acabou de ser criada. Só quem entrou agora é avisado. */
    public static Optional<Aviso> aoSalvar(Escala e, String equipeAntes, List<Membro> membros, LocalDate hoje) {
        LocalDate dia = diaDe(e);
        if (dia == null || dia.isBefore(hoje)) return Optional.empty();
        boolean reuniao = PdfService.ehReuniao(e.getTitulo());

        Set<Long> para;
        if (deLideranca(e)) para = equipeAntes == null ? ids(membros, m -> chamadoParaReuniao(e, m)) : Set.of();
        else {
            Set<String> novos = nomes(e.getEquipe());
            novos.removeAll(nomes(equipeAntes));
            para = fichas(novos, e, membros);
        }
        return montar(para, reuniao ? "Reunião marcada" : "Você entrou na escala de " + CatalogoUnidades.ministerio(e.getDepartamento()),
                resumo(e, dia) + ". Abra para confirmar.", reuniao ? "reuniao|" + e.getData() + "|" + e.getTitulo() : "escala|" + e.getId());
    }

    /** Reunião ou escala que mudou de dia ou de hora: avisa quem já estava nela. Quem entrou na mesma edição recebe o de aoSalvar. */
    public static Optional<Aviso> aoRemarcar(Escala e, String tituloAntes, String dataAntes, String equipeAntes, List<Membro> membros, LocalDate hoje) {
        LocalDate dia = diaDe(e);
        if (dia == null || dia.isBefore(hoje) || !remarcada(e, tituloAntes, dataAntes)) return Optional.empty();
        Escala antes = new Escala();
        antes.setTitulo(tituloAntes); antes.setData(dataAntes);
        LocalDate diaAntes = diaDe(antes);
        Set<String> continuam = nomes(e.getEquipe());
        continuam.retainAll(nomes(equipeAntes));
        String horaAntes = horas(e.getTitulo()).equals(horas(tituloAntes)) ? ""
                : HORA.matcher(String.valueOf(tituloAntes)).results().map(h -> ", " + h.group().trim()).findFirst().orElse("");
        String era = diaAntes == null ? "" : " Antes: " + DIA.format(diaAntes).replace(".", "") + horaAntes + ".";
        boolean reuniao = PdfService.ehReuniao(e.getTitulo());
        String titulo = reuniao ? "Reunião remarcada" : "Sua escala de " + CatalogoUnidades.ministerio(e.getDepartamento())
                + (Objects.equals(e.getData(), dataAntes) ? " mudou de horário" : " mudou de dia");
        return montar(deLideranca(e) ? ids(membros, m -> chamadoParaReuniao(e, m)) : fichas(continuam, e, membros),
                titulo, resumo(e, dia) + "." + era + " Abra para confirmar.", reuniao ? "remarcada|" + e.getData() + "|" + e.getTitulo() : "remarcada|" + e.getId());
    }

    /** Mudou o dia ou a hora (que é escrita no título). Corrigir só o assunto ou a lista não conta. */
    public static boolean remarcada(Escala e, String tituloAntes, String dataAntes) {
        return !Objects.equals(e.getData(), dataAntes) || !horas(e.getTitulo()).equals(horas(tituloAntes));
    }

    /** Reunião ou escala apagada antes de acontecer: avisa todos os chamados. */
    public static Optional<Aviso> aoCancelar(Escala e, List<Membro> membros, LocalDate hoje) {
        LocalDate dia = diaDe(e);
        if (dia == null || dia.isBefore(hoje)) return Optional.empty();
        boolean reuniao = PdfService.ehReuniao(e.getTitulo());
        return montar(deLideranca(e) ? ids(membros, m -> chamadoParaReuniao(e, m)) : fichas(nomes(e.getEquipe()), e, membros),
                reuniao ? "Reunião cancelada" : "Escala de " + CatalogoUnidades.ministerio(e.getDepartamento()) + " cancelada",
                resumo(e, dia) + ". Não vai mais acontecer.", reuniao ? "cancelada|" + e.getData() + "|" + e.getTitulo() : "cancelada|" + e.getId());
    }

    /** Alguém disse que não vai servir: avisa quem lidera o ministério, na unidade e no Frontline. */
    public static Optional<Aviso> aoRecusar(Escala e, Membro quem, List<Membro> membros, LocalDate hoje) {
        LocalDate dia = diaDe(e);
        if (dia == null || dia.isBefore(hoje) || PdfService.ehReuniao(e.getTitulo())) return Optional.empty();
        Set<Long> para = lideresDe(e, membros);
        para.remove(quem.getId());
        return montar(para, quem.getNome() + " não vai poder servir", resumo(e, dia) + ". Veja quem pode entrar no lugar.",
                "recusa|" + e.getId() + "|" + quem.getId());
    }

    /** Na véspera; se o site passou a véspera dormindo, no próprio dia. Quem já disse que não vai fica de fora. */
    public static Optional<Aviso> lembrete(Escala e, List<Membro> membros, LocalDate hoje) {
        LocalDate dia = diaDe(e);
        if (dia == null || PdfService.ehReuniao(e.getTitulo())) return Optional.empty();
        boolean eHoje = dia.equals(hoje);
        if (!eHoje && !dia.equals(hoje.plusDays(1))) return Optional.empty();
        Set<String> vao = nomes(e.getEquipe());
        vao.removeAll(recusaram(e));
        return montar(fichas(vao, e, membros), eHoje ? "Hoje você serve" : "Amanhã você serve", resumo(e, dia) + ".", "lembrete|" + e.getId());
    }

    private static Optional<Aviso> montar(Set<Long> para, String titulo, String corpo, String marca) {
        return para.isEmpty() ? Optional.empty() : Optional.of(new Aviso(para, titulo, corpo, marca));
    }

    private static LocalDate diaDe(Escala e) {
        try { return LocalDate.parse(String.valueOf(e.getData())); } catch (DateTimeParseException x) { return null; }
    }

    /** Reunião de liderança chama só quem lidera naquele nível: a de BEONE:LOUVOR não chama o líder do Frontline, e vice-versa. */
    public static boolean chamadoParaReuniao(Escala e, Membro m) {
        String area = CatalogoUnidades.normalizar(e.getDepartamento());
        return Membro.separar(m.getLiderDe()).stream().map(CatalogoUnidades::normalizar).anyMatch(area::equals);
    }

    public static boolean deLideranca(Escala e) {
        return e.getTitulo() != null && e.getTitulo().contains("[LIDERANÇA]");
    }

    private static String resumo(Escala e, LocalDate dia) {
        String titulo = e.getTitulo() == null ? "" : e.getTitulo().replaceFirst("^\\[[^\\]]*]\\s*", "").trim();
        return (titulo.isEmpty() ? "" : titulo + ", ") + DIA.format(dia).replace(".", "") + " · "
                + CatalogoUnidades.ministerio(e.getDepartamento()) + " " + CatalogoUnidades.unidadeDe(e.getDepartamento()).nome();
    }

    private static final Pattern HORA = Pattern.compile("\\b(\\d{1,2}) ?[h:](\\d{2})?", Pattern.CASE_INSENSITIVE);

    /** "19h30" e "19:30" são a mesma hora, "20h" e "20h00" também. */
    private static List<Integer> horas(String titulo) {
        return HORA.matcher(titulo == null ? "" : titulo).results()
                .map(h -> Integer.parseInt(h.group(1)) * 60 + (h.group(2) == null ? 0 : Integer.parseInt(h.group(2)))).toList();
    }

    private static Set<Long> lideresDe(Escala e, List<Membro> membros) {
        String area = CatalogoUnidades.normalizar(e.getDepartamento()), geral = "FRONTLINE:" + CatalogoUnidades.ministerioDe(area);
        return ids(membros, m -> Membro.separar(m.getLiderDe()).stream().map(CatalogoUnidades::normalizar).anyMatch(a -> a.equals(area) || a.equals(geral)));
    }

    /** Fichas com esses nomes. Nome repetido: vale quem é do ministério; se ninguém for, é alguém de outro que também serve. */
    private static Set<Long> fichas(Set<String> nomes, Escala e, List<Membro> membros) {
        List<String> areas = LiderancaFrontline.comPessoas(CatalogoUnidades.normalizar(e.getDepartamento()));
        Set<Long> r = new HashSet<>();
        for (String n : nomes) {
            List<Membro> iguais = membros.stream().filter(m -> limpo(m.getNome()).equals(n)).toList();
            Set<Long> daqui = ids(iguais, m -> m.getDepartamentos() != null && areas.stream().anyMatch(m.getDepartamentos()::contains));
            r.addAll(daqui.isEmpty() ? ids(iguais, m -> true) : daqui);
        }
        return r;
    }

    private static Set<Long> ids(List<Membro> membros, Predicate<Membro> quais) {
        return membros.stream().filter(quais).map(Membro::getId).collect(Collectors.toCollection(HashSet::new));
    }

    /** Nomes das linhas "Nome (Função)" da equipe. */
    private static Set<String> nomes(String equipe) {
        return (equipe == null ? "" : equipe).lines().map(l -> l.lastIndexOf('(') > 0 ? l.substring(0, l.lastIndexOf('(')) : l)
                .map(RegrasAvisos::limpo).filter(n -> !n.isEmpty()).collect(Collectors.toCollection(HashSet::new));
    }

    static Set<String> recusaram(Escala e) { return responderam(e, "RECUSADO"); }

    /** Nomes de quem deu esta resposta. */
    static Set<String> responderam(Escala e, String resposta) {
        Set<String> r = new HashSet<>();
        try {
            JsonNode conf = JSON.readTree(e.getConfirmacoes() == null ? "{}" : e.getConfirmacoes());
            conf.fields().forEachRemaining(c -> { if (resposta.equals(c.getValue().asText())) r.add(limpo(c.getKey())); });
        } catch (Exception x) { /* respostas com defeito: lembra todo mundo */ }
        return r;
    }

    static String limpo(String s) {
        return s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
