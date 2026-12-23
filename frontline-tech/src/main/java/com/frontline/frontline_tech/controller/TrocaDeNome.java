package com.frontline.frontline_tech.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.model.Escala;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Quem troca de nome no perfil continua nas escalas, com as respostas que já deu. */
final class TrocaDeNome {

    private TrocaDeNome() {}

    private static final ObjectMapper JSON = new ObjectMapper();

    /** Troca o nome na equipe ("Nome (Função)") e nas respostas. Devolve true se mudou algo. */
    static boolean naEscala(Escala e, String de, String para) {
        String antigo = AuthController.normalizar(de), equipe = e.getEquipe(), respostas = e.getConfirmacoes();
        if (equipe != null) {
            e.setEquipe(equipe.lines().map(l -> {
                int i = l.lastIndexOf('(');
                String nome = i > 0 ? l.substring(0, i) : l;
                return !AuthController.normalizar(nome).equals(antigo) ? l : i > 0 ? para + " " + l.substring(i) : para;
            }).collect(Collectors.joining("\n")));
        }
        if (respostas != null && !respostas.isBlank()) {
            try {
                Map<String, Object> novas = new LinkedHashMap<>();
                JSON.readValue(respostas, new TypeReference<LinkedHashMap<String, Object>>() {})
                        .forEach((n, r) -> novas.put(AuthController.normalizar(n).equals(antigo) ? para : n, r));
                e.setConfirmacoes(JSON.writeValueAsString(novas));
            } catch (JsonProcessingException defeito) { /* respostas com defeito ficam como estão */ }
        }
        return !java.util.Objects.equals(equipe, e.getEquipe()) || !java.util.Objects.equals(respostas, e.getConfirmacoes());
    }
}
