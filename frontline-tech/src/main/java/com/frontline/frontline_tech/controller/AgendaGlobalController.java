package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.model.EventoGlobal;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Os eventos que a sede marca para todas as igrejas. Todos veem; só quem vê o Frontline Global pela sede, e o Dev, mudam. */
@RestController
@RequestMapping("/api/agenda-global")
public class AgendaGlobalController {

    private final EventoGlobalRepository eventos;
    private final IgrejaRepository igrejas;
    private final MembroRepository membros;

    public AgendaGlobalController(EventoGlobalRepository eventos, IgrejaRepository igrejas, MembroRepository membros) {
        this.eventos = eventos;
        this.igrejas = igrejas;
        this.membros = membros;
    }

    public record Agenda(boolean podeEditar, List<EventoGlobal> eventos) {}
    public record Dados(String nome, String inicio, String fim, String detalhes) {}

    @GetMapping
    public Agenda listar(Authentication quem) { return new Agenda(podeEditar(quem), eventos.findAllByOrderByInicioAscNomeAsc()); }

    @PostMapping
    public ResponseEntity<?> criar(@RequestBody Dados d, Authentication quem) { return salvar(new EventoGlobal(), d, quem); }

    @PutMapping("/{id}")
    public ResponseEntity<?> mudar(@PathVariable Long id, @RequestBody Dados d, Authentication quem) {
        return salvar(eventos.findById(id).orElse(null), d, quem);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> apagar(@PathVariable Long id, Authentication quem) {
        if (!podeEditar(quem)) return recusar("Só a sede muda a Agenda global.");
        eventos.deleteById(id);
        return ResponseEntity.ok().build();
    }

    private ResponseEntity<?> salvar(EventoGlobal e, Dados d, Authentication quem) {
        if (!podeEditar(quem)) return recusar("Só a sede muda a Agenda global.");
        if (e == null) return recusar("Este evento foi apagado. Atualize a página.");
        String nome = limpo(d.nome()), detalhes = limpo(d.detalhes());
        if (nome.isEmpty() || nome.length() > 120) return recusar("Escreva o nome do evento, com até 120 letras.");
        if (detalhes.length() > 300) return recusar("Os detalhes podem ter até 300 letras.");
        LocalDate inicio = dia(d.inicio()), fim = limpo(d.fim()).isEmpty() ? inicio : dia(d.fim());
        if (inicio == null || fim == null) return recusar("Confira as datas do evento.");
        if (fim.isBefore(inicio)) return recusar("O último dia não pode ser antes do primeiro.");
        return ResponseEntity.ok(eventos.save(e.com(nome, inicio.toString(), fim.toString(), detalhes)));
    }

    private boolean podeEditar(Authentication quem) {
        return Membro.logado(quem, membros::findById).map(m -> "DEV".equalsIgnoreCase(m.getCargo()) || m.isFrontlineGlobal()
                && igrejas.findById(IgrejaAtual.atual()).filter(i -> i.getTipo() == Igreja.Tipo.SEDE).isPresent()).orElse(false);
    }

    /** Data de verdade e num ano possível (2027 digitado como 9027 não entra); senão, null. */
    private static LocalDate dia(String s) {
        try {
            LocalDate d = LocalDate.parse(limpo(s));
            return d.getYear() >= 2000 && d.getYear() < 2100 ? d : null;
        } catch (DateTimeParseException e) { return null; }
    }

    private static String limpo(String s) { return s == null ? "" : s.trim(); }

    // 409 e não 403: no site, 403 quer dizer login vencido e derruba a sessão
    private static ResponseEntity<?> recusar(String motivo) { return ResponseEntity.status(409).body(motivo); }
}
