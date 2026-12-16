package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;

import java.util.HashSet;
import java.util.Set;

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
                && (quem.lidera().contains(a) || quem.lidera().contains("FRONTLINE:" + CatalogoUnidades.ministerioDe(a)));
    }

    /** Motivo para recusar, ou null se pode. Ao mudar a escala de área, vale para todas as áreas envolvidas. */
    public static String recusaEscala(Retrato quem, String... areas) {
        if (quem.cargo().equals("CONVIDADO")) return "Convidado só visualiza.";
        for (String a : areas) if (!cuidaDaArea(quem, a)) return "Você só pode mudar a escala do ministério que lidera.";
        return null;
    }

    public static String recusaLouvor(Retrato quem) {
        return quem.chefia() || quem.cargo().equals("LIDER") && quem.lidera().stream().anyMatch(a -> a.endsWith(":LOUVOR"))
                ? null : "Só quem lidera o Louvor pode mudar o repertório.";
    }

    /** dono: a ficha de quem é a ausência (null se o nome não é de ninguém). propria: é de quem pede. */
    public static String recusaAusencia(Retrato quem, Retrato dono, boolean propria) {
        if (quem.cargo().equals("CONVIDADO")) return "Convidado só visualiza.";
        if (propria || quem.chefia()) return null;
        if (dono != null) {
            Set<String> areas = new HashSet<>(dono.depts());
            areas.addAll(dono.lidera());
            if (areas.stream().anyMatch(a -> cuidaDaArea(quem, a))) return null;
        }
        return "Você só pode marcar a falta de quem é do seu ministério.";
    }
}
