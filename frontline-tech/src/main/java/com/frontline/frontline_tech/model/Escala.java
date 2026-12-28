package com.frontline.frontline_tech.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

import org.hibernate.annotations.DynamicUpdate;

import java.util.UUID;

@Entity
@DynamicUpdate // salvar a escala não pode desfazer a marca do lembrete, gravada por fora
public class Escala extends DaIgreja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String titulo; // Ex: Culto de Celebração
    private String data; // Ex: 15/05/2026

    // =====================================
    // NOVO: DEPARTAMENTO DA ESCALA
    // =====================================
    private String departamento; // Ex: LOUVOR, MIDIA, SALT, etc.

    @Column(columnDefinition = "TEXT")
    private String repertorio;

    @Column(columnDefinition = "TEXT")
    private String equipe;

    // Guardará as confirmações (Verde/Vermelho) em JSON
    @Column(columnDefinition = "TEXT")
    private String confirmacoes;

    // Código do link do WhatsApp: quem tem abre só esta escala, sem login. Aleatório porque o id dá para adivinhar.
    @Column(unique = true, length = 36)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String codigoLink;

    // Data para a qual o lembrete já saiu: se a escala muda de dia, lembra de novo
    @JsonIgnore
    @Column(length = 10)
    private String lembreteDe;

    @PrePersist
    @PreUpdate
    public void garantirCodigoLink() { if (codigoLink == null) codigoLink = UUID.randomUUID().toString(); }

    public String getCodigoLink() { return codigoLink; }

    // --- Getters e Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getData() { return data; }
    public void setData(String data) { this.data = data; }

    public String getRepertorio() { return repertorio; }
    public void setRepertorio(String repertorio) { this.repertorio = repertorio; }

    public String getEquipe() { return equipe; }
    public void setEquipe(String equipe) { this.equipe = equipe; }

    public String getConfirmacoes() { return confirmacoes; }
    public void setConfirmacoes(String confirmacoes) { this.confirmacoes = confirmacoes; }

    // --- Novos Getters e Setters do Departamento ---
    public String getDepartamento() { return departamento; }
    public void setDepartamento(String departamento) { this.departamento = departamento; }
}
