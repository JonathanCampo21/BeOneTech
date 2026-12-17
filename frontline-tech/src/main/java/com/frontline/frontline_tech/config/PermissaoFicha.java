package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.model.Membro;

import java.util.*;
import java.util.function.Predicate;

/**
 * Quem pode mudar o quê numa ficha de membro. Compara a ficha antes e depois da mudança:
 * cada um cuida dos próprios dados, quem lidera cuida do ministério dele, e a chefia cuida de todos.
 * Quem lidera no Frontline é escolha só da chefia.
 */
public final class PermissaoFicha {

    private PermissaoFicha() {}

    private static final Set<String> CHEFIA = Set.of("ADMIN", "DEV", "PASTOR"), ALTOS = Set.of("ADMIN", "DEV");

    /** Cópia da ficha num momento. Tire a de quem pede ANTES de mexer na ficha: pode ser a mesma. */
    public record Retrato(Long id, String nome, String cargo, String whatsapp, String senha, String foto,
                          Set<String> lidera, Set<String> depts, Map<String, String> funcoes, Set<String> gere, Set<String> lideraUnidade) {
        public static Retrato de(Membro m) {
            return new Retrato(m.getId(), texto(m.getNome()), cargoDe(m.getCargo()), texto(m.getWhatsapp()), texto(m.getSenha()),
                    texto(m.getFotoPerfil()), Set.copyOf(Membro.separar(m.getLiderDe())),
                    m.getDepartamentos() == null ? Set.of() : Set.copyOf(m.getDepartamentos()), Map.copyOf(m.getFuncoesPorDepartamento()),
                    Set.copyOf(Membro.separar(m.getGestorDe())), Set.copyOf(Membro.separar(m.getLiderDaUnidade())));
        }

        /** BEONE:SALT → BEONE. O Frontline não tem Líder nem Gestor de unidade, então FRONTLINE nunca bate. */
        static String unidade(String area) {
            String a = CatalogoUnidades.normalizar(area);
            return a.substring(0, a.indexOf(':'));
        }

        public boolean lideraAUnidadeDe(String area) { return cargo.equals("LIDER") && lideraUnidade.contains(unidade(area)); }

        public boolean gereAUnidadeDe(String area) { return gere.contains(unidade(area)); }

        public boolean chefia() { return CHEFIA.contains(cargo); }

        /** Lidera a área: direto, pelo Frontline (FRONTLINE:LOUVOR cuida de BEONE:LOUVOR e BASE:LOUVOR) ou pela unidade inteira. */
        public boolean cuidaDe(String area) {
            return chefia() || cargo.equals("LIDER") && !area.startsWith("FRONTLINE:")
                    && (lidera.contains(area) || lidera.contains("FRONTLINE:" + CatalogoUnidades.ministerioDe(area)) || lideraAUnidadeDe(area));
        }
    }

    private static String texto(String s) { return s == null ? "" : s; }

    private static String cargoDe(String c) {
        String limpo = texto(c).trim().toUpperCase(Locale.ROOT);
        return limpo.isEmpty() ? "MEMBRO" : limpo;
    }

