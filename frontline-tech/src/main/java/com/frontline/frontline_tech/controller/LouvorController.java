package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.Louvor;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.repository.LouvorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/louvores")
@CrossOrigin(origins = "*")
public class LouvorController {

    @Autowired
    private LouvorRepository louvorRepository;

    @Autowired
    private MembroRepository membroRepository;

    /** Resposta de recusa, ou null se pode. 409 e não 403: no site, 403 derruba a sessão. */
    private ResponseEntity<?> recusa(Authentication quem) {
        Retrato autor = Membro.logado(quem, membroRepository::findById).map(Retrato::de).orElse(null);
        if (autor == null) return ResponseEntity.status(403).build();
        String motivo = PermissaoArea.recusaLouvor(autor);
        return motivo == null ? null : ResponseEntity.status(409).body(motivo);
    }

    @GetMapping
    public List<Louvor> listarLouvores() {
        return louvorRepository.findAll();
    }

    @PostMapping
    public ResponseEntity<?> adicionarLouvor(@RequestBody Louvor novoLouvor, Authentication quem) {
        ResponseEntity<?> recusa = recusa(quem);
        if (recusa != null) return recusa;
        novoLouvor.setId(null);
        return ResponseEntity.ok(louvorRepository.save(novoLouvor));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> excluirLouvor(@PathVariable Long id, Authentication quem) {
        ResponseEntity<?> recusa = recusa(quem);
        if (recusa != null) return recusa;
        louvorRepository.deleteById(id);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> atualizarLouvor(@PathVariable Long id, @RequestBody Louvor louvorAtualizado, Authentication quem) {
        ResponseEntity<?> recusa = recusa(quem);
        if (recusa != null) return recusa;
        return louvorRepository.findById(id)
                .map(louvor -> {
                    louvor.setTitulo(louvorAtualizado.getTitulo());
                    louvor.setTom(louvorAtualizado.getTom());
                    louvor.setArtista(louvorAtualizado.getArtista());

                    louvor.setBpm(louvorAtualizado.getBpm());
                    louvor.setCompasso(louvorAtualizado.getCompasso()); // SALVA COMPASSO
                    louvor.setImagemUrl(louvorAtualizado.getImagemUrl());
                    louvor.setLinkCifra(louvorAtualizado.getLinkCifra());
                    louvor.setLinkLetra(louvorAtualizado.getLinkLetra());
                    louvor.setLinkVs(louvorAtualizado.getLinkVs());
                    louvor.setLinkYoutube(louvorAtualizado.getLinkYoutube()); // SALVA YOUTUBE

                    Louvor salvo = louvorRepository.save(louvor);
                    return ResponseEntity.<Object>ok(salvo);
                })
                .orElse(ResponseEntity.notFound().build());
    }
}