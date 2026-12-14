package com.frontline.frontline_tech.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** O que o líder escreveu em "Nosso ministério". Uma linha por área; o conteúdo é um JSON lido e escrito inteiro. */
@Entity
public class PaginaMinisterio {

    @Id
    @Column(length = 60)
    private String area; // BEONE:LOUVOR

    @Column(columnDefinition = "MEDIUMTEXT")
    private String conteudo;

    protected PaginaMinisterio() {}

    public PaginaMinisterio(String area, String conteudo) {
        this.area = area;
        this.conteudo = conteudo;
    }

    public String getArea() { return area; }
    public String getConteudo() { return conteudo; }
}
