package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.IgrejaRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.security.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private IgrejaRepository igrejaRepository;

    @Autowired
    private TokenService tokenService;

    private static final int MAX_ERROS = 5;
    private static final Duration PAUSA = Duration.ofMinutes(5);

    /** Tentativas seguidas sem acertar e a hora da última que contou. Só entram nomes cadastrados. */
    private record Tentativas(int quantas, Instant ultima) {}

    // shortcut: fica na memória e zera quando o servidor reinicia; levar ao banco se houver mais de um servidor
    private final Map<String, Tentativas> tentativas = new ConcurrentHashMap<>();
    private Clock relogio = Clock.systemUTC();

    @PostMapping("/login")
    public ResponseEntity login(@RequestBody Map<String, String> dadosLogin) {
        String nome = normalizar(dadosLogin.get("nome"));
        String senha = dadosLogin.getOrDefault("senha", "");

        // Em todas as igrejas: antes do login não se sabe de qual a pessoa é
        // Nome sem diferenciar maiúsculas, acentos e espaços; com nomes repetidos, vale o de senha certa; repetindo também a senha, a pessoa diz a igreja
        List<Membro> candidatos = IgrejaAtual.emTodas(membroRepository::findAll).stream()
                .filter(m -> normalizar(m.getNome()).equals(nome)).toList();
        if (nome.isEmpty() || candidatos.isEmpty()) {
            return ResponseEntity.status(401).body("Usuário não encontrado!");
        }
        // Conta antes de conferir a senha, para várias tentativas ao mesmo tempo não passarem do limite
        Instant agora = relogio.instant();
        Tentativas t = tentativas.compute(nome, (n, v) -> v == null || !agora.isBefore(v.ultima().plus(PAUSA))
                ? new Tentativas(1, agora) : new Tentativas(v.quantas() + 1, v.quantas() < MAX_ERROS ? agora : v.ultima()));
        if (t.quantas() > MAX_ERROS) {
            return ResponseEntity.status(429).body("Muitas tentativas com a senha errada. Espere 5 minutos e tente de novo.");
        }
        List<Membro> certos = candidatos.stream().filter(m -> m.confereSenha(senha)).toList();
        if (certos.isEmpty()) {
            return ResponseEntity.status(401).body("Senha incorreta!");
        }
        tentativas.remove(nome);

        // Daqui em diante a senha já está certa. 409 e não 403: o site trata 403 como login vencido
        List<Igreja> igrejas = igrejaRepository.findAllById(certos.stream().map(Membro::getIgrejaId).distinct().toList());
        List<Long> fechadas = igrejas.stream().filter(i -> !i.isAtiva()).map(Igreja::getId).toList();
        String escolhida = dadosLogin.get("igreja");
        List<Membro> podem = certos.stream().filter(m -> !fechadas.contains(m.getIgrejaId()))
                .filter(m -> escolhida == null || escolhida.equals(String.valueOf(m.getIgrejaId()))).toList();
        if (podem.isEmpty()) return ResponseEntity.status(409).body("O acesso da sua igreja está desativado.");
        List<Long> onde = podem.stream().map(Membro::getIgrejaId).distinct().toList();
        if (onde.size() > 1) return ResponseEntity.status(409).body(Map.of("igrejas", igrejas.stream().filter(i -> onde.contains(i.getId()))
                .map(i -> Map.of("id", i.getId(), "nome", i.getNome())).toList()));
        Membro membro = podem.get(0);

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
