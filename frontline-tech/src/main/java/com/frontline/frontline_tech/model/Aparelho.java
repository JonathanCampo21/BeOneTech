package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

/** Celular ou computador em que a pessoa ativou os avisos. O endereço e as chaves vêm do navegador. */
@Entity
public class Aparelho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long membroId;

    @Column(nullable = false, unique = true, length = 700)
    private String endereco;

    @Column(nullable = false, length = 120)
    private String p256dh;

    @Column(nullable = false, length = 60)
    private String auth;

    public Long getId() { return id; }

    public Long getMembroId() { return membroId; }
    public void setMembroId(Long membroId) { this.membroId = membroId; }

    public String getEndereco() { return endereco; }
    public void setEndereco(String endereco) { this.endereco = endereco; }

    public String getP256dh() { return p256dh; }
    public void setP256dh(String p256dh) { this.p256dh = p256dh; }

    public String getAuth() { return auth; }
    public void setAuth(String auth) { this.auth = auth; }
}
