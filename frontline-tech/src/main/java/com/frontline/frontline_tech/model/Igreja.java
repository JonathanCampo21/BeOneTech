package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

import java.util.List;

/** Cada igreja que usa o sistema. Só o Dev cadastra e muda (IgrejaController). */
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

    // Só na filha; vazio = responde direto à sede
    private Long regionalId;

    // null = ativa: a primeira igreja já existia antes desta coluna
    private Boolean ativa;

    // Guarda o que está desligado, e não o ligado: ministério novo no catálogo já nasce ligado
    @Column(length = 500)
    private String areasDesligadas;

    // Sigla (RJ), opcional: o Frontline Global filtra pela região dela
    @Column(length = 2)
    private String estado;

    protected Igreja() {}
    public Igreja(String nome, Tipo tipo) { this.nome = nome; this.tipo = tipo; }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public Tipo getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo; }
    public Long getRegionalId() { return regionalId; }
    public void setRegionalId(Long regionalId) { this.regionalId = regionalId; }
    public boolean isAtiva() { return !Boolean.FALSE.equals(ativa); }
    public void setAtiva(boolean ativa) { this.ativa = ativa; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    /** "BASE" = a unidade inteira; "BEONE:KIDS" = um ministério dela. */
    public List<String> getAreasDesligadas() { return Membro.separar(areasDesligadas); }
    public void setAreasDesligadas(List<String> areas) { this.areasDesligadas = String.join(", ", areas); }
}
