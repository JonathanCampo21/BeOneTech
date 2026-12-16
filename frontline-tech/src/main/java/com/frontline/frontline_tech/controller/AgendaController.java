package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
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

/** O calendário pessoal para assinar no celular. O app de calendário não faz login: a chave do link é a senha. */
@RestController
@RequestMapping("/api/agenda")
public class AgendaController {

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private EscalaRepository escalaRepository;

    @Value("${api.security.token.secret}")
    private String segredo;

    @GetMapping("/meu-link")
    public ResponseEntity<?> meuLink(Authentication quem) {
        return Membro.logado(quem, membroRepository::findById)
                .<ResponseEntity<?>>map(m -> ResponseEntity.ok(Map.of("caminho", "/api/agenda/" + m.getId() + "/" + AgendaPessoal.chave(segredo, m.getId()) + ".ics")))
                .orElse(ResponseEntity.status(403).build());
    }

    @GetMapping("/{id}/{chave}.ics")
    public ResponseEntity<String> calendario(@PathVariable Long id, @PathVariable String chave) {
        if (!AgendaPessoal.chaveValida(segredo, id, chave)) return ResponseEntity.notFound().build();
        return membroRepository.findById(id)
                .map(m -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                        .body(AgendaPessoal.ics(m, escalaRepository.findAll(), LocalDate.now(ZoneId.of("America/Sao_Paulo")))))
                .orElse(ResponseEntity.notFound().build());
    }
}
