package com.frontline.frontline_tech.model;

import jakarta.persistence.*;

/** Evento do ano da juventude (acampamento, conferência). Não é escala: só divulga. */
@Entity
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String titulo;
    private String data;    // AAAA-MM-DD
    private String dataFim; // null = um dia só
    private String local;

    @Column(columnDefinition = "TEXT")
    private String descricao;

    @Column(length = 500)
    private String link;

    private String unidade; // FRONTLINE = toda a juventude, BEONE ou BASE

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getData() { return data; }
    public void setData(String data) { this.data = data; }
    public String getDataFim() { return dataFim; }
    public void setDataFim(String dataFim) { this.dataFim = dataFim; }
    public String getLocal() { return local; }
    public void setLocal(String local) { this.local = local; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public String getUnidade() { return unidade; }
    public void setUnidade(String unidade) { this.unidade = unidade; }
}
