package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.Escala;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface EscalaRepository extends JpaRepository<Escala, Long> {
    
    // MÁGICA: O Spring Boot cria a consulta no banco sozinho pra filtrar pelo departamento!
    List<Escala> findByDepartamento(String departamento);

    Optional<Escala> findByCodigoLink(String codigoLink);

    List<Escala> findByData(String data);

    List<Escala> findByDataGreaterThanEqual(String dia);

    @Query("select e.departamento from Escala e where e.data >= :dia")
    List<String> areasAPartirDe(String dia);

    /** 1 = marcou agora; 0 = o lembrete deste dia já tinha saído. */
    @Transactional
    @Modifying
    @Query("update Escala e set e.lembreteDe = :data where e.id = :id and (e.lembreteDe is null or e.lembreteDe <> :data)")
    int marcarLembrete(Long id, String data);
}
