package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

/** Quantas pessoas foram ao culto da unidade no dia. Quem furou a escala fica em Indisponibilidade, como na chamada. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"igreja_id", "unidade", "data"}))
public class RelatorioCulto extends DaIgreja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String unidade; // BEONE ou BASE

    @Column(nullable = false, length = 10)
    private String data; // "YYYY-MM-DD", como na escala

    private int pessoas;

    protected RelatorioCulto() {}
    public RelatorioCulto(String unidade, String data, int pessoas) { this.unidade = unidade; this.data = data; this.pessoas = pessoas; }

    public String getUnidade() { return unidade; }
    public String getData() { return data; }
    public int getPessoas() { return pessoas; }
    public void setPessoas(int pessoas) { this.pessoas = pessoas; }
}
