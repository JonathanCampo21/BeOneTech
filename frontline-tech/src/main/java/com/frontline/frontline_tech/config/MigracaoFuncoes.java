package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IgrejaRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Migração única: o antigo texto "funcao" (funções de todos os ministérios misturadas) vira
 * funções por ministério. Só toca fichas que ainda têm o texto antigo e o apaga no fim,
 * então rodar de novo não muda nada.
 */
@Component
public class MigracaoFuncoes implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(MigracaoFuncoes.class);

    static final Map<String, List<String>> CATALOGO = CatalogoUnidades.funcoesDaUnidade("BEONE");

    private final MembroRepository repository;
    private final EscalaRepository escalas;
    private final IgrejaRepository igrejas;

    public MigracaoFuncoes(MembroRepository repository, EscalaRepository escalas, IgrejaRepository igrejas) {
        this.repository = repository;
        this.escalas = escalas;
        this.igrejas = igrejas;
    }

    @Override
    public void run(String... args) {
        for (Igreja i : igrejas.findAll()) IgrejaAtual.em(i.getId(), () -> { migrarIgreja(); return null; });
    }

    private void migrarIgreja() {
        int migrados = 0;
        int senhas = 0;
        int unidades = 0;
        for (Membro m : repository.findAll()) {
            boolean mudouFuncoes = migrar(m);
            boolean mudouSenha = m.migrarSenhaAntiga();
            boolean mudouUnidade = prefixarUnidade(m);
            boolean mudouLideranca = LiderancaFrontline.sincronizar(m, null);
            mudouLideranca |= tirarFuncoesRemovidas(m);
            mudouLideranca |= gestorSoDeUnidade(m);
            if (mudouFuncoes) migrados++;
            if (mudouSenha) senhas++;
            if (mudouUnidade) unidades++;
            if (mudouFuncoes || mudouSenha || mudouUnidade || mudouLideranca) repository.save(m);
        }
        for (Escala e : escalas.findAll()) {
            boolean mudouUnidade = prefixarUnidade(e);
            boolean semCodigo = e.getCodigoLink() == null;
            if (semCodigo) e.garantirCodigoLink();
            if (mudouUnidade) unidades++;
            if (mudouUnidade || semCodigo) escalas.save(e);
        }
        if (unidades > 0) log.info(">>> Unidades: {} fichas e escalas passaram para a Be One.", unidades);
        if (migrados > 0) log.info(">>> Funções por ministério: {} fichas migradas do formato antigo.", migrados);
        if (senhas > 0) log.info(">>> Senhas: {} trocadas de texto puro para hash.", senhas);
    }

    /** Chaves sem unidade viram Be One (BEONE:LOUVOR). Devolve true se mudou algo; rodar de novo não muda nada. */
    public static boolean prefixarUnidade(Membro m) {
        boolean mudou = false;
        if (m.getDepartamentos() != null) {
            List<String> novos = m.getDepartamentos().stream().map(CatalogoUnidades::normalizar).distinct().toList();
            if (!novos.equals(m.getDepartamentos())) {
                m.setDepartamentos(new ArrayList<>(novos));
                mudou = true;
            }
        }
        Map<String, String> funcoes = new HashMap<>();
        m.getFuncoesPorDepartamento().forEach((d, f) -> funcoes.merge(CatalogoUnidades.normalizar(d), f, (a, b) -> a + ", " + b));
        if (!funcoes.equals(m.getFuncoesPorDepartamento())) {
            m.getFuncoesPorDepartamento().clear();
            m.getFuncoesPorDepartamento().putAll(funcoes);
            mudou = true;
        }
        List<String> lider = Membro.separar(m.getLiderDe());
        if (!lider.isEmpty()) {
            String novo = String.join(", ", lider.stream().map(CatalogoUnidades::normalizar).distinct().toList());
            if (!novo.equals(m.getLiderDe())) {
                m.setLiderDe(novo);
                mudou = true;
            }
        }
        return mudou;
    }

    // Funções que saíram do catálogo: saem das fichas só no ministério de onde saíram (a Técnica segue com Transmissão)
    static final Map<String, Set<String>> REMOVIDAS = Map.of(
            "COMUNICAÇÃO", Set.of("Transmissão", "Camera transmissão"),
            "SALT", Set.of("Conselheiro", "Líder de Célula"),
            "JOIN", Set.of("Líder"),
            "KIDS", Set.of("Professor(a)", "Teatrinho", "Louvor Kids"));

    /** Tira da ficha as funções REMOVIDAS. Devolve true se mudou; rodar de novo não muda nada. */
    public static boolean tirarFuncoesRemovidas(Membro m) {
        boolean mudou = false;
        for (String area : new ArrayList<>(m.getFuncoesPorDepartamento().keySet())) {
            Set<String> fora = REMOVIDAS.getOrDefault(CatalogoUnidades.ministerioDe(area), Set.of());
            List<String> antes = Membro.separar(m.getFuncoesPorDepartamento().get(area));
            List<String> ficam = antes.stream().filter(f -> fora.stream().noneMatch(f::equalsIgnoreCase)).toList();
            if (ficam.size() == antes.size()) continue;
            m.definirFuncoes(area, String.join(", ", ficam));
            mudou = true;
        }
        return mudou;
    }

    /** O Gestor passou a ser da unidade inteira: o de um ministério só (BEONE:SALT) sai, sem virar Gestor de tudo. */
    public static boolean gestorSoDeUnidade(Membro m) {
        List<String> antes = Membro.separar(m.getGestorDe());
        List<String> ficam = antes.stream().filter(u -> u.equals("BEONE") || u.equals("BASE")).toList();
        if (ficam.size() == antes.size()) return false;
        m.setGestorDe(String.join(", ", ficam));
        return true;
    }

    /** Escala sem ministério era do Louvor (o mesmo padrão que o PDF já usava). */
    public static boolean prefixarUnidade(Escala e) {
        String atual = e.getDepartamento();
        String novo = CatalogoUnidades.normalizar(atual == null || atual.isBlank() ? "LOUVOR" : atual);
        if (novo.equals(atual)) return false;
        e.setDepartamento(novo);
        return true;
    }

    /** Distribui o texto antigo de funções pelos ministérios da ficha. Devolve true se mudou algo. */
    static boolean migrar(Membro m) {
        List<String> funcoes = Membro.separar(m.getFuncaoLegada());
        if (funcoes.isEmpty()) return false;

        String cargo = String.valueOf(m.getCargo()).toUpperCase().trim();
        if (m.getDepartamentos() == null) m.setDepartamentos(new ArrayList<>());
        List<String> depts = m.getDepartamentos();

        // Ficha anterior aos ministérios: era do Louvor (era o que a listagem antiga assumia)
        if (depts.isEmpty() && !cargo.equals("CONVIDADO")) {
            depts.add("LOUVOR");
            if (cargo.equals("LIDER") && Membro.separar(m.getLiderDe()).isEmpty()) m.setLiderDe("LOUVOR");
        }

        if (m.getFuncoesPorDepartamento().isEmpty() && !depts.isEmpty()) {
            Map<String, List<String>> porDept = new LinkedHashMap<>();
            for (String f : funcoes) {
                List<String> donos = depts.size() == 1 ? depts
                        : depts.stream().filter(d -> CATALOGO.getOrDefault(d, List.of()).stream().anyMatch(f::equalsIgnoreCase)).toList();
                // Função fora do catálogo numa ficha com vários ministérios: fica no primeiro (o mais antigo)
                if (donos.isEmpty()) donos = List.of(depts.get(0));
                donos.forEach(d -> porDept.computeIfAbsent(d, k -> new ArrayList<>()).add(f));
            }
            porDept.forEach((d, fs) -> m.definirFuncoes(d, String.join(", ", fs)));
        }

        m.setFuncaoLegada(null);
        return true;
    }
}
