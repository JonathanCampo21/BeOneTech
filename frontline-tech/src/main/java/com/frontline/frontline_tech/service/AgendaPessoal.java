package com.frontline.frontline_tech.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.config.RegrasAvisos;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.EventoGlobal;
import com.frontline.frontline_tech.model.Membro;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * O calendário de cada pessoa (formato iCalendar), para assinar no Google Agenda ou no iPhone:
 * as escalas em que ela está e as reuniões para que foi chamada, mais os eventos da sede. Quem disse que não vai sai da lista.
 */
public final class AgendaPessoal {

    private AgendaPessoal() {}

    private static final ZoneId PETROPOLIS = ZoneId.of("America/Sao_Paulo");
    private static final Pattern HORA = Pattern.compile("\\b(\\d{1,2}) ?[h:](\\d{2})?", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final ObjectMapper JSON = new ObjectMapper();

    public static String ics(Membro m, List<Escala> escalas, List<EventoGlobal> daSede, LocalDate hoje) {
        StringBuilder s = new StringBuilder();
        linha(s, "BEGIN:VCALENDAR");
        linha(s, "VERSION:2.0");
        linha(s, "PRODID:-//Frontline//Escalas//PT");
        linha(s, "CALSCALE:GREGORIAN");
        linha(s, "METHOD:PUBLISH");
        linha(s, "X-WR-CALNAME:Frontline · minhas escalas");
        linha(s, "X-WR-TIMEZONE:America/Sao_Paulo");
        linha(s, "REFRESH-INTERVAL;VALUE=DURATION:PT6H");
        linha(s, "X-PUBLISHED-TTL:PT6H");
        boolean dev = "DEV".equals(cargo(m));
        Set<String> jaFoi = new HashSet<>();
        for (Escala e : escalas) {
            LocalDate dia = dia(e);
            if (dev || dia == null || dia.isBefore(hoje.minusDays(30))) continue;
            Optional<String> funcao = funcaoNaEquipe(e, m.getNome());
            boolean chamado = funcao.isPresent() || RegrasAvisos.deLideranca(e)
                    && (RegrasAvisos.chamadoParaReuniao(e, m) || List.of("PASTOR", "ADMIN").contains(cargo(m)));
            // Reunião para várias áreas é um registro por área: no calendário é uma só
            if (!chamado || recusou(e, m.getNome()) || !jaFoi.add(e.getData() + "|" + e.getTitulo())) continue;
            evento(s, e, dia, funcao.orElse(""), m.getId(), hoje);
        }
        for (EventoGlobal g : daSede) {
            LocalDate fim = LocalDate.parse(g.getFim());
            if (fim.isBefore(hoje.minusDays(30))) continue;
            linha(s, "BEGIN:VEVENT");
            linha(s, "UID:sede-" + g.getId() + "@frontline");
            linha(s, "DTSTAMP:" + UTC.format(hoje.atStartOfDay(ZoneOffset.UTC)));
            linha(s, "DTSTART;VALUE=DATE:" + DIA.format(LocalDate.parse(g.getInicio())));
            linha(s, "DTEND;VALUE=DATE:" + DIA.format(fim.plusDays(1)));
            linha(s, "SUMMARY:" + texto(g.getNome()));
            linha(s, "DESCRIPTION:" + texto("Evento da sede" + (g.getDetalhes().isEmpty() ? "" : "\n" + g.getDetalhes())));
            linha(s, "END:VEVENT");
        }
        linha(s, "END:VCALENDAR");
        return s.toString();
    }

    private static void evento(StringBuilder s, Escala e, LocalDate dia, String funcao, Long quem, LocalDate hoje) {
        String titulo = String.valueOf(e.getTitulo()).replaceFirst("^\\[[^\\]]*]\\s*", "").trim();
        String area = CatalogoUnidades.ministerio(e.getDepartamento()) + " · " + CatalogoUnidades.unidadeDe(e.getDepartamento()).nome();
        String descricao = RegrasAvisos.deLideranca(e) ? "Reunião de liderança" : area + (funcao.isEmpty() ? "" : " — sua função: " + funcao);
        linha(s, "BEGIN:VEVENT");
        linha(s, "UID:" + Integer.toHexString((e.getData() + "|" + e.getTitulo()).hashCode()) + "-" + quem + "@frontline");
        linha(s, "DTSTAMP:" + UTC.format(hoje.atStartOfDay(ZoneOffset.UTC)));
        List<MatchResult> horas = HORA.matcher(titulo).results().toList();
        if (horas.isEmpty()) {
            linha(s, "DTSTART;VALUE=DATE:" + DIA.format(dia));
            linha(s, "DTEND;VALUE=DATE:" + DIA.format(dia.plusDays(1)));
        } else {
            MatchResult h = horas.get(horas.size() - 1);
            ZonedDateTime inicio = dia.atTime(Integer.parseInt(h.group(1)) % 24, h.group(2) == null ? 0 : Integer.parseInt(h.group(2))).atZone(PETROPOLIS);
            linha(s, "DTSTART:" + UTC.format(inicio));
            linha(s, "DTEND:" + UTC.format(inicio.plusHours(2)));
        }
        linha(s, "SUMMARY:" + texto(titulo));
        linha(s, "DESCRIPTION:" + texto(descricao + "\nResponda no site do Frontline."));
        linha(s, "BEGIN:VALARM");
        linha(s, "ACTION:DISPLAY");
        linha(s, "TRIGGER:-P1D");
        linha(s, "DESCRIPTION:" + texto(titulo));
        linha(s, "END:VALARM");
        linha(s, "END:VEVENT");
    }

    /** A função da pessoa na equipe ("Ana (Vocal)" → "Vocal"; sem função → ""), ou vazio se ela não está. */
    private static Optional<String> funcaoNaEquipe(Escala e, String nome) {
        String eu = limpo(nome);
        return String.valueOf(e.getEquipe()).lines().map(String::trim).filter(l -> !l.isEmpty()).filter(l -> {
            int i = l.lastIndexOf('(');
            return limpo(i > 0 ? l.substring(0, i) : l).equals(eu);
        }).findFirst().map(l -> l.lastIndexOf('(') > 0 ? l.substring(l.lastIndexOf('(') + 1).replace(")", "").trim() : "");
    }

    private static boolean recusou(Escala e, String nome) {
        try {
            Map<String, Object> conf = JSON.readValue(Objects.requireNonNullElse(e.getConfirmacoes(), "{}"), new TypeReference<>() {});
            return conf.entrySet().stream().anyMatch(c -> limpo(c.getKey()).equals(limpo(nome)) && "RECUSADO".equals(c.getValue()));
        } catch (Exception x) {
            return false; // resposta com defeito conta como sem resposta
        }
    }

    private static LocalDate dia(Escala e) {
        try { return LocalDate.parse(String.valueOf(e.getData())); } catch (DateTimeParseException x) { return null; }
    }

    private static String cargo(Membro m) { return String.valueOf(m.getCargo()).trim().toUpperCase(Locale.ROOT); }

    private static String limpo(String s) {
        return Normalizer.normalize(String.valueOf(s), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String texto(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }

    /** Linha do iCalendar: no máximo 75 bytes, o resto continua na linha de baixo começando com espaço. */
    private static void linha(StringBuilder s, String l) {
        int bytes = 0;
        for (int i = 0; i < l.length(); ) {
            int cp = l.codePointAt(i), n = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (bytes + n > 75) { s.append("\r\n "); bytes = 1; }
            s.appendCodePoint(cp);
            bytes += n;
            i += Character.charCount(cp);
        }
        s.append("\r\n");
    }

    /**
     * A chave do link pessoal: só quem tem o segredo do servidor consegue gerar, e serve só para aquela pessoa.
     * versao: sobe quando a pessoa pede um link novo, e o antigo para de valer; sem versão é o link de sempre.
     */
    public static String chave(String segredo, Long id, Integer versao) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String texto = "agenda:" + id + (versao == null || versao == 0 ? "" : ":" + versao);
            byte[] h = mac.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(h).substring(0, 24);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean chaveValida(String segredo, Long id, Integer versao, String chave) {
        return chave != null && MessageDigest.isEqual(chave(segredo, id, versao).getBytes(StandardCharsets.UTF_8), chave.getBytes(StandardCharsets.UTF_8));
    }
}
