package com.frontline.frontline_tech.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** A chave que identifica este site nos serviços de notificação. Uma linha só; trocar a chave desliga todos os aparelhos. */
@Entity
public class ChaveAvisos {

    @Id
    private Long id;

    @Column(nullable = false, length = 120)
    private String publica;

    @Column(nullable = false, length = 60)
    private String privada;

    protected ChaveAvisos() {}

    public ChaveAvisos(String publica, String privada) {
        this.id = 1L;
        this.publica = publica;
        this.privada = privada;
    }

    public String getPublica() { return publica; }
    public String getPrivada() { return privada; }
}
