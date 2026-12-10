package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Migração única: o antigo texto "funcao" (funções de todos os ministérios misturadas) vira
 * funções por ministério. Só toca fichas que ainda têm o texto antigo e o apaga no fim,
 * então rodar de novo não muda nada.
 */
@Component
public class MigracaoFuncoes implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(MigracaoFuncoes.class);

    // shortcut: cópia de FUNCOES_POR_DEPARTAMENTO do membros.html, usada só nesta migração;
    // se o catálogo for usado em mais lugares, passe a servi-lo pela API.
    static final Map<String, List<String>> CATALOGO = Map.of(
            "LOUVOR", List.of("Vocal", "Violão", "Guitarra", "Baixo", "Bateria", "Teclado", "Ministro", "Diretor Musical"),
            "COMUNICAÇÃO", List.of("Fotografia", "Storymaker", "Transmissão", "Camera transmissão"),
            "SALT", List.of("Intercessão", "Conselheiro", "Apoio Logístico", "Líder de Célula"),
            "27+", List.of("Organização", "Apoio", "Conselheiro"),
            "JOIN", List.of("Líder", "Coordenador", "Boas Vindas"),
            "KIDS", List.of("Professor(a)", "Teatrinho", "Apoio Kids", "Louvor Kids"));

    private final MembroRepository repository;

    public MigracaoFuncoes(MembroRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        int migrados = 0;
        int senhas = 0;
        for (Membro m : repository.findAll()) {
            boolean mudouFuncoes = migrar(m);
            boolean mudouSenha = m.migrarSenhaAntiga();
            if (mudouFuncoes) migrados++;
            if (mudouSenha) senhas++;
            if (mudouFuncoes || mudouSenha) repository.save(m);
        }
        if (migrados > 0) log.info(">>> Funções por ministério: {} fichas migradas do formato antigo.", migrados);
        if (senhas > 0) log.info(">>> Senhas: {} trocadas de texto puro para hash.", senhas);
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
