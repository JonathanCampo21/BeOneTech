package com.frontline.frontline_tech.config;

import java.util.*;

/** Fonte única de unidades, ministérios e funções. Ministério novo = uma linha aqui. */
public final class CatalogoUnidades {

    public record Ministerio(String chave, String nome, String icone, List<String> funcoes) {}

    /** cor = destaque da marca (botões, selos); o visual completo vem da classe "marca" no CSS. */
    public record Unidade(String chave, String nome, String marca, String cor, List<Ministerio> ministerios) {}

    private static final Ministerio LOUVOR = new Ministerio("LOUVOR", "Louvor", "fa-music",
            List.of("Vocal", "Violão", "Guitarra", "Baixo", "Bateria", "Teclado", "Ministro", "Diretor Musical"));
    private static final Ministerio COMUNICACAO = new Ministerio("COMUNICAÇÃO", "Comunicação", "fa-camera",
            List.of("Fotografia", "Storymaker"));
    private static final Ministerio SALT = new Ministerio("SALT", "SALT", "fa-users",
            List.of("Intercessão", "Apoio Logístico", "Coordenador de escala",
                    "Recepção", "Templo - Púlpito", "Templo - Portas e Suporte Operacional"));
    private static final Ministerio VINTE_SETE = new Ministerio("27+", "27+", "fa-plus-circle",
            List.of("Organização", "Apoio", "Conselheiro"));
    private static final Ministerio JOIN = new Ministerio("JOIN", "JOIN", "fa-handshake",
            List.of("Coordenador", "Boas Vindas")); // líder do JOIN é cargo, não função de escala
    private static final Ministerio KIDS = new Ministerio("KIDS", "Kids", "fa-child",
            List.of("Apoio Kids", "Coordenador"));
    private static final Ministerio DIRECAO = new Ministerio("DIRECAO", "Direção de culto", "fa-microphone",
            List.of("Coordenador", "Apoio Direção"));
    // shortcut: funções da Técnica propostas por nós, confirmar com a liderança da Be One e da Base.
    private static final Ministerio TECNICA = new Ministerio("TECNICA", "Técnica", "fa-sliders",
            List.of("Som", "Projeção", "Iluminação", "Transmissão", "Câmera da transmissão"));

    private static final Unidade BEONE = new Unidade("BEONE", "Be One", "marca-beone", "#f6d77a",
            List.of(LOUVOR, COMUNICACAO, TECNICA, SALT, VINTE_SETE, JOIN, KIDS, DIRECAO));
    private static final Unidade BASE = new Unidade("BASE", "Base", "marca-base", "#ff6fd0",
            List.of(LOUVOR, COMUNICACAO, TECNICA, JOIN, SALT, DIRECAO));

    /** Ministérios que não têm liderança do Frontline (o 27+ é só da Be One). */
    private static final Set<String> SEM_FRONTLINE = Set.of("27+");

    /** Ordem: FRONTLINE, BEONE, BASE. O Frontline lidera a união dos ministérios das unidades, menos os de SEM_FRONTLINE. */
    public static final List<Unidade> UNIDADES = List.of(
            new Unidade("FRONTLINE", "Frontline", "marca-frontline", "#2546e0", uniao(BEONE, BASE)), BEONE, BASE);

    private CatalogoUnidades() {}

    private static List<Ministerio> uniao(Unidade... unidades) {
        Map<String, Ministerio> m = new LinkedHashMap<>();
        for (Unidade u : unidades)
            for (Ministerio x : u.ministerios())
                if (!SEM_FRONTLINE.contains(x.chave())) m.putIfAbsent(x.chave(), x);
        return List.copyOf(m.values());
    }

    /** Mesmas regras do chaveNormalizada() do navegador: sem unidade = Be One; "MIDIA" antigo = Comunicação. */
    public static String normalizar(String chave) {
        String c = chave == null ? "" : chave.trim().toUpperCase(Locale.ROOT);
        if (c.isEmpty()) return "";
        if (c.equals("MIDIA")) return "BEONE:COMUNICAÇÃO";
        c = c.contains(":") ? c : "BEONE:" + c;
        // "+" vira espaço num endereço sem codificação: "27+" chegava como "27"
        return c.endsWith(":27") ? c + "+" : c;
    }

    public static String ministerioDe(String chave) {
        String c = normalizar(chave);
        return c.substring(c.indexOf(':') + 1);
    }

    /** O nome do ministério como aparece nas telas: BASE:TECNICA → Técnica. */
    public static String ministerio(String chave) {
        String min = ministerioDe(chave);
        return unidadeDe(chave).ministerios().stream().filter(m -> m.chave().equals(min)).map(Ministerio::nome).findFirst().orElse(min);
    }

    /** A unidade da chave; desconhecida = Frontline (a primeira da lista). */
    public static Unidade unidadeDe(String chave) {
        String c = normalizar(chave);
        return UNIDADES.stream().filter(u -> c.startsWith(u.chave() + ":")).findFirst().orElse(UNIDADES.get(0));
    }

    public static Map<String, List<String>> funcoesDaUnidade(String unidade) {
        Map<String, List<String>> r = new LinkedHashMap<>();
        UNIDADES.stream().filter(u -> u.chave().equals(unidade)).findFirst()
                .ifPresent(u -> u.ministerios().forEach(m -> r.put(m.chave(), m.funcoes())));
        return r;
    }
}
