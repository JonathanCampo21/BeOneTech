package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.model.Membro;

import java.util.ArrayList;
import java.util.List;

/** Quem lidera um ministério pelo Frontline (FRONTLINE:LOUVOR) aparece na lista dele em cada unidade que o tem. */
public final class LiderancaFrontline {

    private LiderancaFrontline() {}

    public static boolean existe(String area) {
        return area.startsWith("FRONTLINE:") && !ministeriosDe(area).isEmpty();
    }

    /** FRONTLINE:LOUVOR → BEONE:LOUVOR, BASE:LOUVOR. */
    public static List<String> ministeriosDe(String area) {
        String min = CatalogoUnidades.ministerioDe(area);
        return CatalogoUnidades.UNIDADES.stream()
                .filter(u -> !u.chave().equals("FRONTLINE") && u.ministerios().stream().anyMatch(m -> m.chave().equals(min)))
                .map(u -> u.chave() + ":" + min).toList();
    }

    /** Área que a tela de liderança do Frontline escolhe: a do Frontline ou o mesmo ministério numa unidade. */
    public static boolean escolhidaNoFrontline(String area) {
        String min = CatalogoUnidades.ministerioDe(area), doFrontline = "FRONTLINE:" + min;
        boolean noFrontline = CatalogoUnidades.UNIDADES.stream().anyMatch(u -> u.chave().equals("FRONTLINE")
                && u.ministerios().stream().anyMatch(m -> m.chave().equals(min))); // o 27+ fica de fora
        return noFrontline && (area.equals(doFrontline) || ministeriosDe(doFrontline).contains(area));
    }

    /** Onde estão as pessoas da área: a própria, ou o ministério em cada unidade quando ela é do Frontline. */
    public static List<String> comPessoas(String area) {
        return existe(area) ? ministeriosDe(area) : List.of(area);
    }

    /**
     * Acerta os ministérios da ficha com a liderança atual. Quem deixou de liderar sai das listas em que
     * não tem função nem liderança própria. Devolve true se mudou algo.
     */
    public static boolean sincronizar(Membro m, String liderDeAntes) {
        List<String> lidera = Membro.separar(m.getLiderDe());
        List<String> depts = new ArrayList<>(m.getDepartamentos() == null ? List.of() : m.getDepartamentos());
        Membro.separar(liderDeAntes).stream().filter(a -> existe(a) && !lidera.contains(a))
                .flatMap(a -> ministeriosDe(a).stream())
                .filter(d -> !m.getFuncoesPorDepartamento().containsKey(d) && !lidera.contains(d))
                .forEach(depts::remove);
        lidera.stream().filter(LiderancaFrontline::existe).flatMap(a -> ministeriosDe(a).stream())
                .filter(d -> !depts.contains(d)).forEach(depts::add);
        if (depts.equals(m.getDepartamentos() == null ? List.of() : m.getDepartamentos())) return false;
        m.setDepartamentos(depts);
        return true;
    }
}
