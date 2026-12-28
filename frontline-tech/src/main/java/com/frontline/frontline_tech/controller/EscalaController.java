package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.config.PermissaoArea;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.config.RegrasAvisos;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.LouvorRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import com.frontline.frontline_tech.service.AvisosService;
import com.frontline.frontline_tech.service.PdfService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/escalas")
@CrossOrigin(origins = "*") // Permite que o frontend converse com o backend sem erros de CORS
public class EscalaController {

    @Autowired
    private EscalaRepository escalaRepository;

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private LouvorRepository louvorRepository;

    @Autowired
    private PdfService pdfService;

    @Autowired
    private AvisosService avisos;

    @Autowired
    private AreasLigadas areas;

    // ATUALIZADO: Agora ele aceita filtrar pelo departamento se o Front-end pedir!
    @GetMapping
    public List<Escala> listarEscalas(@RequestParam(required = false) String departamento) {
        if (departamento != null && !departamento.trim().isEmpty()) {
            return ligadas(escalaRepository.findByDepartamento(CatalogoUnidades.normalizar(departamento)));
        }
        return ligadas(escalaRepository.findAll());
    }

    /** Só as de áreas ligadas nesta igreja; as outras continuam guardadas. */
    private List<Escala> ligadas(List<Escala> escalas) {
        Predicate<String> ligada = areas.daqui();
        return escalas.stream().filter(e -> ligada.test(e.getDepartamento())).toList();
    }

    /** O que a folha do link do WhatsApp mostra; sem as respostas de presença. */
    public record EscalaDoLink(String titulo, String data, String departamento, String equipe, String repertorio, List<MusicaDoLink> louvores) {}
    public record MusicaDoLink(String titulo, Integer bpm, String compasso) {}

    // Única leitura sem login. Reunião não vai por link.
    @GetMapping("/link/{codigo}")
    public ResponseEntity<EscalaDoLink> abrirPeloLink(@PathVariable String codigo) {
        return IgrejaAtual.emTodas(() -> escalaRepository.findByCodigoLink(codigo))
                .filter(e -> !PdfService.ehReuniao(e.getTitulo()) && areas.da(e.getIgrejaId()).test(e.getDepartamento()))
                .map(e -> ResponseEntity.ok(new EscalaDoLink(e.getTitulo(), e.getData(), e.getDepartamento(), e.getEquipe(), e.getRepertorio(), musicasDe(e))))
                .orElse(ResponseEntity.notFound().build());
    }

    /** Só as músicas do repertório desta escala, sem a lista da igreja. */
    private List<MusicaDoLink> musicasDe(Escala e) {
        Set<String> titulos = String.valueOf(e.getRepertorio()).lines()
                .map(l -> (l.contains("(") ? l.substring(0, l.lastIndexOf('(')) : l).trim().toLowerCase()).collect(Collectors.toSet());
        return IgrejaAtual.em(e.getIgrejaId(), louvorRepository::findAll).stream()
                .filter(l -> l.getTitulo() != null && titulos.contains(l.getTitulo().trim().toLowerCase()))
                .map(l -> new MusicaDoLink(l.getTitulo(), l.getBpm(), l.getCompasso())).toList();
    }

    @PostMapping
    public ResponseEntity<?> criarEscala(@RequestBody Escala novaEscala, Authentication quem) {
        novaEscala.setId(null);
        novaEscala.setDepartamento(chaveDaEscala(novaEscala.getDepartamento()));
        ResponseEntity<?> recusa = recusa(quem, PermissaoArea.ehReuniao(novaEscala.getTitulo()), novaEscala.getDepartamento());
        if (recusa != null) return recusa;
        Escala salva = escalaRepository.save(novaEscala);
        avisos.escalaSalva(salva, null);
        return ResponseEntity.ok(salva);
    }

