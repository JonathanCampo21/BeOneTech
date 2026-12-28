package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.Membro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

@Repository
public interface MembroRepository extends JpaRepository<Membro, Long> {
    
    /** Só a hora do acesso: salvar a ficha inteira a cada clique desfaria uma mudança feita por outra pessoa no mesmo instante. 0 = ficha não existe. */
    @Transactional
    @Modifying
    @Query("update Membro m set m.ultimaAtividade = :agora where m.id = :id")
    int registrarAcesso(Long id, LocalDateTime agora);

    /** De qual igreja é a ficha; vazio = ficha não existe. */
    @Query("select m.igrejaId from Membro m where m.id = :id")
    Optional<Long> igrejaDe(Long id);

    // O método antigo que o sistema já usava (NÃO PODEMOS APAGAR)
    Optional<Membro> findByNome(String nome);

    // Os métodos para listar em ordem alfabética
    List<Membro> findAllByOrderByNomeAsc();

    // O método para pesquisar e ordenar
    List<Membro> findByNomeContainingIgnoreCaseOrderByNomeAsc(String nome);

    // ---> NOVO: Busca apenas os membros que tenham o departamento especificado na lista deles!
    List<Membro> findByDepartamentosContainingOrderByNomeAsc(String departamento);
}
