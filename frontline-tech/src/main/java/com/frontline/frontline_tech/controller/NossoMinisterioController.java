package com.frontline.frontline_tech.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.Evento;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.model.PaginaMinisterio;
import com.frontline.frontline_tech.repository.EventoRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.repository.PaginaMinisterioRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.*;

/** "Nosso ministério": a página que o líder de cada ministério escreve e os eventos do ano da juventude. */
@RestController
@RequestMapping("/api")
public class NossoMinisterioController {

    public record Material(String nome, String link) {}
    public record Conteudo(String sobre, String horarios, Map<String, String> funcoes, List<Material> materiais) {}
    public record DadosEvento(String titulo, String data, String dataFim, String local, String descricao, String link, String unidade) {}

    public record Pastor(String nome, String foto) {}

    private static final String FINALIDADES = "FINALIDADES"; // linha da mesma tabela, com um texto por unidade
    private static final Conteudo VAZIO = new Conteudo("", "", Map.of(), List.of());

    private final PaginaMinisterioRepository paginas;
    private final EventoRepository eventos;
    private final MembroRepository membros;
    private final ObjectMapper mapper;

    public NossoMinisterioController(PaginaMinisterioRepository paginas, EventoRepository eventos, MembroRepository membros, ObjectMapper mapper) {
        this.paginas = paginas;
        this.eventos = eventos;
        this.membros = membros;
        this.mapper = mapper;
    }

    @GetMapping("/ministerio")
    public Conteudo pagina(@RequestParam String area) throws JsonProcessingException {
        PaginaMinisterio p = paginas.findById(CatalogoUnidades.normalizar(area)).orElse(null);
        return p == null ? VAZIO : mapper.readValue(p.getConteudo(), Conteudo.class);
    }

    @PutMapping("/ministerio")
    public ResponseEntity<?> salvarPagina(@RequestParam String area, @RequestBody Conteudo c, Authentication quem) {
        Retrato autor = autor(quem);
        if (autor == null) return ResponseEntity.status(403).build();
        String chave = CatalogoUnidades.normalizar(area);
        if (chave.startsWith("FRONTLINE:") || CatalogoUnidades.unidadeDe(chave).ministerios().stream()
                .noneMatch(m -> m.chave().equals(CatalogoUnidades.ministerioDe(chave)))) return erro("Ministério desconhecido.");
        if (!autor.cuidaDe(chave)) return recusar("Só quem lidera este ministério pode mudar a página.");

        Map<String, String> funcoes = new LinkedHashMap<>();
        if (c.funcoes() != null) c.funcoes().forEach((f, t) -> { if (!limpo(t).isEmpty()) funcoes.put(f, limpo(t)); });
        List<Material> materiais = c.materiais() == null ? List.of()
                : c.materiais().stream().map(m -> new Material(limpo(m.nome()), limpo(m.link()))).toList();
        if (limpo(c.sobre()).length() > 3000 || limpo(c.horarios()).length() > 1000 || funcoes.size() > 40 || materiais.size() > 40
                || funcoes.entrySet().stream().anyMatch(f -> f.getKey().length() > 100 || f.getValue().length() > 600)) return erro("Texto grande demais.");
        for (Material m : materiais) {
            if (m.nome().isEmpty() || m.nome().length() > 120) return erro("Escreva o nome de cada material.");
            if (!linkBom(m.link())) return erro("O link de \"" + m.nome() + "\" precisa começar com https://");
        }
        try {
            paginas.save(new PaginaMinisterio(chave, mapper.writeValueAsString(new Conteudo(limpo(c.sobre()), limpo(c.horarios()), funcoes, materiais))));
        } catch (JsonProcessingException e) {
            return erro("Não foi possível ler o texto.");
        }
        return ResponseEntity.ok().build();
    }

    /** Quem está à frente do Frontline. Só nome e foto: telefone não sai daqui. */
    @GetMapping("/ministerio/pastor")
    public List<Pastor> pastor() {
        return membros.findByCargoOrderByNomeAsc("PASTOR").stream().map(m -> new Pastor(m.getNome(), m.getFotoPerfil())).toList();
    }

    /** Para que existem o Frontline, a Be One e a Base: unidade -> texto. */
    @GetMapping("/finalidades")
    public Map<?, ?> finalidades() throws JsonProcessingException {
        PaginaMinisterio p = paginas.findById(FINALIDADES).orElse(null);
        return p == null ? Map.of() : mapper.readValue(p.getConteudo(), Map.class);
    }

