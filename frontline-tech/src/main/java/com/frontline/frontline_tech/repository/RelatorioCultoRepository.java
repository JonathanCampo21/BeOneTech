package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.RelatorioCulto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RelatorioCultoRepository extends JpaRepository<RelatorioCulto, Long> {
    Optional<RelatorioCulto> findByUnidadeAndData(String unidade, String data);
    List<RelatorioCulto> findByDataGreaterThanEqual(String dia);
}
