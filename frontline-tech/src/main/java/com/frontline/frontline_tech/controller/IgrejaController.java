package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Igreja.Tipo;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/** Cadastro das igrejas: só o Dev vê e muda. Igreja nunca é apagada, só desativada. */
@RestController
@RequestMapping("/api/igrejas")
public class IgrejaController {

    private final IgrejaRepository igrejas;
    private final MembroRepository membros;
    private final EscalaRepository escalas;

    public IgrejaController(IgrejaRepository igrejas, MembroRepository membros, EscalaRepository escalas) {
        this.igrejas = igrejas;
        this.membros = membros;
        this.escalas = escalas;
    }

    public record Pastor(String nome, String senha) {
        boolean vazio() { return (nome == null || nome.isBlank()) && (senha == null || senha.isBlank()); }
    }
    public record Dados(String nome, Tipo tipo, Long regionalId, String estado, Boolean ativa, List<String> areasDesligadas, Pastor pastor) {}
    public record Ficha(Long id, String nome, Tipo tipo, Long regionalId, String estado, boolean ativa, List<String> areasDesligadas,
                        long pessoas, List<PastorDela> pastores, boolean minha) {}
    /** veFilhas: abre o Frontline Global (só na sede e nas regionais). */
    public record PastorDela(Long id, String nome, boolean veFilhas) {}
    public record Marca(Long membroId, boolean ve) {}
    public record Uso(long pessoas, long escalas) {}

    @GetMapping
    public ResponseEntity<?> listar(Authentication quem) {
        return ehDev(quem) ? ResponseEntity.ok(fichas()) : recusar(SO_DEV);
    }

    private List<Ficha> fichas() {
        Long minha = IgrejaAtual.atual();
        return IgrejaAtual.emTodas(() -> {
            Map<Long, Long> pessoas = membros.pessoasPorIgreja().stream().collect(Collectors.toMap(l -> (Long) l[0], l -> (Long) l[1]));
            Map<Long, List<PastorDela>> pastores = membros.pastoresPorIgreja().stream()
                    .collect(Collectors.groupingBy(l -> (Long) l[0], Collectors.mapping(l -> new PastorDela((Long) l[1], (String) l[2], Boolean.TRUE.equals(l[3])), Collectors.toList())));
            return igrejas.findAll().stream().map(i -> new Ficha(i.getId(), i.getNome(), i.getTipo(), i.getRegionalId(), i.getEstado(), i.isAtiva(), i.getAreasDesligadas(),
                    pessoas.getOrDefault(i.getId(), 0L), pastores.getOrDefault(i.getId(), List.of()), i.getId().equals(minha))).toList();
        });
    }

    /** Antes de desligar: quantas pessoas e escalas de hoje em diante deixam de aparecer. areas = a lista nova, inteira. */
    @GetMapping("/{id}/uso")
    public ResponseEntity<?> uso(@PathVariable Long id, @RequestParam(defaultValue = "") List<String> areas, Authentication quem) {
        if (!ehDev(quem)) return recusar(SO_DEV);
        Igreja igreja = igrejas.findById(id).orElse(null);
        if (igreja == null) return ResponseEntity.notFound().build();
        java.util.function.Predicate<String> some = a -> AreasLigadas.ligada(igreja.getAreasDesligadas(), a) && !AreasLigadas.ligada(areas, a);
        String hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo")).toString();
        return ResponseEntity.ok(IgrejaAtual.em(id, () -> new Uso(
                membros.areasDasPessoas().stream().filter(l -> some.test((String) l[1])).map(l -> l[0]).distinct().count(),
                escalas.areasAPartirDe(hoje).stream().filter(some).count())));
    }

