package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Quem pode mudar escalas, repertório e ausências: a chefia, e quem lidera a área
 * (direto, ou pelo mesmo ministério no Frontline). Convidado só visualiza.
 */
public final class PermissaoArea {

    private PermissaoArea() {}

    public static boolean cuidaDaArea(Retrato quem, String area) {
        if (quem.chefia()) return true;
        String a = CatalogoUnidades.normalizar(area);
        return quem.cargo().equals("LIDER")
                && (quem.lidera().contains(a) || quem.lidera().contains("FRONTLINE:" + CatalogoUnidades.ministerioDe(a)))
                || quem.lideraAUnidadeDe(a);
    }

    /** Motivo para recusar, ou null se pode. Ao mudar a escala de área, vale para todas as áreas envolvidas. */
    public static String recusaEscala(Retrato quem, String... areas) { return recusaEscala(quem, false, areas); }

    /** reuniao: o evento é reunião (antes ou depois da mudança). O Gestor mexe nas escalas da unidade, não nas reuniões. */
    public static String recusaEscala(Retrato quem, boolean reuniao, String... areas) {
        if (quem.cargo().equals("CONVIDADO")) return "Convidado só visualiza.";
        for (String a : areas) {
            if (cuidaDaArea(quem, a)) continue;
            if (!quem.gereAUnidadeDe(a)) return "Você só pode mudar a escala do ministério que lidera.";
            if (reuniao) return "Reunião só quem lidera o ministério marca ou muda.";
        }
        return null;
    }

    private static final Pattern REUNIAO = Pattern.compile("\\[(LIDERANÇA|EQUIPE|LIDERADOS)\\]");

    /** Reuniões são escalas com a marca no título (o mesmo padrão das telas e do PDF). */
    public static boolean ehReuniao(String titulo) { return titulo != null && REUNIAO.matcher(titulo).find(); }

    public static String recusaLouvor(Retrato quem) {
        // As duas unidades têm Louvor: o Líder de uma delas também cuida do repertório
        return quem.chefia() || quem.cargo().equals("LIDER") && (quem.lidera().stream().anyMatch(a -> a.endsWith(":LOUVOR")) || !quem.lideraUnidade().isEmpty())
                ? null : "Só quem lidera o Louvor pode mudar o repertório.";
    }

    /** dono: a ficha de quem é a ausência (null se o nome não é de ninguém). propria: é de quem pede. */
    public static String recusaAusencia(Retrato quem, Retrato dono, boolean propria) {
        if (quem.cargo().equals("CONVIDADO")) return "Convidado só visualiza.";
        if (propria || quem.chefia()) return null;
        if (dono != null) {
            Set<String> areas = new HashSet<>(dono.depts());
            areas.addAll(dono.lidera());
            if (areas.stream().anyMatch(a -> cuidaDaArea(quem, a) || quem.gereAUnidadeDe(a))) return null;
        }
        return "Você só pode marcar a falta de quem é do seu ministério.";
    }

    /**
     * Na reunião da liderança só do Frontline, a falta de quem foi chamado só a chefia marca ou tira.
     * doDia: as escalas e reuniões do dia da falta; uma reunião são os registros de mesmo título.
     */
    public static String recusaFaltaNaLiderancaFrontline(Retrato quem, Membro dono, boolean propria, List<Escala> doDia) {
        if (propria || quem.chefia() || dono == null) return null;
        boolean chamado = doDia.stream().filter(RegrasAvisos::deLideranca)
                .collect(Collectors.groupingBy(e -> String.valueOf(e.getTitulo()).trim().toUpperCase(Locale.ROOT))).values().stream()
                .filter(r -> r.stream().allMatch(e -> CatalogoUnidades.normalizar(e.getDepartamento()).startsWith("FRONTLINE:")))
                .anyMatch(r -> r.stream().anyMatch(e -> RegrasAvisos.chamadoParaReuniao(e, dono)));
        return chamado ? "Na reunião da liderança do Frontline, só o pastor marca a falta." : null;
    }
}
