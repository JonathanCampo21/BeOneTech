package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.security.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private TokenService tokenService;

    @PostMapping("/login")
    public ResponseEntity login(@RequestBody Map<String, String> dadosLogin) {
        String nome = normalizar(dadosLogin.get("nome"));
        String senha = dadosLogin.getOrDefault("senha", "");

        // Nome sem diferenciar maiúsculas, acentos e espaços; com nomes repetidos, vale o de senha certa
        List<Membro> candidatos = membroRepository.findAll().stream()
                .filter(m -> normalizar(m.getNome()).equals(nome)).toList();
        if (nome.isEmpty() || candidatos.isEmpty()) {
            return ResponseEntity.status(401).body("Usuário não encontrado!");
        }
        Optional<Membro> membroOpt = candidatos.stream().filter(m -> m.confereSenha(senha)).findFirst();
        if (membroOpt.isEmpty()) {
            return ResponseEntity.status(401).body("Senha incorreta!");
        }
        Membro membro = membroOpt.get();

        // 3. Se tudo deu certo, gera o crachá (Token)
        String token = tokenService.gerarToken(membro);

        // Devolve o token e os dados do cara pro Front-end guardar no LocalStorage
        return ResponseEntity.ok(Map.of(
                "token", token,
                "id", membro.getId(),
                "nome", membro.getNome(),
                "cargo", membro.getCargo()
        ));
    }

    static String normalizar(String texto) {
        if (texto == null) return "";
        String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
