package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.EventoGlobal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoGlobalRepository extends JpaRepository<EventoGlobal, Long> {
    List<EventoGlobal> findAllByOrderByInicioAscNomeAsc();
}