    /** Motivo para recusar a mudança, ou null se pode. antes == null: ficha nova. */
    public static String recusaMudar(Retrato quem, Retrato antes, Retrato depois) {
        boolean nova = antes == null;
        if (nova) antes = Retrato.de(new Membro());
        boolean login = !nova && (!antes.nome.equals(depois.nome) || !antes.senha.equals(depois.senha));

        // Admin e Dev: só o Dev dá, tira ou mexe no acesso (a própria senha cada um muda)
        if (!quem.cargo.equals("DEV")) {
            boolean mudouCargo = !antes.cargo.equals(depois.cargo), propria = !nova && Objects.equals(quem.id, antes.id);
            if (mudouCargo && ALTOS.contains(depois.cargo)) return "Só o Dev pode dar este cargo.";
            if (ALTOS.contains(antes.cargo) && (mudouCargo || login && !propria)) return "Só o Dev pode mudar o acesso de um Admin ou Dev.";
        }
        if (quem.chefia()) return null;
        if (quem.cargo.equals("CONVIDADO")) return "Convidado só visualiza.";

        boolean minha = !nova && Objects.equals(quem.id, antes.id);
        if (nova && !quem.cargo.equals("LIDER") && quem.gere.isEmpty()) return "Só quem lidera ou gere o ministério pode cadastrar membros.";
        if (!minha && (login || !nova && !antes.foto.equals(depois.foto))) return "Nome, senha e foto só a própria pessoa ou a chefia podem mudar.";
        if (!antes.gere.equals(depois.gere) || !antes.lideraUnidade.equals(depois.lideraUnidade))
            return "Líder e Gestor do Be One e da Base só a chefia escolhe.";

        if (!antes.cargo.equals(depois.cargo)) {
            if (!quem.cargo.equals("LIDER") || CHEFIA.contains(antes.cargo) || !Set.of("MEMBRO", "LIDER", "CONVIDADO").contains(depois.cargo))
                return "Só a chefia pode dar ou tirar este cargo.";
            if (!depois.cargo.equals("LIDER") && (!depois.lidera.isEmpty() || !depois.lideraUnidade.isEmpty())) return "Esta pessoa ainda lidera outra área.";
        }

        Set<String> areas = diferenca(antes.depts, depois.depts);
        for (String d : uniao(antes.funcoes.keySet(), depois.funcoes.keySet()))
            if (!Objects.equals(antes.funcoes.get(d), depois.funcoes.get(d))) areas.add(d);
        Set<String> chefiaDaArea = diferenca(antes.lidera, depois.lidera); // quem lidera: só quem lidera acima muda
        // Sobra de um ministério em que a pessoa já não estava: limpar não é mexer na área dos outros
        Retrato a0 = antes, d = depois;
        Predicate<String> sobra = a -> !a.startsWith("FRONTLINE:") && !a0.depts.contains(a) && !d.depts.contains(a)
                && !d.lidera.contains(a) && !d.funcoes.containsKey(a);
        areas.removeIf(sobra);
        chefiaDaArea.removeIf(sobra);
        if (!chefiaDaArea.stream().allMatch(quem::cuidaDe)) return "Você só pode mudar o ministério que lidera.";
        for (String a : areas) {
            if (quem.cuidaDe(a)) continue;
            if (!quem.gereAUnidadeDe(a)) return "Você só pode mudar o ministério que lidera.";
            if (antes.depts.contains(a) && !depois.depts.contains(a)) return "O Gestor traz pessoas para os ministérios, mas só quem lidera tira.";
        }

        Predicate<String> doMeu = a -> quem.cuidaDe(a) || quem.gereAUnidadeDe(a);
        if (!minha && !nova && !antes.whatsapp.equals(depois.whatsapp)
                && uniao(antes.depts, depois.depts).stream().noneMatch(doMeu)) return "Esta pessoa não é do seu ministério.";
        return null;
    }

    /** Motivo para recusar a exclusão da ficha, ou null se pode. */
    public static String recusaExcluir(Retrato quem, Retrato alvo) {
        if (!quem.cargo.equals("DEV") && ALTOS.contains(alvo.cargo)) return "Só o Dev pode excluir um Admin ou Dev.";
        if (quem.chefia()) return null;
        Set<String> areas = uniao(alvo.depts, alvo.lidera);
        return !alvo.chefia() && !areas.isEmpty() && areas.stream().allMatch(quem::cuidaDe) ? null
                : "Só a chefia, ou quem lidera todos os ministérios da pessoa, pode excluir a ficha.";
    }

    private static Set<String> uniao(Set<String> a, Set<String> b) {
        Set<String> u = new HashSet<>(a);
        u.addAll(b);
        return u;
    }

    private static Set<String> diferenca(Set<String> a, Set<String> b) {
        Set<String> d = uniao(a, b);
        d.removeIf(x -> a.contains(x) && b.contains(x));
        return d;
    }
}
