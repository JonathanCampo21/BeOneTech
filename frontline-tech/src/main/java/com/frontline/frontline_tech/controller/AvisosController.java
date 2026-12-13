package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.model.Aparelho;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.AparelhoRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.service.AvisosService;
import com.frontline.frontline_tech.service.PushCripto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Cada pessoa liga e desliga os avisos dos próprios aparelhos. */
@RestController
@RequestMapping("/api/avisos")
public class AvisosController {

    /** O que o navegador entrega em PushSubscription.toJSON(). */
    public record Inscricao(String endpoint, Map<String, String> keys) {}

    private final AparelhoRepository aparelhos;
    private final MembroRepository membros;
    private final AvisosService avisos;

    public AvisosController(AparelhoRepository aparelhos, MembroRepository membros, AvisosService avisos) {
        this.aparelhos = aparelhos;
        this.membros = membros;
        this.avisos = avisos;
    }

    @GetMapping("/chave")
    public Map<String, String> chave() { return Map.of("chave", avisos.chave().getPublica()); }

    // Aparelho que já estava ligado passa para quem entrou agora
    @PostMapping("/aparelho")
    public synchronized ResponseEntity<?> ligar(@RequestBody Inscricao i, Authentication quem) {
        Membro eu = Membro.logado(quem, membros::findById).orElse(null);
        if (eu == null) return ResponseEntity.status(403).build();
        String p256dh = i.keys() == null ? null : i.keys().get("p256dh"), auth = i.keys() == null ? null : i.keys().get("auth");
        if (!PushCripto.enderecoConfiavel(i.endpoint()) || i.endpoint().length() > 700 || !chavesValidas(p256dh, auth))
            return ResponseEntity.badRequest().body("Este navegador não mandou um endereço de avisos válido.");

        Aparelho a = aparelhos.findByEndereco(i.endpoint()).orElseGet(Aparelho::new);
        boolean novo = a.getId() == null;
        a.setMembroId(eu.getId());
        a.setEndereco(i.endpoint());
        a.setP256dh(p256dh);
        a.setAuth(auth);
        aparelhos.save(a);
        if (novo) avisos.boasVindas(eu.getId());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/aparelho")
    public ResponseEntity<?> desligar(@RequestBody Inscricao i, Authentication quem) {
        Membro eu = Membro.logado(quem, membros::findById).orElse(null);
        if (eu == null) return ResponseEntity.status(403).build();
        aparelhos.deleteByEnderecoAndMembroId(i.endpoint(), eu.getId());
        return ResponseEntity.ok().build();
    }

    private static boolean chavesValidas(String p256dh, String auth) {
        try { return PushCripto.deBase64(p256dh).length == 65 && PushCripto.deBase64(auth).length == 16; }
        catch (RuntimeException e) { return false; }
    }
}
