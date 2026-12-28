package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

@Entity
public class Indisponibilidade extends DaIgreja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nomeMembro;
    private String data; // Vamos salvar no padrão "YYYY-MM-DD"
    private Long escalaId; // falta num evento do dia; vazio: a pessoa não pode o dia todo (e as faltas antigas)

    // --- Getters e Setters ---
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNomeMembro() {
        return nomeMembro;
    }

    public void setNomeMembro(String nomeMembro) {
        this.nomeMembro = nomeMembro;
    }

    public String getData() {
        return data;
    }

    public void setData(String data) {
        this.data = data;
    }

    public Long getEscalaId() { return escalaId; }

    public void setEscalaId(Long escalaId) { this.escalaId = escalaId; }
}