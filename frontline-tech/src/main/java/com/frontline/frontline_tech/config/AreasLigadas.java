package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.repository.IgrejaRepository;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** O que cada igreja tem ligado. Uma filha pode não ter a Base, ou um ministério do Be One. */
@Component
public class AreasLigadas {

    public static final String RECUSA = "Esta área está desligada na sua igreja.";

    private final IgrejaRepository igrejas;

    public AreasLigadas(IgrejaRepository igrejas) { this.igrejas = igrejas; }

    /** Diz se a área está ligada na igreja de quem pede. */
    public Predicate<String> daqui() { return da(IgrejaAtual.atual()); }

    public Predicate<String> da(Long igreja) {
        Optional<Igreja> i = igreja == null ? Optional.empty() : igrejas.findById(igreja);
        return area -> i.map(x -> ligada(x, area)).orElse(true);
    }

    /** Igreja desativada não tem área nenhuma ligada. */
    public static boolean ligada(Igreja igreja, String area) { return igreja.isAtiva() && ligada(igreja.getAreasDesligadas(), area); }

    /** area: "BASE", "BASE:LOUVOR" ou "FRONTLINE:LOUVOR" (ligada enquanto alguma unidade tiver o ministério). */
    public static boolean ligada(Collection<String> desligadas, String area) {
        if (area == null) return true;
        if (desligadas.contains(area)) return false;
        if (CatalogoUnidades.UNIDADES.stream().anyMatch(u -> u.chave().equals(area))) return true;
        String c = CatalogoUnidades.normalizar(area);
        List<String> nasUnidades = LiderancaFrontline.ministeriosDe(c);
        if (c.startsWith("FRONTLINE:")) return nasUnidades.isEmpty() || nasUnidades.stream().anyMatch(a -> ligada(desligadas, a));
        return !desligadas.contains(c) && !desligadas.contains(CatalogoUnidades.unidadeDe(c).chave());
    }

    /** As desligadas como devem ser guardadas (unidade sem nenhum ministério = unidade desligada), ou vazio se a lista não faz sentido. */
    public static Optional<List<String>> conferir(Collection<String> desligadas) {
        List<String> limpas = new java.util.ArrayList<>();
        int inteiras = 0, conhecidas = 0;
        List<CatalogoUnidades.Unidade> unidades = CatalogoUnidades.UNIDADES.stream().filter(u -> !u.chave().equals("FRONTLINE")).toList();
        for (var u : unidades) {
            List<String> areas = u.ministerios().stream().map(m -> u.chave() + ":" + m.chave()).toList();
            List<String> fora = areas.stream().filter(desligadas::contains).toList();
            boolean inteira = desligadas.contains(u.chave()) || fora.size() == areas.size();
            conhecidas += fora.size() + (desligadas.contains(u.chave()) ? 1 : 0);
            if (inteira) { inteiras++; limpas.add(u.chave()); } else limpas.addAll(fora);
        }
        return inteiras == unidades.size() || conhecidas != desligadas.size() ? Optional.empty() : Optional.of(limpas);
    }
}
