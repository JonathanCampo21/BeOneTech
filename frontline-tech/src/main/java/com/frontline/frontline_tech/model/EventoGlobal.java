package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

/** Evento da sede (Agenda global). Não é de uma igreja: aparece no calendário de todas. Datas em AAAA-MM-DD, como na Escala. */
@Entity
public class EventoGlobal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 10)
    private String inicio;

    // Último dia, contando ele; evento de um dia só repete o início
    @Column(nullable = false, length = 10)
    private String fim;

    @Column(length = 300)
    private String detalhes;

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getInicio() { return inicio; }
    public String getFim() { return fim; }
    public String getDetalhes() { return detalhes; }

    public EventoGlobal com(String nome, String inicio, String fim, String detalhes) {
        this.nome = nome;
        this.inicio = inicio;
        this.fim = fim;
        this.detalhes = detalhes;
        return this;
    }
}