    @PostMapping
    public ResponseEntity<?> criar(@RequestBody Dados dados, Authentication quem) {
        if (!ehDev(quem)) return recusar(SO_DEV);
        // Sem ninguém dentro não haveria como entrar nela: a igreja nasce com o pastor
        if (dados.pastor() == null || dados.pastor().vazio()) return recusar("Escreva o nome e a senha do primeiro pastor.");
        return salvar(null, dados);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> mudar(@PathVariable Long id, @RequestBody Dados dados, Authentication quem) {
        if (!ehDev(quem)) return recusar(SO_DEV);
        Igreja igreja = igrejas.findById(id).orElse(null);
        return igreja == null ? ResponseEntity.notFound().build() : salvar(igreja, dados);
    }

    /** Pastor por pastor: quem acompanha as outras igrejas. */
    @PutMapping("/{id}/global")
    public ResponseEntity<?> marcarGlobal(@PathVariable Long id, @RequestBody Marca marca, Authentication quem) {
        if (!ehDev(quem)) return recusar(SO_DEV);
        Igreja igreja = igrejas.findById(id).orElse(null);
        if (igreja == null || marca.membroId() == null) return ResponseEntity.notFound().build();
        if (marca.ve() && igreja.getTipo() == Tipo.FILHA) return recusar("Uma igreja filha não acompanha outras.");
        return IgrejaAtual.em(id, () -> {
            Membro pastor = membros.findById(marca.membroId()).filter(m -> "PASTOR".equalsIgnoreCase(m.getCargo())).orElse(null);
            if (pastor == null) return recusar("Esta pessoa não é pastor desta igreja.");
            pastor.marcarVeFilhas(marca.ve());
            membros.save(pastor);
            return ResponseEntity.ok(new PastorDela(pastor.getId(), pastor.getNome(), marca.ve()));
        });
    }

    private ResponseEntity<?> salvar(Igreja atual, Dados d) {
        Long id = atual == null ? null : atual.getId();
        List<String> desligadas = AreasLigadas.conferir(d.areasDesligadas() == null ? List.of() : d.areasDesligadas()).orElse(null);
        String erro = erro(id, d, desligadas);
        if (erro != null) return recusar(erro);
        Pastor p = d.pastor() == null || d.pastor().vazio() ? null : d.pastor();
        Membro pastor = null;
        if (p != null) {
            if (p.nome() == null || p.nome().isBlank() || p.senha() == null || p.senha().isBlank()) return recusar("Escreva o nome e a senha do pastor.");
            String nome = AuthController.normalizar(p.nome());
            pastor = id == null ? null : IgrejaAtual.em(id, membros::findAll).stream()
                    .filter(m -> AuthController.normalizar(m.getNome()).equals(nome)).findFirst().orElse(null);
            if (pastor != null && !"PASTOR".equalsIgnoreCase(pastor.getCargo()))
                return recusar("Já existe alguém com este nome nesta igreja, com outro cargo. O pastor de lá muda o cargo na Gestão de usuários.");
            if (pastor == null) {
                pastor = new Membro();
                pastor.setNome(p.nome().trim());
                pastor.setCargo("PASTOR");
                pastor.setDepartamentos(new ArrayList<>());
            }
            pastor.setSenha(p.senha());
        }

        Igreja igreja = atual == null ? new Igreja(d.nome().trim(), d.tipo()) : atual;
        igreja.setNome(d.nome().trim());
        igreja.setTipo(d.tipo());
        igreja.setRegionalId(d.tipo() == Tipo.FILHA ? d.regionalId() : null);
        igreja.setEstado(d.estado() == null || d.estado().isBlank() ? null : d.estado());
        igreja.setAtiva(!Boolean.FALSE.equals(d.ativa()));
        igreja.setAreasDesligadas(desligadas);
        Long salva = igrejas.save(igreja).getId();
        Membro ficha = pastor;
        if (ficha != null) IgrejaAtual.em(salva, () -> membros.save(ficha));
        return ResponseEntity.ok(fichas().stream().filter(f -> f.id().equals(salva)).findFirst().orElseThrow());
    }

    private String erro(Long id, Dados d, List<String> desligadas) {
        if (d.nome() == null || d.nome().isBlank()) return "Escreva o nome da igreja.";
        if (d.tipo() == null) return "Escolha o tipo da igreja.";
        List<Igreja> outras = igrejas.findAll().stream().filter(i -> !i.getId().equals(id)).toList();
        String nome = AuthController.normalizar(d.nome());
        if (outras.stream().anyMatch(i -> AuthController.normalizar(i.getNome()).equals(nome))) return "Já existe uma igreja com este nome.";
        if (d.tipo() == Tipo.SEDE && outras.stream().anyMatch(i -> i.getTipo() == Tipo.SEDE)) return "Já existe uma sede cadastrada.";
        if (d.tipo() == Tipo.FILHA && d.regionalId() != null
                && outras.stream().noneMatch(i -> i.getId().equals(d.regionalId()) && i.getTipo() == Tipo.REGIONAL)) return "Escolha uma igreja regional.";
        if (d.estado() != null && !d.estado().isBlank() && !ESTADOS.contains(d.estado())) return "Escolha um estado da lista.";
        if (id != null && d.tipo() != Tipo.REGIONAL && outras.stream().anyMatch(i -> id.equals(i.getRegionalId())))
            return "Ainda há igrejas filhas ligadas a esta regional. Mude as filhas primeiro.";
        if (Boolean.FALSE.equals(d.ativa()) && IgrejaAtual.atual().equals(id)) return "Esta é a sua igreja: desativada, você também não entraria mais.";
        return desligadas == null ? "Deixe pelo menos uma área do Be One ou da Base ligada." : null;
    }

    private static final Set<String> ESTADOS = Set.of("AC", "AL", "AM", "AP", "BA", "CE", "DF", "ES", "GO", "MA", "MG", "MS", "MT", "PA", "PB", "PE", "PI", "PR", "RJ", "RN", "RO", "RR", "RS", "SC", "SE", "SP", "TO");
    private static final String SO_DEV = "Só o Dev cuida do cadastro das igrejas.";

    private boolean ehDev(Authentication quem) {
        return Membro.logado(quem, membros::findById).map(m -> "DEV".equalsIgnoreCase(String.valueOf(m.getCargo()).trim())).orElse(false);
    }

    // 409 e não 403: no site, 403 quer dizer login vencido e derruba a sessão
    private static ResponseEntity<?> recusar(String motivo) { return ResponseEntity.status(409).body(motivo); }
}