    /** Resposta de recusa, ou null se quem pede lidera todas as áreas. 409 e não 403: no site, 403 derruba a sessão. */
    private ResponseEntity<?> recusa(Authentication quem, boolean reuniao, String... dela) {
        Retrato autor = Membro.logado(quem, membroRepository::findById).map(Retrato::de).orElse(null);
        if (autor == null) return ResponseEntity.status(403).build();
        String motivo = PermissaoArea.recusaEscala(autor, reuniao, dela);
        if (motivo == null && !Stream.of(dela).allMatch(areas.daqui())) motivo = AreasLigadas.RECUSA;
        return motivo == null ? null : ResponseEntity.status(409).body(motivo);
    }

    // Aba aberta antes da troca para Frontline ainda manda "LOUVOR": guarda já com a unidade (vazio = Louvor, como na migração)
    private static String chaveDaEscala(String departamento) {
        String c = CatalogoUnidades.normalizar(departamento);
        return c.isEmpty() ? "BEONE:LOUVOR" : c;
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> atualizarEscala(@PathVariable Long id, @RequestBody Escala escalaAtualizada, Authentication quem) {
        Escala atual = escalaRepository.findById(id).orElse(null);
        if (atual == null) return ResponseEntity.notFound().build();
        ResponseEntity<?> recusa = recusa(quem, PermissaoArea.ehReuniao(atual.getTitulo()) || PermissaoArea.ehReuniao(escalaAtualizada.getTitulo()),
                atual.getDepartamento(), chaveDaEscala(escalaAtualizada.getDepartamento()));
        if (recusa != null) return recusa;
        return Optional.of(atual)
                .map(escala -> {
                    String equipeAntes = escala.getEquipe() == null ? "" : escala.getEquipe();
                    String tituloAntes = escala.getTitulo(), dataAntes = escala.getData();
                    escala.setTitulo(escalaAtualizada.getTitulo());
                    escala.setData(escalaAtualizada.getData());
                    escala.setEquipe(escalaAtualizada.getEquipe());
                    escala.setRepertorio(escalaAtualizada.getRepertorio());
                    
                    // NOVO: Atualiza o departamento se houver alteração
                    escala.setDepartamento(chaveDaEscala(escalaAtualizada.getDepartamento()));

                    // PRESERVA AS CONFIRMAÇÕES DA EQUIPE
                    if (escalaAtualizada.getConfirmacoes() != null) escala.setConfirmacoes(escalaAtualizada.getConfirmacoes());
                    // Quem podia no dia antigo pode não poder no novo: todos confirmam de novo
                    boolean remarcada = RegrasAvisos.remarcada(escala, tituloAntes, dataAntes);
                    if (remarcada) escala.setConfirmacoes("{}");

                    Escala salva = escalaRepository.save(escala);
                    avisos.escalaSalva(salva, equipeAntes);
                    if (remarcada) avisos.reuniaoRemarcada(salva, tituloAntes, dataAntes, equipeAntes);
                    return ResponseEntity.ok(salva);
                })
                .get();
    }

    // Presença: muda só a resposta de quem está logado. Pelo PUT, duas pessoas respondendo ao mesmo tempo
    // apagavam a resposta uma da outra (cada aba mandava a lista inteira). synchronized: o site roda numa instância só.
    @PutMapping("/{id}/presenca")
    public synchronized ResponseEntity<?> responderPresenca(@PathVariable Long id, @RequestBody Map<String, String> corpo, Authentication quem) {
        String resposta = corpo.get("resposta");
        if (!"CONFIRMADO".equals(resposta) && !"RECUSADO".equals(resposta)) return ResponseEntity.badRequest().body("Resposta inválida.");
        Escala escala = escalaRepository.findById(id).orElse(null);
        Membro membro = Membro.logado(quem, membroRepository::findById).orElse(null);
        if (escala == null || membro == null) return ResponseEntity.notFound().build();

        // Guarda com o nome como está na escala: é por ele que as telas procuram a resposta
        boolean chamado = RegrasAvisos.deLideranca(escala)
                && (RegrasAvisos.chamadoParaReuniao(escala, membro) || List.of("PASTOR", "ADMIN").contains(membro.getCargo()));
        String eu = AuthController.normalizar(membro.getNome());
        Optional<String> naLista = String.valueOf(escala.getEquipe()).lines()
                .map(l -> l.lastIndexOf('(') > 0 ? l.substring(0, l.lastIndexOf('(')) : l).map(String::trim)
                .filter(n -> AuthController.normalizar(n).equals(eu)).findFirst();
        if (naLista.isEmpty() && !chamado) return ResponseEntity.status(409).body("Você não está nesta escala.");
        boolean jaTinhaRecusado;
        try {
            Map<String, Object> conf = new LinkedHashMap<>();
            if (escala.getConfirmacoes() != null && !escala.getConfirmacoes().isBlank())
                conf.putAll(JSON.readValue(escala.getConfirmacoes(), new TypeReference<Map<String, Object>>() {}));
            jaTinhaRecusado = "RECUSADO".equals(conf.put(naLista.orElse(membro.getNome()), resposta));
            escala.setConfirmacoes(JSON.writeValueAsString(conf));
        } catch (JsonProcessingException e) {
            return ResponseEntity.internalServerError().body("As respostas desta escala estão com defeito.");
        }
        Escala salva = escalaRepository.save(escala);
        if ("RECUSADO".equals(resposta) && !jaTinhaRecusado) avisos.presencaRecusada(salva, membro);
        return ResponseEntity.ok(salva);
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @DeleteMapping("/{id}")
    public ResponseEntity<?> excluirEscala(@PathVariable Long id, Authentication quem) {
        Escala e = escalaRepository.findById(id).orElse(null);
        if (e == null) return ResponseEntity.ok().build();
        ResponseEntity<?> recusa = recusa(quem, PermissaoArea.ehReuniao(e.getTitulo()), e.getDepartamento());
        if (recusa != null) return recusa;
        escalaRepository.delete(e);
        avisos.reuniaoCancelada(e);
        return ResponseEntity.ok().build();
    }

    // ATUALIZADO: O PDF agora respeita o departamento (para não imprimir a escala da Mídia junto com o Louvor)
    @GetMapping("/pdf")
    public ResponseEntity<byte[]> baixarEscalaPdf(
            @RequestParam(required = false) String mes,
            @RequestParam(required = false) String departamento,
            @RequestParam(required = false) Long id,
            @RequestParam(defaultValue = "false") boolean frontline) {
        try {
            List<Escala> escalasParaImprimir;
            String nomeArquivo = "Escalas_Frontline.pdf";

            if (id != null) {
                Escala escala = escalaRepository.findById(id).orElse(null);
                if (escala == null) return new ResponseEntity<>(HttpStatus.NOT_FOUND);

                escalasParaImprimir = ligadas(List.of(escala));
                nomeArquivo = "Escala_" + escala.getData() + ".pdf";

            } else {
                // Filtra pelo departamento primeiro, se houver
                List<Escala> baseList;
                if (departamento != null && !departamento.trim().isEmpty()) {
                    departamento = CatalogoUnidades.normalizar(departamento);
                    baseList = ligadas(escalaRepository.findByDepartamento(departamento));
                    nomeArquivo = "Escalas_" + departamento + ".pdf";
                } else {
                    baseList = ligadas(escalaRepository.findAll());
                }

                // Depois filtra pelo mês, se houver
                if (mes != null && !mes.trim().isEmpty()) {
                    escalasParaImprimir = baseList.stream()
                            .filter(e -> e.getData() != null && e.getData().startsWith(mes) && !PdfService.ehReuniao(e.getTitulo()))
                            .sorted(Comparator.comparing(Escala::getData))
                            .collect(Collectors.toList());
                    
                    nomeArquivo = "Escalas_" + (departamento != null ? departamento + "_" : "") + "Mes_" + mes + ".pdf";
                } else {
                    escalasParaImprimir = baseList;
                }
            }

            if (escalasParaImprimir.isEmpty()) {
                return new ResponseEntity<>(HttpStatus.NO_CONTENT);
            }

            byte[] pdfBytes = pdfService.gerarPdfEscala(escalasParaImprimir, id == null ? mes : null, frontline);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", nomeArquivo);

            return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);

        } catch (Exception e) {
            e.printStackTrace();
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}
