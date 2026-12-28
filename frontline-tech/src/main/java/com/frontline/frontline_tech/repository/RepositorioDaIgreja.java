package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.DaIgreja;
import jakarta.persistence.EntityManager;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

import java.util.List;
import java.util.Optional;

/** Base de todos os repositórios: o registro de outra igreja, buscado por id, é como se não existisse. */
public class RepositorioDaIgreja<T, ID> extends SimpleJpaRepository<T, ID> {

    private final boolean daIgreja;

    public RepositorioDaIgreja(JpaEntityInformation<T, ?> info, EntityManager em) {
        super(info, em);
        daIgreja = DaIgreja.class.isAssignableFrom(info.getJavaType());
    }

    @Override
    public Optional<T> findById(ID id) {
        // Pela consulta, que passa pelo filtro; a busca direta do Hibernate 6.4 não passa
        return daIgreja ? findAllById(List.of(id)).stream().findFirst() : super.findById(id);
    }
}
