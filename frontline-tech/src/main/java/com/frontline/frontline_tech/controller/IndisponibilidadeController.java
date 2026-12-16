package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Indisponibilidade;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IndisponibilidadeRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/indisponibilidade") // O endereço exato que o JS está procurando!
@CrossOrigin(origins = "*")
public class IndisponibilidadeController {

    @Autowired
    private IndisponibilidadeRepository repo;

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private EscalaRepository escalaRepository;

    // Lista TODAS as faltas do sistema
    @GetMapping
    public List<Indisponibilidade> listarTodas() {
        return repo.findAll();
    }

    // Busca quem não pode em uma data específica
    @GetMapping("/data/{data}")
    public List<Indisponibilidade> buscarPorData(@PathVariable String data) {
        return repo.findByData(data);
    }

    // A própria pessoa marca o dia em que não pode; quem lidera marca a falta na chamada
    @PostMapping
    public ResponseEntity<?> salvar(@RequestBody Indisponibilidade ind, Authentication quem) {
        ResponseEntity<?> recusa = recusa(quem, ind, true);
        if (recusa != null) return recusa;
        ind.setId(null);
        return ResponseEntity.ok(repo.save(ind));
    }

    // Deleta caso o membro mude de ideia e decida ir
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletar(@PathVariable Long id, Authentication quem) {
        Indisponibilidade ind = repo.findById(id).orElse(null);
        if (ind == null) return ResponseEntity.ok().build();
        ResponseEntity<?> recusa = recusa(quem, ind, false);
        if (recusa != null) return recusa;
        repo.deleteById(id);
        return ResponseEntity.ok().build();
    }

    /** Resposta de recusa, ou null se pode. 409 e não 403: no site, 403 derruba a sessão. */
    private ResponseEntity<?> recusa(Authentication quem, Indisponibilidade ind, boolean nova) {
        Membro autor = Membro.logado(quem, membroRepository::findById).orElse(null);
        if (autor == null) return ResponseEntity.status(403).build();
        String alvo = AuthController.normalizar(ind.getNomeMembro());
        Membro dono = membroRepository.findAll().stream()
                .filter(m -> AuthController.normalizar(m.getNome()).equals(alvo)).findFirst().orElse(null);
        boolean propria = !alvo.isEmpty() && alvo.equals(AuthController.normalizar(autor.getNome()));
        String motivo = PermissaoArea.recusaAusencia(Retrato.de(autor), dono == null ? null : Retrato.de(dono), propria);
        if (motivo == null && ind.getData() != null) {
            List<Escala> doDia = escalaRepository.findByData(ind.getData());
            if (ind.getEscalaId() != null) { // falta num evento: só ele conta
                doDia = doDia.stream().filter(e -> ind.getEscalaId().equals(e.getId())).toList();
                if (doDia.isEmpty() && nova) return ResponseEntity.status(409).body("Este evento não é desse dia."); // apagado depois: a falta ainda sai
            }
            motivo = PermissaoArea.recusaFaltaNaLiderancaFrontline(Retrato.de(autor), dono, propria, doDia);
        }
        return motivo == null ? null : ResponseEntity.status(409).body(motivo);
    }
}
