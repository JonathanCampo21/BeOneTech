package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.config.SaudeIgreja;
import com.frontline.frontline_tech.config.SaudeIgreja.*;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Como cada igreja está. A própria: a chefia dela. As outras (Frontline Global): só quem o Dev marcou, e só leitura.
 * É o único lugar em que o dado de uma igreja aparece em outra: nunca leva contato nem foto.
 */
@RestController
@RequestMapping("/api/saude")
public class SaudeController {

    private final IgrejaRepository igrejas;
    private final MembroRepository membros;
    private final EscalaRepository escalas;
    private final IndisponibilidadeRepository faltas;
    private final RelatorioCultoRepository relatorios;

    public SaudeController(IgrejaRepository igrejas, MembroRepository membros, EscalaRepository escalas,
                           IndisponibilidadeRepository faltas, RelatorioCultoRepository relatorios) {
        this.igrejas = igrejas;
        this.membros = membros;
        this.escalas = escalas;
        this.faltas = faltas;
        this.relatorios = relatorios;
    }

    /** dias: só ao abrir uma igreja. */
    public record Retorno(Long id, String nome, Igreja.Tipo tipo, Long regionalId, String estado, List<String> pastores, Saude saude, List<Dia> dias) {}

    @GetMapping
    public ResponseEntity<?> daMinha(Authentication quem) {
        if (!Membro.logado(quem, membros::findById).map(m -> Retrato.de(m).chefia()).orElse(false)) return recusar("Só o pastor vê estes números.");
        return ResponseEntity.ok(montar(igrejas.findById(IgrejaAtual.atual()).orElseThrow(), true));
    }

    @GetMapping("/igrejas")
    public ResponseEntity<?> listar(Authentication quem) {
        return acompanha(quem).<ResponseEntity<?>>map(lista -> ResponseEntity.ok(lista.stream().map(i -> montar(i, false)).toList()))
                .orElseGet(() -> recusar("Você não acompanha outras igrejas."));
    }

    @GetMapping("/igrejas/{id}")
    public ResponseEntity<?> abrir(@PathVariable Long id, Authentication quem) {
        return acompanha(quem).orElse(List.of()).stream().filter(i -> i.getId().equals(id)).findFirst()
                .<ResponseEntity<?>>map(i -> ResponseEntity.ok(montar(i, true))).orElseGet(() -> recusar("Você não acompanha esta igreja."));
    }

    /** As igrejas que a pessoa acompanha, sem a própria (só o Dev vê a dele aqui também). Vazio = não acompanha nenhuma. */
    private Optional<List<Igreja>> acompanha(Authentication quem) {
        Membro m = Membro.logado(quem, membros::findById).orElse(null);
        Igreja minha = igrejas.findById(IgrejaAtual.atual()).orElse(null);
        if (m == null || minha == null) return Optional.empty();
        boolean dev = Retrato.de(m).cargo().equals("DEV"), regional = minha.getTipo() == Igreja.Tipo.REGIONAL;
        if (!dev && (!m.isFrontlineGlobal() || minha.getTipo() == Igreja.Tipo.FILHA)) return Optional.empty();
        return Optional.of(igrejas.findAll().stream().filter(i -> i.isAtiva() && (dev || !i.getId().equals(minha.getId())))
                .filter(i -> dev || !regional || i.getTipo() == Igreja.Tipo.FILHA && minha.getId().equals(i.getRegionalId())).toList());
    }

    private Retorno montar(Igreja igreja, boolean comDias) {
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        String desde = hoje.minusDays(SaudeIgreja.DIAS_LIDOS).toString();
        Dados dados = IgrejaAtual.em(igreja.getId(), () -> {
            Map<Long, Set<String>> areas = membros.areasDasPessoas().stream()
                    .collect(Collectors.groupingBy(l -> (Long) l[0], Collectors.mapping(l -> (String) l[1], Collectors.toSet())));
            List<Ficha> pessoas = membros.nomesECargos().stream()
                    .map(l -> new Ficha((String) l[1], String.valueOf(l[2]).trim(), (String) l[3], areas.getOrDefault((Long) l[0], Set.of()))).toList();
            return new Dados(escalas.findByDataGreaterThanEqual(desde), faltas.findByDataGreaterThanEqual(desde),
                    relatorios.findByDataGreaterThanEqual(desde), pessoas, igreja.getAreasDesligadas());
        });
        List<String> pastores = dados.pessoas().stream().filter(p -> p.cargo().equals("PASTOR")).map(Ficha::nome).sorted().toList();
        return new Retorno(igreja.getId(), igreja.getNome(), igreja.getTipo(), igreja.getRegionalId(), igreja.getEstado(), pastores,
                SaudeIgreja.calcular(dados, hoje), comDias ? SaudeIgreja.dias(dados, hoje) : null);
    }

    // 409 e não 403: no site, 403 quer dizer login vencido e derruba a sessão
    private static ResponseEntity<?> recusar(String motivo) { return ResponseEntity.status(409).body(motivo); }
}
