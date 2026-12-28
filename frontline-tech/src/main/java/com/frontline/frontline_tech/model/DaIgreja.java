package com.frontline.frontline_tech.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.frontline.frontline_tech.config.IgrejaAtual;
import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;

/** Registro que pertence a uma igreja. O Hibernate preenche ao criar e filtra em toda consulta (IgrejaAtual). */
@MappedSuperclass
public abstract class DaIgreja {

    @TenantId
    @JsonIgnore // quem define é o servidor, nunca o corpo do pedido
    @Column(name = "igreja_id")
    private Long igrejaId;

    public Long getIgrejaId() { return igrejaId; }

    // Segunda trava: busca por id não passa pelo filtro do Hibernate, então o registro confere ao ser lido
    @PostLoad
    void conferirLeitura() {
        if (!IgrejaAtual.alcanca(igrejaId)) throw new IllegalStateException("Registro de outra igreja.");
    }

    @PrePersist @PreUpdate
    void conferirGravacao() {
        if (!IgrejaAtual.definida()) throw new IllegalStateException("Gravação sem igreja definida.");
    }
}
