package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

@Entity
public class Igreja {

    public enum Tipo { SEDE, REGIONAL, FILHA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Tipo tipo;

    protected Igreja() {}
    public Igreja(String nome, Tipo tipo) { this.nome = nome; this.tipo = tipo; }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public Tipo getTipo() { return tipo; }
}