    @PutMapping("/finalidades")
    public ResponseEntity<?> salvarFinalidades(@RequestBody Map<String, String> textos, Authentication quem) throws JsonProcessingException {
        ResponseEntity<?> nao = recusaSemFrontline(quem, "Só a liderança do Frontline pode mudar este texto.");
        if (nao != null) return nao;
        Map<String, String> limpos = new LinkedHashMap<>();
        for (var u : CatalogoUnidades.UNIDADES) {
            String texto = limpo(textos.get(u.chave()));
            if (texto.length() > 1500) return erro("Texto grande demais.");
            if (!texto.isEmpty()) limpos.put(u.chave(), texto);
        }
        paginas.save(new PaginaMinisterio(FINALIDADES, mapper.writeValueAsString(limpos)));
        return ResponseEntity.ok().build();
    }

    @GetMapping("/eventos")
    public List<Evento> eventos() {
        return eventos.findAllByOrderByDataAsc();
    }

    @PostMapping("/eventos")
    public ResponseEntity<?> criarEvento(@RequestBody DadosEvento d, Authentication quem) {
        ResponseEntity<?> nao = recusaEventos(quem);
        return nao != null ? nao : guardar(new Evento(), d);
    }

    @PutMapping("/eventos/{id}")
    public ResponseEntity<?> mudarEvento(@PathVariable Long id, @RequestBody DadosEvento d, Authentication quem) {
        ResponseEntity<?> nao = recusaEventos(quem);
        if (nao != null) return nao;
        Evento e = eventos.findById(id).orElse(null);
        return e == null ? ResponseEntity.notFound().build() : guardar(e, d);
    }

    @DeleteMapping("/eventos/{id}")
    public ResponseEntity<?> apagarEvento(@PathVariable Long id, Authentication quem) {
        ResponseEntity<?> nao = recusaEventos(quem);
        if (nao != null) return nao;
        eventos.findById(id).ifPresent(eventos::delete);
        return ResponseEntity.ok().build();
    }

    private ResponseEntity<?> guardar(Evento e, DadosEvento d) {
        String titulo = limpo(d.titulo()), local = limpo(d.local()), descricao = limpo(d.descricao()), link = limpo(d.link()), unidade = limpo(d.unidade());
        if (titulo.isEmpty() || titulo.length() > 120) return erro("Escreva o nome do evento.");
        if (local.length() > 200 || descricao.length() > 2000) return erro("Texto grande demais.");
        if (!link.isEmpty() && !linkBom(link)) return erro("O link precisa começar com https://");
        if (CatalogoUnidades.UNIDADES.stream().noneMatch(u -> u.chave().equals(unidade))) return erro("Escolha para quem é o evento.");
        LocalDate inicio, fim;
        try {
            inicio = LocalDate.parse(limpo(d.data()));
            fim = limpo(d.dataFim()).isEmpty() ? inicio : LocalDate.parse(limpo(d.dataFim()));
        } catch (DateTimeException x) {
            return erro("Confira a data do evento.");
        }
        if (fim.isBefore(inicio)) return erro("O evento termina antes de começar. Confira as datas.");
        e.setTitulo(titulo);
        e.setLocal(local);
        e.setDescricao(descricao);
        e.setLink(link);
        e.setUnidade(unidade);
        e.setData(inicio.toString());
        e.setDataFim(fim.equals(inicio) ? null : fim.toString());
        return ResponseEntity.ok(eventos.save(e));
    }

    private ResponseEntity<?> recusaEventos(Authentication quem) {
        return recusaSemFrontline(quem, "Só a liderança do Frontline pode mudar os eventos.");
    }

    /** O que é da juventude toda: só a chefia e quem lidera pelo Frontline. */
    private ResponseEntity<?> recusaSemFrontline(Authentication quem, String motivo) {
        Retrato autor = autor(quem);
        if (autor == null) return ResponseEntity.status(403).build();
        boolean pode = autor.chefia() || autor.cargo().equals("LIDER") && autor.lidera().stream().anyMatch(a -> a.startsWith("FRONTLINE:"));
        return pode ? null : recusar(motivo);
    }

    private Retrato autor(Authentication quem) {
        return Membro.logado(quem, membros::findById).map(Retrato::de).orElse(null);
    }

    private static String limpo(String s) { return s == null ? "" : s.trim(); }

    private static boolean linkBom(String s) { return s.length() <= 500 && s.matches("(?i)https?://\\S+"); }

    private static ResponseEntity<?> erro(String motivo) { return ResponseEntity.badRequest().body(motivo); }

    // 409 e não 403: no site, 403 quer dizer login vencido e derruba a sessão
    private static ResponseEntity<?> recusar(String motivo) { return ResponseEntity.status(409).body(motivo); }
}
