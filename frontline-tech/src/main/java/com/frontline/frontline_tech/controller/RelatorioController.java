package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.config.EquipeDoCulto;
import com.frontline.frontline_tech.config.EquipeDoCulto.Pessoa;
import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.*;
import com.frontline.frontline_tech.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Relatório do culto: quem cuida do SALT da unidade lança quantas pessoas foram e quem furou a escala. */
@RestController
@RequestMapping("/api/relatorios/{unidade}")
public class RelatorioController {

    private static final int DIAS_NA_LISTA = 60, MAXIMO = 100_000;

    private final RelatorioCultoRepository relatorios;
    private final EscalaRepository escalas;
    private final IndisponibilidadeRepository faltas;
    private final MembroRepository membros;
    private final AreasLigadas areasLigadas;

    public RelatorioController(RelatorioCultoRepository relatorios, EscalaRepository escalas, IndisponibilidadeRepository faltas,
                               MembroRepository membros, AreasLigadas areasLigadas) {
        this.relatorios = relatorios;
        this.escalas = escalas;
        this.faltas = faltas;
        this.membros = membros;
        this.areasLigadas = areasLigadas;
    }

    public record Falta(Long escalaId, String nome) {}
    public record Dados(Integer pessoas, List<Falta> faltas) {}
    /** pessoas: null = ainda não lançado. */
    public record Culto(String data, Integer pessoas) {}
    public record Ficha(String data, Integer pessoas, List<Pessoa> equipe) {}

    /** Os cultos dos últimos dois meses, do mais novo ao mais antigo. */
    @GetMapping
    public ResponseEntity<?> listar(@PathVariable String unidade, Authentication quem) {
        String recusa = recusa(quem, unidade);
        if (recusa != null) return recusar(recusa);
        String hoje = hoje().toString(), desde = hoje().minusDays(DIAS_NA_LISTA).toString();
        Map<String, Integer> dias = new TreeMap<>(Comparator.reverseOrder());
        escalas.findByDataGreaterThanEqual(desde).stream().filter(e -> EquipeDoCulto.daUnidade(e, unidade) && e.getData().compareTo(hoje) <= 0)
                .forEach(e -> dias.put(e.getData(), null));
        relatorios.findByDataGreaterThanEqual(desde).stream().filter(r -> r.getUnidade().equals(unidade)).forEach(r -> dias.put(r.getData(), r.getPessoas()));
        return ResponseEntity.ok(dias.entrySet().stream().map(d -> new Culto(d.getKey(), d.getValue())).toList());
    }

    @GetMapping("/{data}")
    public ResponseEntity<?> abrir(@PathVariable String unidade, @PathVariable String data, Authentication quem) {
        String recusa = recusa(quem, unidade);
        if (recusa == null) recusa = recusaDia(data);
        return recusa == null ? ResponseEntity.ok(ficha(unidade, data)) : recusar(recusa);
    }

    /** Lançar de novo corrige: vale sempre o último envio, inclusive a lista de quem furou. */
    @PutMapping("/{data}")
    @Transactional
    public ResponseEntity<?> salvar(@PathVariable String unidade, @PathVariable String data, @RequestBody Dados dados, Authentication quem) {
        String recusa = recusa(quem, unidade);
        if (recusa == null) recusa = recusaDia(data);
        if (recusa != null) return recusar(recusa);
        if (dados.pessoas() == null || dados.pessoas() < 0 || dados.pessoas() > MAXIMO) return recusar("Escreva quantas pessoas foram ao culto.");

        List<Pessoa> equipe = ficha(unidade, data).equipe();
        Map<String, Pessoa> marcadas = new LinkedHashMap<>();
        for (Falta f : dados.faltas() == null ? List.<Falta>of() : dados.faltas()) {
            Pessoa p = equipe.stream().filter(x -> chave(x.escalaId(), x.nome()).equals(chave(f.escalaId(), f.nome()))).findFirst().orElse(null);
            if (p == null) return recusar("A escala deste culto mudou. Abra o relatório de novo.");
            if (!p.avisou()) marcadas.put(chave(p.escalaId(), p.nome()), p); // quem avisou não furou
        }

        RelatorioCulto r = relatorios.findByUnidadeAndData(unidade, data).orElseGet(() -> new RelatorioCulto(unidade, data, 0));
        r.setPessoas(dados.pessoas());
        relatorios.save(r);
        Set<Long> doCulto = new HashSet<>(equipe.stream().map(Pessoa::escalaId).toList());
        for (Indisponibilidade i : faltas.findByData(data))
            if (doCulto.contains(i.getEscalaId()) && marcadas.remove(chave(i.getEscalaId(), i.getNomeMembro())) == null) faltas.delete(i);
        for (Pessoa p : marcadas.values()) {
            Indisponibilidade i = new Indisponibilidade();
            i.setNomeMembro(p.nome());
            i.setData(data);
            i.setEscalaId(p.escalaId());
            faltas.save(i);
        }
        return ResponseEntity.ok(new Culto(data, r.getPessoas()));
    }

    private Ficha ficha(String unidade, String data) {
        List<Indisponibilidade> doDia = faltas.findByData(data);
        List<Pessoa> equipe = escalas.findByData(data).stream().filter(e -> EquipeDoCulto.daUnidade(e, unidade))
                .flatMap(e -> EquipeDoCulto.de(e, doDia).stream()).toList();
        return new Ficha(data, relatorios.findByUnidadeAndData(unidade, data).map(RelatorioCulto::getPessoas).orElse(null), equipe);
    }

    private static String chave(Long escala, String nome) { return escala + "|" + AuthController.normalizar(nome); }

    private static LocalDate hoje() { return LocalDate.now(ZoneId.of("America/Sao_Paulo")); }

    private String recusa(Authentication quem, String unidade) {
        if (!Set.of("BEONE", "BASE").contains(unidade)) return "Escolha Be One ou Base.";
        if (!Membro.logado(quem, membros::findById).map(m -> PermissaoArea.cuidaDaArea(Retrato.de(m), unidade + ":SALT")).orElse(false))
            return "Só quem lidera o SALT lança o relatório do culto.";
        return areasLigadas.daqui().test(unidade) ? null : AreasLigadas.RECUSA;
    }

    private static String recusaDia(String data) {
        try {
            return LocalDate.parse(data).isAfter(hoje()) ? "Este culto ainda não aconteceu." : null;
        } catch (DateTimeParseException x) { return "Escolha o dia do culto."; }
    }

    // 409 e não 403: no site, 403 quer dizer login vencido e derruba a sessão
    private static ResponseEntity<?> recusar(String motivo) { return ResponseEntity.status(409).body(motivo); }
}
