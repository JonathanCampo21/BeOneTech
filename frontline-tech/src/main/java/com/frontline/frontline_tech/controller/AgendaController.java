package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.EventoGlobalRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.service.AgendaPessoal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.function.Predicate;

/** O calendário pessoal para assinar no celular. O app de calendário não faz login: a chave do link é a senha. */
@RestController
@RequestMapping("/api/agenda")
public class AgendaController {

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private EscalaRepository escalaRepository;

    @Autowired
    private EventoGlobalRepository eventosDaSede;

    @Autowired
    private AreasLigadas areas;

    @Value("${api.security.token.secret}")
    private String segredo;

    @GetMapping("/meu-link")
    public ResponseEntity<?> meuLink(Authentication quem) {
        return Membro.logado(quem, membroRepository::findById)
                .<ResponseEntity<?>>map(m -> ResponseEntity.ok(Map.of("caminho", caminho(m))))
                .orElse(ResponseEntity.status(403).build());
    }

    /** Link novo: o antigo (encaminhado sem querer, por exemplo) para de funcionar. */
    @PostMapping("/novo-link")
    public ResponseEntity<?> novoLink(Authentication quem) {
        return Membro.logado(quem, membroRepository::findById)
                .<ResponseEntity<?>>map(m -> {
                    m.setVersaoAgenda((m.getVersaoAgenda() == null ? 0 : m.getVersaoAgenda()) + 1);
                    return ResponseEntity.ok(Map.of("caminho", caminho(membroRepository.save(m))));
                })
                .orElse(ResponseEntity.status(403).build());
    }

    private String caminho(Membro m) {
        return "/api/agenda/" + m.getId() + "/" + AgendaPessoal.chave(segredo, m.getId(), m.getVersaoAgenda()) + ".ics";
    }

    @GetMapping("/{id}/{chave}.ics")
    public ResponseEntity<String> calendario(@PathVariable Long id, @PathVariable String chave) {
        return IgrejaAtual.emTodas(() -> membroRepository.findById(id))
                .filter(m -> AgendaPessoal.chaveValida(segredo, id, m.getVersaoAgenda(), chave))
                .map(m -> { Predicate<String> ligada = areas.da(m.getIgrejaId()); return ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                        .body(AgendaPessoal.ics(m, IgrejaAtual.em(m.getIgrejaId(), escalaRepository::findAll).stream()
                                .filter(e -> ligada.test(e.getDepartamento())).toList(), eventosDaSede.findAllByOrderByInicioAscNomeAsc(), LocalDate.now(ZoneId.of("America/Sao_Paulo")))); })
                .orElse(ResponseEntity.notFound().build());
    }
}
