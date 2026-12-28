package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Indisponibilidade;

import java.util.*;

/** Quem estava na escala de um culto e o que aconteceu com cada um. */
public final class EquipeDoCulto {

    /** furou: faltou sem avisar. avisou: respondeu que não ia ou marcou o dia como indisponível. */
    public record Pessoa(Long escalaId, String area, String nome, String funcao, boolean furou, boolean avisou) {
        public boolean serviu() { return !furou && !avisou; }
    }

    private EquipeDoCulto() {}

    /** Reunião não é culto. O culto do Frontline vale para as duas unidades. */
    public static boolean daUnidade(Escala e, String unidade) {
        String area = CatalogoUnidades.normalizar(e.getDepartamento());
        return e.getData() != null && !PermissaoArea.ehReuniao(e.getTitulo()) && (area.startsWith(unidade + ":") || area.startsWith("FRONTLINE:"));
    }

    /** Uma linha por pessoa, com as funções juntas. */
    public static List<Pessoa> de(Escala e, Collection<Indisponibilidade> faltas) {
        Set<String> naoVao = RegrasAvisos.recusaram(e), furaram = new HashSet<>();
        for (Indisponibilidade f : faltas) {
            if (!e.getData().equals(f.getData())) continue;
            if (f.getEscalaId() == null) naoVao.add(RegrasAvisos.limpo(f.getNomeMembro()));
            else if (f.getEscalaId().equals(e.getId())) furaram.add(RegrasAvisos.limpo(f.getNomeMembro()));
        }
        Map<String, Pessoa> pessoas = new LinkedHashMap<>();
        for (String linha : (e.getEquipe() == null ? "" : e.getEquipe()).lines().toList()) {
            int i = linha.lastIndexOf('('), fim = linha.lastIndexOf(')');
            String nome = (i > 0 ? linha.substring(0, i) : linha).trim(), k = RegrasAvisos.limpo(nome);
            if (k.isEmpty()) continue;
            String funcao = i > 0 && fim > i ? linha.substring(i + 1, fim).trim() : "";
            Pessoa ja = pessoas.get(k);
            if (ja != null) funcao = String.join(", ", new LinkedHashSet<>(List.of(ja.funcao(), funcao)));
            boolean avisou = naoVao.contains(k);
            pessoas.put(k, new Pessoa(e.getId(), CatalogoUnidades.normalizar(e.getDepartamento()), ja == null ? nome : ja.nome(), funcao, furaram.contains(k) && !avisou, avisou));
        }
        return List.copyOf(pessoas.values());
    }
}
