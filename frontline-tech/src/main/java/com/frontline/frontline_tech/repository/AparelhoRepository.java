package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.Aparelho;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AparelhoRepository extends JpaRepository<Aparelho, Long> {
    List<Aparelho> findByMembroIdIn(Collection<Long> membros);
    Optional<Aparelho> findByEndereco(String endereco);
    @Transactional void deleteByEnderecoAndMembroId(String endereco, Long membroId);
    @Transactional void deleteByMembroId(Long membroId);
}
