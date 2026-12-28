package com.frontline.frontline_tech.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.config.RegrasAvisos;
import com.frontline.frontline_tech.config.RegrasAvisos.Aviso;
import com.frontline.frontline_tech.model.Aparelho;
import com.frontline.frontline_tech.model.ChaveAvisos;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.AparelhoRepository;
import com.frontline.frontline_tech.repository.ChaveAvisosRepository;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IgrejaRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiFunction;

/** Avisos no celular (Web Push). Saem em segundo plano: um aviso que falha nunca atrapalha quem está salvando a escala. */
@Service
public class AvisosService {

    private static final Logger LOG = LoggerFactory.getLogger(AvisosService.class);
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AparelhoRepository aparelhos;
    private final ChaveAvisosRepository chaves;
    private final MembroRepository membros;
    private final EscalaRepository escalas;
    private final IgrejaRepository igrejas;
    private final ExecutorService fila = Executors.newSingleThreadExecutor(r -> new Thread(r, "avisos"));
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private ChaveAvisos chave;

    public AvisosService(AparelhoRepository aparelhos, ChaveAvisosRepository chaves, MembroRepository membros, EscalaRepository escalas, IgrejaRepository igrejas) {
        this.aparelhos = aparelhos;
        this.chaves = chaves;
        this.membros = membros;
        this.escalas = escalas;
        this.igrejas = igrejas;
    }

    @PreDestroy
    void terminar() { fila.shutdown(); }

    /** Criada na primeira vez e guardada no banco. Os dois endereços do site usam o mesmo banco: quem chega depois lê a do outro. */
    public synchronized ChaveAvisos chave() {
        if (chave == null) chave = chaves.findById(1L).orElseGet(() -> {
            try {
                KeyPair par = PushCripto.novoPar();
                return chaves.saveAndFlush(new ChaveAvisos(PushCripto.base64(PushCripto.publicaCrua(par.getPublic())),
                        PushCripto.base64(PushCripto.privadaCrua(par.getPrivate()))));
            } catch (DataIntegrityViolationException e) {
                return chaves.findById(1L).orElseThrow();
            } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
        });
        return chave;
    }

    public void escalaSalva(Escala e, String equipeAntes) {
        // Criada em cima da hora: o aviso de entrada já diz o dia, o lembrete viria logo atrás
        if (equipeAntes == null && e.getData() != null && e.getData().compareTo(hoje().plusDays(1).toString()) <= 0)
            escalas.marcarLembrete(e.getId(), e.getData());
        avisar((fichas, hoje) -> RegrasAvisos.aoSalvar(e, equipeAntes, fichas, hoje));
    }

    public void reuniaoRemarcada(Escala e, String tituloAntes, String dataAntes, String equipeAntes) {
        avisar((fichas, hoje) -> RegrasAvisos.aoRemarcar(e, tituloAntes, dataAntes, equipeAntes, fichas, hoje));
    }

    public void reuniaoCancelada(Escala e) {
        avisar((fichas, hoje) -> RegrasAvisos.aoCancelar(e, fichas, hoje));
    }

    public void presencaRecusada(Escala e, Membro quem) {
        avisar((fichas, hoje) -> RegrasAvisos.aoRecusar(e, quem, fichas, hoje));
    }

    public void boasVindas(Long membroId) {
        avisar((fichas, hoje) -> Optional.of(new Aviso(Set.of(membroId), "Avisos ativados", "É assim que você vai saber das suas escalas e reuniões.", "ativado")));
    }

    /** De dia, com o site acordado. Quem o acorda é o .github/workflows/acordar.yml: ao ligar, ele já confere os lembretes. */
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 */15 9-20 * * *", zone = "America/Sao_Paulo")
    public void lembrar() {
        int hora = LocalTime.now(BRASILIA).getHour();
        if (hora >= 9 && hora <= 20) lembrarTodas();
    }

    public void lembrarTodas() {
        for (Igreja i : igrejas.findAll()) IgrejaAtual.em(i.getId(), () -> { lembrarDaIgreja(i); return null; });
    }

    private void lembrarDaIgreja(Igreja igreja) {
        for (LocalDate dia : List.of(hoje(), hoje().plusDays(1)))
            for (Escala e : escalas.findByData(dia.toString()))
                // Só um servidor consegue marcar: ninguém recebe o mesmo lembrete duas vezes
                if (AreasLigadas.ligada(igreja, e.getDepartamento()) && escalas.marcarLembrete(e.getId(), e.getData()) == 1) avisar((fichas, hoje) -> RegrasAvisos.lembrete(e, fichas, hoje));
    }

    private static LocalDate hoje() { return LocalDate.now(BRASILIA); }

    private void avisar(BiFunction<List<Membro>, LocalDate, Optional<Aviso>> regra) {
        Long igreja = IgrejaAtual.atual(); // a fila é outra linha de execução: leva a igreja junto
        fila.execute(() -> {
            try (var escopo = IgrejaAtual.abrir(igreja)) {
                if (aparelhos.count() == 0) return;
                Aviso a = regra.apply(membros.findAll(), hoje()).orElse(null);
                if (a == null) return;
                byte[] corpo = JSON.writeValueAsBytes(Map.of("titulo", a.titulo(), "corpo", a.corpo(), "marca", a.marca()));
                for (Aparelho ap : aparelhos.findByMembroIdIn(a.para())) enviar(ap, corpo);
            } catch (Exception e) { LOG.warn("Aviso não enviado", e); }
        });
    }

    private void enviar(Aparelho ap, byte[] corpo) {
        try {
            URI destino = URI.create(ap.getEndereco());
            KeyPair par = PushCripto.parDeChaves(chave().getPublica(), chave().getPrivada());
            String cracha = JWT.create().withAudience("https://" + destino.getHost()).withSubject("https://be-one-tech.onrender.com")
                    .withExpiresAt(Instant.now().plus(Duration.ofHours(12)))
                    .sign(Algorithm.ECDSA256((ECPublicKey) par.getPublic(), (ECPrivateKey) par.getPrivate()));
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(destino).timeout(Duration.ofSeconds(15))
                    .header("Authorization", "vapid t=" + cracha + ", k=" + chave().getPublica())
                    .header("Content-Encoding", "aes128gcm").header("Content-Type", "application/octet-stream")
                    .header("TTL", "86400").header("Urgency", "high")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(PushCripto.cifrar(corpo, ap.getP256dh(), ap.getAuth()))).build(),
                    HttpResponse.BodyHandlers.ofString());
            // 404 e 410: a pessoa desativou ou desinstalou
            if (r.statusCode() == 404 || r.statusCode() == 410) aparelhos.delete(ap);
            else if (r.statusCode() >= 300) LOG.warn("Aviso recusado por {}: {} {}", destino.getHost(), r.statusCode(), r.body());
        } catch (InterruptedException e) { Thread.currentThread().interrupt();
        } catch (Exception e) { LOG.warn("Falha ao enviar para o aparelho {}", ap.getId(), e); }
    }
}
