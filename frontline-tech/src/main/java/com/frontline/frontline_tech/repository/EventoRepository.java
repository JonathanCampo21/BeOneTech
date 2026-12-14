package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.Evento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoRepository extends JpaRepository<Evento, Long> {
    List<Evento> findAllByOrderByDataAsc();
}
